package com.racikode.browser.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/**
 * Dynamically updates the Android launcher App Icon to match the user's selected BrowserThemeId
 * using manifest <activity-alias> components.
 */
object AppIconManager {

    private const val NAMESPACE = "com.racikode.browser"

    private val aliasMap: Map<BrowserThemeId, String> = mapOf(
        BrowserThemeId.CAKEPBET to "$NAMESPACE.LauncherCakepbet",
        BrowserThemeId.SPEED_MODE to "$NAMESPACE.LauncherSpeedMode",
        BrowserThemeId.MINIMALIST to "$NAMESPACE.LauncherMinimalist",
        BrowserThemeId.IOS_LIGHT to "$NAMESPACE.LauncherIosLight",
        BrowserThemeId.DARK_AMOLED to "$NAMESPACE.LauncherDarkAmoled",
        BrowserThemeId.GTA6 to "$NAMESPACE.LauncherGta6",
        BrowserThemeId.TECH to "$NAMESPACE.LauncherTech",
        BrowserThemeId.CYBERPUNK to "$NAMESPACE.LauncherCyberpunk",
        BrowserThemeId.RETRO to "$NAMESPACE.LauncherRetro",
        BrowserThemeId.THE_MAN to "$NAMESPACE.LauncherTheMan"
    )

    fun aliasNameFor(themeId: BrowserThemeId): String {
        return aliasMap[themeId] ?: "$NAMESPACE.LauncherCakepbet"
    }

    fun restartApp(context: Context) {
        runCatching {
            val intent = Intent(context, com.racikode.browser.MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun applyThemeIcon(context: Context, themeId: BrowserThemeId) {
        val pm = context.packageManager
        val targetAlias = aliasNameFor(themeId)
        val targetComponent = ComponentName(context.packageName, targetAlias)

        runCatching {
            val currentState = pm.getComponentEnabledSetting(targetComponent)
            if (currentState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return
            }

            // Enable target alias first so launcher never sees zero launcher activities
            pm.setComponentEnabledSetting(
                targetComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )

            // Disable all other aliases
            aliasMap.values.forEach { alias ->
                if (alias != targetAlias) {
                    val other = ComponentName(context.packageName, alias)
                    pm.setComponentEnabledSetting(
                        other,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
        }
    }
}
