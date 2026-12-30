package jp.kztproject.rewardedtodo.feature.reward.inventory

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import jp.kztproject.rewardedtodo.application.reward.usecase.GetAcquiredRewardsUseCase
import jp.kztproject.rewardedtodo.domain.reward.AcquiredReward
import jp.kztproject.rewardedtodo.domain.reward.AcquiredRewardPage
import jp.kztproject.rewardedtodo.domain.reward.RewardDescription
import jp.kztproject.rewardedtodo.domain.reward.RewardId
import jp.kztproject.rewardedtodo.domain.reward.RewardName
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en")
class AcquiredRewardScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `resuming the same screen removes a reward used on another device`() {
        val reward = AcquiredReward(
            AcquiredReward.Id("reward"),
            RewardId(1),
            RewardName("Coffee"),
            RewardDescription(null),
            "2026-11-07T00:00:00Z",
            null,
        )
        val getRewards = mockk<GetAcquiredRewardsUseCase>()
        coEvery { getRewards.execute(false, null) } returnsMany listOf(
            AcquiredRewardPage(listOf(reward), null),
            AcquiredRewardPage(emptyList(), null),
        )
        val viewModel = AcquiredRewardViewModel(getRewards, mockk())
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }

        composeRule.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                AcquiredRewardScreen(viewModel)
            }
        }
        composeRule.onNodeWithText("Coffee").assertExists()
        coVerify(exactly = 1) { getRewards.execute(false, null) }

        composeRule.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.CREATED }
        composeRule.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.RESUMED }

        composeRule.onNodeWithText("Coffee").assertDoesNotExist()
        composeRule.onNodeWithText("No rewards to display").assertExists()
        coVerify(exactly = 2) { getRewards.execute(false, null) }
    }

    @Test
    fun `using a voucher requires confirmation`() {
        val reward = createReward(usedAt = null)
        val used = mutableListOf<AcquiredReward>()
        setContent(InventoryState(items = listOf(reward), loaded = true)) { used += it }

        composeRule.onNodeWithText("Mark as used").performClick()
        used shouldBe emptyList()

        composeRule.onNode(hasText("Mark as used") and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        used shouldBe listOf(reward)
    }

    @Test
    fun `same vouchers are shown as one stack and one voucher is used at a time`() {
        val newer = createReward(usedAt = null, id = "newer")
        val older = createReward(usedAt = null, id = "older")
        val used = mutableListOf<AcquiredReward>()
        setContent(InventoryState(items = listOf(newer, older), loaded = true)) { used += it }

        composeRule.onNodeWithText("×2").assertExists()
        composeRule.onNodeWithText("Mark as used").performClick()
        composeRule.onNodeWithText("Mark 1 of your 2 “Coffee” vouchers as used?", substring = true).assertExists()
        composeRule.onNode(hasText("Mark as used") and hasClickAction() and hasAnyAncestor(isDialog())).performClick()

        used shouldBe listOf(older)
    }

    @Test
    fun `a voucher cannot be used while loading`() {
        setContent(InventoryState(items = listOf(createReward(usedAt = null)), loading = true, loaded = true))

        composeRule.onNodeWithText("Mark as used").assertIsNotEnabled()
    }

    @Test
    fun `vouchers cannot be used and have no count until every page is loaded`() {
        val rewards = listOf(createReward(usedAt = null, id = "newer"), createReward(usedAt = null, id = "older"))
        setContent(InventoryState(items = rewards, cursor = "next", loaded = true, error = IOException()))

        composeRule.onNodeWithText("Mark as used").assertIsNotEnabled()
        composeRule.onNodeWithText("×2").assertDoesNotExist()
        composeRule.onNodeWithText("Load more").assertIsEnabled()
    }

    @Test
    fun `a used voucher shows the used date and no use action`() {
        val reward = createReward(usedAt = "2026-11-08T00:00:00Z")
        setContent(InventoryState(used = true, items = listOf(reward), loaded = true))

        composeRule.onNodeWithText("Used: 2026/11/0", substring = true).assertExists()
        composeRule.onNodeWithText("Mark as used").assertDoesNotExist()
    }

    private fun setContent(state: InventoryState, onUse: (AcquiredReward) -> Unit = {}) {
        composeRule.setContent {
            AcquiredRewardContent(state = state, onSelect = {}, onRefresh = {}, onMore = {}, onUse = onUse)
        }
    }

    private fun createReward(usedAt: String?, id: String = "reward") = AcquiredReward(
        AcquiredReward.Id(id),
        RewardId(1),
        RewardName("Coffee"),
        RewardDescription(null),
        "2026-11-07T00:00:00Z",
        usedAt,
    )
}
