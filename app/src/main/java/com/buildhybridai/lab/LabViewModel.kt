package com.buildhybridai.lab

import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.DownloadStatus
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.OnDeviceModelStatus
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.content
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private const val TAG = "HybridLab"
private const val CLOUD_MODEL_KEY = "cloud_model_name"
private const val DEFAULT_CLOUD_MODEL = "gemini-3.5-flash-lite"

@OptIn(PublicPreviewAPI::class)
enum class RoutingMode(val label: String, val sdkMode: InferenceMode) {
    PREFER_DEVICE("Prefer device", InferenceMode.PREFER_ON_DEVICE),
    ONLY_DEVICE("Only device", InferenceMode.ONLY_ON_DEVICE),
    PREFER_CLOUD("Prefer cloud", InferenceMode.PREFER_IN_CLOUD),
    ONLY_CLOUD("Only cloud", InferenceMode.ONLY_IN_CLOUD)
}

enum class LabTest(val label: String) {
    TEXT("Text"),
    STREAM("Streaming"),
    IMAGE("Image + text"),
    JSON("Structured JSON"),
    LONG("Long input"),
    PDF("PDF")
}

enum class Source(val label: String) { DEVICE("ON DEVICE"), CLOUD("CLOUD") }

data class LabResult(
    val id: Long,
    val test: LabTest,
    val mode: RoutingMode,
    val source: Source? = null,
    val output: String = "",
    val firstChunkMs: Long? = null,
    val totalMs: Long? = null,
    val failed: Boolean = false
)

data class LabState(
    val firebaseReady: Boolean = false,
    val modelStatus: String = "Not checked",
    val canDownload: Boolean = false,
    val cloudModel: String = DEFAULT_CLOUD_MODEL,
    val mode: RoutingMode = RoutingMode.PREFER_DEVICE,
    val running: Boolean = false,
    val results: List<LabResult> = emptyList()
)

