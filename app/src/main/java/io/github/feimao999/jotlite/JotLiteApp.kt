package io.github.feimao999.jotlite

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import io.github.feimao999.jotlite.bridge.NativeBridge
import io.github.feimao999.jotlite.prefs.MobilePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

class JotLiteApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    lateinit var mobilePreferences: MobilePreferences
        private set

    private val _isBiometricLocked = MutableStateFlow(false)
    val isBiometricLocked: StateFlow<Boolean> = _isBiometricLocked.asStateFlow()

    private var lastBackgroundTimestampMs: Long = 0L
    private var unlockedAtLeastOnceThisProcess: Boolean = false

    override fun onCreate() {
        super.onCreate()
        mobilePreferences = MobilePreferences(this)

        // Require fingerprint unlock on cold process launch if enabled
        if (mobilePreferences.state.value.biometricEnabled) {
            _isBiometricLocked.value = true
        }

        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    val prefs = mobilePreferences.state.value
                    if (prefs.biometricEnabled) {
                        if (!unlockedAtLeastOnceThisProcess) {
                            _isBiometricLocked.value = true
                        } else if (lastBackgroundTimestampMs > 0L) {
                            val elapsed = System.currentTimeMillis() - lastBackgroundTimestampMs
                            if (elapsed >= prefs.biometricRelockTimeoutMs) {
                                _isBiometricLocked.value = true
                            }
                        }
                    } else {
                        _isBiometricLocked.value = false
                    }

                    // Activate foreground-only sync (skipping auto-open if local Vault Lock requires passphrase first)
                    appScope.launch {
                        runCatching {
                            val dir = File(filesDir, "jotlite")
                            if (!NativeBridge.isVaultLocked(dir)) {
                                NativeBridge.ensureInitialized(dir)
                                NativeBridge.setForeground(true)
                            }
                        }
                    }
                }

                override fun onStop(owner: LifecycleOwner) {
                    lastBackgroundTimestampMs = System.currentTimeMillis()
                    // Stop all background sync timers immediately when leaving foreground (zero battery drain)
                    appScope.launch {
                        NativeBridge.setForeground(false)
                    }
                }
            },
        )
    }

    fun markBiometricUnlocked() {
        unlockedAtLeastOnceThisProcess = true
        lastBackgroundTimestampMs = 0L
        _isBiometricLocked.value = false
    }
}
