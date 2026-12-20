package io.github.sarathm1.networth.security

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import android.app.Activity
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
import android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.time.Duration.Companion.milliseconds

/**
 * Whether the app is locked. One per process, so a fresh launch always starts locked; the activity
 * reports when it leaves and returns to the screen.
 */
class AppLock {
    private val _locked = MutableStateFlow(true)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    /** When the unlocked app left the screen, on a clock the user can't change. */
    private var leftAt: Long? = null
    private var prompting = false
    /** The system prompt opens by itself once per visit; after that it takes a tap. */
    private var offered = false

    /** Google's sign-in screen is about to open over the app: that visit doesn't count as leaving. */
    private var visitingGoogle = false
    fun leavingForGoogle() { visitingGoogle = true }

    fun onLeave(autoLock: AutoLock) {
        if (visitingGoogle) { visitingGoogle = false; return }
        if (!prompting) offered = false
        if (_locked.value) return
        leftAt = SystemClock.elapsedRealtime()
        if (autoLock == AutoLock.Immediately) _locked.value = true
    }

    fun onReturn(autoLock: AutoLock) {
        val away = leftAt?.let { (SystemClock.elapsedRealtime() - it).milliseconds } ?: return
        leftAt = null
        if (autoLock.locksAfter(away)) _locked.value = true
    }

    fun offerUnlock(activity: Activity) { if (!offered) unlock(activity) }

    /** Asks for the fingerprint, face or the phone's own screen lock. */
    fun unlock(activity: Activity) {
        if (prompting) return
        offered = true
        // With no screen lock on the phone there is nothing to check against, and refusing would trap the data.
        if (!phoneHasScreenLock(activity)) { _locked.value = false; return }
        prompting = true
        BiometricPrompt.Builder(activity)
            .setTitle("Unlock NetWorth")
            .setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
            .setConfirmationRequired(false)
            .build()
            .authenticate(CancellationSignal(), activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { prompting = false; _locked.value = false }
                override fun onAuthenticationError(code: Int, message: CharSequence) { prompting = false }
            })
    }

    /**
     * Asks for the fingerprint or screen lock once, to show the owner what the lock will be like.
     * True if they passed it, or if the phone has no screen lock to ask for.
     */
    suspend fun confirm(activity: Activity): Boolean {
        if (!phoneHasScreenLock(activity)) return true
        return suspendCancellableCoroutine { done ->
            BiometricPrompt.Builder(activity)
                .setTitle("Turn on the lock")
                .setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
                .setConfirmationRequired(false)
                .build()
                .authenticate(CancellationSignal(), activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { done.resume(true) }
                    override fun onAuthenticationError(code: Int, message: CharSequence) { done.resume(false) }
                })
        }
    }

    companion object {
        fun phoneHasScreenLock(activity: Activity) =
            activity.getSystemService(BiometricManager::class.java).canAuthenticate(BIOMETRIC_STRONG or DEVICE_CREDENTIAL) !=
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
    }
}
