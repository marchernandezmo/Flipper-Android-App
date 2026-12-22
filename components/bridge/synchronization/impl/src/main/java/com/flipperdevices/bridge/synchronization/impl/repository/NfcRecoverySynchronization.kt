package com.flipperdevices.bridge.synchronization.impl.repository

import com.flipperdevices.bridge.connection.feature.storage.api.fm.FListingStorageApi
import com.flipperdevices.bridge.connection.feature.storage.api.model.FileType
import com.flipperdevices.bridge.dao.api.delegates.key.SimpleKeyApi
import com.flipperdevices.bridge.dao.api.model.FlipperFile
import com.flipperdevices.bridge.dao.api.model.FlipperFilePath
import com.flipperdevices.bridge.dao.api.model.FlipperKey
import com.flipperdevices.bridge.dao.api.model.FlipperKeyPath
import com.flipperdevices.bridge.dao.api.model.FlipperKeyType
import com.flipperdevices.bridge.synchronization.impl.executor.AbstractKeyStorage
import com.flipperdevices.bridge.synchronization.impl.model.KeyWithHash
import com.flipperdevices.bridge.synchronization.impl.repository.flipper.FlipperHashRepository
import com.flipperdevices.bridge.synchronization.impl.repository.flipper.SIZE_BYTES_LIMIT
import com.flipperdevices.core.ktx.jre.md5
import com.flipperdevices.core.progress.DetailedProgressWrapperTracker
import kotlinx.collections.immutable.persistentListOf

/**
 * Lab only: download verified NFC files into a separate app database.
 * Never compare against or write the bidirectional manifest.
 * No update, rename, delete, upload, or automatic conflict resolution.
 */
class NfcRecoverySynchronization(
    private val listingApi: FListingStorageApi,
    private val hashes: FlipperHashRepository,
    private val flipperStorage: AbstractKeyStorage,
    private val simpleKeyApi: SimpleKeyApi
) : KeysSynchronization {
    override suspend fun syncKeys(progressTracker: DetailedProgressWrapperTracker, force: Boolean): Int {
        val listing = listingApi.ls("/ext/nfc").getOrThrow()
        val expected = listing.filter {
            it.fileType == FileType.FILE && isNfcName(it.fileName) && it.size in 1..SIZE_BYTES_LIMIT.toLong()
        }.map { FlipperFilePath(FlipperKeyType.NFC.flipperDir, it.fileName) }
        check(expected.distinct().size == expected.size) { "Duplicate NFC listing" }

        val remote = hashes.getHashesForType(FlipperKeyType.NFC, progressTracker)
        check(remote.map { it.keyPath }.toSet() == expected.toSet() && remote.size == expected.size) {
            "NFC listing changed or incomplete; retry instead of inferring deletions"
        }
        val byPath = remote.associateBy { it.keyPath }
        var imported = 0
        for (entry in remote.filter { it.keyPath.extension == "nfc" }) {
            val path = entry.keyPath
            if (exists(path)) continue
            val main = readVerified(entry)
            val shadowEntry = byPath[path.copy(nameWithExtension = path.nameWithoutExtension + ".shd")]
            val additional = if (shadowEntry != null) {
                persistentListOf(readVerified(shadowEntry))
            } else {
                persistentListOf()
            }
            if (exists(path)) continue
            simpleKeyApi.insertKey(
                FlipperKey(
                    mainFile = main,
                    additionalFiles = additional,
                    synchronized = true,
                    deleted = false
                )
            )
            imported++
        }
        return imported
    }

    private suspend fun exists(path: FlipperFilePath): Boolean =
        simpleKeyApi.getKey(FlipperKeyPath(path, deleted = false)) != null ||
            simpleKeyApi.getKey(FlipperKeyPath(path, deleted = true)) != null

    private suspend fun readVerified(entry: KeyWithHash): FlipperFile {
        check(entry.hash.matches(Regex("[0-9a-fA-F]{32}"))) { "Missing or invalid NFC checksum" }
        val content = flipperStorage.loadFile(entry.keyPath)
        val length = content.length()
        check(length != null && length in 1..SIZE_BYTES_LIMIT.toLong()) { "Invalid NFC length" }
        check(content.openStream().md5().equals(entry.hash, ignoreCase = true)) {
            "NFC data does not match device checksum"
        }
        return FlipperFile(entry.keyPath, content)
    }

    private fun isNfcName(name: String): Boolean =
        !name.startsWith('.') && name.none { it == '/' || it == '\\' || it.code < 32 } &&
            (name.endsWith(".nfc") || name.endsWith(".shd"))
}
