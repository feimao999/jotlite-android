package io.github.feimao999.jotlite.bridge

import androidx.annotation.Keep

@Keep
interface NativeEventListener {
    @Keep
    fun onRuntimeEvent(eventJson: String)
}
