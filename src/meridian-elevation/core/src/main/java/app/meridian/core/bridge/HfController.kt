package app.meridian.core.bridge

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.meridian.core.state.ElevatedAction
import com.meridian.core.model.HfHub
import com.meridian.core.model.HfTokenStore
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Hugging Face browser for Core. Lists GGUF repos and files with fit marks from this phone's RAM,
 * and downloads into Core's model library only after the user confirms. Files land in the library
 * folder, so com.meridian.core.models shares them with Chat right away.
 */
object HfController {
    private val io = Executors.newSingleThreadExecutor()
    private val dlIo = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val cancel = AtomicBoolean(false)
    @Volatile private var ctx: Context? = null
    private var tokens: HfTokenStore? = null

    var ramBytes by mutableStateOf(0L); private set
    var busy by mutableStateOf(false); private set
    var message by mutableStateOf<String?>(null)
    var repo by mutableStateOf<String?>(null)
    val repos = mutableStateListOf<HfHub.Repo>()
    val files = mutableStateListOf<HfHub.GgufFile>()
    var hasToken by mutableStateOf(false); private set
    /** key = repo/path of the running download, progress pair, phase. */
    var dlKey by mutableStateOf<String?>(null); private set
    var dlDone by mutableStateOf(0L); private set
    var dlTotal by mutableStateOf(0L); private set
    var dlPhase by mutableStateOf(""); private set
    /** Shared with Meridian Chat through family settings ("vpnOnly"): no Hugging Face traffic without a VPN. */
    var vpnOnly by mutableStateOf(false); private set

    fun init(c: Context) {
        val app = c.applicationContext
        ctx = app
        tokens = HfTokenStore(app)
        hasToken = tokens?.has() == true
        val am = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        ramBytes = mi.totalMem
        reloadVpnPref()
    }

    /** Re-reads the shared setting; Chat may have changed it. */
    fun reloadVpnPref() {
        vpnOnly = try { org.json.JSONObject(CoreRuntime.prefs().json()).optBoolean("vpnOnly", false) } catch (_: Exception) { false }
    }

    fun changeVpnOnly(on: Boolean) {
        vpnOnly = on
        // Written on its own; FamilyPrefs.put merges, so the other settings stay as they are.
        CoreRuntime.prefs().put(org.json.JSONObject().put("vpnOnly", on).toString(), System.currentTimeMillis())
    }

    private fun vpnActive(): Boolean {
        val c = ctx ?: return false
        return try {
            val cm = c.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        } catch (_: Exception) { false }
    }

    /** Message when VPN-only is on and no VPN is up; null when the request may go out. */
    private fun vpnBlock(): String? {
        reloadVpnPref()
        return if (vpnOnly && !vpnActive()) VPN_MSG else null
    }

    private const val VPN_MSG = "VPN-only is on and no VPN is active; nothing was sent."

    fun fitOf(bytes: Long): String = HfHub.fit(bytes, ramBytes)

    fun saveToken(t: String): Boolean {
        val ok = tokens?.put(t) == true
        hasToken = tokens?.has() == true
        return ok
    }

    fun search(q: String) {
        vpnBlock()?.let { message = it; return }
        busy = true; message = null; repo = null; files.clear()
        io.execute {
            try {
                val r = HfHub.search(q, tokens?.get() ?: "", 30)
                main.post { repos.clear(); repos.addAll(r); busy = false }
            } catch (e: Exception) {
                main.post { busy = false; message = "Hugging Face: ${e.message}" }
            }
        }
    }

    fun openRepo(id: String) {
        vpnBlock()?.let { message = it; return }
        busy = true; message = null
        io.execute {
            try {
                val f = HfHub.files(id, tokens?.get() ?: "", ramBytes)
                main.post { repo = id; files.clear(); files.addAll(f); busy = false }
            } catch (e: Exception) {
                main.post { busy = false; message = "Hugging Face: ${e.message}" }
            }
        }
    }

    fun closeRepo() { repo = null; files.clear() }

    fun downloaded(f: HfHub.GgufFile): Boolean = HfHub.complete(CoreRuntime.library().root(), f)

    fun partialBytes(f: HfHub.GgufFile): Long =
        if (downloaded(f)) 0L else HfHub.partialBytes(CoreRuntime.library().root(), f)

    fun download(f: HfHub.GgufFile) {
        if (dlKey != null) return
        vpnBlock()?.let { message = it; return }
        val key = f.repo + "/" + f.path
        dlKey = key; dlDone = partialBytes(f); dlTotal = f.bytes; dlPhase = "download"; message = null
        cancel.set(false)
        dlIo.execute {
            try {
                val token = tokens?.get() ?: ""
                HfHub.checkSizes(f, token)
                HfHub.download(CoreRuntime.library().root(), f, token, cancel) { done, total, phase ->
                    main.post { dlDone = done; dlTotal = total; dlPhase = phase }
                }
                CoreRuntime.reloadModels()
                CoreRuntime.appendLog("Meridian Core", ElevatedAction.LOAD_MODEL)
                main.post { dlKey = null; message = null; val cur = files.toList(); files.clear(); files.addAll(cur) }
            } catch (e: Exception) {
                main.post { dlKey = null; message = e.message ?: "Download failed" }
            }
        }
    }

    fun pause() { cancel.set(true) }

    /** Opens a huggingface.co page in the browser (any other host is refused). */
    fun open(url: String?) {
        val c = ctx ?: return
        val target = if (url.isNullOrEmpty()) HfHub.BROWSE_URL else url
        if (!target.startsWith(HfHub.BASE + "/")) return
        try {
            c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) { message = "No browser found." }
    }

    /** The default small model, as a verified Hugging Face file. */
    val recommended: HfHub.GgufFile = HfHub.GgufFile(
        "Qwen/Qwen2.5-1.5B-Instruct-GGUF", "qwen2.5-1.5b-instruct-q4_k_m.gguf", 1_117_320_736L,
        "6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e"
    )
}
