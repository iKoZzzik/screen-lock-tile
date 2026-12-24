package com.example.screenlock

import android.content.Context
import android.content.SharedPreferences

/** Хранит состояние блокировки, чтобы плитка знала своё состояние до запуска службы. */
object LockState {

    private const val PREFS = "lock_prefs"
    private const val KEY_LOCKED = "locked"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isLocked(context: Context): Boolean = prefs(context).getBoolean(KEY_LOCKED, false)

    fun setLocked(context: Context, locked: Boolean) {
        prefs(context).edit().putBoolean(KEY_LOCKED, locked).apply()
    }
}
