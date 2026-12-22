package com.flipperdevices.bridge.synchronization.impl.di

import com.flipperdevices.bridge.connection.feature.storage.api.FStorageFeatureApi
import com.flipperdevices.bridge.synchronization.impl.executor.FlipperKeyStorage
import com.flipperdevices.bridge.synchronization.impl.repository.FavoriteSynchronization
import com.flipperdevices.bridge.synchronization.impl.repository.FavoriteSynchronizationImpl
import com.flipperdevices.bridge.synchronization.impl.repository.KeysSynchronization
import com.flipperdevices.bridge.synchronization.impl.repository.NfcRecoverySynchronization
import com.flipperdevices.bridge.synchronization.impl.repository.flipper.FlipperFavoritesRepositoryImpl
import com.flipperdevices.bridge.synchronization.impl.repository.flipper.FlipperHashRepositoryImpl
import com.flipperdevices.bridge.synchronization.impl.repository.manifest.ManifestRepositoryImpl
import com.flipperdevices.bridge.synchronization.impl.repository.manifest.ManifestStorageImpl

class TaskSynchronizationComponentImpl(
    deps: TaskSynchronizationComponentDependencies,
    storageFeatureApi: FStorageFeatureApi
) : TaskSynchronizationComponent,
    TaskSynchronizationComponentDependencies by deps {
    private val manifestStorage = ManifestStorageImpl(context)

    override val manifestRepository = ManifestRepositoryImpl(
        manifestStorage = manifestStorage
    )

    private val flipperHashRepository = FlipperHashRepositoryImpl(
        flipperStorageApi = storageFeatureApi.listingApi()
    )

    private val flipperStorage = FlipperKeyStorage(
        fileDownloadApi = storageFeatureApi.downloadApi(),
        fileUploadApi = storageFeatureApi.uploadApi(),
        fileDeleteApi = storageFeatureApi.deleteApi()
    )

    private val favoritesRepository = FlipperFavoritesRepositoryImpl()

    override val keysSynchronization: KeysSynchronization = NfcRecoverySynchronization(
        listingApi = storageFeatureApi.listingApi(),
        hashes = flipperHashRepository,
        flipperStorage = flipperStorage,
        simpleKeyApi = simpleKeyApi
    )

    override val favoriteSynchronization: FavoriteSynchronization = FavoriteSynchronizationImpl(
        favoriteApi = favoriteApi,
        manifestRepository = manifestRepository,
        flipperStorage = flipperStorage,
        favoritesRepository = favoritesRepository
    )
}
