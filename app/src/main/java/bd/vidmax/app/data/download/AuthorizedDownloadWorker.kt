package bd.vidmax.app.data.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.ServiceInfo
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Resumable downloader for URLs explicitly authorized by a configured VidMax source.
 * This deliberately does not extract media from arbitrary websites or bypass DRM.
 */
class AuthorizedDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
        .build()

    override suspend fun doWork(): Result {
        val id = inputData.getLong(KEY_ID, -1L)
        val title = inputData.getString(KEY_TITLE).orEmpty().ifBlank { "VidMax download" }
        val rawUrl = inputData.getString(KEY_URL).orEmpty()
        val fileName = inputData.getString(KEY_FILE).orEmpty()
        if (id <= 0L || fileName.isBlank() || fileName.contains("/") || fileName.contains("\\") ||
            fileName == "." || fileName == ".." || !DownloadUrlPolicy.isAllowed(rawUrl)
        ) {
            return Result.failure(workDataOf(KEY_ERROR to "Invalid or non-HTTPS download URL."))
        }

        val directory = downloadDirectory(applicationContext)
        if (!directory.exists() && !directory.mkdirs()) {
            return Result.failure(workDataOf(KEY_ERROR to "Cannot create download directory."))
        }
        val target = File(directory, fileName)
        val part = File(directory, "$fileName.part")
        if (target.exists() && target.length() > 0L) return Result.success()

        createNotificationChannel()
        setForeground(createForegroundInfo(id, title, "Preparing download…", 0, false))

        return try {
            downloadWithResume(rawUrl, part, id, title)
            if (!part.exists() || part.length() <= 0L) {
                return Result.failure(workDataOf(KEY_ERROR to "The server returned an empty file."))
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            Result.success(workDataOf(KEY_PATH to target.absolutePath))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: UnsupportedMediaPlaylistException) {
            Result.failure(workDataOf(KEY_ERROR to e.message))
        } catch (e: IOException) {
            if (runAttemptCount < 3) Result.retry()
            else Result.failure(workDataOf(KEY_ERROR to (e.message ?: "Network error")))
        } catch (e: Exception) {
            Result.failure(workDataOf(KEY_ERROR to (e.message ?: "Download failed")))
        }
    }

    private suspend fun downloadWithResume(
        initialUrl: String,
        part: File,
        id: Long,
        title: String
    ) {
        var currentUrl = initialUrl
        var redirects = 0
        while (true) {
            val existing = part.takeIf { it.exists() }?.length() ?: 0L
            val request = Request.Builder().url(currentUrl).apply {
                header("User-Agent", "VidMaxBD/2.0 Android")
                header("Accept", "*/*")
                if (existing > 0L) header("Range", "bytes=$existing-")
            }.build()

            client.newCall(request).execute().use { response ->
                if (response.code in 300..399) {
                    if (redirects++ >= MAX_REDIRECTS) throw IOException("Too many redirects.")
                    val location = response.header("Location") ?: throw IOException("Redirect has no destination.")
                    val next = response.request.url.resolve(location)
                        ?: throw IOException("Invalid redirect destination.")
                    if (next.scheme != "https" || next.username.isNotEmpty() || next.password.isNotEmpty()) {
                        throw IOException("Redirect destination must remain a valid HTTPS URL.")
                    }
                    currentUrl = next.toString()
                    return@use
                }

                if (response.code == 416 && existing > 0L) {
                    val range = response.header("Content-Range").orEmpty()
                    val total = range.substringAfter('/', "").toLongOrNull()
                    if (total != null && total == existing) return
                    throw IOException("Server rejected the resume range.")
                }
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")

                val contentType = response.header("Content-Type").orEmpty().lowercase()
                val path = response.request.url.encodedPath.lowercase()
                if (path.endsWith(".m3u8") || "mpegurl" in contentType || "vnd.apple.mpegurl" in contentType) {
                    throw UnsupportedMediaPlaylistException(
                        "This source provided an HLS playlist. HLS download is not enabled in this integration step."
                    )
                }

                val contentRange = response.header("Content-Range")
                val rangeMatch = if (response.code == 206) {
                    RANGE_PATTERN.matchEntire(contentRange.orEmpty())
                        ?: throw IOException("The server returned an invalid partial-content range.")
                } else null
                if (rangeMatch != null) {
                    val rangeStart = rangeMatch.groupValues[1].toLongOrNull()
                    val rangeEnd = rangeMatch.groupValues[2].toLongOrNull()
                    val rangeTotal = rangeMatch.groupValues[3].toLongOrNull()
                    if (rangeStart == null || rangeStart != existing || rangeEnd == null || rangeEnd < rangeStart ||
                        (rangeTotal != null && rangeEnd != rangeTotal - 1L)
                    ) {
                        throw IOException("The server returned an incomplete or mismatched byte range.")
                    }
                }
                val append = existing > 0L && response.code == 206
                val outputStart = if (append) existing else 0L
                val body = response.body ?: throw IOException("The server returned an empty response body.")
                val bodyLength = body.contentLength()
                val total = rangeMatch?.groupValues?.get(3)?.toLongOrNull()
                    ?: if (bodyLength < 0L) -1L else outputStart + bodyLength
                java.io.FileOutputStream(part, append).buffered().use { sink ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE * 4)
                        var downloaded = outputStart
                        var lastUpdate = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            sink.write(buffer, 0, count)
                            downloaded += count
                            val now = System.currentTimeMillis()
                            if (now - lastUpdate >= PROGRESS_INTERVAL_MS) {
                                setProgress(workDataOf(KEY_BYTES to downloaded, KEY_TOTAL to total))
                                updateNotification(id, title, downloaded, total)
                                lastUpdate = now
                            }
                        }
                        sink.flush()
                        setProgress(workDataOf(KEY_BYTES to downloaded, KEY_TOTAL to total))
                    }
                }
                return
            }
            // A redirect updates currentUrl and loops; a non-redirect response returns above.
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "VidMax downloads", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun notification(id: Long, title: String, text: String, progress: Int, indeterminate: Boolean) =
        NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, indeterminate)
            .build()

    private fun createForegroundInfo(id: Long, title: String, text: String, progress: Int, indeterminate: Boolean): ForegroundInfo {
        val n = notification(id, title, text, progress, indeterminate)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notificationId(id), n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else ForegroundInfo(notificationId(id), n)
    }

    private fun updateNotification(id: Long, title: String, downloaded: Long, total: Long) {
        val percent = if (total > 0L) (downloaded * 100L / total).toInt().coerceIn(0, 100) else 0
        val text = if (total > 0L) "$percent% • ${downloaded / 1024} / ${total / 1024} KB" else "${downloaded / 1024} KB downloaded"
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId(id), notification(id, title, text, percent, total <= 0L))
    }

    companion object {
        const val KEY_ID = "download_id"
        const val KEY_TITLE = "title"
        const val KEY_URL = "url"
        const val KEY_FILE = "file_name"
        const val KEY_BYTES = "downloaded_bytes"
        const val KEY_TOTAL = "total_bytes"
        const val KEY_ERROR = "error"
        const val KEY_PATH = "file_path"
        const val CHANNEL_ID = "vidmax_downloads"
        private const val MAX_REDIRECTS = 5
        private const val PROGRESS_INTERVAL_MS = 500L
        private val RANGE_PATTERN = Regex("""bytes (\d+)-(\d+)/(\d+|\*)""")

        fun uniqueName(id: Long) = "vidmax_authorized_download_$id"
        private fun notificationId(id: Long) = (id % Int.MAX_VALUE).toInt().coerceAtLeast(1)

        fun downloadDirectory(context: Context): File {
            val base = context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            return File(base, "VidMaxBD")
        }
    }
}

class UnsupportedMediaPlaylistException(message: String) : IOException(message)

object DownloadUrlPolicy {
    fun isAllowed(value: String): Boolean {
        val url = value.toHttpUrlOrNull() ?: return false
        return url.isHttps && url.username.isEmpty() && url.password.isEmpty() && url.host.isNotBlank()
    }
}
