package jp.kztproject.rewardedtodo.feature.reward.inventory

import jp.kztproject.rewardedtodo.domain.reward.AcquiredReward

/** 同じ内容の引換券の束。[vouchers] は獲得日時の新しい順。 */
internal data class VoucherStack(val vouchers: List<AcquiredReward>) {
    val count: Int = vouchers.size

    /** 次に使う券。古いものから使う。 */
    val next: AcquiredReward = vouchers.last()

    /** 古い券を使っても変わらないよう、最も新しい券のIDで束を識別する。 */
    val key: String = vouchers.first().id.value
}

/** 未使用の券は同じ内容ごとにまとめる。使用済みの券は使用日時が異なるため、1枚ずつ扱う。 */
internal fun List<AcquiredReward>.toVoucherStacks(): List<VoucherStack> {
    val (unused, used) = partition { it.usedAt == null }
    return unused.groupBy { Triple(it.rewardId, it.name, it.description) }.values.map(::VoucherStack) +
        used.map { VoucherStack(listOf(it)) }
}
