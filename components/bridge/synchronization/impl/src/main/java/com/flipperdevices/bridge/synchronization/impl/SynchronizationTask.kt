package com.flipperdevices.bridge.synchronization.impl

import com.flipperdevices.bridge.connection.feature.provider.api.FFeatureProvider
import com.flipperdevices.bridge.connection.feature.provider.api.getSync
import com.flipperdevices.bridge.connection.feature.storage.api.FStorageFeatureApi
import com.flipperdevices.bridge.synchronization.api.SynchronizationState
import com.flipperdevices.bridge.synchronization.impl.di.TaskSynchronizationComponent
import com.flipperdevices.bridge.synchronization.impl.executor.DiffKeyExecutor
import com.flipperdevices.bridge.synchronization.impl.model.RestartSynchronizationException
import com.flipperdevices.bridge.synchronization.impl.repository.FavoriteSynchronization
import com.flipperdevices.bridge.synchronization.impl.repository.flipper.FlipperHashRepository
import com.flipperdevices.bridge.synchronization.impl.repository.flipper.TimestampSynchronizationChecker
import com.flipperdevices.core.di.AppGraph
import com.flipperdevices.core.di.ComponentHolder
import com.flipperdevices.core.ktx.jre.FlipperDispatchers
import com.flipperdevices.core.log.LogTagProvider
import com.flipperdevices.core.log.info
import com.flipperdevices.core.progress.DetailedProgressListener
import com.flipperdevices.core.progress.DetailedProgressWrapperTracker
import com.flipperdevices.core.ui.lifecycle.FOneTimeExecutionBleTask
import dev.zacsweers.metro.ContributesBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding

interface SynchronizationTask {

    data object SynchronizationStartedProgressDetail : DetailedProgressListener.Detail
    data object SynchronizationFinishedProgressDetail : DetailedProgressListener.Detail

    fun start(
        input: Unit,
        stateListener: suspend (SynchronizationState) -> Unit
    ): Job

    suspend fun onStop()

    interface Builder {
        fun build(force: Boolean): SynchronizationTask
    }
}

@ContributesBinding(AppGraph::class, binding<SynchronizationTask.Builder>())
class SynchronizationTaskBuilder @Inject constructor(
    private val featureProvider: FFeatureProvider
) : SynchronizationTask.Builder {
    override fun build(force: Boolean): SynchronizationTask {
        return SynchronizationTaskImpl(
            featureProvider
        )
    }
}

private const val START_SYNCHRONIZATION_PERCENT = 0.01f

class SynchronizationTaskImpl(
    private val featureProvider: FFeatureProvider
) : FOneTimeExecutionBleTask<Unit, SynchronizationState>(),
    SynchronizationTask,
    LogTagProvider {
    override val TAG = "SynchronizationTask"

    private fun mapState(
        detail: DetailedProgressListener.Detail?,
        progress: Float,
    ): SynchronizationState.InProgress {
        return when (detail) {
            is DiffKeyExecutor.DiffProgressDetail -> {
                SynchronizationState.InProgress.FileInProgress(
                    progress = progress,
                    fileName = detail.fileName,
                )
            }

            is TimestampSynchronizationChecker.TimestampsProgressDetail -> {
                SynchronizationState.InProgress.Prepare(
                    progress = progress,
                )
            }

            is FavoriteSynchronization.FavoritesProgressDetail -> {
                SynchronizationState.InProgress.Favorites(
                    progress = progress,
                )
            }

            is FlipperHashRepository.HashesProgressDetail -> {
                SynchronizationState.InProgress.PrepareHashes(
                    progress = progress,
                    keyType = detail.keyType
                )
            }

            else -> SynchronizationState.InProgress.Default(
                progress = progress,
            )
        }
    }

    override suspend fun startInternal(
        scope: CoroutineScope,
        input: Unit,
        stateListener: suspend (SynchronizationState) -> Unit
    ) {
        val storageFeatureApi = featureProvider
            .getSync<FStorageFeatureApi>()
            ?: error("Can't find storage feature api")
        startInternal(
            scope = scope,
            storageFeatureApi = storageFeatureApi,
            progressTracker = DetailedProgressWrapperTracker(
                min = 0f,
                max = 1f,
                progressListener = { progress, detail ->
                    val state = mapState(detail, progress)
                    stateListener(state)
                }
            )
        )
        stateListener(SynchronizationState.Finished)
    }

    override suspend fun onStopAsync(stateListener: suspend (SynchronizationState) -> Unit) {
        stateListener(SynchronizationState.Finished)
    }

    private suspend fun startInternal(
        scope: CoroutineScope,
        storageFeatureApi: FStorageFeatureApi,
        progressTracker: DetailedProgressWrapperTracker
    ) {
        info { "#startInternal" }
        try {
            progressTracker.onProgress(
                current = START_SYNCHRONIZATION_PERCENT,
                detail = SynchronizationTask.SynchronizationStartedProgressDetail
            )
            launch(
                storageFeatureApi = storageFeatureApi,
                progressTracker = DetailedProgressWrapperTracker(
                    min = START_SYNCHRONIZATION_PERCENT,
                    max = 1.0f,
                    progressListener = progressTracker
                )
            )
            progressTracker.onProgress(
                current = 1.0f,
                detail = SynchronizationTask.SynchronizationFinishedProgressDetail
            )
        } catch (
            @Suppress("SwallowedException")
            restartException: RestartSynchronizationException
        ) {
            info { "Synchronization request restart" }
            startInternal(scope, storageFeatureApi, progressTracker)
        }
    }

    private suspend fun launch(
        storageFeatureApi: FStorageFeatureApi,
        progressTracker: DetailedProgressWrapperTracker
    ) = withContext(FlipperDispatchers.workStealingDispatcher) {
        val taskComponent = TaskSynchronizationComponent.ManualFactory
            .create(
                deps = ComponentHolder.component(),
                storageFeatureApi = storageFeatureApi
            )

        taskComponent.keysSynchronization.syncKeys(progressTracker, force = true)
        progressTracker.onProgress(1.0f, SynchronizationTask.SynchronizationFinishedProgressDetail)
    }
}
