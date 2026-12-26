package com.hdmedia.downloader

import androidx.test.platform.app.InstrumentationRegistry
import com.hdmedia.downloader.core.download.*
import com.hdmedia.downloader.core.media.*
import com.hdmedia.downloader.core.browser.Session
import com.hdmedia.downloader.data.model.*
import org.junit.Test
import org.junit.Assert.*
import java.io.File

class MediaTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    @Test fun codecAndGallery() {
        YtDlpEngine.ensureInitialized(context)
        val source = File(context.cacheDir, "pattern.mp4")
        instrumentation.context.assets.open(source.name).use { input ->
            source.outputStream().use { input.copyTo(it) }
        }
        val out = YtDlpEngine.transcode(context, source)
        val video = YtDlpEngine.inspectMp4(out)
        assertTrue(video.hasVideo && video.isH264 && video.hasAudio)
        assertEquals(180, video.width)
        assertEquals(320, video.height)
        val uri = checkNotNull(GallerySaver.saveFileToGallery(context, out, true))
        assertTrue(context.contentResolver.openInputStream(uri)!!.use { it.read() != -1 })
        context.contentResolver.delete(uri,null,null)
    }
    @Test fun preferencesAndQueue() {
        val task = DownloadTask(url="https://www.instagram.com/p/example/",mediaType=MediaType.VIDEO_OR_POST)
        assertEquals(1, DownloadQueueStore.addTasks(listOf(task,task)).size)
        DownloadQueueStore.init(context)
        assertEquals(task.url,DownloadQueueStore.getTask(task.id)?.url)
        assertTrue(DownloadQueueStore.addTasks(listOf(task)).isEmpty())
        DownloadQueueStore.updateTask(task.id, DownloadStatus.COMPLETED)
        DownloadQueueStore.clearFinished()
        DownloadQueueStore.init(context)
        assertNull(DownloadQueueStore.getTask(task.id))
    }
    @Test fun linksAndPortrait() {
        assertFalse(Session.enabled(context))
        assertTrue(Session.instagram("https://www.instagram.com/p/example/"))
        assertFalse(Session.instagram("https://www.instagram.com.example.org/"))
        assertFalse(Session.instagram("https://example.org/?instagram.com"))
        assertEquals(Platform.GENERIC,Platform.detect("https://example.org/?x.com"))
        val hd = MediaFormat("one","",1920,1080,true,"mp4")
        val portrait = hd.copy(width=1440,height=2560)
        assertEquals(portrait, MediaQualitySelector.selectBestVideo(listOf(hd,portrait)))
        assertTrue(MediaQualitySelector.buildTwitterPhotoCandidates("https://pbs.twimg.com/media/demo?format=png").first().endsWith("format=png&name=orig"))
    }
}
