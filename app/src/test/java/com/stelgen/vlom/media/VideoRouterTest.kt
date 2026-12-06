package com.stelgen.vlom.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * TASK-07: роутинг видеоссылок (JVM, без Android).
 */
class VideoRouterTest {

    @Test
    fun `direct media files classified DIRECT`() {
        assertEquals(VideoRouter.Route.DIRECT, VideoRouter.route("http://x/video.mp4"))
        assertEquals(VideoRouter.Route.DIRECT, VideoRouter.route("http://x/movie.MKV"))
        assertEquals(VideoRouter.Route.DIRECT, VideoRouter.route("http://x/film.Avi"))
        assertEquals(VideoRouter.Route.DIRECT, VideoRouter.route("http://x/v.webm"))
        assertEquals(VideoRouter.Route.DIRECT, VideoRouter.route("http://x/c.mov"))
        assertEquals(VideoRouter.Route.DIRECT, VideoRouter.route("http://x/live.ts"))
    }

    @Test
    fun `hls m3u8 classified HLS`() {
        assertEquals(VideoRouter.Route.HLS, VideoRouter.route("http://x/stream.m3u8"))
        assertEquals(VideoRouter.Route.HLS, VideoRouter.route("http://x/stream.m3u8?token=abc"))
        assertEquals(VideoRouter.Route.HLS, VideoRouter.route("http://x/stream.M3U8#frag=1"))
    }

    @Test
    fun `dash mpd classified DASH`() {
        assertEquals(VideoRouter.Route.DASH, VideoRouter.route("http://x/manifest.mpd"))
        assertEquals(VideoRouter.Route.DASH, VideoRouter.route("http://x/manifest.MPD?x=1"))
    }

    @Test
    fun `everything else classified WEB`() {
        assertEquals(VideoRouter.Route.WEB, VideoRouter.route("http://example.com/"))
        assertEquals(VideoRouter.Route.WEB, VideoRouter.route("https://site.org/page.html"))
        assertEquals(VideoRouter.Route.WEB, VideoRouter.route("http://x/stream"))
        assertEquals(VideoRouter.Route.WEB, VideoRouter.route("http://x/file.txt"))
        assertEquals(VideoRouter.Route.WEB, VideoRouter.route(""))
    }

    @Test
    fun `mime type by extension`() {
        assertEquals("video/mp4", VideoRouter.mimeType("http://x/a.mp4"))
        assertEquals("video/webm", VideoRouter.mimeType("http://x/a.webm"))
        assertEquals("video/mp2t", VideoRouter.mimeType("http://x/a.ts"))
        assertNull(VideoRouter.mimeType("http://x/a.html"))
        assertNull(VideoRouter.mimeType(""))
    }
}
