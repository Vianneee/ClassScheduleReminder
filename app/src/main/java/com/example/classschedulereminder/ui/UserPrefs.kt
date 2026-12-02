package com.example.classschedulereminder.ui

import android.content.Context

object UserPrefs {
    private const val FILE = "user_prefs"

    fun name(c: Context): String =
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("name", "") ?: ""

    fun onboarded(c: Context): Boolean =
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean("onboarded", false)

    fun finish(c: Context, name: String) {
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString("name", name.trim())
            .putBoolean("onboarded", true)
            .apply()
    }
}