package com.mikonoma.remindmed.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.sync.AccountState

/** At the end of the top bar of the main screens, as in Google's apps: the picture or initial of whoever is signed in, or a person. */
@Composable
fun AccountButton(account: AccountState, onClick: () -> Unit) {
    val description = stringResource(R.string.account_and_settings)
    val signedIn = account as? AccountState.SignedIn
    val initial = signedIn?.email?.take(1)?.uppercase()
    // A few kilobytes: read at once, the initial doesn't flash by first.
    val photo = remember(signedIn?.photo) { signedIn?.photo?.let { BitmapFactory.decodeFile(it.path) }?.asImageBitmap() }
    IconButton(onClick, Modifier.testTag("account").semantics { contentDescription = description }) {
        if (photo != null) {
            Image(photo, contentDescription = null, Modifier.size(32.dp).clip(CircleShape), contentScale = ContentScale.Crop)
        } else if (initial == null) {
            Icon(painterResource(R.drawable.ic_account), contentDescription = null)
        } else {
            Surface(Modifier.size(32.dp), CircleShape, MaterialTheme.colorScheme.primary) {
                Box(contentAlignment = Alignment.Center) { Text(initial, Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}
