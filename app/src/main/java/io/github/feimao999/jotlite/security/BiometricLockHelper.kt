package io.github.feimao999.jotlite.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Pure biometric authenticator (fingerprint / hardware biometric sensor ONLY).
 *
 * Explicitly excludes `Authenticators.DEVICE_CREDENTIAL` so Android never falls back to
 * the system lockscreen PIN, pattern, or password prompt.
 */
object BiometricLockHelper {

    private fun resolvePureBiometricMask(context: Context): Int? {
        val mgr = BiometricManager.from(context)
        if (mgr.canAuthenticate(Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS) {
            return Authenticators.BIOMETRIC_STRONG
        }
        if (mgr.canAuthenticate(Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS) {
            return Authenticators.BIOMETRIC_WEAK
        }
        return null
    }

    fun isPureBiometricAvailable(context: Context): Boolean =
        resolvePureBiometricMask(context) != null

    fun unavailabilityReason(context: Context): String {
        val mgr = BiometricManager.from(context)
        return when (mgr.canAuthenticate(Authenticators.BIOMETRIC_STRONG or Authenticators.BIOMETRIC_WEAK)) {
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "手机尚未录入指纹，请先在系统设置中录入指纹"
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> "当前设备不支持指纹/生物识别硬件"
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> "指纹传感器当前不可用，请稍后再试"
            else -> "当前无法启用纯指纹识别"
        }
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String = "指纹解锁 JotLite",
        subtitle: String = "请轻触指纹传感器验证身份",
        onSuccess: () -> Unit,
        onError: (String) -> Unit = {},
    ) {
        val mask = resolvePureBiometricMask(activity)
        if (mask == null) {
            onError(unavailabilityReason(activity))
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_CANCELED
                    ) {
                        onError(errString.toString())
                    }
                }
            },
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(mask) // Pure biometric ONLY — never DEVICE_CREDENTIAL!
            .setConfirmationRequired(false)
            .setNegativeButtonText("取消")
            .build()

        prompt.authenticate(info)
    }
}
