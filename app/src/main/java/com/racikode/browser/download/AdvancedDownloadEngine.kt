package com.racikode.browser.download

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.webkit.CookieManager
import androidx.core.content.FileProvider
import com.racikode.browser.data.PreferencesManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Multi-threaded, pause/resume-capable Advanced Download Engine.
 * Supports HTTP Range segmented parallel downloads, persistent chunk offsets in SQLite,
 * live speed/ETA smoothing, blob/data URL saving, and Android 9-15+ MediaStore/FileProvider publishing.
 */
class AdvancedDownloadEngine(
    private val context: Context,
    private val preferences: PreferencesManager,
    private val dns: Dns = Dns.SYSTEM
) {
    private val db = DownloadDatabase(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val stagingDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "staging").apply { mkdirs() }
    private val privateFallbackDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "BrowserGuweh").apply { mkdirs() }

    private var semaphore = Semaphore(preferences.state.value.maxConcurrentDownloads)

    private val httpClient = OkHttpClient.Builder()
        .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
        .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
        .dns(dns)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val _downloads = MutableStateFlow(db.getAllDownloads())
    val downloads: StateFlow<List<DownloadItem>> = _downloads.asStateFlow()

    fun enqueueDownload(
        url: String,
        suggestedFileName: String? = null,
        mimeType: String = "application/octet-stream",
        userAgent: String = "",
        referer: String = "",
        threadCount: Int = preferences.state.value.downloadThreads
    ): DownloadItem {
        val id = UUID.randomUUID().toString()
        val resolvedName = DownloadChunkPlanner.resolveFileName(
            url = url,
            contentDisposition = suggestedFileName?.let { "filename=\"$it\"" },
            mimeType = mimeType
        )
        val partFile = File(stagingDir, "$id.part")
        val item = DownloadItem(
            id = id,
            url = url.trim(),
            fileName = resolvedName,
            mimeType = mimeType.ifBlank { "application/octet-stream" },
            threadCount = threadCount.coerceIn(1, 16),
            status = DownloadStatus.QUEUED,
            partFilePath = partFile.absolutePath,
            userAgent = userAgent,
            referer = referer
        )
        db.upsertDownload(item)
        _downloads.update { listOf(item) + it }
        launchDownloadJob(item)
        DownloadForegroundService.startService(context)
        return item
    }

    fun saveBase64Data(dataUri: String, suggestedFileName: String, mimeType: String) {
        scope.launch {
            runCatching {
                val base64Part = dataUri.substringAfter("base64,", "")
                if (base64Part.isEmpty()) return@launch
                val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                val id = UUID.randomUUID().toString()
                val fileName = DownloadChunkPlanner.resolveFileName(
                    url = suggestedFileName,
                    contentDisposition = "filename=\"$suggestedFileName\"",
                    mimeType = mimeType
                )
                val tempFile = File(stagingDir, "$id.part")
                tempFile.writeBytes(bytes)
                val (finalPath, contentUri) = publishCompletedFile(tempFile, fileName, mimeType)
                val item = DownloadItem(
                    id = id,
                    url = "blob://local",
                    fileName = fileName,
                    mimeType = mimeType.ifBlank { "application/octet-stream" },
                    totalBytes = bytes.size.toLong(),
                    downloadedBytes = bytes.size.toLong(),
                    threadCount = 1,
                    status = DownloadStatus.COMPLETED,
                    finalFilePath = finalPath,
                    contentUri = contentUri
                )
                db.upsertDownload(item)
                _downloads.update { listOf(item) + it }
                DownloadForegroundService.notifyCompleted(context, item)
            }
        }
    }

    fun pauseDownload(id: String) {
        activeJobs.remove(id)?.cancel()
        updateItem(id) { item ->
            if (item.status == DownloadStatus.RUNNING || item.status == DownloadStatus.QUEUED) {
                item.copy(status = DownloadStatus.PAUSED, speedBytesPerSec = 0L, etaSeconds = -1L)
            } else item
        }
    }

    fun resumeDownload(id: String) {
        val current = _downloads.value.firstOrNull { it.id == id } ?: return
        if (current.status == DownloadStatus.COMPLETED || current.status == DownloadStatus.RUNNING) return
        val resumed = current.copy(status = DownloadStatus.QUEUED, errorMessage = null, speedBytesPerSec = 0L)
        db.upsertDownload(resumed)
        replaceItem(resumed)
        launchDownloadJob(resumed)
        DownloadForegroundService.startService(context)
    }

    fun retryDownload(id: String) {
        val current = _downloads.value.firstOrNull { it.id == id } ?: return
        db.saveChunks(id, emptyList())
        File(current.partFilePath).takeIf { it.exists() }?.delete()
        val reset = current.copy(
            downloadedBytes = 0L,
            speedBytesPerSec = 0L,
            etaSeconds = -1L,
            status = DownloadStatus.QUEUED,
            errorMessage = null
        )
        db.upsertDownload(reset)
        replaceItem(reset)
        launchDownloadJob(reset)
        DownloadForegroundService.startService(context)
    }

    fun cancelDownload(id: String) {
        activeJobs.remove(id)?.cancel()
        val item = _downloads.value.firstOrNull { it.id == id }
        if (item != null && item.partFilePath.isNotEmpty()) {
            File(item.partFilePath).takeIf { it.exists() }?.delete()
        }
        updateItem(id) {
            it.copy(status = DownloadStatus.CANCELLED, speedBytesPerSec = 0L, etaSeconds = -1L)
        }
    }

    fun deleteDownload(id: String, deleteDiskFile: Boolean = true) {
        activeJobs.remove(id)?.cancel()
        val item = _downloads.value.firstOrNull { it.id == id }
        if (item != null) {
            File(item.partFilePath).takeIf { it.exists() }?.delete()
            if (deleteDiskFile) {
                if (item.finalFilePath.isNotEmpty()) {
                    File(item.finalFilePath).takeIf { it.exists() }?.delete()
                }
                if (item.contentUri.startsWith("content://")) {
                    runCatching { context.contentResolver.delete(Uri.parse(item.contentUri), null, null) }
                }
            }
        }
        db.deleteDownload(id)
        _downloads.update { list -> list.filterNot { it.id == id } }
    }

    fun clearCompleted() {
        val completed = _downloads.value.filter { it.status == DownloadStatus.COMPLETED || it.status == DownloadStatus.CANCELLED }
        completed.forEach { db.deleteDownload(it.id) }
        _downloads.update { list ->
            list.filterNot { it.status == DownloadStatus.COMPLETED || it.status == DownloadStatus.CANCELLED }
        }
    }

    fun openDownload(item: DownloadItem): Boolean {
        val uri = resolvePlayableUri(item) ?: return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, item.mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun shareDownload(item: DownloadItem): Boolean {
        val uri = resolvePlayableUri(item) ?: return false
        return runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = item.mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share ${item.fileName}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    private fun resolvePlayableUri(item: DownloadItem): Uri? {
        if (item.contentUri.isNotEmpty()) {
            return Uri.parse(item.contentUri)
        }
        if (item.finalFilePath.isNotEmpty()) {
            val file = File(item.finalFilePath)
            if (file.exists()) {
                return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
        }
        return null
    }

    private fun launchDownloadJob(initialItem: DownloadItem) {
        val job = scope.launch {
            semaphore.withPermit {
                try {
                    executeDownload(initialItem)
                } catch (_: CancellationException) {
                    // Paused or cancelled cleanly
                } catch (t: Throwable) {
                    updateItem(initialItem.id) {
                        it.copy(
                            status = DownloadStatus.FAILED,
                            speedBytesPerSec = 0L,
                            etaSeconds = -1L,
                            errorMessage = t.message ?: "Download failed"
                        )
                    }
                } finally {
                    activeJobs.remove(initialItem.id)
                }
            }
        }
        activeJobs[initialItem.id] = job
    }

    private suspend fun executeDownload(initialItem: DownloadItem) {
        var workingItem = initialItem.copy(status = DownloadStatus.RUNNING, errorMessage = null)
        replaceItem(workingItem)
        db.upsertDownload(workingItem)

        val savedChunks = db.getChunks(workingItem.id).toMutableList()
        val probe = if (workingItem.totalBytes <= 0L || savedChunks.isEmpty()) {
            probeRemoteMetadata(workingItem)
        } else {
            RemoteProbe(
                totalBytes = workingItem.totalBytes,
                supportsRanges = workingItem.supportsRanges,
                fileName = workingItem.fileName,
                mimeType = workingItem.mimeType
            )
        }

        val finalName = if (initialItem.fileName.startsWith("download_") && probe.fileName != null) {
            probe.fileName
        } else {
            workingItem.fileName
        }

        val partFile = File(workingItem.partFilePath.ifEmpty { File(stagingDir, "${workingItem.id}.part").absolutePath })
        partFile.parentFile?.mkdirs()

        val chunks = if (savedChunks.isNotEmpty() && savedChunks.all { it.endByte >= 0 || probe.totalBytes < 0 }) {
            savedChunks
        } else {
            val planned = DownloadChunkPlanner.planChunks(
                downloadId = workingItem.id,
                totalBytes = probe.totalBytes,
                requestedThreads = workingItem.threadCount,
                supportsRanges = probe.supportsRanges
            )
            db.saveChunks(workingItem.id, planned)
            planned.toMutableList()
        }

        if (probe.totalBytes > 0L) {
            RandomAccessFile(partFile, "rw").use { raf ->
                if (raf.length() < probe.totalBytes) {
                    raf.setLength(probe.totalBytes)
                }
            }
        }

        workingItem = workingItem.copy(
            fileName = finalName,
            mimeType = probe.mimeType ?: workingItem.mimeType,
            totalBytes = probe.totalBytes,
            supportsRanges = probe.supportsRanges,
            threadCount = chunks.size,
            partFilePath = partFile.absolutePath
        )
        replaceItem(workingItem)
        db.upsertDownload(workingItem)

        val totalDownloadedCounter = AtomicLong(chunks.sumOf { it.downloadedInChunk })
        val chunkStates = chunks.toTypedArray()

        coroutineScope {
            // Progress & speed telemetry ticker
            val monitorJob = launch {
                var lastBytes = totalDownloadedCounter.get()
                var lastTime = System.currentTimeMillis()
                var smoothedSpeed = 0L
                while (isActive) {
                    delay(650)
                    val now = System.currentTimeMillis()
                    val currentBytes = totalDownloadedCounter.get()
                    val elapsedMs = (now - lastTime).coerceAtLeast(1L)
                    val instantSpeed = ((currentBytes - lastBytes).coerceAtLeast(0L) * 1000L) / elapsedMs
                    smoothedSpeed = if (smoothedSpeed == 0L) instantSpeed else (smoothedSpeed * 6 + instantSpeed * 4) / 10
                    val remaining = if (workingItem.totalBytes > 0L) (workingItem.totalBytes - currentBytes).coerceAtLeast(0L) else -1L
                    val eta = if (remaining >= 0L && smoothedSpeed > 0L) remaining / smoothedSpeed else -1L

                    lastBytes = currentBytes
                    lastTime = now

                    db.saveChunks(workingItem.id, chunkStates.toList())
                    val updated = workingItem.copy(
                        downloadedBytes = currentBytes,
                        speedBytesPerSec = smoothedSpeed,
                        etaSeconds = eta,
                        updatedAt = now
                    )
                    workingItem = updated
                    replaceItem(updated)
                    db.upsertDownload(updated)
                }
            }

            try {
                val jobs = chunkStates.indices.map { idx ->
                    async(Dispatchers.IO) {
                        val chunk = chunkStates[idx]
                        if (!chunk.isFinished) {
                            downloadSingleChunk(
                                item = workingItem,
                                chunk = chunk,
                                partFile = partFile,
                                onAdvance = { newCurrent, delta ->
                                    chunkStates[idx] = chunk.copy(currentByte = newCurrent)
                                    totalDownloadedCounter.addAndGet(delta)
                                }
                            )
                        }
                    }
                }
                jobs.awaitAll()
            } finally {
                monitorJob.cancel()
                db.saveChunks(workingItem.id, chunkStates.toList())
            }
        }

        val finalDownloaded = totalDownloadedCounter.get()
        val (publishedPath, publishedUri) = publishCompletedFile(
            sourcePartFile = partFile,
            fileName = workingItem.fileName,
            mimeType = workingItem.mimeType
        )
        val completed = workingItem.copy(
            totalBytes = if (workingItem.totalBytes > 0) workingItem.totalBytes else finalDownloaded,
            downloadedBytes = finalDownloaded,
            speedBytesPerSec = 0L,
            etaSeconds = 0L,
            status = DownloadStatus.COMPLETED,
            finalFilePath = publishedPath,
            contentUri = publishedUri,
            updatedAt = System.currentTimeMillis()
        )
        db.upsertDownload(completed)
        replaceItem(completed)
        DownloadForegroundService.notifyCompleted(context, completed)
    }

    private fun downloadSingleChunk(
        item: DownloadItem,
        chunk: DownloadChunk,
        partFile: File,
        onAdvance: (newCurrentByte: Long, deltaBytes: Long) -> Unit
    ) {
        val builder = Request.Builder().url(item.url)
        attachHeaders(builder, item)

        val useRange = item.supportsRanges && chunk.endByte >= chunk.startByte
        if (useRange) {
            builder.header("Range", "bytes=${chunk.currentByte}-${chunk.endByte}")
        }

        httpClient.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful && response.code != 206) {
                error("Server returned HTTP ${response.code}")
            }
            val body = response.body ?: error("Empty response stream")
            val stream = body.byteStream()
            val buffer = ByteArray(64 * 1024)

            RandomAccessFile(partFile, "rw").use { raf ->
                var cursor = chunk.currentByte
                raf.seek(cursor)
                while (true) {
                    val read = stream.read(buffer)
                    if (read == -1) break
                    raf.write(buffer, 0, read)
                    cursor += read
                    onAdvance(cursor, read.toLong())
                }
            }
        }
    }

    private data class RemoteProbe(
        val totalBytes: Long,
        val supportsRanges: Boolean,
        val fileName: String?,
        val mimeType: String?
    )

    private fun probeRemoteMetadata(item: DownloadItem): RemoteProbe {
        val headReq = Request.Builder().url(item.url).head().apply {
            attachHeaders(this, item)
        }.build()

        runCatching {
            httpClient.newCall(headReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val len = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                    val acceptRanges = resp.header("Accept-Ranges")?.equals("bytes", ignoreCase = true) == true
                    val disp = resp.header("Content-Disposition")
                    val mime = resp.header("Content-Type")?.substringBefore(';')?.trim()
                    val name = DownloadChunkPlanner.parseContentDisposition(disp)
                    if (len > 0L) {
                        return RemoteProbe(len, acceptRanges, name, mime)
                    }
                }
            }
        }

        // Fallback: GET bytes=0-0 for servers rejecting HEAD
        val rangeReq = Request.Builder().url(item.url).header("Range", "bytes=0-0").apply {
            attachHeaders(this, item)
        }.build()
        return runCatching {
            httpClient.newCall(rangeReq).execute().use { resp ->
                val contentRange = resp.header("Content-Range") // bytes 0-0/123456
                val totalFromRange = contentRange?.substringAfterLast('/')?.toLongOrNull()
                val len = totalFromRange ?: resp.header("Content-Length")?.toLongOrNull() ?: -1L
                val supports = resp.code == 206 || resp.header("Accept-Ranges")?.equals("bytes", ignoreCase = true) == true
                val name = DownloadChunkPlanner.parseContentDisposition(resp.header("Content-Disposition"))
                val mime = resp.header("Content-Type")?.substringBefore(';')?.trim()
                RemoteProbe(len, supports && len > 0L, name, mime)
            }
        }.getOrElse {
            RemoteProbe(-1L, false, null, null)
        }
    }

    private fun attachHeaders(builder: Request.Builder, item: DownloadItem) {
        if (item.userAgent.isNotBlank()) {
            builder.header("User-Agent", item.userAgent)
        }
        if (item.referer.isNotBlank()) {
            builder.header("Referer", item.referer)
        }
        runCatching {
            CookieManager.getInstance().getCookie(item.url)
        }.getOrNull()?.takeIf { it.isNotBlank() }?.let { cookies ->
            builder.header("Cookie", cookies)
        }
    }

    private fun publishCompletedFile(
        sourcePartFile: File,
        fileName: String,
        mimeType: String
    ): Pair<String, String> {
        val safeName = ensureUniqueName(fileName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType.ifBlank { "application/octet-stream" })
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/BrowserGuweh")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                val copied = runCatching {
                    resolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(sourcePartFile).use { input ->
                            input.copyTo(out, 64 * 1024)
                        }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    sourcePartFile.delete()
                    true
                }.getOrDefault(false)
                if (copied) {
                    return "" to uri.toString()
                }
            }
        }

        // Android 9 (API 28) public Downloads fallback or app-scoped external Downloads
        val publicDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "BrowserGuweh"
        )
        val targetDir = if (publicDir.exists() || publicDir.mkdirs()) publicDir else privateFallbackDir
        val destFile = uniqueDiskFile(targetDir, safeName)
        if (!sourcePartFile.renameTo(destFile)) {
            sourcePartFile.copyTo(destFile, overwrite = true)
            sourcePartFile.delete()
        }
        return destFile.absolutePath to ""
    }

    private fun ensureUniqueName(name: String): String {
        val existingNames = _downloads.value.map { it.fileName }.toHashSet()
        if (!existingNames.contains(name)) return name
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var index = 1
        while (existingNames.contains("$stem ($index)$ext")) {
            index++
        }
        return "$stem ($index)$ext"
    }

    private fun uniqueDiskFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var idx = 1
        while (candidate.exists()) {
            candidate = File(dir, "$stem ($idx)$ext")
            idx++
        }
        return candidate
    }

    private fun updateItem(id: String, transform: (DownloadItem) -> DownloadItem) {
        _downloads.update { list ->
            list.map { item ->
                if (item.id == id) {
                    val updated = transform(item)
                    db.upsertDownload(updated)
                    updated
                } else item
            }
        }
    }

    private fun replaceItem(updated: DownloadItem) {
        _downloads.update { list ->
            list.map { if (it.id == updated.id) updated else it }
        }
    }
}
