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
        // Ensure default credentials exist for seamless security out-of-the-box
        if (!Prefs.hasAppLock()) {
            Prefs.setAppLock("412357")
        }
        if (!Prefs.hasPin()) {
            Prefs.setPin("1930")
        }
    }
}
