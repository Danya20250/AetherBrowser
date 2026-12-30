package com.himinima.aetherbrowser.data

import android.app.DownloadManager
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat

data class DownloadItem(
    val id: Long,
    val fileName: String,
    val url: String,
    val localUri: String?,
    val mime: String,
    val status: Int,
    val bytes: Long,
    val total: Long,
    val startedAt: Long
) {
    val progress: Float
        get() = if (total > 0) (bytes.toFloat() / total).coerceIn(0f, 1f) else 0f

    val isRunning: Boolean
        get() = status == DownloadManager.STATUS_RUNNING || status == DownloadManager.STATUS_PENDING || status == DownloadManager.STATUS_PAUSED

    val isDone: Boolean get() = status == DownloadManager.STATUS_SUCCESSFUL
    val isFailed: Boolean get() = status == DownloadManager.STATUS_FAILED
}

object Downloads {

    fun manager(context: Context): DownloadManager =
        ContextCompat.getSystemService(context, DownloadManager::class.java)!!

    fun canWriteToPublicDownloads(context: Context): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= 29) true
        else ContextCompat.checkSelfPermission(context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    fun resolveFileName(url: String, contentDisposition: String?, mime: String?): String {
        return parseFileName(contentDisposition)?.takeIf { it.isNotBlank() } ?: guessName(url, mime)
    }

    fun enqueue(
        context: Context,
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mime: String?,
        suggestedName: String?,
        folder: String? = null
    ): Long? {
        return runCatching {
            val fileName = suggestedName?.takeIf { it.isNotBlank() }
                ?: resolveFileName(url, contentDisposition, mime)
            val mimeType = mime?.takeIf { it.isNotBlank() } ?: guessMime(fileName)
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setTitle(fileName)
                setDescription("Aether Browser")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
                if (mimeType != null) setMimeType(mimeType)
                if (!userAgent.isNullOrBlank()) addRequestHeader("User-Agent", userAgent)
                CookieManager.getInstance().getCookie(url)?.let { addRequestHeader("Cookie", it) }
                val targetFolder = folder ?: if (mimeType?.startsWith("image/") == true) {
                    Environment.DIRECTORY_PICTURES
                } else if (mimeType?.startsWith("video/") == true) {
                    Environment.DIRECTORY_MOVIES
                } else if (mimeType?.startsWith("audio/") == true) {
                    Environment.DIRECTORY_MUSIC
                } else {
                    Environment.DIRECTORY_DOWNLOADS
                }
                runCatching {
                    setDestinationInExternalPublicDir(targetFolder, fileName)
                }.onFailure {
                    setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
                }
            }
            manager(context).enqueue(request)
        }.getOrNull()
    }

    private fun parseFileName(disposition: String?): String? {
        if (disposition.isNullOrBlank()) return null
        val star = Regex("filename\\*=UTF-8''([^;]+)", RegexOption.IGNORE_CASE).find(disposition)
        if (star != null) {
            return runCatching { Uri.decode(star.groupValues[1].trim()) }.getOrNull()
        }
        val simple = Regex("filename=\"?([^\";]+)\"?", RegexOption.IGNORE_CASE).find(disposition)
        return simple?.groupValues?.get(1)?.trim()
    }

    private fun guessName(url: String, mime: String?): String {
        val last = Uri.parse(url).lastPathSegment?.substringBefore('?')?.takeIf { it.isNotBlank() }
        if (last != null && last.contains('.')) return last
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime ?: "") ?: "bin"
        return "download_${System.currentTimeMillis()}.$ext"
    }

    private fun guessMime(name: String): String? {
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext.isEmpty()) return null
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    fun list(context: Context): List<DownloadItem> {
        val out = ArrayList<DownloadItem>()
        val dm = manager(context)
        val all = runCatching { dm.query(DownloadManager.Query()) }.getOrNull()
        all?.use { c ->
            while (c.moveToNext()) out.add(readRow(c))
        }
        return out.distinctBy { it.id }.sortedByDescending { it.startedAt }
    }

    private fun readRow(c: Cursor): DownloadItem {
        fun col(name: String): Int = c.getColumnIndex(name)
        val idIdx = col(DownloadManager.COLUMN_ID)
        val id = if (idIdx >= 0) c.getLong(idIdx) else 0L
        fun s(name: String): String {
            val i = col(name)
            return if (i >= 0) (c.getString(i) ?: "") else ""
        }
        fun l(name: String): Long {
            val i = col(name)
            return if (i >= 0) c.getLong(i) else 0L
        }
        return DownloadItem(
            id = id,
            fileName = s(DownloadManager.COLUMN_TITLE),
            url = s(DownloadManager.COLUMN_URI),
            localUri = s(DownloadManager.COLUMN_LOCAL_URI).ifBlank { null },
            mime = s(DownloadManager.COLUMN_MEDIA_TYPE),
            status = l(DownloadManager.COLUMN_STATUS).toInt(),
            bytes = l(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR),
            total = l(DownloadManager.COLUMN_TOTAL_SIZE_BYTES),
            startedAt = l(DownloadManager.COLUMN_LAST_MODIFIED_TIMESTAMP)
        )
    }

    fun remove(context: Context, id: Long, deleteFile: Boolean): Boolean =
        runCatching { manager(context).remove(id) > 0 }.getOrDefault(false)

    /** Пытается открыть скачанный файл в подходящем приложении. false — не получилось. */
    fun openFile(context: Context, item: DownloadItem): Boolean {
        if (!item.isDone) return false
        val uris = ArrayList<Uri>()
        // 1) родной URI DownloadManager: работает на всех версиях и выдаёт право чтения
        runCatching { manager(context).getUriForDownloadedFile(item.id) }
            .getOrNull()?.let { uris.add(it) }
        // 2) localUri: content:// как есть, file:// — наружу через FileProvider
        item.localUri?.let { raw ->
            runCatching {
                val u = Uri.parse(raw)
                if (u.scheme == "file") {
                    val path = u.path ?: return@runCatching
                    uris.add(
                        androidx.core.content.FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            java.io.File(path)
                        )
                    )
                } else {
                    uris.add(u)
                }
            }
        }
        val mime = item.mime.takeIf { it.isNotBlank() && it != "application/octet-stream" }
            ?: guessMime(item.fileName)
            ?: "*/*"
        for (uri in uris) {
            val quick = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(
                    android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            if (runCatching { context.startActivity(quick) }.isSuccess) return true
        }
        return false
    }

    fun activeCount(context: Context): Int = list(context).count { it.isRunning }

    /** Активные загрузки: PENDING дольше 60 секунд считается зависшей и в число «живых» не входит. */
    fun trulyRunning(item: DownloadItem, now: Long = System.currentTimeMillis()): Boolean {
        if (!item.isRunning) return false
        if (item.status == DownloadManager.STATUS_PENDING && now - item.startedAt > 60_000L) return false
        return true
    }

    fun statusLabel(item: DownloadItem): String = when (item.status) {
        DownloadManager.STATUS_SUCCESSFUL -> "Готово"
        DownloadManager.STATUS_FAILED -> "Ошибка"
        DownloadManager.STATUS_PAUSED -> "Пауза"
        DownloadManager.STATUS_PENDING -> "Ожидание"
        else -> if (item.total > 0) "${(item.progress * 100).toInt()}%" else "Загрузка"
    }

    fun formatSize(bytes: Long, total: Long): String {
        val mb = 1024.0 * 1024.0
        return if (total > 0) {
            String.format(java.util.Locale.US, "%.1f / %.1f МБ", bytes / mb, total / mb)
        } else {
            String.format(java.util.Locale.US, "%.1f МБ", bytes / mb)
        }
    }
}
