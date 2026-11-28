package dev.namdev.ottplayer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreamingPolicyTest {

    @Test
    fun `phones on mobile data are capped, TVs and Wi-Fi are not, data saver always is`() {
        assertEquals(720, StreamingPolicy(FormFactor.Phone, meteredNetwork = true).maxVideoHeight)
        assertNull(StreamingPolicy(FormFactor.Phone, meteredNetwork = false).maxVideoHeight)
        assertNull(StreamingPolicy(FormFactor.Tv, meteredNetwork = true).maxVideoHeight)
        assertEquals(480, StreamingPolicy(FormFactor.Tv, meteredNetwork = false, dataSaver = true).maxVideoHeight)
    }

    @Test
    fun `phones start sooner than TVs`() {
        assertEquals(1_000, StreamingPolicy(FormFactor.Phone, false).minBufferBeforePlayMs)
        assertEquals(2_500, StreamingPolicy(FormFactor.Tv, false).minBufferBeforePlayMs)
    }
}
