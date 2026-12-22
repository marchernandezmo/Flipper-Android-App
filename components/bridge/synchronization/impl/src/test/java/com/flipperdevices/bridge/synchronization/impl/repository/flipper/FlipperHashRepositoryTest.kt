package com.flipperdevices.bridge.synchronization.impl.repository.flipper

import com.flipperdevices.bridge.connection.feature.storage.api.fm.FListingStorageApi
import com.flipperdevices.bridge.dao.api.model.FlipperKeyType
import com.flipperdevices.bridge.synchronization.impl.utils.detailedProgressWrapperTrackerStub
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertSame
import org.junit.Test
import java.io.IOException

class FlipperHashRepositoryTest {
    @Test
    fun `listing failure is not an empty NFC folder`() = runTest {
        val storage = mockk<FListingStorageApi>()
        val failure = IOException("Simulated interrupted listing")
        coEvery { storage.lsWithMd5("/ext/nfc") } returns Result.failure(failure)
        val underTest = FlipperHashRepositoryImpl(storage)

        val result = runCatching {
            underTest.getHashesForType(FlipperKeyType.NFC, detailedProgressWrapperTrackerStub())
        }

        assertSame(failure, result.exceptionOrNull())
    }
}
