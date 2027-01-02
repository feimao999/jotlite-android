package io.github.feimao999.jotlite.bridge

import androidx.annotation.Keep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

@Keep
object NativeBridge {
    init {
        System.loadLibrary("jotlite_jni")
    }

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        coerceInputValues = true
    }

    private val _events = MutableSharedFlow<JsonObject>(extraBufferCapacity = 64)
    val events: SharedFlow<JsonObject> = _events.asSharedFlow()

    @Volatile
    private var initialized = false

    val isInitialized: Boolean
        get() = initialized

    private val eventListener = object : NativeEventListener {
        override fun onRuntimeEvent(eventJson: String) {
            runCatching {
                json.parseToJsonElement(eventJson).jsonObject
            }.onSuccess { obj ->
                _events.tryEmit(obj)
            }
        }
    }

    @Keep
    @JvmStatic
    private external fun nativeIsVaultLocked(dataDir: String): Boolean

    @Keep
    @JvmStatic
    private external fun nativeUnlockVault(dataDir: String, passphrase: String): String

    @Keep
    @JvmStatic
    private external fun nativeInit(dataDir: String, listener: NativeEventListener?): String

    @Keep
    @JvmStatic
    private external fun nativeSetForeground(active: Boolean): String

    @Keep
    @JvmStatic
    private external fun nativeDispatch(method: String, paramsJson: String): String

    @Keep
    @JvmStatic
    private external fun nativeShutdown()

    suspend fun isVaultLocked(dataDir: File): Boolean = withContext(Dispatchers.IO) {
        dataDir.mkdirs()
        nativeIsVaultLocked(dataDir.absolutePath)
    }

    suspend fun unlockVault(dataDir: File, passphrase: String) = withContext(Dispatchers.IO) {
        dataDir.mkdirs()
        val raw = nativeUnlockVault(dataDir.absolutePath, passphrase)
        unwrapEnvelope(raw)
    }

    suspend fun ensureInitialized(dataDir: File) = withContext(Dispatchers.IO) {
        if (initialized) return@withContext
        synchronized(this@NativeBridge) {
            if (initialized) return@synchronized
            dataDir.mkdirs()
            val raw = nativeInit(dataDir.absolutePath, eventListener)
            unwrapEnvelope(raw)
            initialized = true
        }
    }

    suspend fun setForeground(active: Boolean) = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext
        runCatching {
            unwrapEnvelope(nativeSetForeground(active))
        }
    }

    suspend fun callRaw(method: String, params: JsonElement = JsonNull): JsonElement =
        withContext(Dispatchers.IO) {
            val payload = if (params is JsonNull) "{}" else json.encodeToString(JsonElement.serializer(), params)
            val raw = nativeDispatch(method, payload)
            unwrapEnvelope(raw)
        }

    suspend inline fun <reified T> call(method: String, params: JsonElement = JsonNull): T {
        val elem = callRaw(method, params)
        return json.decodeFromJsonElement(kotlinx.serialization.serializer<T>(), elem)
    }

    suspend fun sealAndShutdown() = withContext(Dispatchers.IO) {
        synchronized(this@NativeBridge) {
            if (initialized) {
                runCatching { nativeShutdown() }
                initialized = false
            }
        }
    }

    fun shutdown() {
        synchronized(this) {
            if (initialized) {
                runCatching { nativeShutdown() }
                initialized = false
            }
        }
    }

    private fun unwrapEnvelope(raw: String): JsonElement {
        val root = json.parseToJsonElement(raw).jsonObject
        val ok = root["ok"]?.jsonPrimitive?.booleanOrNull ?: false
        if (!ok) {
            val err = root["error"]?.jsonPrimitive?.content ?: "未知核心错误"
            throw JotCoreException(err)
        }
        return root["data"] ?: JsonNull
    }
}

class JotCoreException(message: String) : Exception(message)
