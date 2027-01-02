package com.mikonoma.remindmed.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.sync.AccountState

/** At the end of the top bar of the main screens, as in Google's apps: the initial of whoever is signed in, or a person. */
@Composable
fun AccountButton(account: AccountState, onClick: () -> Unit) {
    val description = stringResource(R.string.account_and_settings)
    val initial = (account as? AccountState.SignedIn)?.email?.take(1)?.uppercase()
    IconButton(onClick, Modifier.semantics { contentDescription = description }) {
        if (initial == null) {
            Icon(painterResource(R.drawable.ic_account), contentDescription = null)
        } else {
            Surface(Modifier.size(32.dp), CircleShape, MaterialTheme.colorScheme.primary) {
                Box(contentAlignment = Alignment.Center) { Text(initial, Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}
