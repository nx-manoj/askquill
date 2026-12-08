package com.askquill.app.ai

import android.content.Context
import android.app.ActivityManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.StatFs
import android.os.Process
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

sealed interface ModelStatus {
    data class Missing(val partialBytes: Long = 0) : ModelStatus
    data class Downloading(val bytes: Long) : ModelStatus
    data object Checking : ModelStatus
    data object Installed : ModelStatus
    data object Unsupported : ModelStatus
    data class Failed(val message: String) : ModelStatus
}

class OfflineModel private constructor(private val context: Context) {
    private val directory = context.noBackupFilesDir
    private val model = File(directory, "qwen2.5-0.5b-instruct-74a4da8c.gguf")
    private val partial = File(directory, "${model.name}.part")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val modelLock = Mutex()
    private var idleRelease: Job? = null
    private var transfer: Job? = null
    private val mutableStatus = MutableStateFlow<ModelStatus>(
        when {
            !Process.is64Bit() -> ModelStatus.Unsupported
            model.length() == DOWNLOAD_BYTES -> ModelStatus.Installed
            else -> missing()
        }
    )
    val status = mutableStatus.asStateFlow()

    fun download(wifiOnly: Boolean) {
        if (transfer?.isActive == true) return
        if (mutableStatus.value !is ModelStatus.Missing && mutableStatus.value !is ModelStatus.Failed) return
        transfer = scope.launch {
            mutableStatus.value = ModelStatus.Downloading(partial.length())
            try {
                withContext(Dispatchers.IO) {
                    downloadFile(wifiOnly)
                    verifyFile()
                    currentCoroutineContext().ensureActive()
                    if (!partial.renameTo(model)) throw IOException("Could not save the model.")
                }
                mutableStatus.value = ModelStatus.Installed
            } catch (error: CancellationException) {
                mutableStatus.value = if (model.length() == DOWNLOAD_BYTES) ModelStatus.Installed else missing()
                throw error
            } catch (error: ModelDownloadException) {
                mutableStatus.value = ModelStatus.Failed(error.message.orEmpty())
            } catch (error: IOException) {
                mutableStatus.value = ModelStatus.Failed("Download interrupted. Check your connection and try again.")
            } catch (error: SecurityException) {
                mutableStatus.value = ModelStatus.Failed("AskQuill could not access the internet to download the model.")
            }
        }
    }

    fun cancelDownload() {
        transfer?.cancel()
    }

    fun remove() {
        if (transfer?.isActive == true || mutableStatus.value != ModelStatus.Installed) return
        scope.launch {
            modelLock.withLock {
                val removed = withContext(Dispatchers.IO) {
                    idleRelease?.cancel()
                    if (idleRelease != null) NativeInference.release()
                    idleRelease = null
                    model.delete() || !model.exists()
                }
                if (removed) mutableStatus.value = missing()
            }
        }
    }

    suspend fun generate(system: String, request: String, grammar: String = ""): String =
        modelLock.withLock {
            check(mutableStatus.value == ModelStatus.Installed) { "Download the offline model first." }
            runInterruptible(Dispatchers.IO) {
                val memory = ActivityManager.MemoryInfo()
                context.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
                if (memory.lowMemory) throw IOException("Free some device memory and try again.")
                try {
                    val inference = NativeInference
                    idleRelease?.cancel()
                    try {
                        inference.generate(
                            model.absolutePath.encodeToByteArray(),
                            system.encodeToByteArray(),
                            request.encodeToByteArray(),
                            grammar.encodeToByteArray(),
                            Runtime.getRuntime().availableProcessors().coerceIn(1, 4),
                            Thread.currentThread()
                        )?.decodeToString()?.trim()?.takeIf(String::isNotEmpty)
                            ?: throw IOException("Quill couldn't finish the answer. Try a shorter sentence or try again.")
                    } finally {
                        idleRelease = scope.launch(Dispatchers.IO) {
                            delay(60_000)
                            modelLock.withLock {
                                currentCoroutineContext().ensureActive()
                                NativeInference.release()
                                idleRelease = null
                            }
                        }
                    }
                } catch (error: LinkageError) {
                    throw IOException("Offline AI isn't available on this device.", error)
                }
            }
        }

    private fun missing() = ModelStatus.Missing(partial.length().coerceIn(0, DOWNLOAD_BYTES))

