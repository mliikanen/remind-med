package com.mikonoma.remindmed.ui

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource

/** Switches between the main screens. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainBar(shown: MainScreen, onShow: (MainScreen) -> Unit) = ShortNavigationBar {
    MainScreen.entries.forEach { screen ->
        ShortNavigationBarItem(
            selected = screen == shown,
            onClick = { if (screen != shown) onShow(screen) },
            icon = { Icon(painterResource(screen.icon), contentDescription = null) },
            modifier = Modifier.testTag(screen.tag),
            label = { Text(stringResource(screen.title)) },
        )
    }
}
