package jp.kztproject.rewardedtodo

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.res.painterResource
import jp.kztproject.rewardedtodo.common.ui.R as UiResources

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopBar(@StringRes titleResourceId: Int, onSettingClicked: () -> Unit) {
    TopAppBar(
        title = {
            Text(text = stringResource(id = titleResourceId))
        },
        colors = TopAppBarDefaults.topAppBarColors().copy(
            containerColor = MaterialTheme.colorScheme.primary,
            titleContentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        actions = {
            IconButton(
                onClick = onSettingClicked,
            ) {
                Icon(
                    painter = painterResource(UiResources.drawable.ic_settings),
                    contentDescription = "setting_button",
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
    )
}

@Preview
@Composable
fun TopBarPreview() {
    val destination = TopLevelDestination.TODO
    TopBar(
        titleResourceId = destination.iconTextId,
        onSettingClicked = {},
    )
}
