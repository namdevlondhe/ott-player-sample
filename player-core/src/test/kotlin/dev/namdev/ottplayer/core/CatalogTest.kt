package dev.namdev.ottplayer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CatalogTest {

    private fun catalog(streams: String, rows: String = """[{"title": "All", "streams": ["a"]}]""") =
        Catalog.parse("""{"rows": $rows, "streams": $streams}""")

    private fun stream(extra: String = "", uri: String = "https://cdn.example/a.m3u8") =
        """[{"id": "a", "title": "A", "format": "hls", "uri": "$uri", "poster": "a" $extra}]"""

    private fun error(block: () -> Unit) = assertThrows(CatalogException::class.java, block).message!!

    @Test
    fun `the app's catalog is valid and every row has streams`() {
        val catalog = Catalog.parse(File("../app/src/main/assets/catalog.json").readText())
        assertEquals(listOf("Video on demand", "Live with DVR", "Protected", "Formats"), catalog.rows.map { it.title })
        assertTrue(catalog.streams.any { it.live && it.format == StreamFormat.Dash })
        assertTrue(catalog.streams.any { it.drm?.scheme == DrmScheme.Widevine })
        assertEquals(StreamFormat.Progressive, catalog.stream("screens-mp4")!!.format)
    }

    @Test
    fun `DRM, live and headers are read`() {
        val drm = """, "live": true, "drm": {"licenseUri": "https://license.example", "headers": {"X-Token": "t"}}"""
        val a = catalog(stream(drm)).stream("a")!!
        assertTrue(a.live)
        assertEquals(DrmScheme.Widevine, a.drm!!.scheme)
        assertEquals(mapOf("X-Token" to "t"), a.drm!!.headers)
    }

    @Test
    fun `mistakes fail on load with a message that names the stream`() {
        assertTrue(error { catalog(stream(uri = "http://cdn.example/a.m3u8")) }.contains("'a' must use https"))
        assertTrue(error { catalog(stream(), rows = """[{"title": "R", "streams": ["b"]}]""") }.contains("'b'"))
        assertTrue(
            error {
                catalog(stream(""", "drm": {"licenseUri": "https://l"}""").replace("hls", "progressive"))
            }.contains("DRM needs HLS or DASH"),
        )
        assertTrue(error { catalog(stream(""", "format": "smooth"""")) }.contains("not valid"))
        assertTrue(error { catalog(stream().replace("\"a\",", "\"Bad ID\",")) }.contains("Bad ID"))
    }
}
