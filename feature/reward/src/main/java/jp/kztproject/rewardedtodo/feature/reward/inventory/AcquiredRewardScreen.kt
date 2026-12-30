package jp.kztproject.rewardedtodo.feature.reward.inventory

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jp.kztproject.rewardedtodo.common.ui.theme.RewardedTodoScheme
import jp.kztproject.rewardedtodo.domain.reward.*
import jp.kztproject.rewardedtodo.feature.reward.detail.ErrorMessageClassifier
import jp.kztproject.rewardedtodo.presentation.reward.R

@Composable
internal fun AcquiredRewardScreen(viewModel: AcquiredRewardViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    AcquiredRewardContent(
        state = state,
        onSelect = viewModel::select,
        onRefresh = viewModel::refresh,
        onMore = viewModel::loadMore,
        onUse = { viewModel.use(it.id) },
    )
}

@Composable
internal fun AcquiredRewardContent(
    state: InventoryState,
    onSelect: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onMore: () -> Unit,
    onUse: (AcquiredReward) -> Unit,
) {
    var selected by remember { mutableStateOf<VoucherStack?>(null) }
    val stacks = remember(state.items) { state.items.toVoucherStacks() }
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilterChip(
                selected = !state.used,
                onClick = { onSelect(false) },
                enabled = !state.loading,
                label = { Text(stringResource(R.string.reward_unused)) },
            )
            FilterChip(
                selected = state.used,
                onClick = { onSelect(true) },
                enabled = !state.loading,
                label = { Text(stringResource(R.string.reward_used)) },
            )
            TextButton(onClick = onRefresh, enabled = !state.loading) {
                Text(stringResource(R.string.reward_refresh))
            }
        }
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.error?.let {
            Text(stringResource(ErrorMessageClassifier(it).messageId), color = MaterialTheme.colorScheme.error)
        }
        if (state.loaded && state.items.isEmpty()) Text(stringResource(R.string.reward_inventory_empty))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(stacks, key = { it.key }) { stack ->
                // 続きのページが残っている間は、枚数も最も古い券も確定しない
                val isComplete = state.cursor == null
                RewardVoucher(stack, enabled = !state.loading && isComplete, showCount = isComplete) {
                    selected = stack
                }
            }
            if (state.cursor != null) {
                item {
                    TextButton(onClick = onMore, enabled = !state.loading) {
                        Text(stringResource(R.string.reward_more))
                    }
                }
            }
        }
    }
    selected?.let { stack ->
        val name = stack.next.name.value
        val message = if (stack.count > 1) {
            stringResource(R.string.reward_use_one_confirm, name, stack.count)
        } else {
            stringResource(R.string.reward_use_confirm, name)
        }
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(stringResource(R.string.reward_use)) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = {
                    selected = null
                    onUse(stack.next)
                }) {
                    Text(stringResource(R.string.reward_use))
                }
            },
            dismissButton = {
                TextButton(onClick = { selected = null }) { Text(stringResource(R.string.reward_cancel)) }
            },
        )
    }
}

@Preview
@Composable
fun AcquiredRewardPreview() {
    AcquiredRewardThemedPreview(isDark = false, used = false)
}

@Preview
@Composable
fun AcquiredRewardDarkPreview() {
    AcquiredRewardThemedPreview(isDark = true, used = false)
}

@Preview
@Composable
fun AcquiredRewardUsedPreview() {
    AcquiredRewardThemedPreview(isDark = false, used = true)
}

@Preview
@Composable
fun AcquiredRewardUsedDarkPreview() {
    AcquiredRewardThemedPreview(isDark = true, used = true)
}

@Composable
private fun AcquiredRewardThemedPreview(isDark: Boolean, used: Boolean) {
    val rewards = listOf(
        "映画を見る" to "好きな映画を1本",
        "マッサージ" to "60分コース",
        "マッサージ" to "60分コース",
        "コーヒー豆" to null,
        "コーヒー豆" to null,
        "コーヒー豆" to null,
        "ずっと気になっていた温泉旅館に一泊する" to "平日に有給を取って、朝食付きのプランでゆっくり過ごす",
    ).mapIndexed { index, (name, description) ->
        AcquiredReward(
            AcquiredReward.Id("preview$index"),
            RewardId(1),
            RewardName(name),
            RewardDescription(description),
            "2026-11-07T00:00:00Z",
            if (used) "2026-11-08T00:00:00Z" else null,
        )
    }
    MaterialTheme(colorScheme = RewardedTodoScheme(isDark)) {
        Surface(color = MaterialTheme.colorScheme.background) {
            AcquiredRewardContent(
                state = InventoryState(used = used, items = rewards, loaded = true),
                onSelect = {},
                onRefresh = {},
                onMore = {},
                onUse = {},
            )
        }
    }
}
