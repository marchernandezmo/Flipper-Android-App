package com.flipperdevices.bridge.connection.feature.rpc.storage

import com.flipperdevices.bridge.connection.feature.rpc.model.FlipperRequest
import com.flipperdevices.bridge.connection.feature.rpc.model.FlipperRequestPriority
import com.flipperdevices.bridge.connection.feature.rpc.model.wrapToRequest
import com.flipperdevices.protobuf.Main
import com.flipperdevices.protobuf.system.PingRequest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class FRequestStorageTest {
    lateinit var subject: FRequestStorage

    @Before
    fun setUp() {
        subject = FRequestStorage()
    }

    @Test
    fun `Check that object with highest priority returns first`() = runBlocking {
        val lowPriority = Main(system_ping_request = PingRequest()).wrapToRequest(FlipperRequestPriority.BACKGROUND)
        val mediumPriority = Main(system_ping_request = PingRequest()).wrapToRequest()
        val highestPriority = Main(system_ping_request = PingRequest()).wrapToRequest(FlipperRequestPriority.FOREGROUND)

        subject.sendRequest(mediumPriority, lowPriority, highestPriority)

        assertEquals(highestPriority, subject.getNextRequest(timeout = 100))
        assertEquals(mediumPriority, subject.getNextRequest(timeout = 100))
        assertEquals(lowPriority, subject.getNextRequest(timeout = 100))
    }

    @Test
    fun `Check that oldest object returns first`() = runBlocking {
        val lowPriority = FlipperRequest(Main(system_ping_request = PingRequest()), 300L)
        val mediumPriority = FlipperRequest(Main(system_ping_request = PingRequest()), 200L)
        val highestPriority = FlipperRequest(Main(system_ping_request = PingRequest()), 100L)

        subject.sendRequest(mediumPriority, lowPriority, highestPriority)

        assertEquals(highestPriority, subject.getNextRequest(timeout = 100))
        assertEquals(mediumPriority, subject.getNextRequest(timeout = 100))
        assertEquals(lowPriority, subject.getNextRequest(timeout = 100))
    }

    @Test
    fun `Return null if not present request`() = runBlocking {
        val request = Main(system_ping_request = PingRequest()).wrapToRequest(FlipperRequestPriority.BACKGROUND)

        subject.sendRequest(request)

        assertEquals(request, subject.getNextRequest(timeout = 100))
        assertNull(subject.getNextRequest(timeout = 100))
    }
}
