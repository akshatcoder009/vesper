package com.kio.vesper.security

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.provider.Settings
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.kio.vesper.data.GlassStyle
import com.kio.vesper.data.LockMethod
import com.kio.vesper.data.LockSettingsState
import com.kio.vesper.data.RelockTimeout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class LockRepository private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val stateLock = Any()
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val random = SecureRandom()

    private val prefs: SharedPreferences = createEncryptedPrefs(appContext)
    private val _state = MutableStateFlow(loadStateLocked())
    val state: StateFlow<LockSettingsState> = _state.asStateFlow()

    private fun createEncryptedPrefs(context: Context): SharedPreferences {
        return try {
            buildEncryptedPrefs(context)
        } catch (e: AEADBadTagException) {
            context.deleteSharedPreferences(PREFS_NAME)
            buildEncryptedPrefs(context)
        } catch (e: GeneralSecurityException) {
            // Only wipe if Keystore key/cipher is unrecoverably corrupted
            if (e.cause is AEADBadTagException) {
                context.deleteSharedPreferences(PREFS_NAME)
                buildEncryptedPrefs(context)
            } else {
                throw e
            }
        }
    }

    private fun buildEncryptedPrefs(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private fun currentBootCount(): Int {
        return runCatching {
            Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT, 0)
        }.getOrDefault(0)
    }

    private fun loadStateLocked(): LockSettingsState {
        val method = runCatching {
            LockMethod.valueOf(prefs.getString(KEY_LOCK_METHOD, LockMethod.PIN.name) ?: LockMethod.PIN.name)
        }.getOrDefault(LockMethod.PIN)

        val timeout = runCatching {
            RelockTimeout.valueOf(
                prefs.getString(KEY_RELOCK_TIMEOUT, RelockTimeout.IMMEDIATE.name)
                    ?: RelockTimeout.IMMEDIATE.name
            )
        }.getOrDefault(RelockTimeout.IMMEDIATE)

        val glassStyle = runCatching {
            GlassStyle.valueOf(
                prefs.getString(KEY_GLASS_STYLE, GlassStyle.FULL_GLASSY.name)
                    ?: GlassStyle.FULL_GLASSY.name
            )
        }.getOrDefault(GlassStyle.FULL_GLASSY)

        val locked = prefs.getStringSet(KEY_LOCKED_PACKAGES, emptySet())?.toSet() ?: emptySet()
        val now = SystemClock.elapsedRealtime()
        val bootCount = currentBootCount()
        val storedBootCount = prefs.getInt(KEY_LOCKOUT_BOOT_COUNT, bootCount)
        val lockoutActive = prefs.getBoolean(KEY_LOCKOUT_ACTIVE, false)
        var lockoutUntil = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)

        if (lockoutActive && storedBootCount != bootCount) {
            // Device rebooted while lockout was active: re-arm full cooldown
            lockoutUntil = now + LOCKOUT_DURATION_MS
            prefs.edit()
                .putLong(KEY_LOCKOUT_UNTIL, lockoutUntil)
                .putInt(KEY_LOCKOUT_BOOT_COUNT, bootCount)
                .apply()
        } else if (!lockoutActive || lockoutUntil <= now || lockoutUntil > now + LOCKOUT_DURATION_MS) {
            lockoutUntil = 0L
            if (lockoutActive) {
                prefs.edit().putBoolean(KEY_LOCKOUT_ACTIVE, false).putLong(KEY_LOCKOUT_UNTIL, 0L).apply()
            }
        }

        return LockSettingsState(
            setupCompleted = prefs.getBoolean(KEY_SETUP_COMPLETED, false),
            lockMethod = method,
            pinLength = prefs.getInt(KEY_PIN_LENGTH, 4).coerceIn(4, 8),
            lockedPackages = locked,
            relockTimeout = timeout,
            lockSelf = prefs.getBoolean(KEY_LOCK_SELF, true),
            maxBrightness = prefs.getBoolean(KEY_MAX_BRIGHTNESS, false),
            showAppInfo = prefs.getBoolean(KEY_SHOW_APP_INFO, true),
            hapticFeedback = prefs.getBoolean(KEY_HAPTIC_FEEDBACK, true),
            glassStyle = glassStyle,
            failedAttempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0),
            lockoutUntilElapsed = lockoutUntil
        )
    }

    fun hasCredential(): Boolean = synchronized(stateLock) {
        !prefs.getString(KEY_CREDENTIAL_HASH, null).isNullOrEmpty() &&
            !prefs.getString(KEY_CREDENTIAL_SALT, null).isNullOrEmpty()
    }

    suspend fun saveCredentialAsync(method: LockMethod, rawSecret: String) =
        withContext(Dispatchers.Default) {
            val salt = ByteArray(SALT_BYTES)
            random.nextBytes(salt)
            val hash = pbkdf2(rawSecret, salt)
            val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
            val hashB64 = Base64.encodeToString(hash, Base64.NO_WRAP)

            synchronized(stateLock) {
                val newPinLen = if (method == LockMethod.PIN) {
                    rawSecret.length.coerceIn(4, 8)
                } else {
                    _state.value.pinLength
                }
                prefs.edit()
                    .putString(KEY_LOCK_METHOD, method.name)
                    .putString(KEY_CREDENTIAL_SALT, saltB64)
                    .putString(KEY_CREDENTIAL_HASH, hashB64)
                    .putInt(KEY_PIN_LENGTH, newPinLen)
                    .putBoolean(KEY_SETUP_COMPLETED, true)
                    .putInt(KEY_FAILED_ATTEMPTS, 0)
                    .putLong(KEY_LOCKOUT_UNTIL, 0L)
                    .putBoolean(KEY_LOCKOUT_ACTIVE, false)
                    .commit()

                _state.update {
                    it.copy(
                        setupCompleted = true,
                        lockMethod = method,
                        pinLength = newPinLen,
                        failedAttempts = 0,
                        lockoutUntilElapsed = 0L
                    )
                }
            }
        }

    suspend fun verifyCredentialAsync(rawSecret: String): VerifyResult =
        withContext(Dispatchers.Default) {
            val salt: ByteArray
            val expectedHash: ByteArray
            synchronized(stateLock) {
                val now = SystemClock.elapsedRealtime()
                val currentLockout = _state.value.lockoutUntilElapsed
                if (currentLockout > now) {
                    val remainingSec = ((currentLockout - now + 999L) / 1000L).toInt().coerceAtLeast(1)
                    return@withContext VerifyResult.LockedOut(remainingSec)
                }
                val saltB64 = prefs.getString(KEY_CREDENTIAL_SALT, null) ?: return@withContext VerifyResult.Failed(0)
                val hashB64 = prefs.getString(KEY_CREDENTIAL_HASH, null) ?: return@withContext VerifyResult.Failed(0)
                salt = Base64.decode(saltB64, Base64.NO_WRAP)
                expectedHash = Base64.decode(hashB64, Base64.NO_WRAP)
            }

            val actualHash = pbkdf2(rawSecret, salt)
            val matches = MessageDigest.isEqual(expectedHash, actualHash)

            synchronized(stateLock) {
                val now = SystemClock.elapsedRealtime()
                val currentLockout = _state.value.lockoutUntilElapsed
                if (currentLockout > now) {
                    val remainingSec = ((currentLockout - now + 999L) / 1000L).toInt().coerceAtLeast(1)
                    return@withContext VerifyResult.LockedOut(remainingSec)
                }

                if (matches) {
                    prefs.edit()
                        .putInt(KEY_FAILED_ATTEMPTS, 0)
                        .putLong(KEY_LOCKOUT_UNTIL, 0L)
                        .putBoolean(KEY_LOCKOUT_ACTIVE, false)
                        .commit()
                    _state.update { it.copy(failedAttempts = 0, lockoutUntilElapsed = 0L) }
                    VerifyResult.Success
                } else {
                    val attempts = _state.value.failedAttempts + 1
                    if (attempts >= MAX_ATTEMPTS_BEFORE_LOCKOUT) {
                        val lockoutUntil = now + LOCKOUT_DURATION_MS
                        val bootCount = currentBootCount()
                        prefs.edit()
                            .putInt(KEY_FAILED_ATTEMPTS, 0)
                            .putLong(KEY_LOCKOUT_UNTIL, lockoutUntil)
                            .putBoolean(KEY_LOCKOUT_ACTIVE, true)
                            .putInt(KEY_LOCKOUT_BOOT_COUNT, bootCount)
                            .commit()
                        _state.update { it.copy(failedAttempts = 0, lockoutUntilElapsed = lockoutUntil) }
                        VerifyResult.LockedOut((LOCKOUT_DURATION_MS / 1000L).toInt())
                    } else {
                        prefs.edit()
                            .putInt(KEY_FAILED_ATTEMPTS, attempts)
                            .commit()
                        _state.update { it.copy(failedAttempts = attempts) }
                        VerifyResult.Failed(MAX_ATTEMPTS_BEFORE_LOCKOUT - attempts)
                    }
                }
            }
        }

    /** Pure read-only query safe to call during composition. */
    fun getRemainingLockoutSeconds(): Int {
        val now = SystemClock.elapsedRealtime()
        val until = _state.value.lockoutUntilElapsed
        if (until <= now) return 0
        return ((until - now + 999L) / 1000L).toInt().coerceAtLeast(1)
    }

    fun clearExpiredLockoutIfNeeded() {
        val now = SystemClock.elapsedRealtime()
        val until = _state.value.lockoutUntilElapsed
        if (until != 0L && until <= now) {
            synchronized(stateLock) {
                if (_state.value.lockoutUntilElapsed in 1..now) {
                    _state.update { it.copy(lockoutUntilElapsed = 0L) }
                    persistScope.launch {
                        synchronized(stateLock) {
                            prefs.edit()
                                .putLong(KEY_LOCKOUT_UNTIL, 0L)
                                .putBoolean(KEY_LOCKOUT_ACTIVE, false)
                                .apply()
                        }
                    }
                }
            }
        }
    }

    fun setPackageLocked(packageName: String, locked: Boolean) {
        if (packageName == appContext.packageName) return
        val snapshot: Set<String>
        synchronized(stateLock) {
            val current = _state.value.lockedPackages
            val updated = if (locked) current + packageName else current - packageName
            if (updated == current) return
            snapshot = updated
            _state.update { it.copy(lockedPackages = updated) }
        }
        persistScope.launch {
            synchronized(stateLock) {
                prefs.edit().putStringSet(KEY_LOCKED_PACKAGES, snapshot).apply()
            }
        }
    }

    fun setRelockTimeout(timeout: RelockTimeout) {
        synchronized(stateLock) {
            _state.update { it.copy(relockTimeout = timeout) }
        }
        persistScope.launch {
            synchronized(stateLock) {
                prefs.edit().putString(KEY_RELOCK_TIMEOUT, timeout.name).apply()
            }
        }
    }

    fun setLockSelf(enabled: Boolean) {
        synchronized(stateLock) {
            _state.update { it.copy(lockSelf = enabled) }
        }
        persistScope.launch {
            synchronized(stateLock) {
                prefs.edit().putBoolean(KEY_LOCK_SELF, enabled).apply()
            }
        }
    }

    fun setMaxBrightness(enabled: Boolean) {
        synchronized(stateLock) {
            _state.update { it.copy(maxBrightness = enabled) }
        }
        persistScope.launch {
            synchronized(stateLock) {
                prefs.edit().putBoolean(KEY_MAX_BRIGHTNESS, enabled).apply()
            }
        }
    }

    fun setShowAppInfo(enabled: Boolean) {
        synchronized(stateLock) {
            _state.update { it.copy(showAppInfo = enabled) }
        }
        persistScope.launch {
            synchronized(stateLock) {
                prefs.edit().putBoolean(KEY_SHOW_APP_INFO, enabled).apply()
            }
        }
    }

    fun setHapticFeedback(enabled: Boolean) {
        synchronized(stateLock) {
            _state.update { it.copy(hapticFeedback = enabled) }
        }
        persistScope.launch {
            synchronized(stateLock) {
                prefs.edit().putBoolean(KEY_HAPTIC_FEEDBACK, enabled).apply()
            }
        }
    }

    fun setGlassStyle(style: GlassStyle) {
        synchronized(stateLock) {
            _state.update { it.copy(glassStyle = style) }
        }
        persistScope.launch {
            synchronized(stateLock) {
                prefs.edit().putString(KEY_GLASS_STYLE, style.name).apply()
            }
        }
    }

    private fun pbkdf2(secret: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(secret.toCharArray(), salt, PBKDF2_ITERATIONS, HASH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    sealed interface VerifyResult {
        data object Success : VerifyResult
        data class Failed(val attemptsRemaining: Int) : VerifyResult
        data class LockedOut(val secondsRemaining: Int) : VerifyResult
    }

    companion object {
        private const val PREFS_NAME = "vesper_secure_prefs"
        private const val KEY_SETUP_COMPLETED = "setup_completed"
        private const val KEY_LOCK_METHOD = "lock_method"
        private const val KEY_CREDENTIAL_SALT = "credential_salt"
        private const val KEY_CREDENTIAL_HASH = "credential_hash"
        private const val KEY_PIN_LENGTH = "pin_length"
        private const val KEY_LOCKED_PACKAGES = "locked_packages"
        private const val KEY_RELOCK_TIMEOUT = "relock_timeout"
        private const val KEY_LOCK_SELF = "lock_self"
        private const val KEY_MAX_BRIGHTNESS = "max_brightness"
        private const val KEY_SHOW_APP_INFO = "show_app_info"
        private const val KEY_HAPTIC_FEEDBACK = "haptic_feedback"
        private const val KEY_GLASS_STYLE = "glass_style"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_UNTIL = "lockout_until_elapsed"
        private const val KEY_LOCKOUT_ACTIVE = "lockout_active"
        private const val KEY_LOCKOUT_BOOT_COUNT = "lockout_boot_count"

        private const val SALT_BYTES = 16
        private const val PBKDF2_ITERATIONS = 100_000
        private const val HASH_BITS = 256
        private const val MAX_ATTEMPTS_BEFORE_LOCKOUT = 5
        private const val LOCKOUT_DURATION_MS = 30_000L

        @Volatile
        private var instance: LockRepository? = null

        fun getInstance(context: Context): LockRepository {
            return instance ?: synchronized(this) {
                instance ?: LockRepository(context).also { instance = it }
            }
        }
    }
}
