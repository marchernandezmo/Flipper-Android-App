package com.flipperdevices.bridge.synchronization.impl.repository

import com.flipperdevices.bridge.dao.api.model.FlipperFilePath
import com.flipperdevices.bridge.synchronization.impl.executor.AbstractKeyStorage
import com.flipperdevices.bridge.synchronization.impl.executor.DiffKeyExecutor
import com.flipperdevices.bridge.synchronization.impl.model.DiffSource
import com.flipperdevices.bridge.synchronization.impl.model.KeyAction
import com.flipperdevices.bridge.synchronization.impl.model.KeyDiff
import com.flipperdevices.bridge.synchronization.impl.model.KeyWithHash
import com.flipperdevices.bridge.synchronization.impl.repository.manifest.DiffMergeHelper
import com.flipperdevices.bridge.synchronization.impl.utils.detailedProgressWrapperTrackerStub
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyDiffApplierTest {
    @Test
    fun `failed NFC download aborts before applying outgoing diffs`() = runTest {
        val android = mockk<AbstractKeyStorage>()
        val flipper = mockk<AbstractKeyStorage>()
        val merger = mockk<DiffMergeHelper>()
        val executor = mockk<DiffKeyExecutor>()
        val incoming = KeyDiff(
            KeyWithHash(FlipperFilePath("nfc", "test.nfc"), "hash"),
            KeyAction.ADD,
            DiffSource.FLIPPER
        )
        val outgoing = KeyDiff(
            KeyWithHash(FlipperFilePath("nfc", "local.nfc"), "other"),
            KeyAction.ADD,
            DiffSource.ANDROID
        )
        coEvery { merger.mergeDiffs(listOf(incoming), listOf(outgoing)) } returns listOf(incoming, outgoing)
        coEvery { executor.executeBatch(flipper, android, listOf(incoming), any()) } returns emptyList()
        coEvery { executor.executeBatch(android, flipper, listOf(outgoing), any()) } returns listOf(outgoing)
        val underTest = KeyDiffApplierImpl(merger, executor, android, flipper)

        val result = runCatching {
            underTest.applyDiffs(listOf(incoming), listOf(outgoing), detailedProgressWrapperTrackerStub())
        }

        assertTrue(result.exceptionOrNull() is IllegalStateException)
        coVerify(exactly = 0) { executor.executeBatch(android, flipper, any(), any()) }
    }
}
