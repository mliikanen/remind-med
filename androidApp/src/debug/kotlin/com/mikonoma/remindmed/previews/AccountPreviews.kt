package com.mikonoma.remindmed.previews

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import com.mikonoma.remindmed.sync.AccountState
import com.mikonoma.remindmed.sync.SignInProblem
import com.mikonoma.remindmed.ui.AccountButton
import com.mikonoma.remindmed.ui.AccountSection
import com.mikonoma.remindmed.ui.RemindMedTheme
import com.mikonoma.remindmed.ui.SignOutDialog
import java.io.File

private val signedIn = AccountState.SignedIn("anna@example.com", monday.atTime(morning))

/** Every state of the settings' account section, one below the other. */
@ScreenshotTest
@LongLightAndDark
@Composable
fun AccountSignedOutAndIn() = Accounts(
    AccountState.SignedOut(SignInProblem.UNREACHABLE),
    signedIn,
    signedIn.copy(hasUnsent = true, needsSignIn = true, needsUpdate = true),
)

@ScreenshotTest
@LongLightAndDark
@Composable
fun AccountChoosing() = Accounts(
    AccountState.Choosing(listOf("Iron", "Vitamin D"), listOf("Iron", "Magnesium")),
    AccountState.Choosing(listOf("Iron", "Vitamin D"), inAccount = null),
)

@ScreenshotTest
@LightAndDark
@Composable
fun AccountSigningOut() = RemindMedTheme { SignOutDialog(losesChanges = false) {} }

@ScreenshotTest
@LightAndDark
@Composable
fun AccountLosingChanges() = RemindMedTheme { SignOutDialog(losesChanges = true) {} }

@Composable
private fun Accounts(vararg accounts: AccountState) = RemindMedTheme {
    Surface {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(32.dp)) { accounts.forEach { AccountSection(it) {} } }
    }
}

/** The picture is made up. */
@ScreenshotTest
@LightAndDark
@Composable
fun AccountButtons() = RemindMedTheme {
    val cache = LocalContext.current.cacheDir
    val photo = remember {
        File(cache, "preview-photo").apply {
            val picture = createBitmap(PICTURE, PICTURE).apply { eraseColor(Color.rgb(255, 183, 77)) }
            outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    Surface {
        Row {
            listOf(AccountState.SignedOut(), signedIn, signedIn.copy(photo = photo)).forEach { AccountButton(it, onClick = {}) }
        }
    }
}

private const val PICTURE = 192
