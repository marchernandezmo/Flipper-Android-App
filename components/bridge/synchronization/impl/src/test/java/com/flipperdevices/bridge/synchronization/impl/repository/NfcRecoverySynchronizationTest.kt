package com.flipperdevices.bridge.synchronization.impl.repository

import com.flipperdevices.bridge.connection.feature.storage.api.fm.FListingStorageApi
import com.flipperdevices.bridge.connection.feature.storage.api.model.FileType
import com.flipperdevices.bridge.connection.feature.storage.api.model.ListingItem
import com.flipperdevices.bridge.dao.api.delegates.key.SimpleKeyApi
import com.flipperdevices.bridge.dao.api.model.FlipperFile
import com.flipperdevices.bridge.dao.api.model.FlipperFilePath
import com.flipperdevices.bridge.dao.api.model.FlipperKey
import com.flipperdevices.bridge.dao.api.model.FlipperKeyContent
import com.flipperdevices.bridge.dao.api.model.FlipperKeyPath
import com.flipperdevices.bridge.dao.api.model.FlipperKeyType
import com.flipperdevices.bridge.synchronization.impl.executor.AbstractKeyStorage
import com.flipperdevices.bridge.synchronization.impl.model.KeyWithHash
import com.flipperdevices.bridge.synchronization.impl.repository.flipper.FlipperHashRepository
import com.flipperdevices.bridge.synchronization.impl.utils.detailedProgressWrapperTrackerStub
import com.flipperdevices.core.ktx.jre.md5
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NfcRecoverySynchronizationTest {
    private val path = FlipperFilePath("nfc", "synthetic.nfc")
    private val content = FlipperKeyContent.RawData("synthetic test data".toByteArray())
    private val listing = mockk<FListingStorageApi>()
    private val hashes = mockk<FlipperHashRepository>()
    private val remote = mockk<AbstractKeyStorage>()
    private val local = mockk<SimpleKeyApi>(relaxUnitFun = true)
    private val subject = NfcRecoverySynchronization(listing, hashes, remote, local)

    private fun setup(hash: String = content.bytes.md5()) {
        coEvery { listing.ls("/ext/nfc") } returns
            Result.success(listOf(ListingItem(path.nameWithExtension, FileType.FILE, content.length())))
        coEvery { hashes.getHashesForType(FlipperKeyType.NFC, any()) } returns listOf(KeyWithHash(path, hash))
        coEvery { remote.loadFile(path) } returns content
        coEvery { local.getKey(any()) } returns null
    }

    private fun verifyNoMutation() {
        coVerify(exactly = 0) { remote.saveFile(any(), any()) }
        coVerify(exactly = 0) { remote.modify(any(), any()) }
        coVerify(exactly = 0) { remote.deleteFile(any()) }
        coVerify(exactly = 0) { local.updateKeyContent(any(), any()) }
    }

    @Test
    fun `new verified NFC is imported without remote changes`() = runTest {
        setup()
        assertEquals(1, subject.syncKeys(detailedProgressWrapperTrackerStub(), true))
        coVerify(exactly = 1) {
            local.insertKey(FlipperKey(FlipperFile(path, content), synchronized = true, deleted = false))
        }
        verifyNoMutation()
    }

    @Test
    fun `existing or locally deleted NFC is never overwritten`() = runTest {
        setup()
        coEvery { local.getKey(FlipperKeyPath(path, deleted = true)) } returns
            FlipperKey(FlipperFile(path, content), synchronized = true, deleted = true)
        assertEquals(0, subject.syncKeys(detailedProgressWrapperTrackerStub(), true))
        coVerify(exactly = 0) { remote.loadFile(any()) }
        coVerify(exactly = 0) { local.insertKey(any()) }
        verifyNoMutation()
    }

    @Test
    fun `checksum mismatch and incomplete inventory abort safely`() = runTest {
        setup("00000000000000000000000000000000")
        assertTrue(runCatching { subject.syncKeys(detailedProgressWrapperTrackerStub(), true) }.isFailure)
        coEvery { hashes.getHashesForType(FlipperKeyType.NFC, any()) } returns emptyList()
        assertTrue(runCatching { subject.syncKeys(detailedProgressWrapperTrackerStub(), true) }.isFailure)
        coVerify(exactly = 0) { local.insertKey(any()) }
        verifyNoMutation()
    }
}
