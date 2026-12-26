package jp.kztproject.rewardedtodo.feature.reward.inventory

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection

/** 末尾側の半券との境目の上下に、半円の切り欠きを入れた引換券の形。 */
internal data class VoucherShape(val stubWidth: Dp, val notchRadius: Dp, val cornerRadius: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val radius = with(density) { notchRadius.toPx() }
        val corner = with(density) { cornerRadius.toPx() }
        val stub = with(density) { stubWidth.toPx() }
        val tearX = if (layoutDirection == LayoutDirection.Ltr) size.width - stub else stub

        val body = Path().apply {
            addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(corner)))
        }
        val notches = Path().apply {
            addOval(Rect(Offset(tearX, 0f), radius))
            addOval(Rect(Offset(tearX, size.height), radius))
        }
        return Outline.Generic(Path.combine(PathOperation.Difference, body, notches))
    }
}
