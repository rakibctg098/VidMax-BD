package bd.vidmax.app.data.download

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import androidx.core.content.FileProvider
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import bd.vidmax.app.data.model.MediaItem
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

class DownloadRepository(context: Context) {

    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    private val workManager = WorkManager.getInstance(appContext)
    private val prefs = appContext.getSharedPreferences("vidmax_downloads", Context.MODE_PRIVATE)

    @Synchronized
    fun enqueue(item: MediaItem): Long {
        require(item.downloadable) { "This media is not authorized for downloading." }
        val url = item.downloadUrl ?: throw IllegalArgumentException("Download URL is missing.")
        require(DownloadUrlPolicy.isAllowed(url)) { "Only valid HTTPS download URLs are allowed." }

        val existing = readEntries().firstOrNull {
            it.engine == ENGINE_RESUMABLE && it.url == url &&
                it.status in listOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING, DownloadStatus.PAUSED)
        }
        if (existing != null) return existing.downloadId

        val guessed = URLUtil.guessFileName(url, null, null)
        val safeBase = guessed.replace(Regex("[^A-Za-z0-9._-]"), "_").take(100)
            .ifBlank { "vidmax_media.bin" }
        val directory = AuthorizedDownloadWorker.downloadDirectory(appContext)
        val fileName = uniqueFileName(directory, "${System.currentTimeMillis()}_$safeBase")
        val entries = readEntries()
        var id = System.currentTimeMillis().coerceAtLeast(1L)
        while (entries.any { it.downloadId == id }) id++
        val entry = DownloadEntry(
            downloadId = id,
            title = item.title,
            sourceName = item.sourceName,
            url = url,
            fileName = fileName,
            status = DownloadStatus.QUEUED,
            engine = ENGINE_RESUMABLE
        )
        saveEntries(entries + entry)
        enqueueWorker(entry)
        return id
    }

    @Synchronized
    fun refresh(): List<DownloadEntry> {
        val updated = readEntries().map { entry ->
            if (entry.engine != ENGINE_RESUMABLE) queryLegacyEntry(entry) else queryWorkerEntry(entry)
        }
        saveEntries(updated)
        return updated.sortedByDescending { it.createdAt }
    }

    private fun queryWorkerEntry(entry: DownloadEntry): DownloadEntry {
        val info = runCatching {
            workManager.getWorkInfosForUniqueWork(AuthorizedDownloadWorker.uniqueName(entry.downloadId))
                .get(5, TimeUnit.SECONDS).firstOrNull()
        }.getOrNull() ?: return entry

        val bytes = info.progress.getLong(AuthorizedDownloadWorker.KEY_BYTES, entry.downloadedBytes)
        val total = info.progress.getLong(AuthorizedDownloadWorker.KEY_TOTAL, entry.totalBytes)
        val mapped = when (info.state) {
            WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> DownloadStatus.QUEUED
            WorkInfo.State.RUNNING -> DownloadStatus.DOWNLOADING
            WorkInfo.State.SUCCEEDED -> DownloadStatus.COMPLETED
            WorkInfo.State.FAILED -> DownloadStatus.FAILED
            WorkInfo.State.CANCELLED -> when (entry.status) {
                DownloadStatus.PAUSED -> DownloadStatus.PAUSED
                DownloadStatus.CANCELLED -> DownloadStatus.CANCELLED
                else -> DownloadStatus.FAILED
            }
        }
        return entry.copy(
            status = mapped,
            downloadedBytes = bytes,
            totalBytes = total,
            reason = if (mapped == DownloadStatus.FAILED) 1 else 0,
            errorMessage = info.outputData.getString(AuthorizedDownloadWorker.KEY_ERROR)
        )
    }

    private fun queryLegacyEntry(entry: DownloadEntry): DownloadEntry {
        if (entry.status in listOf(DownloadStatus.CANCELLED, DownloadStatus.FAILED)) return entry
        val cursor = manager.query(DownloadManager.Query().setFilterById(entry.downloadId)) ?: return entry
        cursor.use {
            if (!it.moveToFirst()) return entry
            val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val downloaded = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val reason = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
            val mapped = when (status) {
                DownloadManager.STATUS_PENDING -> DownloadStatus.QUEUED
                DownloadManager.STATUS_RUNNING -> DownloadStatus.DOWNLOADING
                DownloadManager.STATUS_PAUSED -> DownloadStatus.PAUSED
                DownloadManager.STATUS_SUCCESSFUL -> DownloadStatus.COMPLETED
                DownloadManager.STATUS_FAILED -> DownloadStatus.FAILED
                else -> entry.status
            }
            return entry.copy(status = mapped, downloadedBytes = downloaded, totalBytes = total, reason = reason)
        }
    }

    @Synchronized
    fun pause(downloadId: Long) {
        val entry = readEntries().firstOrNull { it.downloadId == downloadId } ?: return
        if (entry.engine != ENGINE_RESUMABLE) return
        workManager.cancelUniqueWork(AuthorizedDownloadWorker.uniqueName(downloadId)).result.get(10, TimeUnit.SECONDS)
        saveEntries(readEntries().map { if (it.downloadId == downloadId) it.copy(status = DownloadStatus.PAUSED) else it })
    }

    @Synchronized
    fun resume(downloadId: Long) {
        val entries = readEntries()
        val entry = entries.firstOrNull { it.downloadId == downloadId } ?: return
        if (entry.engine != ENGINE_RESUMABLE || entry.status != DownloadStatus.PAUSED) return
        val resumed = entry.copy(status = DownloadStatus.QUEUED)
        saveEntries(entries.map { if (it.downloadId == downloadId) resumed else it })
        enqueueWorker(resumed)
    }

    @Synchronized
    fun cancel(downloadId: Long) {
        val entry = readEntries().firstOrNull { it.downloadId == downloadId }
        if (entry?.engine == ENGINE_RESUMABLE) {
            workManager.cancelUniqueWork(AuthorizedDownloadWorker.uniqueName(downloadId)).result.get(10, TimeUnit.SECONDS)
            File(AuthorizedDownloadWorker.downloadDirectory(appContext), "${entry.fileName}.part").delete()
        } else {
            manager.remove(downloadId)
        }
        saveEntries(readEntries().map {
            if (it.downloadId == downloadId) it.copy(status = DownloadStatus.CANCELLED) else it
        })
    }

    fun getDownloadedUri(downloadId: Long): Uri? {
        val entry = readEntries().firstOrNull { it.downloadId == downloadId } ?: return null
        if (entry.engine != ENGINE_RESUMABLE) return manager.getUriForDownloadedFile(downloadId)
        val file = File(AuthorizedDownloadWorker.downloadDirectory(appContext), entry.fileName)
        if (!file.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
        }.getOrNull()
    }

    fun getMimeType(downloadId: Long): String? {
        val entry = readEntries().firstOrNull { it.downloadId == downloadId } ?: return null
        if (entry.engine != ENGINE_RESUMABLE) return manager.getMimeTypeForDownloadedFile(downloadId)
        val extension = entry.fileName.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "application/octet-stream"
    }

    @Synchronized
    fun removeHistory(downloadId: Long) {
        saveEntries(readEntries().filterNot { it.downloadId == downloadId })
    }

    private fun enqueueWorker(entry: DownloadEntry) {
        val input = Data.Builder()
            .putLong(AuthorizedDownloadWorker.KEY_ID, entry.downloadId)
            .putString(AuthorizedDownloadWorker.KEY_TITLE, entry.title)
            .putString(AuthorizedDownloadWorker.KEY_URL, entry.url)
            .putString(AuthorizedDownloadWorker.KEY_FILE, entry.fileName)
            .build()
        val request = OneTimeWorkRequestBuilder<AuthorizedDownloadWorker>()
            .setInputData(input)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria( androidx.work.BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniqueWork(
            AuthorizedDownloadWorker.uniqueName(entry.downloadId),
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    private fun uniqueFileName(directory: File, candidate: String): String {
        val base = candidate.substringBeforeLast('.', candidate)
        val extension = candidate.substringAfterLast('.', "").takeIf { it.isNotBlank() }?.let { ".$it" }.orEmpty()
        var name = candidate
        var suffix = 1
        while (File(directory, name).exists() || File(directory, "$name.part").exists()) {
            name = "${base}_$suffix$extension"
            suffix++
        }
        return name
    }

    private fun readEntries(): List<DownloadEntry> {
        val array = runCatching { JSONArray(prefs.getString("entries", "[]")) }.getOrElse { JSONArray() }
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val status = runCatching { DownloadStatus.valueOf(obj.optString("status", "FAILED")) }
                    .getOrDefault(DownloadStatus.FAILED)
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
                        createdAt = obj.optLong("createdAt"),
                        engine = obj.optString("engine", "legacy"),
                        errorMessage = obj.optString("errorMessage").takeIf { it.isNotBlank() }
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
                    put("engine", entry.engine)
                    put("errorMessage", entry.errorMessage)
                }
            )
        }
        prefs.edit().putString("entries", array.toString()).apply()
    }

    companion object {
        private const val ENGINE_RESUMABLE = "resumable"
    }
}
