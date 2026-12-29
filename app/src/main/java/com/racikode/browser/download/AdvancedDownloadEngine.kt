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
import com.racikode.browser.browser.WebViewFactory
import com.racikode.browser.data.PreferencesManager
import com.racikode.browser.video.HlsKeyInfo
import com.racikode.browser.video.VideoFormat
import com.racikode.browser.video.VideoUrlAnalyzer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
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
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Multi-threaded, pause/resume-capable Advanced Download Engine.
 * Supports HTTP Range segmented parallel downloads, persistent chunk offsets in SQLite,
 * live speed/ETA smoothing, blob/data URL saving, and Android 9-15+ MediaStore/FileProvider publishing.
 */
class AdvancedDownloadEngine(
    private val context: Context,
    private val preferences: PreferencesManager,
    private val dns: Dns = Dns.SYSTEM,
    baseHttpClient: OkHttpClient? = null
) {
    private val db = DownloadDatabase(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val pairedAudioUrls = ConcurrentHashMap<String, String>()
    private val stagingDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "staging").apply { mkdirs() }
    private val privateFallbackDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "BrowserGuweh").apply { mkdirs() }

    private var semaphore = Semaphore(preferences.state.value.maxConcurrentDownloads)

    private val httpClient = (baseHttpClient?.newBuilder() ?: OkHttpClient.Builder()
        .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
        .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
        .dns(dns))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val _downloads = MutableStateFlow(db.getAllDownloads())
    val downloads: StateFlow<List<DownloadItem>> = _downloads.asStateFlow()

    fun resumeInterruptedDownloads() {
        val interrupted = _downloads.value.filter {
            (it.status == DownloadStatus.RUNNING || it.status == DownloadStatus.QUEUED) &&
                !activeJobs.containsKey(it.id)
        }
        interrupted.forEach { item ->
            launchDownloadJob(item)
        }
    }

    fun enqueueDownload(
        url: String,
        suggestedFileName: String? = null,
        mimeType: String = "application/octet-stream",
        userAgent: String = "",
        referer: String = "",
        threadCount: Int = preferences.state.value.downloadThreads,
        audioUrl: String = ""
    ): DownloadItem {
        val id = UUID.randomUUID().toString()
        if (audioUrl.isNotBlank()) {
            pairedAudioUrls[id] = audioUrl.trim()
        }
        val sanitizedSuggestion = suggestedFileName
            ?.replace(';', '_')
            ?.replace('"', '_')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        val resolvedName = DownloadChunkPlanner.resolveFileName(
            url = url,
            contentDisposition = sanitizedSuggestion?.let { "filename=\"$it\"" },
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
            userAgent = userAgent.ifBlank { WebViewFactory.MOBILE_USER_AGENT },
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
        pairedAudioUrls.remove(id)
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
        pairedAudioUrls.remove(id)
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

        if (VideoUrlAnalyzer.inferFormat(workingItem.url, workingItem.mimeType) == VideoFormat.HLS) {
            executeHlsDownload(workingItem)
            return
        }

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

        // If the remote server actually serves an HLS M3U8 playlist despite a non-.m3u8 URL, switch to HLS stitcher!
        if (VideoUrlAnalyzer.inferFormat(workingItem.url, probe.mimeType) == VideoFormat.HLS) {
            executeHlsDownload(workingItem.copy(mimeType = probe.mimeType ?: VideoFormat.HLS.defaultMimeType))
            return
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

        if (probe.totalBytes > 0L && chunks.size > 1) {
            RandomAccessFile(partFile, "rw").use { raf ->
                if (raf.length() < probe.totalBytes) {
                    raf.setLength(probe.totalBytes)
                }
            }
        }

        workingItem = workingItem.copy(
            fileName = finalName,
            mimeType = probe.mimeType?.takeIf { !it.startsWith("text/html", ignoreCase = true) } ?: workingItem.mimeType,
            totalBytes = probe.totalBytes,
            supportsRanges = probe.supportsRanges,
            threadCount = chunks.size,
            partFilePath = partFile.absolutePath
        )
        replaceItem(workingItem)
        db.upsertDownload(workingItem)

        val totalDownloadedCounter = AtomicLong(chunks.sumOf { it.downloadedInChunk })
        val chunkStates = chunks.toTypedArray()

        var multiThreadFailed = false
        var multiThreadError: Throwable? = null

        if (chunks.size > 1) {
            try {
                coroutineScope {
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
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                // Video CDNs often block parallel Range connections (403/429/503) or ignore Range -> gracefully fall back to single-stream GET!
                multiThreadFailed = true
                multiThreadError = t
            }
        }

        val finalDownloaded = if (chunks.size <= 1 || multiThreadFailed) {
            if (multiThreadFailed) {
                db.saveChunks(workingItem.id, emptyList())
                if (partFile.exists()) partFile.delete()
                workingItem = workingItem.copy(
                    threadCount = 1,
                    supportsRanges = false,
                    downloadedBytes = 0L
                )
                replaceItem(workingItem)
                db.upsertDownload(workingItem)
            }
            val singleResult = runCatching {
                executeSingleStreamDownload(workingItem, partFile)
            }.getOrElse { singleErr ->
                throw (singleErr.takeIf { it !is CancellationException } ?: multiThreadError ?: singleErr)
            }
            if (singleResult.detectedHlsPlaylist) {
                if (partFile.exists()) partFile.delete()
                executeHlsDownload(workingItem.copy(mimeType = VideoFormat.HLS.defaultMimeType))
                return
            }
            workingItem = workingItem.copy(
                totalBytes = if (singleResult.totalBytes > 0L) singleResult.totalBytes else workingItem.totalBytes,
                mimeType = singleResult.mimeType ?: workingItem.mimeType
            )
            singleResult.downloadedBytes
        } else {
            totalDownloadedCounter.get()
        }

        if (finalDownloaded <= 0L) {
            error("Server returned empty video stream (0 bytes)")
        }

        // If this is an adaptive HD video paired with an AAC audio track (e.g. YouTube 1080p/720p),
        // download the audio track and losslessly mux them into one playable MP4 with audio!
        val pairedAudio = pairedAudioUrls[workingItem.id]
        var fileToPublish = partFile
        var publishedBytes = finalDownloaded
        var audioPartFile: File? = null
        var muxedFile: File? = null

        if (!pairedAudio.isNullOrBlank()) {
            audioPartFile = File(stagingDir, "${workingItem.id}.audio.part")
            muxedFile = File(stagingDir, "${workingItem.id}.muxed.mp4")
            try {
                val audioItem = workingItem.copy(
                    url = pairedAudio,
                    mimeType = "audio/mp4",
                    fileName = "${workingItem.id}.m4a"
                )
                executeCallWithOriginFallback(pairedAudio, audioItem).use { audioResp ->
                    if (!audioResp.isSuccessful) error("Gagal mengunduh audio video (HTTP ${audioResp.code})")
                    val audioBody = audioResp.body ?: error("Stream audio kosong")
                    FileOutputStream(audioPartFile).use { out ->
                        audioBody.byteStream().copyTo(out, 64 * 1024)
                    }
                }
                Mp4AudioVideoMuxer.mux(partFile, audioPartFile, muxedFile)
                if (muxedFile.exists() && muxedFile.length() > 0L) {
                    fileToPublish = muxedFile
                    publishedBytes = muxedFile.length()
                    partFile.delete()
                }
            } finally {
                audioPartFile.delete()
            }
        }

        val (publishedPath, publishedUri) = publishCompletedFile(
            sourcePartFile = fileToPublish,
            fileName = workingItem.fileName,
            mimeType = workingItem.mimeType
        )
        muxedFile?.takeIf { it.exists() }?.delete()
        pairedAudioUrls.remove(workingItem.id)

        val completed = workingItem.copy(
            totalBytes = publishedBytes,
            downloadedBytes = publishedBytes,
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

    private data class SingleStreamResult(
        val downloadedBytes: Long,
        val totalBytes: Long,
        val mimeType: String?,
        val detectedHlsPlaylist: Boolean = false
    )

    private fun isVideoDownload(item: DownloadItem): Boolean {
        val mime = item.mimeType.lowercase()
        val name = item.fileName.lowercase()
        return mime.startsWith("video/") ||
            mime.contains("mpegurl") ||
            name.endsWith(".mp4") || name.endsWith(".webm") ||
            name.endsWith(".mkv") || name.endsWith(".mov") ||
            name.endsWith(".ts") || name.endsWith(".m4v")
    }

    private fun executeCallWithOriginFallback(
        url: String,
        item: DownloadItem,
        rangeHeader: String? = null
    ): okhttp3.Response {
        val req1 = Request.Builder().url(url).apply {
            attachHeaders(this, item, includeOrigin = true)
            if (!rangeHeader.isNullOrBlank()) header("Range", rangeHeader)
        }.build()
        val resp1 = httpClient.newCall(req1).execute()
        if (resp1.code != 403) return resp1
        resp1.close()

        val req2 = Request.Builder().url(url).apply {
            attachHeaders(this, item, includeOrigin = false)
            if (!rangeHeader.isNullOrBlank()) header("Range", rangeHeader)
        }.build()
        return httpClient.newCall(req2).execute()
    }

    private suspend fun executeSingleStreamDownload(
        initialItem: DownloadItem,
        partFile: File
    ): SingleStreamResult = coroutineScope {
        executeCallWithOriginFallback(initialItem.url, initialItem).use { response ->
            if (!response.isSuccessful) {
                error("Server menolak unduhan (HTTP ${response.code})")
            }
            val contentType = response.header("Content-Type")?.substringBefore(';')?.trim()
            if (VideoUrlAnalyzer.inferFormat(initialItem.url, contentType) == VideoFormat.HLS) {
                return@coroutineScope SingleStreamResult(0L, -1L, contentType, detectedHlsPlaylist = true)
            }
            if (isVideoDownload(initialItem) && VideoUrlAnalyzer.isRejectedContentType(contentType)) {
                error("Server mengirim ${contentType ?: "halaman web"}, bukan file video")
            }
            val body = response.body ?: error("Empty response stream")
            val totalLen = body.contentLength()
            val stream = body.byteStream()
            val buffer = ByteArray(64 * 1024)

            val firstRead = stream.read(buffer)
            if (firstRead <= 0) {
                error("Server returned empty response body")
            }
            // Detect mislabelled HLS playlists sent with text/plain or application/octet-stream
            val headerProbe = String(buffer, 0, minOf(firstRead, 64), Charsets.UTF_8)
            if (headerProbe.trimStart().startsWith("#EXTM3U", ignoreCase = true)) {
                return@coroutineScope SingleStreamResult(0L, -1L, VideoFormat.HLS.defaultMimeType, detectedHlsPlaylist = true)
            }
            if (isVideoDownload(initialItem) && VideoUrlAnalyzer.looksLikeHtmlOrErrorText(buffer, firstRead)) {
                error("File dari server bukan video yang dapat diputar (HTML/Error)")
            }

            val resolvedMime = contentType
                ?.takeIf { !VideoUrlAnalyzer.isRejectedContentType(it) && it.isNotBlank() }
                ?: initialItem.mimeType

            var workingItem = initialItem.copy(
                totalBytes = if (totalLen > 0L) totalLen else initialItem.totalBytes,
                mimeType = resolvedMime
            )
            replaceItem(workingItem)

            var downloaded = 0L
            var lastBytes = 0L
            var lastTickMs = System.currentTimeMillis()
            var smoothedSpeed = 0L

            FileOutputStream(partFile).use { out ->
                out.write(buffer, 0, firstRead)
                downloaded += firstRead
                while (true) {
                    ensureActive()
                    val read = stream.read(buffer)
                    if (read == -1) break
                    out.write(buffer, 0, read)
                    downloaded += read

                    val now = System.currentTimeMillis()
                    val elapsed = now - lastTickMs
                    if (elapsed >= 550L) {
                        val instantSpeed = ((downloaded - lastBytes).coerceAtLeast(0L) * 1000L) / elapsed.coerceAtLeast(1L)
                        smoothedSpeed = if (smoothedSpeed == 0L) instantSpeed else (smoothedSpeed * 6 + instantSpeed * 4) / 10
                        val remaining = if (workingItem.totalBytes > 0L) (workingItem.totalBytes - downloaded).coerceAtLeast(0L) else -1L
                        val eta = if (remaining >= 0L && smoothedSpeed > 0L) remaining / smoothedSpeed else -1L
                        lastBytes = downloaded
                        lastTickMs = now
                        workingItem = workingItem.copy(
                            downloadedBytes = downloaded,
                            speedBytesPerSec = smoothedSpeed,
                            etaSeconds = eta,
                            updatedAt = now
                        )
                        replaceItem(workingItem)
                        db.upsertDownload(workingItem)
                    }
                }
                out.flush()
            }

            SingleStreamResult(
                downloadedBytes = downloaded,
                totalBytes = if (totalLen > 0L) totalLen else downloaded,
                mimeType = resolvedMime
            )
        }
    }

    /**
     * Downloads an HLS (.m3u8) stream by fetching all media segments (with BYTERANGE & AES-128 support)
     * and stitching them cleanly into a single playable .ts or .mp4 video file.
     */
    private suspend fun executeHlsDownload(initialItem: DownloadItem) = coroutineScope {
        var playlistUrl = initialItem.url
        var playlistText = fetchText(playlistUrl, initialItem)

        // If given a master playlist, automatically resolve to highest-quality media variant
        val variants = VideoUrlAnalyzer.parseHlsMasterPlaylist(playlistUrl, playlistText)
        if (variants.isNotEmpty()) {
            playlistUrl = variants.first().url
            playlistText = fetchText(playlistUrl, initialItem)
        }

        val mediaPlaylist = VideoUrlAnalyzer.parseHlsMediaPlaylist(playlistUrl, playlistText)
        if (mediaPlaylist.keyInfo?.isUnsupportedDrm == true) {
            error("Stream dilindungi DRM (${mediaPlaylist.keyInfo.method}) sehingga tidak dapat diunduh")
        }
        if (mediaPlaylist.isNonVideoTrack) {
            error("Playlist ini bukan track video (subtitle/audio)")
        }
        if (mediaPlaylist.segmentEntries.isEmpty()) {
            error("Tidak ada segmen video di playlist HLS ini")
        }

        val aesKeyBytes: ByteArray? = mediaPlaylist.keyInfo
            ?.takeIf { it.isAes128 && !it.uri.isNullOrBlank() }
            ?.let { fetchBytes(it.uri!!, initialItem) }

        val isFmp4 = !mediaPlaylist.initMapUrl.isNullOrBlank()
        val targetExt = if (isFmp4) "mp4" else "ts"
        val targetMime = if (isFmp4) "video/mp4" else "video/mp2t"
        val normalizedFileName = when {
            initialItem.fileName.endsWith(".m3u8", ignoreCase = true) ->
                initialItem.fileName.dropLast(5) + ".$targetExt"
            initialItem.fileName.endsWith(".$targetExt", ignoreCase = true) ->
                initialItem.fileName
            initialItem.fileName.contains('.') ->
                initialItem.fileName.substringBeforeLast('.') + ".$targetExt"
            else ->
                "${initialItem.fileName}.$targetExt"
        }

        val partFile = File(initialItem.partFilePath.ifEmpty { File(stagingDir, "${initialItem.id}.part").absolutePath })
        partFile.parentFile?.mkdirs()
        if (partFile.exists()) partFile.delete()

        var workingItem = initialItem.copy(
            fileName = normalizedFileName,
            mimeType = targetMime,
            threadCount = 1,
            supportsRanges = false,
            partFilePath = partFile.absolutePath
        )
        replaceItem(workingItem)
        db.upsertDownload(workingItem)

        val totalSegments = mediaPlaylist.segmentEntries.size
        var downloadedBytes = 0L
        var lastBytes = 0L
        var lastTickMs = System.currentTimeMillis()
        var smoothedSpeed = 0L

        FileOutputStream(partFile).use { out ->
            // Write fMP4 init segment if present (with optional BYTERANGE)
            if (!mediaPlaylist.initMapUrl.isNullOrBlank()) {
                ensureActive()
                val initRange = if (mediaPlaylist.initMapByteRangeLength > 0L && mediaPlaylist.initMapByteRangeOffset >= 0L) {
                    val end = mediaPlaylist.initMapByteRangeOffset + mediaPlaylist.initMapByteRangeLength - 1L
                    "bytes=${mediaPlaylist.initMapByteRangeOffset}-$end"
                } else null
                val initData = fetchBytesWithRetry(mediaPlaylist.initMapUrl, workingItem, rangeHeader = initRange)
                out.write(initData)
                downloadedBytes += initData.size
            }

            mediaPlaylist.segmentEntries.forEachIndexed { index, segment ->
                ensureActive()
                val segRange = if (segment.hasByteRange) {
                    val end = segment.byteRangeOffset + segment.byteRangeLength - 1L
                    "bytes=${segment.byteRangeOffset}-$end"
                } else null
                val rawSegment = fetchBytesWithRetry(segment.url, workingItem, rangeHeader = segRange)
                val finalSegment = if (aesKeyBytes != null && aesKeyBytes.size == 16) {
                    decryptAes128Segment(
                        encrypted = rawSegment,
                        key = aesKeyBytes,
                        keyInfo = mediaPlaylist.keyInfo,
                        sequenceNumber = mediaPlaylist.mediaSequence + index
                    )
                } else {
                    rawSegment
                }
                if (index == 0 && VideoUrlAnalyzer.looksLikeHtmlOrErrorText(finalSegment, finalSegment.size)) {
                    error("Segmen HLS ditolak server (HTML/Error)")
                }
                out.write(finalSegment)
                downloadedBytes += finalSegment.size

                val now = System.currentTimeMillis()
                val elapsed = now - lastTickMs
                if (elapsed >= 500L || index == totalSegments - 1) {
                    val instantSpeed = ((downloadedBytes - lastBytes).coerceAtLeast(0L) * 1000L) / elapsed.coerceAtLeast(1L)
                    smoothedSpeed = if (smoothedSpeed == 0L) instantSpeed else (smoothedSpeed * 6 + instantSpeed * 4) / 10
                    val completedCount = index + 1
                    val avgPerSegment = (downloadedBytes / completedCount.toLong()).coerceAtLeast(1L)
                    val estimatedTotal = if (completedCount == totalSegments) downloadedBytes else avgPerSegment * totalSegments
                    val remainingBytes = (estimatedTotal - downloadedBytes).coerceAtLeast(0L)
                    val eta = if (smoothedSpeed > 0L) remainingBytes / smoothedSpeed else -1L

                    lastBytes = downloadedBytes
                    lastTickMs = now

                    workingItem = workingItem.copy(
                        totalBytes = estimatedTotal,
                        downloadedBytes = downloadedBytes,
                        speedBytesPerSec = smoothedSpeed,
                        etaSeconds = eta,
                        updatedAt = now
                    )
                    replaceItem(workingItem)
                    db.upsertDownload(workingItem)
                }
            }
            out.flush()
        }

        if (downloadedBytes < 16_384L) {
            partFile.delete()
            error("Stream HLS terlalu kecil/kosong (${DownloadChunkPlanner.formatBytes(downloadedBytes)})")
        }

        val (publishedPath, publishedUri) = publishCompletedFile(
            sourcePartFile = partFile,
            fileName = workingItem.fileName,
            mimeType = workingItem.mimeType
        )
        val completed = workingItem.copy(
            totalBytes = downloadedBytes,
            downloadedBytes = downloadedBytes,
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

    private fun fetchText(url: String, item: DownloadItem): String {
        executeCallWithOriginFallback(url, item).use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code} saat memuat playlist HLS")
            return resp.body?.string() ?: error("Playlist HLS kosong")
        }
    }

    private suspend fun fetchBytesWithRetry(
        url: String,
        item: DownloadItem,
        rangeHeader: String? = null,
        maxAttempts: Int = 3
    ): ByteArray {
        var lastError: Throwable? = null
        for (attempt in 1..maxAttempts) {
            try {
                return fetchBytes(url, item, rangeHeader)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                lastError = t
                if (attempt < maxAttempts) delay(350L * attempt)
            }
        }
        throw (lastError ?: IllegalStateException("Gagal mengunduh segmen HLS"))
    }

    private fun fetchBytes(url: String, item: DownloadItem, rangeHeader: String? = null): ByteArray {
        executeCallWithOriginFallback(url, item, rangeHeader).use { resp ->
            if (!resp.isSuccessful && resp.code != 206) error("HTTP ${resp.code} saat mengunduh segmen HLS")
            return resp.body?.bytes() ?: error("Segmen HLS kosong")
        }
    }

    private fun decryptAes128Segment(
        encrypted: ByteArray,
        key: ByteArray,
        keyInfo: HlsKeyInfo?,
        sequenceNumber: Long
    ): ByteArray {
        val ivBytes = if (!keyInfo?.ivHex.isNullOrBlank()) {
            val hex = keyInfo!!.ivHex!!.padStart(32, '0').takeLast(32)
            ByteArray(16) { idx ->
                hex.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
            }
        } else {
            ByteBuffer.allocate(16).putLong(0L).putLong(sequenceNumber).array()
        }
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(ivBytes))
        return cipher.doFinal(encrypted)
    }

    private fun downloadSingleChunk(
        item: DownloadItem,
        chunk: DownloadChunk,
        partFile: File,
        onAdvance: (newCurrentByte: Long, deltaBytes: Long) -> Unit
    ) {
        val useRange = item.supportsRanges && chunk.endByte >= chunk.startByte
        val rangeHeader = if (useRange) "bytes=${chunk.currentByte}-${chunk.endByte}" else null

        executeCallWithOriginFallback(item.url, item, rangeHeader).use { response ->
            if (!response.isSuccessful && response.code != 206) {
                error("Server returned HTTP ${response.code}")
            }
            if (useRange && chunk.chunkIndex > 0 && response.code != 206) {
                error("Server ignored Range header (HTTP ${response.code})")
            }
            val ct = response.header("Content-Type")?.substringBefore(';')?.trim()
            if (isVideoDownload(item) && VideoUrlAnalyzer.isRejectedContentType(ct)) {
                error("Server mengirim ${ct ?: "HTML"}, bukan file video")
            }
            val body = response.body ?: error("Empty response stream")
            val stream = body.byteStream()
            val buffer = ByteArray(64 * 1024)

            RandomAccessFile(partFile, "rw").use { raf ->
                var cursor = chunk.currentByte
                var checkedMagic = chunk.chunkIndex > 0 || !isVideoDownload(item)
                raf.seek(cursor)
                while (true) {
                    val read = stream.read(buffer)
                    if (read == -1) break
                    if (!checkedMagic) {
                        checkedMagic = true
                        if (VideoUrlAnalyzer.looksLikeHtmlOrErrorText(buffer, read)) {
                            error("File dari server bukan video yang dapat diputar")
                        }
                    }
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
                if (!resp.isSuccessful && resp.code != 206) {
                    return@use RemoteProbe(-1L, false, null, null)
                }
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

    private fun attachHeaders(
        builder: Request.Builder,
        item: DownloadItem,
        includeOrigin: Boolean = true
    ) {
        builder.header("Accept", "*/*")
        val ua = item.userAgent.ifBlank { WebViewFactory.MOBILE_USER_AGENT }
        builder.header("User-Agent", ua)
        // YouTube googlevideo streams authenticate purely via signed query params + client UA;
        // sending web Referer/Origin/Cookies triggers HTTP 403 Forbidden.
        val isGoogleVideo = item.url.contains("googlevideo.com", ignoreCase = true)
        if (!isGoogleVideo) {
            if (item.mimeType.startsWith("video/", ignoreCase = true)) {
                builder.header("Sec-Fetch-Dest", "video")
                builder.header("Sec-Fetch-Mode", "no-cors")
            }
            if (item.referer.isNotBlank()) {
                builder.header("Referer", item.referer)
                if (includeOrigin) {
                    val origin = VideoUrlAnalyzer.extractOrigin(item.referer)
                    if (origin.isNotBlank()) {
                        builder.header("Origin", origin)
                    }
                }
                val cookies = runCatching {
                    val cm = CookieManager.getInstance()
                    cm.getCookie(item.url)?.takeIf { it.isNotBlank() }
                        ?: cm.getCookie(item.referer)?.takeIf { it.isNotBlank() }
                }.getOrNull()
                if (!cookies.isNullOrBlank()) {
                    builder.header("Cookie", cookies)
                }
            }
        }
    }

    fun trimMemory() {
        runCatching { httpClient.connectionPool.evictAll() }
    }

    private fun publishCompletedFile(
        sourcePartFile: File,
        fileName: String,
        mimeType: String
    ): Pair<String, String> {
        val safeName = ensureUniqueName(fileName)
        val safeMime = mimeType.ifBlank { "application/octet-stream" }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, safeMime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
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

        // Android 9 (API 28) public Downloads root directory (with fallback to app external Downloads)
        @Suppress("DEPRECATION")
        val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val targetDir = if (publicDir.exists() || publicDir.mkdirs()) publicDir else privateFallbackDir
        val destFile = uniqueDiskFile(targetDir, safeName)
        if (!sourcePartFile.renameTo(destFile)) {
            sourcePartFile.copyTo(destFile, overwrite = true)
            sourcePartFile.delete()
        }
        runCatching {
            android.media.MediaScannerConnection.scanFile(
                context,
                arrayOf(destFile.absolutePath),
                arrayOf(safeMime),
                null
            )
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
