package bd.vidmax.app.data.download

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.URLUtil
import bd.vidmax.app.data.model.MediaItem
import org.json.JSONArray
import org.json.JSONObject

class DownloadRepository(context: Context) {

    private val appContext = context.applicationContext

    private val manager =
        appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    private val prefs = appContext.getSharedPreferences(
        "vidmax_downloads",
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun enqueue(item: MediaItem): Long {
        require(item.downloadable) {
            "This media is not authorized for downloading."
        }

        val url = item.downloadUrl
            ?: throw IllegalArgumentException("Download URL is missing.")

        val uri = Uri.parse(url)
        require(
            uri.scheme.equals("https", ignoreCase = true) &&
                !uri.host.isNullOrBlank() &&
                uri.userInfo == null
        ) {
            "Only valid HTTPS download URLs are allowed."
        }

        val existing = readEntries().firstOrNull {
            it.url == url &&
                it.status in listOf(
                    DownloadStatus.QUEUED,
                    DownloadStatus.DOWNLOADING,
                    DownloadStatus.PAUSED
                )
        }
        if (existing != null) return existing.downloadId

        val guessed = URLUtil.guessFileName(url, null, null)
        val baseName = guessed
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(100)
            .ifBlank { "vidmax_media.bin" }
        val fileName = "${System.currentTimeMillis()}_$baseName"

        val request = DownloadManager.Request(uri)
            .setTitle(item.title)
            .setDescription("VidMax BD • ${item.sourceName}")
            .setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
            )
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalFilesDir(
                appContext,
                Environment.DIRECTORY_DOWNLOADS,
                fileName
            )

        val id = manager.enqueue(request)
        val entry = DownloadEntry(
            downloadId = id,
            title = item.title,
            sourceName = item.sourceName,
            url = url,
            fileName = fileName,
            status = DownloadStatus.QUEUED
        )
        saveEntries(readEntries() + entry)
        return id
    }

    @Synchronized
    fun refresh(): List<DownloadEntry> {
        val updated = readEntries().map { entry ->
            if (entry.status in listOf(
                    DownloadStatus.CANCELLED,
                    DownloadStatus.FAILED
                )
            ) entry else queryEntry(entry)
        }
        saveEntries(updated)
        return updated.sortedByDescending { it.createdAt }
    }

    private fun queryEntry(entry: DownloadEntry): DownloadEntry {
        val cursor = manager.query(
            DownloadManager.Query().setFilterById(entry.downloadId)
        ) ?: return entry

        cursor.use {
            if (!it.moveToFirst()) return entry

            val status = it.getInt(
                it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)
            )
            val downloaded = it.getLong(
                it.getColumnIndexOrThrow(
                    DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR
                )
            )
            val total = it.getLong(
                it.getColumnIndexOrThrow(
                    DownloadManager.COLUMN_TOTAL_SIZE_BYTES
                )
            )
            val reason = it.getInt(
                it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)
            )

            val mappedStatus = when (status) {
                DownloadManager.STATUS_PENDING -> DownloadStatus.QUEUED
                DownloadManager.STATUS_RUNNING -> DownloadStatus.DOWNLOADING
                DownloadManager.STATUS_PAUSED -> DownloadStatus.PAUSED
                DownloadManager.STATUS_SUCCESSFUL -> DownloadStatus.COMPLETED
                DownloadManager.STATUS_FAILED -> DownloadStatus.FAILED
                else -> entry.status
            }

            return entry.copy(
                status = mappedStatus,
                downloadedBytes = downloaded,
                totalBytes = total,
                reason = reason
            )
        }
    }

    fun getDownloadedUri(downloadId: Long): Uri? =
        manager.getUriForDownloadedFile(downloadId)

    fun getMimeType(downloadId: Long): String? =
        manager.getMimeTypeForDownloadedFile(downloadId)

    @Synchronized
    fun cancel(downloadId: Long) {
        manager.remove(downloadId)
        saveEntries(
            readEntries().map {
                if (it.downloadId == downloadId) {
                    it.copy(status = DownloadStatus.CANCELLED)
                } else it
            }
        )
    }

    @Synchronized
    fun removeHistory(downloadId: Long) {
        // Removes the VidMax history entry only; it does not delete a completed file.
        saveEntries(readEntries().filter { it.downloadId != downloadId })
    }

    private fun readEntries(): List<DownloadEntry> {
        val array = runCatching {
            JSONArray(prefs.getString("entries", "[]"))
        }.getOrElse { JSONArray() }

        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val status = runCatching {
                    DownloadStatus.valueOf(obj.optString("status", "FAILED"))
                }.getOrDefault(DownloadStatus.FAILED)

                add(
                    DownloadEntry(
                        downloadId = obj.optLong("downloadId"),
                        title = obj.optString("title"),
                        sourceName = obj.optString("sourceName"),
                        url = obj.optString("url"),
                        fileName = obj.optString("fileName"),
                        status = status,
                        downloadedBytes = obj.optLong("downloadedBytes"),
                        totalBytes = obj.optLong("totalBytes", -1L),
                        reason = obj.optInt("reason"),
                        createdAt = obj.optLong("createdAt")
                    )
                )
            }
        }
    }

    private fun saveEntries(entries: List<DownloadEntry>) {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject().apply {
                    put("downloadId", entry.downloadId)
                    put("title", entry.title)
                    put("sourceName", entry.sourceName)
                    put("url", entry.url)
                    put("fileName", entry.fileName)
                    put("status", entry.status.name)
                    put("downloadedBytes", entry.downloadedBytes)
                    put("totalBytes", entry.totalBytes)
                    put("reason", entry.reason)
                    put("createdAt", entry.createdAt)
                }
            )
        }
        prefs.edit().putString("entries", array.toString()).apply()
    }
}
