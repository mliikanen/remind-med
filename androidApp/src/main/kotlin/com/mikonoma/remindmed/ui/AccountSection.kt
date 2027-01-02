package com.mikonoma.remindmed.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.settings.SettingsIntent
import com.mikonoma.remindmed.sync.AccountState
import com.mikonoma.remindmed.sync.MedsChoice
import com.mikonoma.remindmed.sync.SignInProblem

@Composable
fun AccountSection(account: AccountState, onIntent: (SettingsIntent) -> Unit) = FormSection(R.string.account, problem = null) {
    when (account) {
        is AccountState.SignedOut -> {
            Text(stringResource(R.string.account_text))
            Text(stringResource(R.string.account_privacy))
            account.problem?.let { Problem(it) }
            FilledTonalButton(onClick = { onIntent(SettingsIntent.SignIn) }, Modifier.testTag("sign-in")) { Text(stringResource(R.string.sign_in)) }
        }

        AccountState.SigningIn -> CircularProgressIndicator(Modifier.size(24.dp))

        is AccountState.Choosing -> Choosing(account, onIntent)

        is AccountState.SignedIn -> SignedIn(account, onIntent)
    }
}

@Composable
private fun SignedIn(account: AccountState.SignedIn, onIntent: (SettingsIntent) -> Unit) {
    val email = account.email
    Text(if (email.isNullOrEmpty()) stringResource(R.string.signed_in) else stringResource(R.string.signed_in_as, email))
    Text(
        account.upToDateAt?.let { stringResource(R.string.up_to_date_at, dateWithYear(it.toLocalDate()), timeText(it)) }
            ?: stringResource(R.string.never_up_to_date),
    )
    if (account.hasUnsent) Text(stringResource(R.string.changes_waiting))
    if (account.needsUpdate) Text(stringResource(R.string.needs_update), color = MaterialTheme.colorScheme.error)
    account.problem?.let { Problem(it) }
    if (account.needsSignIn) {
        Text(stringResource(R.string.sign_in_again_text), color = MaterialTheme.colorScheme.error)
        FilledTonalButton(onClick = { onIntent(SettingsIntent.SignIn) }, Modifier.testTag("sign-in")) { Text(stringResource(R.string.sign_in_again)) }
    }
    if (account.isSigningOut) {
        CircularProgressIndicator(Modifier.size(24.dp))
    } else {
        TextButton(onClick = { onIntent(SettingsIntent.SignOut) }, Modifier.testTag("sign-out")) { Text(stringResource(R.string.sign_out)) }
    }
}

@Composable
private fun Problem(problem: SignInProblem) = Text(
    stringResource(
        when (problem) {
            SignInProblem.FAILED -> R.string.sign_in_failed
            SignInProblem.UNREACHABLE -> R.string.sign_in_unreachable
            SignInProblem.OTHER_ACCOUNT -> R.string.sign_in_other_account
            SignInProblem.NEEDS_UPDATE -> R.string.needs_update
        },
    ),
    color = MaterialTheme.colorScheme.error,
)

@Composable
private fun Choosing(account: AccountState.Choosing, onIntent: (SettingsIntent) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(stringResource(R.string.which_meds), style = MaterialTheme.typography.titleSmall)
    Text(stringResource(R.string.meds_on_phone, account.onPhone.joinToString()))
    val inAccount = account.inAccount
    if (inAccount == null) {
        Text(stringResource(R.string.sign_in_unreachable), color = MaterialTheme.colorScheme.error)
        FilledTonalButton(onClick = {
            onIntent(SettingsIntent.ChooseMeds(MedsChoice.ASK_AGAIN))
        }, Modifier.testTag("meds-ask-again")) { Text(stringResource(R.string.try_again)) }
    } else {
        Text(stringResource(R.string.meds_in_account, inAccount.joinToString()))
        Text(stringResource(R.string.which_meds_text))
        FilledTonalButton(onClick = {
            onIntent(SettingsIntent.ChooseMeds(MedsChoice.KEEP_BOTH))
        }, Modifier.testTag("meds-keep-both")) { Text(stringResource(R.string.keep_both)) }
        FilledTonalButton(onClick = {
            onIntent(SettingsIntent.ChooseMeds(MedsChoice.KEEP_ACCOUNTS))
        }, Modifier.testTag("meds-keep-accounts")) { Text(stringResource(R.string.keep_accounts)) }
    }
    TextButton(onClick = { onIntent(SettingsIntent.ChooseMeds(MedsChoice.CANCEL)) }, Modifier.testTag("meds-cancel")) { Text(stringResource(R.string.cancel)) }
}

/** Before signing out, and again if something would be lost. */
@Composable
fun SignOutDialog(losesChanges: Boolean, onIntent: (SettingsIntent) -> Unit) = AlertDialog(
    onDismissRequest = { onIntent(SettingsIntent.CancelSignOut) },
    modifier = Modifier.screenTag("sign-out-dialog"),
    title = { Text(stringResource(if (losesChanges) R.string.lose_changes_title else R.string.sign_out_title)) },
    text = { Text(stringResource(if (losesChanges) R.string.lose_changes_text else R.string.sign_out_text)) },
    confirmButton = {
        TextButton(onClick = {
            onIntent(SettingsIntent.ConfirmSignOut)
        }, Modifier.testTag("sign-out-dialog-confirm")) { Text(stringResource(if (losesChanges) R.string.sign_out_anyway else R.string.sign_out)) }
    },
    dismissButton = {
        TextButton(onClick = { onIntent(SettingsIntent.CancelSignOut) }, Modifier.testTag("sign-out-dialog-cancel")) { Text(stringResource(R.string.cancel)) }
    },
)