    private suspend fun downloadFile(wifiOnly: Boolean) {
        var offset = partial.length()
        if (offset == DOWNLOAD_BYTES) return
        if (offset > DOWNLOAD_BYTES) {
            if (!partial.delete()) throw IOException("Could not reset the partial download.")
            offset = 0
        }

        val manager = context.getSystemService(ConnectivityManager::class.java)
        val network = manager.activeNetwork ?: throw ModelDownloadException("Connect to the internet to download offline AI.")
        if (wifiOnly && manager.getNetworkCapabilities(network)
                ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) != true
        ) {
            throw ModelDownloadException("Connect to Wi-Fi or turn off Wi-Fi only to download.")
        }

        val url = URL(DOWNLOAD_URL)
        val connection = network.openConnection(url) as HttpsURLConnection
        try {
            connection.connectTimeout = 20_000
            connection.readTimeout = 20_000
            connection.setRequestProperty("Accept-Encoding", "identity")
            if (offset > 0) connection.setRequestProperty("Range", "bytes=$offset-")
            val append = when (connection.responseCode) {
                206 -> {
                    val expected = "bytes $offset-${DOWNLOAD_BYTES - 1}/$DOWNLOAD_BYTES"
                    if (connection.getHeaderField("Content-Range") != expected) {
                        throw IOException("Unexpected download range.")
                    }
                    true
                }
                200 -> false
                else -> throw IOException("Could not download the model.")
            }
            if (!append) offset = 0
            val contentLength = connection.getHeaderFieldLong("Content-Length", -1)
            if (contentLength >= 0 && contentLength != DOWNLOAD_BYTES - offset) {
                throw IOException("Unexpected model length.")
            }
            val reusable = if (append) 0 else partial.length()
            if (StatFs(directory.path).availableBytes + reusable < DOWNLOAD_BYTES - offset + SPACE_RESERVE) {
                throw ModelDownloadException("Free up space on your phone and try again.")
            }

            val buffer = ByteArray(128 * 1024)
            var received = offset
            var displayed = received
            val operation = currentCoroutineContext()
            connection.inputStream.use { input ->
                FileOutputStream(partial, append).use { output ->
                    while (true) {
                        operation.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (received + count > DOWNLOAD_BYTES) throw IOException("Model download exceeded the expected size.")
                        output.write(buffer, 0, count)
                        received += count
                        if (received - displayed >= PROGRESS_INTERVAL) {
                            mutableStatus.value = ModelStatus.Downloading(received)
                            displayed = received
                        }
                    }
                    if (received != DOWNLOAD_BYTES) throw IOException("Incomplete model download.")
                    output.fd.sync()
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun verifyFile() {
        mutableStatus.value = ModelStatus.Checking
        val operation = currentCoroutineContext()
        val sha256 = MessageDigest.getInstance("SHA-256")
        partial.inputStream().use { input ->
            val buffer = ByteArray(128 * 1024)
            while (true) {
                operation.ensureActive()
                val count = input.read(buffer)
                if (count < 0) break
                sha256.update(buffer, 0, count)
            }
        }
        val checksum = sha256.digest().joinToString("") { "%02x".format(it) }
        if (checksum != DOWNLOAD_SHA256) {
            partial.delete()
            throw ModelDownloadException("The downloaded file didn't pass verification. Try downloading it again.")
        }
    }

    private class ModelDownloadException(message: String) : IOException(message)

    companion object {
        const val DOWNLOAD_BYTES = 491_400_032L
        const val MODEL_LABEL = "Qwen2.5-0.5B-Instruct"
        private const val SPACE_RESERVE = 24L * 1024 * 1024
        private const val PROGRESS_INTERVAL = 512L * 1024
        private const val DOWNLOAD_SHA256 = "74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db"
        private const val DOWNLOAD_URL =
            "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/" +
                "6dd44a1fb35d11b5d1b28902876ce3cc9e882d0e/qwen2.5-0.5b-instruct-q4_k_m.gguf"

        @Volatile private var instance: OfflineModel? = null

        fun get(context: Context): OfflineModel = instance ?: synchronized(this) {
            instance ?: OfflineModel(context.applicationContext).also { instance = it }
        }
    }
}

internal object NativeInference {
    init {
        System.loadLibrary("askquill_inference")
    }

    external fun release()

    external fun generate(
        path: ByteArray,
        system: ByteArray,
        request: ByteArray,
        grammar: ByteArray,
        threads: Int,
        thread: Thread
    ): ByteArray?
}
