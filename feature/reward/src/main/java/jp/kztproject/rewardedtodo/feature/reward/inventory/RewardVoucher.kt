package jp.kztproject.rewardedtodo.feature.reward.inventory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import jp.kztproject.rewardedtodo.domain.reward.AcquiredReward
import jp.kztproject.rewardedtodo.presentation.reward.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import jp.kztproject.rewardedtodo.common.ui.R as UiResources

private val StubWidth = 112.dp
private val NotchRadius = 10.dp
private val VoucherMinHeight = 112.dp
private val StackOffset = 6.dp
private val voucherShape = VoucherShape(stubWidth = StubWidth, notchRadius = NotchRadius, cornerRadius = 12.dp)

private const val MAX_BACK_VOUCHERS = 2
private const val DISABLED_CONTENT_ALPHA = 0.5f

@Composable
internal fun RewardVoucher(stack: VoucherStack, enabled: Boolean, showCount: Boolean = true, onUse: () -> Unit) {
    val backCount = (stack.count - 1).coerceAtMost(MAX_BACK_VOUCHERS)
    Box(Modifier.fillMaxWidth()) {
        for (depth in backCount downTo 1) {
            BackVoucher(
                depth = depth,
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = StackOffset * depth)
                    .padding(top = StackOffset * depth, bottom = StackOffset * (backCount - depth)),
            )
        }
        FrontVoucher(stack, enabled, showCount, onUse, Modifier.padding(bottom = StackOffset * backCount))
    }
}

/** 束の後ろに重なって見える券。切り取り線の位置を手前の券に揃える。 */
@Composable
private fun BackVoucher(depth: Int, modifier: Modifier = Modifier) {
    val colorScheme = MaterialTheme.colorScheme
    val stubWidth = StubWidth - StackOffset * depth
    Surface(
        modifier = modifier,
        shape = voucherShape.copy(stubWidth = stubWidth),
        color = colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
    ) {
        Box(contentAlignment = Alignment.CenterEnd) {
            Box(Modifier.width(stubWidth).fillMaxHeight().background(colorScheme.primary))
        }
    }
}

@Composable
private fun FrontVoucher(
    stack: VoucherStack,
    enabled: Boolean,
    showCount: Boolean,
    onUse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isUsed = stack.next.usedAt != null
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = voucherShape,
        color = if (isUsed) colorScheme.surfaceVariant else colorScheme.surface,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
    ) {
        Row(Modifier.height(IntrinsicSize.Min).heightIn(min = VoucherMinHeight)) {
            VoucherBody(stack.next, stack.count.takeIf { showCount && it > 1 }, isUsed, Modifier.weight(1f))
            if (isUsed) UsedStub() else UseStub(enabled, onUse)
        }
    }
}

@Composable
private fun VoucherBody(reward: AcquiredReward, count: Int?, isUsed: Boolean, modifier: Modifier = Modifier) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier.fillMaxHeight().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = reward.name.value,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (isUsed) colorScheme.onSurfaceVariant else colorScheme.onSurface,
            )
            count?.let { VoucherCount(it) }
        }
        reward.description.value?.takeIf { it.isNotBlank() }?.let {
            Text(text = it, style = MaterialTheme.typography.bodyMedium, color = colorScheme.onSurfaceVariant)
        }
        Column {
            VoucherDate(stringResource(R.string.reward_acquired_at, localTime(reward.acquiredAt)))
            reward.usedAt?.let { VoucherDate(stringResource(R.string.reward_used_at, localTime(it))) }
        }
    }
}

@Composable
private fun VoucherCount(count: Int) {
    val description = pluralStringResource(R.plurals.reward_voucher_count, count, count)
    Text(
        text = "×$count",
        modifier = Modifier
            .semantics { contentDescription = description }
            .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
    )
}

@Composable
private fun VoucherDate(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun UseStub(enabled: Boolean, onUse: () -> Unit) {
    val colorScheme = MaterialTheme.colorScheme
    val contentColor = colorScheme.onPrimary.copy(alpha = if (enabled) 1f else DISABLED_CONTENT_ALPHA)
    Column(
        modifier = Modifier
            .width(StubWidth)
            .fillMaxHeight()
            .background(colorScheme.primary)
            .clickable(enabled = enabled, role = Role.Button, onClick = onUse)
            .tearLine(colorScheme.onPrimary)
            .padding(horizontal = 4.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(UiResources.drawable.ic_confirmation_number),
            contentDescription = null,
            modifier = Modifier.size(32.dp),
            tint = contentColor,
        )
        Text(
            text = stringResource(R.string.reward_use),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = contentColor,
        )
    }
}

@Composable
private fun UsedStub() {
    val stampColor = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .width(StubWidth)
            .fillMaxHeight()
            .tearLine(stampColor)
            .padding(horizontal = 8.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.reward_used),
            modifier = Modifier
                .rotate(-12f)
                .border(2.dp, stampColor, RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = stampColor,
        )
    }
}

private fun Modifier.tearLine(color: Color): Modifier = drawBehind {
    val x = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width
    val inset = (NotchRadius + 4.dp).toPx()
    drawLine(
        color = color.copy(alpha = 0.6f),
        start = Offset(x, inset),
        end = Offset(x, size.height - inset),
        strokeWidth = 2.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
    )
}

private fun localTime(value: String): String = runCatching {
    DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm").withZone(ZoneId.systemDefault()).format(Instant.parse(value))
}.getOrDefault(value)
