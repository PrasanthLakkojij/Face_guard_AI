package com.example.faceguard.core

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.MessageDigest
import java.util.UUID

/**
 * FROZEN CONTRACT — never rename or change signatures.
 *
 * Singleton for all persistent state. Uses AES-256-GCM EncryptedSharedPreferences
 * so embeddings, PIN hash, and settings are encrypted on disk.
 *
 * Must call init(ctx) before any other member (done in FaceGuardApp.onCreate).
 */
object Prefs {
    private lateinit var sp: SharedPreferences

    fun init(ctx: Context) {
        val key = MasterKey.Builder(ctx)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        sp = EncryptedSharedPreferences.create(
            ctx,
            "faceguard",
            key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
        // One-time migration for Change D: remove old stored/seeded credentials
        if (!sp.getBoolean("v4_migrated", false)) {
            sp.edit()
                .remove("app_lock")
                .remove("app_lock_salt")
                .remove("pin")
                .remove("salt")
                .putBoolean("v4_migrated", true)
                .apply()
        }
    }

    /** Whether the security lock is currently active. */
    var securityOn: Boolean
        get() = sp.getBoolean("on", false)
        set(v) { sp.edit().putBoolean("on", v).apply() }

    /** Entrance lock toggle to protect FaceGuard app entry. */
    var entranceLock: Boolean
        get() = sp.getBoolean("entrance", true)
        set(v) { sp.edit().putBoolean("entrance", v).apply() }

    /** Cosine-similarity threshold for USER vs STRANGER decision. Default 0.5. */
    var threshold: Float
        get() = sp.getFloat("th", 0.5f)
        set(v) { sp.edit().putFloat("th", v).apply() }

    /** Package names of apps that are locked. */
    var protectedPkgs: Set<String>
        get() = HashSet(sp.getStringSet("pkgs", emptySet()) ?: emptySet())
        set(v) { sp.edit().putStringSet("pkgs", HashSet(v)).apply() }

    /**
     * Owner face embeddings (up to 5). Each is a 512-d L2-normalised FloatArray.
     * Stored as pipe-separated comma-separated floats.
     * Photos are NEVER stored — only the embeddings.
     */
    var owners: List<FloatArray>
        get() = (sp.getString("owners", "") ?: "")
            .split("|")
            .filter { it.isNotBlank() }
            .map { s -> s.split(",").map { it.toFloat() }.toFloatArray() }
        set(v) {
            sp.edit()
                .putString("owners", v.joinToString("|") { it.joinToString(",") })
                .apply()
        }

    /** Returns true if a PIN/Pattern has been set for protected apps. */
    fun hasPin(): Boolean = sp.getString("pin", null) != null

    /** Stores a salted SHA-256 hash of the PIN. Never stores the raw PIN. */
    fun setPin(pin: String) {
        val salt = UUID.randomUUID().toString()
        sp.edit()
            .putString("salt", salt)
            .putString("pin", hash(salt, pin))
            .apply()
    }

    /** Returns true if the given PIN matches the stored hash. */
    fun checkPin(pin: String): Boolean {
        val salt = sp.getString("salt", null) ?: return false
        return sp.getString("pin", null) == hash(salt, pin)
    }

    // ── Master App Entry Lock (To open and access FaceGuard settings) ──────────

    /** Returns true if a Master App Lock has been configured to enter FaceGuard. */
    fun hasAppLock(): Boolean = sp.getString("app_lock", null) != null

    /** Sets the Master App Lock key/pattern to protect FaceGuard from unauthorized entry. */
    fun setAppLock(key: String) {
        val salt = UUID.randomUUID().toString()
        sp.edit()
            .putString("app_lock_salt", salt)
            .putString("app_lock", hash(salt, key))
            .apply()
    }

    /** Verifies the entered Master App Lock key/pattern. */
    fun checkAppLock(key: String): Boolean {
        val salt = sp.getString("app_lock_salt", null) ?: return false
        return sp.getString("app_lock", null) == hash(salt, key)
    }

    private fun hash(salt: String, pin: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest((salt + pin).toByteArray())
            .joinToString("") { "%02x".format(it) }
}
