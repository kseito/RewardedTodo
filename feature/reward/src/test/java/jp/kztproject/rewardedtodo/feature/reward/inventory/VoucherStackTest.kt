package jp.kztproject.rewardedtodo.feature.reward.inventory

import io.kotest.matchers.shouldBe
import jp.kztproject.rewardedtodo.domain.reward.AcquiredReward
import jp.kztproject.rewardedtodo.domain.reward.RewardDescription
import jp.kztproject.rewardedtodo.domain.reward.RewardId
import jp.kztproject.rewardedtodo.domain.reward.RewardName
import org.junit.Test

class VoucherStackTest {
    @Test
    fun `unused vouchers with the same content are stacked and the oldest is used first`() {
        val stacks = listOf(voucher("new"), voucher("tea", name = "Tea"), voucher("old")).toVoucherStacks()

        stacks.map { it.count } shouldBe listOf(2, 1)
        stacks.first().next.id.value shouldBe "old"
        stacks.first().key shouldBe "new"
    }

    @Test
    fun `vouchers acquired before and after editing the reward are not stacked`() {
        val stacks = listOf(
            voucher("renamed", name = "Iced coffee"),
            voucher("described", description = "Large"),
            voucher("original"),
        ).toVoucherStacks()

        stacks.map { it.count } shouldBe listOf(1, 1, 1)
    }

    @Test
    fun `used vouchers are not stacked`() {
        val stacks = listOf(
            voucher("first", usedAt = "2026-11-09T00:00:00Z"),
            voucher("second", usedAt = "2026-11-08T00:00:00Z"),
        ).toVoucherStacks()

        stacks.map { it.next.id.value } shouldBe listOf("first", "second")
    }

    private fun voucher(id: String, name: String = "Coffee", description: String? = null, usedAt: String? = null) =
        AcquiredReward(
            AcquiredReward.Id(id),
            RewardId(1),
            RewardName(name),
            RewardDescription(description),
            "2026-11-07T00:00:00Z",
            usedAt,
        )
}
