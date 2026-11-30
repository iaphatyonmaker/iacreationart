package com.iaphatyon.vozpadres

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings

object AppLauncher {

    private data class AppInfo(val label: String, val normalized: String, val component: String)

    private var cache: List<AppInfo>? = null

    private fun normalize(s: String): String = s
        .lowercase()
        .replace(Regex("[áàä]"), "a")
        .replace(Regex("[éèë]"), "e")
        .replace(Regex("[íìï]"), "i")
        .replace(Regex("[óòö]"), "o")
        .replace(Regex("[úùü]"), "u")
        .replace(Regex("[^a-z0-9 ]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun installedApps(context: Context): List<AppInfo> {
        cache?.let { return it }
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        val list = resolveInfos.mapNotNull { ri ->
            val label = ri.loadLabel(pm)?.toString() ?: return@mapNotNull null
            if (label.isBlank()) null
            else AppInfo(label, normalize(label), ri.activityInfo.packageName)
        }.sortedByDescending { it.normalized.length }
        cache = list
        return list
    }

    fun findApp(context: Context, spokenName: String): AppInfo? {
        val wanted = normalize(spokenName)
        if (wanted.isBlank()) return null
        val apps = installedApps(context)
        apps.firstOrNull { it.normalized == wanted }?.let { return it }
        apps.firstOrNull { it.normalized.startsWith(wanted) || it.normalized.startsWith("$wanted ") }?.let { return it }
        apps.firstOrNull { it.normalized.contains(wanted) }?.let { return it }
        apps.firstOrNull { wanted.contains(it.normalized) && it.normalized.length >= 3 }?.let { return it }
        return null
    }

    fun launch(context: Context, app: AppInfo): Boolean {
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage(app.component)
            if (intent == null) false
            else {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            }
        } catch (e: Exception) {
            false
        }
    }

    fun dial(context: Context, number: String?) {
        val uri = if (number.isNullOrBlank()) Uri.parse("tel:")
        else Uri.parse("tel:${Uri.encode(number)}")
        val intent = Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openSettings(context: Context) {
        val intent = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openContacts(context: Context) {
        val intent = Intent(Intent.ACTION_VIEW, android.provider.ContactsContract.Contacts.CONTENT_URI)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun refreshCache() {
        cache = null
    }
}
