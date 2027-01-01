package com.mikonoma.remindmed.ui

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.mikonoma.remindmed.R

/** Switches between the two main screens. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainBar(isToday: Boolean, onSwitch: () -> Unit) = ShortNavigationBar {
    ShortNavigationBarItem(
        selected = isToday,
        onClick = { if (!isToday) onSwitch() },
        icon = { Icon(painterResource(R.drawable.ic_today), contentDescription = null) },
        label = { Text(stringResource(R.string.today)) },
    )
    ShortNavigationBarItem(
        selected = !isToday,
        onClick = { if (isToday) onSwitch() },
        icon = { Icon(painterResource(R.drawable.ic_pill), contentDescription = null) },
        label = { Text(stringResource(R.string.meds)) },
    )
}
