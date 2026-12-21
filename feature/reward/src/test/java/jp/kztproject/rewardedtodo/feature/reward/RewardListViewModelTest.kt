package jp.kztproject.rewardedtodo.feature.reward

import jp.kztproject.rewardedtodo.application.reward.usecase.RecoverLotteryUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import jp.kztproject.rewardedtodo.application.reward.usecase.BatchLotteryUseCase
import jp.kztproject.rewardedtodo.application.reward.usecase.DeleteRewardUseCase
import jp.kztproject.rewardedtodo.application.reward.usecase.GetPointUseCase
import jp.kztproject.rewardedtodo.application.reward.usecase.GetRewardsUseCase
import jp.kztproject.rewardedtodo.application.reward.usecase.LotteryUseCase
import jp.kztproject.rewardedtodo.application.reward.usecase.SaveRewardUseCase
import jp.kztproject.rewardedtodo.domain.reward.NumberOfTicket
import jp.kztproject.rewardedtodo.domain.reward.exception.LackOfTicketsException
import jp.kztproject.rewardedtodo.domain.reward.exception.RewardServerException
import java.io.IOException
import jp.kztproject.rewardedtodo.feature.reward.list.RewardListViewModel
import jp.kztproject.rewardedtodo.test.reward.DummyCreator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import io.kotest.matchers.shouldBe
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@ExperimentalCoroutinesApi
@RunWith(RobolectricTestRunner::class)
class RewardListViewModelTest {

    private val mockLotteryUseCase = mockk<LotteryUseCase>()

    private val mockBatchLotteryUseCase = mockk<BatchLotteryUseCase>()

    private lateinit var viewModel: RewardListViewModel

    private val mockGetRewardsUseCase = mockk<GetRewardsUseCase>()

    private val mockGetPointUseCase = mockk<GetPointUseCase>()

    private val mockSaveRewardUseCase = mockk<SaveRewardUseCase>()

    private val mockDeleteRewardUseCase = mockk<DeleteRewardUseCase>()

    private val mockRecover = mockk<RecoverLotteryUseCase>()

