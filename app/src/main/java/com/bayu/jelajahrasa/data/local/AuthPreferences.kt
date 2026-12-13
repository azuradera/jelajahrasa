package com.bayu.jelajahrasa.data.local

import android.content.Context
import android.content.SharedPreferences

class AuthPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("auth_security_prefs", Context.MODE_PRIVATE)

    var failedLoginAttempts: Int
        get() = prefs.getInt("failed_attempts", 0)
        set(value) = prefs.edit().putInt("failed_attempts", value).apply()

    var lockoutCycles: Int
        get() = prefs.getInt("lockout_cycles", 0)
        set(value) = prefs.edit().putInt("lockout_cycles", value).apply()

    var lockoutUntilTimestamp: Long
        get() = prefs.getLong("lockout_until_timestamp", 0L)
        set(value) = prefs.edit().putLong("lockout_until_timestamp", value).apply()

    var isPostResetPhase: Boolean
        get() = prefs.getBoolean("is_post_reset_phase", false)
        set(value) = prefs.edit().putBoolean("is_post_reset_phase", value).apply()

    fun resetAll() {
        prefs.edit().clear().apply()
    }
}
