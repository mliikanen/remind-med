package com.mikonoma.remindmed.sync

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.mikonoma.remindmed.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.tasks.await

/** How the address of a Google picture asks for 96 pixels, which is too few for the button. */
private val SMALL_PHOTO = Regex("=s96-c$")

/** Google's own sign-in, and Firebase, which remembers who is signed in. */
class GoogleAccount(private val context: Context) : Account {
    private val auth = FirebaseAuth.getInstance()
    override val user = MutableStateFlow(auth.currentUser.toUser())

    init {
        auth.addAuthStateListener { user.value = it.currentUser.toUser() }
    }

    override suspend fun signIn(activity: Activity): SignIn = try {
        val option = GetSignInWithGoogleOption.Builder(context.getString(R.string.default_web_client_id)).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = CredentialManager.create(context).getCredential(activity, request).credential
        val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
        val signedIn = auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await().user.toUser()
        user.value = signedIn
        if (signedIn == null) SignIn.Failed else SignIn.Done(signedIn)
    } catch (_: GetCredentialCancellationException) {
        SignIn.Cancelled
    } catch (e: NoCredentialException) {
        // No Google account on this phone, and none was added.
        failed(e)
    } catch (e: GetCredentialException) {
        failed(e)
    } catch (e: GoogleIdTokenParsingException) {
        failed(e)
    } catch (e: FirebaseException) {
        failed(e)
    }

    override suspend fun signOut() {
        auth.signOut()
        user.value = null
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (e: ClearCredentialException) {
            // Only what Google offers first the next time.
            Log.w("RemindMed", "can't forget the chosen account", e)
        }
    }

    private fun failed(cause: Exception): SignIn {
        Log.w("RemindMed", "can't sign in", cause)
        return SignIn.Failed
    }

    private fun FirebaseUser?.toUser() = this?.let { User(it.uid, it.email.orEmpty(), it.photoUrl?.toString()?.replace(SMALL_PHOTO, "=s192-c")) }
}

fun account(context: Context): Account {
    FirebaseApp.initializeApp(context)
    return GoogleAccount(context)
}