@OptIn(PublicPreviewAPI::class)
class LabViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(
        LabState(firebaseReady = FirebaseApp.getApps(application).isNotEmpty())
    )
    val state = _state.asStateFlow()

    private var nextId = 0L

    init {
        if (_state.value.firebaseReady) {
            loadRemoteConfig()
            checkModel()
        }
    }

    fun selectMode(mode: RoutingMode) = _state.update { it.copy(mode = mode) }

    /** Lets the cloud model be changed from the Firebase console without a new build. */
    private fun loadRemoteConfig() {
        viewModelScope.launch {
            try {
                val config = Firebase.remoteConfig
                config.setConfigSettingsAsync(
                    remoteConfigSettings {
                        minimumFetchIntervalInSeconds = if (BuildConfig.DEBUG) 0 else 3600
                    }
                ).await()
                config.setDefaultsAsync(mapOf(CLOUD_MODEL_KEY to DEFAULT_CLOUD_MODEL)).await()
                config.fetchAndActivate().await()
                _state.update { it.copy(cloudModel = config.getString(CLOUD_MODEL_KEY)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Remote Config unavailable, using the built-in model name", e)
            }
        }
    }

    /** Status, download and warm-up for the on-device model. */
    private fun onDeviceModel() = createModel(RoutingMode.PREFER_DEVICE).onDeviceExtension

    fun checkModel() {
        viewModelScope.launch {
            try {
                val extension = onDeviceModel()
                val status = extension?.checkStatus()
                val text = when (status) {
                    OnDeviceModelStatus.AVAILABLE -> "Available"
                    OnDeviceModelStatus.DOWNLOADABLE -> "Supported, not downloaded"
                    OnDeviceModelStatus.DOWNLOADING -> "Downloading"
                    else -> "Not available on this phone"
                }
                setModelStatus(text, canDownload = status == OnDeviceModelStatus.DOWNLOADABLE)
                // Loads the model into memory so the first request isn't slowed down.
                if (status == OnDeviceModelStatus.AVAILABLE) extension.warmUp()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "On-device status check failed", e)
                setModelStatus("Check failed: ${e.message}")
            }
        }
    }

    fun downloadModel() {
        viewModelScope.launch {
            setModelStatus("Starting download")
            try {
                onDeviceModel()?.download()?.collect { status ->
                    when (status) {
                        is DownloadStatus.DownloadStarted -> setModelStatus("Downloading")
                        is DownloadStatus.DownloadInProgress -> setModelStatus(
                            "Downloading: ${status.totalBytesDownloaded / 1_000_000} MB"
                        )
                        is DownloadStatus.DownloadCompleted -> setModelStatus("Available")
                        is DownloadStatus.DownloadFailed ->
                            setModelStatus("Download failed", canDownload = true)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setModelStatus("Download failed: ${e.message}", canDownload = true)
            }
        }
    }

    private fun setModelStatus(text: String, canDownload: Boolean = false) =
        _state.update { it.copy(modelStatus = text, canDownload = canDownload) }

    private fun createModel(mode: RoutingMode) =
        Firebase.ai(
            backend = GenerativeBackend.googleAI(),
            useLimitedUseAppCheckTokens = true
        ).generativeModel(
            modelName = _state.value.cloudModel,
            onDeviceConfig = OnDeviceConfig(mode = mode.sdkMode)
        )

    fun run(test: LabTest, customPrompt: String = "") {
        val current = _state.value
        if (current.running || !current.firebaseReady) return

        val pending = LabResult(id = nextId++, test = test, mode = current.mode)
        _state.update { it.copy(running = true, results = listOf(pending) + it.results) }

        viewModelScope.launch {
            val start = SystemClock.elapsedRealtime()
            fun elapsed() = SystemClock.elapsedRealtime() - start
            var result = pending
            try {
                val model = createModel(current.mode)
                val prompt = customPrompt.ifBlank { TestInputs.SHORT_TEXT }
                when (test) {
                    LabTest.TEXT -> {
                        val response = model.generateContent(prompt)
                        result = result.copy(
                            output = response.text.orEmpty(),
                            source = response.inferenceSource.toSource()
                        )
                    }

                    LabTest.STREAM -> {
                        model.generateContentStream(prompt).collect { chunk ->
                            result = result.copy(
                                output = result.output + chunk.text.orEmpty(),
                                source = chunk.inferenceSource.toSource(),
                                firstChunkMs = result.firstChunkMs ?: elapsed()
                            )
                            publish(result)
                        }
                    }

                    LabTest.IMAGE -> {
                        val response = model.generateContent(
                            content {
                                image(TestInputs.receiptBitmap())
                                text("What is the shop name and the total on this receipt?")
                            }
                        )
                        result = result.copy(
                            output = response.text.orEmpty(),
                            source = response.inferenceSource.toSource()
                        )
                    }

                    LabTest.JSON -> {
                        val response = model.generateObject(
                            TaskList.firebaseAISchema(),
                            "Extract the tasks from this message:\n" +
                                customPrompt.ifBlank { TestInputs.MESSAGE_WITH_TASKS }
                        )
                        val tasks = response.getObject()?.tasks.orEmpty()
                        result = result.copy(
                            output = tasks.joinToString("\n") { task ->
                                "• ${task.title}" +
                                    if (task.due.isBlank()) "" else " (due ${task.due})"
                            },
                            source = response.response.inferenceSource.toSource()
                        )
                    }

                    LabTest.LONG -> {
                        val response = model.generateContent(TestInputs.longText())
                        result = result.copy(
                            output = response.text.orEmpty(),
                            source = response.inferenceSource.toSource()
                        )
                    }

                    LabTest.PDF -> {
                        val response = model.generateContent(
                            content {
                                inlineData(TestInputs.reportPdf(), "application/pdf")
                                text("What needs fixing according to this report?")
                            }
                        )
                        result = result.copy(
                            output = response.text.orEmpty(),
                            source = response.inferenceSource.toSource()
                        )
                    }
                }
                result = result.copy(totalMs = elapsed())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "${test.label} failed in ${current.mode}", e)
                result = result.copy(
                    output = "${e.javaClass.simpleName}: ${e.message}",
                    totalMs = elapsed(),
                    failed = true
                )
            }
            publish(result)
            logResult(result)
            _state.update { it.copy(running = false) }
        }
    }

    /** One line per finished test, so a run can be read back with `adb logcat -s HybridLab`. */
    private fun logResult(result: LabResult) {
        if (!BuildConfig.DEBUG) return
        Log.i(
            TAG,
            "RESULT test=${result.test} mode=${result.mode} source=${result.source} " +
                "failed=${result.failed} firstMs=${result.firstChunkMs} " +
                "totalMs=${result.totalMs} output=${result.output.replace('\n', ' ').take(300)}"
        )
    }

    private fun publish(result: LabResult) = _state.update { state ->
        state.copy(results = state.results.map { if (it.id == result.id) result else it })
    }

    private fun InferenceSource.toSource() =
        if (this == InferenceSource.ON_DEVICE) Source.DEVICE else Source.CLOUD
}
