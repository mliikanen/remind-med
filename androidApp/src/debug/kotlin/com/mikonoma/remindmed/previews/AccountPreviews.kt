package com.mikonoma.remindmed.previews

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.sync.AccountState
import com.mikonoma.remindmed.sync.SignInProblem
import com.mikonoma.remindmed.ui.AccountSection
import com.mikonoma.remindmed.ui.RemindMedTheme
import com.mikonoma.remindmed.ui.SignOutDialog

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