    @Before
    fun setup() {
        coEvery { mockRecover.execute() } returns null
        coEvery { mockRecover.hasPendingRequest() } returns false
        coEvery { mockGetRewardsUseCase.execute() } returns listOf(DummyCreator.createDummyReward())
        coEvery { mockGetRewardsUseCase.executeAsFlow() } returns flowOf(
            listOf(
                DummyCreator.createDummyReward(),
            ),
        )
        val dummyPoint = DummyCreator.createDummyRewardPoint()
        coEvery { mockGetPointUseCase.execute() } returns flowOf(dummyPoint)

        viewModel = RewardListViewModel(
            mockLotteryUseCase,
            mockBatchLotteryUseCase,
            mockGetRewardsUseCase,
            mockGetPointUseCase,
            mockSaveRewardUseCase,
            mockDeleteRewardUseCase,
            mockRecover,
        )

        Dispatchers.setMain(Dispatchers.Unconfined)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testGetRewards() = runTest {
        viewModel.refresh()
        val rewardList = viewModel.rewardList.first { it.isNotEmpty() }
        rewardList.size shouldBe 1
    }

    @Test
    fun `isInitialLoading is true until rewards are fetched for the first time`() = runTest {
        viewModel.isInitialLoading.value shouldBe true

        viewModel.loadRewardsIfNeeded()

        viewModel.isInitialLoading.first { !it } shouldBe false
        viewModel.rewardList.value.size shouldBe 1
    }

    @Test
    fun `isInitialLoading clears even when the first fetch fails`() = runTest {
        coEvery { mockGetRewardsUseCase.execute() } throws RuntimeException("network error")

        viewModel.loadRewardsIfNeeded()

        viewModel.isInitialLoading.first { !it } shouldBe false
        viewModel.result.first { it != null }?.isFailure shouldBe true
    }

    @Test
    fun `loadRewardsIfNeeded does not show the pull-to-refresh indicator`() = runTest {
        var isRefreshingWhileFetching: Boolean? = null
        coEvery { mockGetRewardsUseCase.execute() } coAnswers {
            isRefreshingWhileFetching = viewModel.isRefreshing.value
            listOf(DummyCreator.createDummyReward())
        }

        viewModel.loadRewardsIfNeeded()

        viewModel.isInitialLoading.first { !it } shouldBe false
        isRefreshingWhileFetching shouldBe false
    }

    @Test
    fun `loadRewardsIfNeeded fetches neither rewards nor point once rewards are loaded`() = runTest {
        val collector = backgroundScope.launch { viewModel.rewardPoint.collect {} }
        viewModel.rewardPoint.first { it == 10 } shouldBe 10
        viewModel.loadRewardsIfNeeded()
        viewModel.isInitialLoading.first { !it } shouldBe false

        viewModel.loadRewardsIfNeeded()
        viewModel.loadRewardsIfNeeded()

        coVerify(exactly = 1) { mockGetRewardsUseCase.execute() }
        coVerify(exactly = 1) { mockGetPointUseCase.execute() }
        collector.cancel()
    }

    @Test
    fun `loadRewardsIfNeeded retries loading point when the last point fetch failed`() = runTest {
        coEvery { mockGetPointUseCase.execute() } returnsMany listOf(
            flow { throw RuntimeException("network error") },
            flowOf(NumberOfTicket(10)),
        )
        val collector = backgroundScope.launch { viewModel.rewardPoint.collect {} }
        viewModel.loadRewardsIfNeeded()
        viewModel.result.first { it != null }?.isFailure shouldBe true
        viewModel.isInitialLoading.first { !it } shouldBe false

        viewModel.loadRewardsIfNeeded()

        viewModel.rewardPoint.first { it == 10 } shouldBe 10
        viewModel.loadRewardsIfNeeded()
        coVerify(exactly = 2) { mockGetPointUseCase.execute() }
        coVerify(exactly = 1) { mockGetRewardsUseCase.execute() }
        collector.cancel()
    }

    @Test
    fun `loadRewardsIfNeeded retries loading rewards when the first fetch failed`() = runTest {
        coEvery { mockGetRewardsUseCase.execute() } throws RuntimeException("network error") andThen
            listOf(DummyCreator.createDummyReward())

        viewModel.loadRewardsIfNeeded()
        viewModel.isInitialLoading.first { !it } shouldBe false
        viewModel.loadRewardsIfNeeded()

        viewModel.rewardList.first { it.isNotEmpty() }.size shouldBe 1
        coVerify(exactly = 2) { mockGetRewardsUseCase.execute() }
    }

    @Test
    fun testRewardPoint() = runTest {
        val point = viewModel.rewardPoint.first { it != 0 }

        point shouldBe 10
    }

    @Test
    fun `rewardPoint refreshes after single lottery`() = runTest {
        // ネットワークモードのワンショットFlowを模し、execute()呼び出しごとに異なる値を返す
        coEvery { mockGetPointUseCase.execute() } returnsMany listOf(
            flowOf(NumberOfTicket(10)),
            flowOf(NumberOfTicket(9)),
        )
        coEvery { mockLotteryUseCase.execute() } returns Result.success(null)
        viewModel = RewardListViewModel(
            mockLotteryUseCase,
            mockBatchLotteryUseCase,
            mockGetRewardsUseCase,
            mockGetPointUseCase,
            mockSaveRewardUseCase,
            mockDeleteRewardUseCase,
            mockRecover,
        )
        val collector = backgroundScope.launch { viewModel.rewardPoint.collect {} }
        viewModel.rewardPoint.first { it == 10 } shouldBe 10

        viewModel.startLottery()

        viewModel.rewardPoint.first { it == 9 } shouldBe 9
        collector.cancel()
    }

    @Test
    fun `refresh re-fetches rewardPoint and clears isRefreshing`() = runTest {
        coEvery { mockGetPointUseCase.execute() } returnsMany listOf(
            flowOf(NumberOfTicket(10)),
            flowOf(NumberOfTicket(12)),
        )
        viewModel = RewardListViewModel(
            mockLotteryUseCase,
            mockBatchLotteryUseCase,
            mockGetRewardsUseCase,
            mockGetPointUseCase,
            mockSaveRewardUseCase,
            mockDeleteRewardUseCase,
            mockRecover,
        )
        val collector = backgroundScope.launch { viewModel.rewardPoint.collect {} }
        viewModel.rewardPoint.first { it == 10 } shouldBe 10

        viewModel.refresh()

        viewModel.rewardPoint.first { it == 12 } shouldBe 12
        viewModel.isRefreshing.value shouldBe false
        collector.cancel()
    }

    @Test
    fun `isRefreshing clears when point fetch fails on refresh`() = runTest {
        coEvery { mockGetPointUseCase.execute() } returnsMany listOf(
            flowOf(NumberOfTicket(10)),
            flow { throw RuntimeException("network error") },
        )
        viewModel = RewardListViewModel(
            mockLotteryUseCase,
            mockBatchLotteryUseCase,
            mockGetRewardsUseCase,
            mockGetPointUseCase,
            mockSaveRewardUseCase,
            mockDeleteRewardUseCase,
            mockRecover,
        )
        val collector = backgroundScope.launch { viewModel.rewardPoint.collect {} }
        viewModel.rewardPoint.first { it == 10 } shouldBe 10

        viewModel.refresh()

        viewModel.result.first { it != null }?.isFailure shouldBe true
        viewModel.isRefreshing.value shouldBe false
        collector.cancel()
    }

    @Test
    fun `no rewards error does not block the next single draw`() = runTest {
        val error = RewardServerException("NO_ACTIVE_REWARDS")
        coEvery { mockLotteryUseCase.execute() } returnsMany listOf(Result.failure(error), Result.success(null))

        viewModel.startLottery()
        viewModel.obtainedReward.value?.exceptionOrNull() shouldBe error
        viewModel.hasPendingLottery.value shouldBe false

        viewModel.startLottery()
        viewModel.obtainedReward.value?.isSuccess shouldBe true
    }

    @Test
    fun `insufficient points does not leave a batch draw pending`() = runTest {
        val error = LackOfTicketsException()
        coEvery { mockBatchLotteryUseCase.execute(10) } returns Result.failure(error)

        viewModel.startBatchLottery(10)

        viewModel.batchLotteryResult.value?.exceptionOrNull() shouldBe error
        viewModel.hasPendingLottery.value shouldBe false
    }

    @Test
    fun `a saved request blocks new draws until a definitive recovery error clears it`() = runTest {
        coEvery { mockLotteryUseCase.execute() } returns Result.failure(IOException("lost response"))
        coEvery { mockRecover.hasPendingRequest() } returnsMany listOf(true, false)
        val error = LackOfTicketsException()
        coEvery { mockRecover.execute() } throws error

        viewModel.startLottery()
        viewModel.hasPendingLottery.value shouldBe true

        viewModel.recoverLottery()
        viewModel.result.value?.exceptionOrNull() shouldBe error
        viewModel.hasPendingLottery.value shouldBe false
    }
}
