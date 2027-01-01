package com.mikonoma.noteparser

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** What a sign-in that was started needs for finishing it. Only the app that has the [verifier] can use the code that the browser returns. */
class SignInAttempt(val verifier: String, val state: String) {
    /** What the provider is told of the verifier beforehand. */
    val challenge: String get() = encode(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))

    override fun toString() = "***"

    companion object {
        private const val BYTES = 32

        fun new() = SignInAttempt(random(), random())

        private fun random() = encode(ByteArray(BYTES).also(SecureRandom()::nextBytes))

        private fun encode(bytes: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }
}

sealed interface Connected {
    data class WithKey(val key: ApiKey) : Connected

    data class Failed(val kind: FailureKind) : Connected
}
