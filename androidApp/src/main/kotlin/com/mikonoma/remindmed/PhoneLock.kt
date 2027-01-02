package com.mikonoma.remindmed

import android.app.KeyguardManager
import android.content.Context

/** Whether only someone who knows the PIN, or has the right finger or face, could use the phone now. */
fun interface PhoneLock {
    fun isLocked(): Boolean
}

class AndroidPhoneLock(private val context: Context) : PhoneLock {
    override fun isLocked() = context.getSystemService(KeyguardManager::class.java).isDeviceLocked
}
