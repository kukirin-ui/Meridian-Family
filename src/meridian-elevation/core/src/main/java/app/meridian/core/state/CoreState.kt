package app.meridian.core.state

import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Screen { HOME, SETUP, MODELS, SETTINGS, LOG, ABOUT }
enum class Language(val tag: String) { EN("en"), HR("hr") }
enum class ThemeMode { DARK, LIGHT }
enum class TextSizeLevel(val scale: Float) { SMALL(0.9f), DEFAULT(1f), LARGE(1.2f) }
enum class PhoneFamily { SAMSUNG, HONOR, STOCK }
enum class ElevatedAction { GRANT_ACCESS, START_SERVER, STOP_SERVER, LOAD_MODEL }

data class Model(
    val id: String,
    val name: String,
    val sizeBytes: Long,
    val quant: String,
    val usedBy: List<String>
)

data class LogEntry(val time: String, val app: String, val action: ElevatedAction)

val RecommendedModel = Model(
    "qwen2-5-1-5b-instruct-q4-k-m-gguf",
    "Qwen2.5 1.5B Instruct",
    1_120_000_000L,
    "Q4_K_M",
    emptyList()
)

fun detectPhoneFamily(): PhoneFamily = when (Build.MANUFACTURER.lowercase()) {
    "samsung" -> PhoneFamily.SAMSUNG
    "honor" -> PhoneFamily.HONOR
    else -> PhoneFamily.STOCK
}

fun formatSize(bytes: Long): String = when {
    bytes >= 1_000_000_000L -> "%.2f GB".format(bytes / 1_000_000_000.0)
    else -> "%.0f MB".format(bytes / 1_000_000.0)
}

/**
 * Shared UI state for Meridian Core. Persistence and providers are handled by
 * [app.meridian.core.bridge.CoreRuntime] — this object is the Compose-facing mirror.
 */
object CoreState {
    var running by mutableStateOf(false)
    /** Wireless-debugging link. Home reads this instead of treating "paired" as "running". */
    var link by mutableStateOf(LinkSnapshot(LinkSnapshot.Phase.DISCONNECTED, null, null, false, false))
    /** True while the on-phone helper is answering. Wi-Fi can be off in this state. */
    var helperUp by mutableStateOf(false)
    val priorityNotes = mutableStateMapOf<String, String>()
    var priorityBusy by mutableStateOf<String?>(null)
    /** Set when a family app opened Core with ACTION_OPEN_PAIRING and this phone has never paired. */
    var openPairing by mutableStateOf(false)
    val connectedApps = mutableStateListOf<String>()
    val models = mutableStateListOf<Model>()
    val log = mutableStateListOf<LogEntry>()

    var language by mutableStateOf(Language.EN)
    var theme by mutableStateOf(ThemeMode.DARK)
    var reduceMotion by mutableStateOf(false)
    var haptics by mutableStateOf(true)
    var textSize by mutableStateOf(TextSizeLevel.DEFAULT)
    var highContrast by mutableStateOf(false)
    var phoneFamily by mutableStateOf(detectPhoneFamily())
}

/**
 * Bridge to the real ADB pairing layer.
 * Invokes [done] on the main thread with true when the 6-digit code pairs.
 */
object Pairing {
    var tryPair: (code: String, done: (Boolean) -> Unit) -> Unit = { _, done -> done(false) }
}
