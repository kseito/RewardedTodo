package jp.kztproject.rewardedtodo.feature.reward.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import jp.kztproject.rewardedtodo.application.reward.model.error.OverMaxRewardsException
import jp.kztproject.rewardedtodo.application.reward.usecase.BatchLotteryUseCase
import jp.kztproject.rewardedtodo.application.reward.usecase.DeleteRewardUseCase
import jp.kztproject.rewardedtodo.application.reward.usecase.GetPointUseCase
import jp.kztproject.rewardedtodo.application.reward.usecase.GetRewardsUseCase
import jp.kztproject.rewardedtodo.application.reward.usecase.LotteryUseCase
import jp.kztproject.rewardedtodo.application.reward.usecase.SaveRewardUseCase
import jp.kztproject.rewardedtodo.domain.reward.BatchLotteryResult
import jp.kztproject.rewardedtodo.domain.reward.Reward
import jp.kztproject.rewardedtodo.domain.reward.RewardCollection
import jp.kztproject.rewardedtodo.domain.reward.AcquiredReward
import jp.kztproject.rewardedtodo.application.reward.usecase.RecoverLotteryUseCase
import kotlinx.coroutines.CancellationException
import jp.kztproject.rewardedtodo.domain.reward.RewardInput
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RewardListViewModel @Inject constructor(
    private val lotteryUseCase: LotteryUseCase,
    private val batchLotteryUseCase: BatchLotteryUseCase,
    private val getRewardsUseCase: GetRewardsUseCase,
    private val getPointUseCase: GetPointUseCase,
    private val saveRewardUseCase: SaveRewardUseCase,
    private val deleteRewardUseCase: DeleteRewardUseCase,
    private val recoverLotteryUseCase: RecoverLotteryUseCase,
) : ViewModel() {

    private val rewardsState = MutableStateFlow<List<Reward>>(emptyList())
    val rewardList: StateFlow<List<Reward>> = rewardsState
    val isSaving = MutableStateFlow(false)
    val hasPendingLottery: StateFlow<Boolean>
        field = MutableStateFlow(false)
    val isRecovering = MutableStateFlow(false)

    /** 報酬一覧を一度も取得し終えていない間は true。 */
    val isInitialLoading: StateFlow<Boolean>
        field = MutableStateFlow(true)

    private var hasLoadedRewards = false
    private var initialLoadJob: Job? = null
    private var hasPointLoadFailed = false

    private suspend fun reloadRewards(reportError: Boolean = true) {
        try {
            rewardsState.value = getRewardsUseCase.execute()
            hasLoadedRewards = true
        } catch (
            e: CancellationException,
        ) {
            throw e
        } catch (e: Exception) {
            if (reportError) result.value = Result.failure(e)
        }
        isInitialLoading.value = false
    }

    // ポイント再取得を駆動するトリガー。抽選後など、値の変化を能動的に反映したいときに発火する。
    // ネットワークモードの getNumberOfTicket() はワンショットFlowのため、購読しっぱなしでは
    // 抽選後に再emitされない。トリガーで再フェッチして両モードに対応する。
    // extraBufferCapacity=1 で購読中の tryEmit を確実にバッファする。
    private val pointRefreshTrigger = MutableSharedFlow<Unit>(replay = 0, extraBufferCapacity = 1)

    // 一度購読を始めたら ViewModel が破棄されるまで止めない。
    // タブを離れて戻ってきたときに onStart から再取得されないようにするため。
    val rewardPoint: StateFlow<Int> = pointRefreshTrigger
        .onStart { emit(Unit) }
        .flatMapLatest {
            // catch を flatMapLatest 内に置き、1回の取得失敗で共有ストリームを終わらせない。
            // 外側に置くと例外で StateFlow の収集が止まり、以降のトリガーで復帰できなくなる。
            flow { emitAll(getPointUseCase.execute()) }
                .map { it.value }
                .onEach {
                    hasPointLoadFailed = false
                    isRefreshing.value = false
                }
                .catch {
                    hasPointLoadFailed = true
                    result.value = Result.failure(it)
                    isRefreshing.value = false
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Lazily,
            initialValue = 0,
        )
    val result: StateFlow<Result<Unit>?>
        field = MutableStateFlow<Result<Unit>?>(null)
    val obtainedReward: StateFlow<Result<AcquiredReward?>?>
        field = MutableStateFlow<Result<AcquiredReward?>?>(null)
    val batchLotteryResult: StateFlow<Result<BatchLotteryResult>?>
        field = MutableStateFlow<Result<BatchLotteryResult>?>(null)
    val isSingleLottering: StateFlow<Boolean>
        field = MutableStateFlow(false)
    val isBatchLottering: StateFlow<Boolean>
        field = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean>
        field = MutableStateFlow(false)

    /**
     * 画面を表示したときに呼ぶ。報酬一覧をまだ取得できていなければ取得する。
     *
     * 取得済みなら一覧もチケット残数も引き直さない。最新化はプルリフレッシュで行う。
     * ただしチケット残数の直前の取得が失敗していた場合は取り直す。
     */
    fun loadRewardsIfNeeded() {
        if (!hasLoadedRewards && initialLoadJob?.isActive != true) {
            initialLoadJob = viewModelScope.launch { reloadRewards() }
        }
        if (hasPointLoadFailed) {
            pointRefreshTrigger.tryEmit(Unit)
        }
        recoverLottery()
    }

    fun refresh() {
        if (isRefreshing.value) return
        isRefreshing.value = true
        viewModelScope.launch {
            try {
                reloadRewards()
                pointRefreshTrigger.tryEmit(Unit)
            } finally {
                isRefreshing.value = false
            }
        }
    }

    fun recoverLottery() {
        if (isRecovering.value || isSingleLottering.value || isBatchLottering.value) return
        isRecovering.value = true
        viewModelScope.launch {
            try {
                val recovered = recoverLotteryUseCase.execute()
                hasPendingLottery.value = false
                if (recovered != null) {
                    if (recovered.count == 1) {
                        obtainedReward.value = Result.success(recovered.wonRewards.singleOrNull())
                    } else {
                        batchLotteryResult.value =
                            Result.success(BatchLotteryResult(recovered.wonRewards, recovered.missCount))
                    }
                    reloadRewards()
                    pointRefreshTrigger.tryEmit(Unit)
                }
            } catch (
                e: CancellationException,
            ) {
                throw e
            } catch (
                e: Exception,
            ) {
                refreshPendingLottery()
                result.value = Result.failure(e)
            } finally {
                isRecovering.value = false
            }
        }
    }

    private suspend fun refreshPendingLottery() {
        try {
            hasPendingLottery.value = recoverLotteryUseCase.hasPendingRequest()
        } catch (_: IOException) {
            // If local storage cannot be read, retain the last known state.
        }
    }

    fun startLottery() {
        if (isSingleLottering.value || isBatchLottering.value || isRecovering.value || hasPendingLottery.value) return
        isSingleLottering.value = true
        viewModelScope.launch {
            try {
                obtainedReward.value = lotteryUseCase.execute()
                if (obtainedReward.value?.isFailure == true) refreshPendingLottery()
                reloadRewards()
                pointRefreshTrigger.tryEmit(Unit)
            } finally {
                isSingleLottering.value = false
            }
        }
    }

    fun resetObtainedReward() {
        obtainedReward.value = null
    }

    fun startBatchLottery(count: Int = BatchLotteryResult.DEFAULT_COUNT) {
        if (isSingleLottering.value || isBatchLottering.value || isRecovering.value || hasPendingLottery.value) return
        isBatchLottering.value = true
        viewModelScope.launch {
            try {
                batchLotteryResult.value = batchLotteryUseCase.execute(count)
                if (batchLotteryResult.value?.isFailure == true) refreshPendingLottery()
                reloadRewards()
                pointRefreshTrigger.tryEmit(Unit)
            } finally {
                isBatchLottering.value = false
            }
        }
    }

    fun resetBatchLotteryResult() {
        batchLotteryResult.value = null
    }

    fun validateRewards(onSuccess: () -> Unit) {
        viewModelScope.launch {
            val rewards = rewardList.value
            if (rewards.size >= RewardCollection.MAX) {
                // TODO Create error property to show this error
                obtainedReward.value = Result.failure(OverMaxRewardsException())
            } else {
                onSuccess()
            }
        }
    }

    fun saveReward(reward: RewardInput) {
        if (isSaving.value) return
        isSaving.value = true
        viewModelScope.launch {
            try {
                result.value = saveRewardUseCase.execute(reward)
                if (result.value?.isSuccess == true) reloadRewards(reportError = false)
            } catch (
                e: CancellationException,
            ) {
                throw e
            } catch (e: Exception) {
                result.value = Result.failure(e)
            } finally {
                isSaving.value = false
            }
        }
    }

    fun clearResult() {
        result.value = null
    }

    fun deleteReward(reward: Reward) {
        if (isSaving.value) return
        isSaving.value = true
        viewModelScope.launch {
            try {
                deleteRewardUseCase.execute(reward)
                result.value = Result.success(Unit)
                reloadRewards(reportError = false)
            } catch (
                e: CancellationException,
            ) {
                throw e
            } catch (e: Exception) {
                result.value = Result.failure(e)
            } finally {
                isSaving.value = false
            }
        }
    }
}
