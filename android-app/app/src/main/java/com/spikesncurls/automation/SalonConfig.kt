package com.spikesncurls.automation

import android.content.Context

object SalonConfig {
    private const val PREFS = "spikes_curls_prefs"
    private const val KEY_URL = "supabase_url"
    private const val KEY_KEY = "supabase_anon_key"
    private const val KEY_TEST_PHONE = "test_phone"
    private const val KEY_TEST_MODE = "test_mode"
    private const val KEY_AUTO_CLEAN = "auto_clean_completed"
    private const val KEY_POPUP_ENABLED = "popup_enabled"

    const val SALON_ID = "spikes-n-curls-nashik"
    const val DEFAULT_SUPABASE_URL = "https://yxwnwyzzfxaqoitfbmeo.supabase.co"
    const val DEFAULT_SUPABASE_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Inl4d253eXp6ZnhhcW9pdGZibWVvIiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTgwNDMzNzYsImV4cCI6MjExMzYxOTM3Nn0.AgClNZ9zhcl0qJHPj2NT9EQnBmF-KX1Z3_LVXQywsVM"
    const val DEFAULT_TEST_PHONE = "9800000000"

    fun getSupabaseUrl(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_URL, DEFAULT_SUPABASE_URL)?.trim().orEmpty()

    fun getSupabaseKey(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_KEY, DEFAULT_SUPABASE_KEY)?.trim().orEmpty()

    fun getTestPhone(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_TEST_PHONE, DEFAULT_TEST_PHONE)?.trim().orEmpty()

    fun isTestMode(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_TEST_MODE, true)

    fun isAutoCleanEnabled(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_CLEAN, true)

    fun setAutoClean(ctx: Context, enabled: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_AUTO_CLEAN, enabled)
            .apply()
    }

    fun isPopupEnabled(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_POPUP_ENABLED, true)

    fun setPopupEnabled(ctx: Context, enabled: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_POPUP_ENABLED, enabled)
            .apply()
    }

    fun saveSettings(ctx: Context, url: String, key: String, testPhone: String, testMode: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_URL, url.trim().trimEnd('/'))
            .putString(KEY_KEY, key.trim())
            .putString(KEY_TEST_PHONE, testPhone.trim())
            .putBoolean(KEY_TEST_MODE, testMode)
            .apply()
    }

    fun isConfigured(ctx: Context): Boolean =
        getSupabaseUrl(ctx).startsWith("http") && getSupabaseKey(ctx).isNotBlank()
}
