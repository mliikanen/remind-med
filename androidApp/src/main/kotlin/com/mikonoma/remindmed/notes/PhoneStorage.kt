package com.mikonoma.remindmed.notes

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Not readable before the phone is first unlocked after a restart, and left out of backups like everything else in the app. */
class Preferences(private val context: Context) : PrivateValues {
    private val preferences by lazy { context.getSharedPreferences("engines", Context.MODE_PRIVATE) }

    override fun get(name: String): String? = preferences.getString(name, null)

    // At once, so that a removed key is gone when the screen says so.
    override fun set(name: String, value: String?) = preferences.edit(commit = true) { if (value == null) remove(name) else putString(name, value) }
}

/** Encrypts with a key that never leaves the phone's secure hardware. So what is stored is useless anywhere else. */
class KeystoreCipher : KeyCipher {
    private val keystore by lazy { KeyStore.getInstance(KEYSTORE).apply { load(null) } }

    override fun encrypt(text: String): String = try {
        encryptWith(secret() ?: newSecret(), text)
    } catch (_: GeneralSecurityException) {
        // The old one is broken, and so is what it encrypted.
        encryptWith(newSecret(), text)
    }

    override fun decrypt(text: String): String? = try {
        val bytes = Base64.decode(text, Base64.NO_WRAP)
        secret()?.let { secret ->
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secret, GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
            cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).decodeToString()
        }
    } catch (_: GeneralSecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        // Not something that encrypt returned.
        null
    }

    private fun encryptWith(secret: SecretKey, text: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secret)
        return Base64.encodeToString(cipher.iv + cipher.doFinal(text.toByteArray()), Base64.NO_WRAP)
    }

    private fun secret() = keystore.getKey(ALIAS, null) as SecretKey?

    private fun newSecret(): SecretKey {
        val use = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).apply { init(use) }.generateKey()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "engine-keys"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
