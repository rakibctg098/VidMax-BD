package bd.vidmax.app.data.download

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadUrlPolicyTest {
    @Test
    fun acceptsHttpsDownloadUrls() {
        assertTrue(DownloadUrlPolicy.isAllowed("https://cdn.example.org/video.mp4"))
        assertTrue(DownloadUrlPolicy.isAllowed("https://media.example.org/file?id=42"))
    }

    @Test
    fun rejectsHttpAndCredentialBearingUrls() {
        assertFalse(DownloadUrlPolicy.isAllowed("http://cdn.example.org/video.mp4"))
        assertFalse(DownloadUrlPolicy.isAllowed("https://user:pass@cdn.example.org/video.mp4"))
        assertFalse(DownloadUrlPolicy.isAllowed("not a url"))
        assertFalse(DownloadUrlPolicy.isAllowed(""))
    }
}
