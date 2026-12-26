package com.hdmedia.downloader.core.browser

import android.content.Context
import android.webkit.CookieManager
import java.io.File
import java.net.URI

object Session {
    fun instagram(url: String?) = runCatching {
        val u = URI(url ?: "")
        u.scheme == "https" && u.rawUserInfo == null && u.port in listOf(-1,443) &&
            u.host?.lowercase() in setOf("instagram.com","www.instagram.com","m.instagram.com")
    }.getOrDefault(false)

    fun enabled(context: Context) = context.getSharedPreferences("session",0).getBoolean("allow",false)
    fun allow(context: Context, value: Boolean) {
        context.getSharedPreferences("session",0).edit().putBoolean("allow",value).apply()
    }

    // Only the user's own WebView session, only for a confirmed Instagram download.
    fun forPost(context: Context, url: String): File? {
        if (!enabled(context) || !instagram(url)) return null
        val raw = CookieManager.getInstance().getCookie("https://www.instagram.com/") ?: return null
        val lines = raw.split(';').mapNotNull { field ->
            val key = field.substringBefore('=').trim()
            val value = field.substringAfter('=', "")
            if (key !in setOf("sessionid","csrftoken","ds_user_id") || value.isBlank() ||
                value.any { it.isISOControl() }) null
            else ".instagram.com\tTRUE\t/\tTRUE\t0\t$key\t$value"
        }
        if (lines.isEmpty()) return null
        val temp = File.createTempFile("ig_session_", ".txt", context.cacheDir)
        return try {
            temp.writeText("# Netscape HTTP Cookie File\n"+lines.joinToString("\n")+"\n")
            temp
        } catch (e: Exception) { temp.delete(); throw e }
    }
}
