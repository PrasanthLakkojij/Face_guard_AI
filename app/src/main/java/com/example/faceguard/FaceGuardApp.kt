package com.example.faceguard

import android.app.Application
import com.example.faceguard.core.Prefs

/**
 * Application class — initialises EncryptedSharedPreferences once,
 * before any Activity or Service starts.
 */
class FaceGuardApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
    }
}
