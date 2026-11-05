package com.anydl.app.core.network

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class CookieSessionManager(context: Context) {

    private val prefs: SharedPreferences by lazy {
        try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            EncryptedSharedPreferences.create(
                context,
                "anydl_auth_sessions",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            context.getSharedPreferences("anydl_auth_sessions_fallback", Context.MODE_PRIVATE)
        }
    }

    fun saveInstagramCookies(cookies: String) {
        prefs.edit().putString("ig_cookies", cookies).apply()
    }

    fun getInstagramCookies(): String? {
        return prefs.getString("ig_cookies", null)
    }

    fun isInstagramLoggedIn(): Boolean {
        val cookies = getInstagramCookies() ?: return false
        return cookies.contains("sessionid=") && cookies.contains("ds_user_id=")
    }

    fun saveFacebookCookies(cookies: String) {
        prefs.edit().putString("fb_cookies", cookies).apply()
    }

    fun getFacebookCookies(): String? {
        return prefs.getString("fb_cookies", null)
    }

    fun isFacebookLoggedIn(): Boolean {
        val cookies = getFacebookCookies() ?: return false
        return cookies.contains("c_user=") && cookies.contains("xs=")
    }

    fun clearAllCookies() {
        prefs.edit().clear().apply()
    }
}

