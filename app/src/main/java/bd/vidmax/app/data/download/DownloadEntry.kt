package bd.vidmax.app.data.download

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class DownloadEntry(
    val downloadId: Long,
    val title: String,
    val sourceName: String,
    val url: String,
    val fileName: String,
    val status: DownloadStatus,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val reason: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val engine: String = "legacy",
    val errorMessage: String? = null
) {
    val progress: Int
        get() = if (totalBytes > 0L) {
            ((downloadedBytes * 100L) / totalBytes)
                .toInt().coerceIn(0, 100)
        } else 0
}
