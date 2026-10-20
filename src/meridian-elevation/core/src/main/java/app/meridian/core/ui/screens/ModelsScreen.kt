package app.meridian.core.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.meridian.core.R
import app.meridian.core.bridge.CoreRuntime
import app.meridian.core.bridge.HfController
import com.meridian.core.model.HfHub
import androidx.compose.ui.text.input.PasswordVisualTransformation
import app.meridian.core.state.CoreState
import app.meridian.core.state.ElevatedAction
import app.meridian.core.state.Model
import app.meridian.core.state.RecommendedModel
import app.meridian.core.state.formatSize
import app.meridian.core.ui.components.ConfirmDialog
import app.meridian.core.ui.components.LabeledValue
import app.meridian.core.ui.components.MButton
import app.meridian.core.ui.components.MCard
import app.meridian.core.ui.components.ToggleRow
import java.util.concurrent.Executors

@Composable
fun ModelsScreen() {
    LaunchedEffect(Unit) { HfController.reloadVpnPref() }
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var toDelete by remember { mutableStateOf<Model?>(null) }
    var confirmDownload by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var downloadError by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    var hfQuery by rememberSaveable { mutableStateOf("") }
    var hfToken by remember { mutableStateOf("") }
    var hfConfirm by remember { mutableStateOf<HfHub.GgufFile?>(null) }
    val shown = CoreState.models.filter { it.name.contains(query, ignoreCase = true) }
    val hasRecommended = CoreState.models.any {
        it.id.contains("qwen2") || it.name.contains("Qwen2.5 1.5B", ignoreCase = true)
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        importing = true
        Executors.newSingleThreadExecutor().execute {
            try {
                val name = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')
                    ?: "import.gguf"
                val fileName = if (name.endsWith(".gguf", true)) name else "$name.gguf"
                context.contentResolver.openInputStream(uri)?.use { input ->
                    CoreRuntime.library().importStream(input, fileName)
                }
                CoreRuntime.reloadModels()
                CoreRuntime.appendLog("Meridian Core", ElevatedAction.LOAD_MODEL)
            } catch (e: Exception) {
                downloadError = e.message
            } finally {
                importing = false
            }
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text(stringResource(R.string.models_title), style = MaterialTheme.typography.titleLarge) }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.models_search)) }
            )
        }
        item {
            MButton(
                stringResource(R.string.models_add_storage),
                onClick = { picker.launch(arrayOf("*/*")) },
                primary = false,
                enabled = !importing && downloadProgress == null
            )
        }
        if (!hasRecommended) {
            item {
                MButton(
                    stringResource(R.string.models_download_recommended),
                    onClick = { hfConfirm = HfController.recommended },
                    enabled = HfController.dlKey == null
                )
            }
        }
        item { Text(stringResource(R.string.hf_title), style = MaterialTheme.typography.titleMedium) }
        item {
            Text(
                stringResource(R.string.hf_lead, formatSize(HfController.ramBytes)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            OutlinedTextField(
                value = hfQuery,
                onValueChange = { hfQuery = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.hf_search_hint)) }
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MButton(
                    if (HfController.busy) stringResource(R.string.hf_searching) else stringResource(R.string.hf_search),
                    onClick = { HfController.search(hfQuery) },
                    modifier = Modifier.weight(1f),
                    enabled = !HfController.busy
                )
                MButton(
                    stringResource(R.string.hf_open_site),
                    onClick = { HfController.open(null) },
                    modifier = Modifier.weight(1f),
                    primary = false
                )
            }
        }
        item {
            MCard {
                ToggleRow(
                    title = stringResource(R.string.hf_vpn_only),
                    desc = stringResource(R.string.hf_vpn_only_desc),
                    checked = HfController.vpnOnly,
                    onChange = { HfController.changeVpnOnly(it) }
                )
            }
        }
        HfController.message?.let { m -> item { Text(m, color = MaterialTheme.colorScheme.error) } }
        HfController.dlKey?.let { key ->
            item {
                val total = HfController.dlTotal
                val frac = if (total > 0) (HfController.dlDone.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                MCard {
                    Text(
                        if (HfController.dlPhase == "verify") stringResource(R.string.hf_verifying) else stringResource(R.string.models_downloading),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(key, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    Text("${formatSize(HfController.dlDone)} / ${formatSize(total)}", style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { HfController.pause() }, modifier = Modifier.align(Alignment.End)) {
                        Text(stringResource(R.string.hf_pause))
                    }
                }
            }
        }
        val hfRepo = HfController.repo
        if (hfRepo != null) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { HfController.closeRepo() }) { Text(stringResource(R.string.btn_back)) }
                    Spacer(Modifier.width(8.dp))
                    Text(hfRepo, style = MaterialTheme.typography.titleSmall)
                }
            }
            if (HfController.files.isEmpty()) item { Text(stringResource(R.string.hf_no_files)) }
            items(HfController.files.toList(), key = { "f:" + it.repo + "/" + it.path }) { f ->
                HfFileCard(f, onGet = { hfConfirm = f })
            }
        } else {
            items(HfController.repos.toList(), key = { "r:" + it.id }) { r ->
                MCard {
                    Text(r.id, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.hf_repo_stats, r.downloads, r.likes) +
                            if (r.gated) " · " + stringResource(R.string.hf_gated) else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (r.gated) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MButton(stringResource(R.string.hf_show_files), onClick = { HfController.openRepo(r.id) },
                            modifier = Modifier.weight(1f), primary = false, enabled = !HfController.busy)
                        MButton(stringResource(R.string.hf_open_model), onClick = { HfController.open(r.pageUrl()) },
                            modifier = Modifier.weight(1f), primary = false)
                    }
                }
            }
        }
        item {
            Text(stringResource(R.string.hf_browser_import), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            MCard {
                Text(stringResource(R.string.hf_token_title), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(if (HfController.hasToken) R.string.hf_token_saved else R.string.hf_token_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = hfToken,
                    onValueChange = { hfToken = it },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("hf_…") }
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MButton(stringResource(R.string.hf_token_save), onClick = { HfController.saveToken(hfToken); hfToken = "" },
                        modifier = Modifier.weight(1f), primary = false, enabled = hfToken.isNotBlank())
                    if (HfController.hasToken) {
                        MButton(stringResource(R.string.hf_token_remove), onClick = { HfController.saveToken("") },
                            modifier = Modifier.weight(1f), primary = false)
                    }
                }
            }
        }
        item { Text(stringResource(R.string.hf_library), style = MaterialTheme.typography.titleMedium) }
        downloadProgress?.let { (got, total) ->
            item {
                val frac = if (total > 0) (got.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                MCard {
                    Text(stringResource(R.string.models_downloading), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (total > 0) "${formatSize(got)} / ${formatSize(total)}" else formatSize(got),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        downloadError?.let { err ->
            item { Text(err, color = MaterialTheme.colorScheme.error) }
        }
        if (shown.isEmpty() && downloadProgress == null) {
            item { Text(stringResource(R.string.models_empty), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(shown, key = { it.id }) { model ->
            ModelCard(model = model, onDelete = { toDelete = model })
        }
    }

    if (confirmDownload) {
        ConfirmDialog(
            title = stringResource(R.string.models_download_confirm_title),
            body = stringResource(
                R.string.models_download_confirm_body,
                RecommendedModel.name,
                formatSize(RecommendedModel.sizeBytes)
            ),
            confirmText = stringResource(R.string.btn_download),
            onConfirm = {
                confirmDownload = false
                downloadError = null
                downloadProgress = 0L to RecommendedModel.sizeBytes
                CoreRuntime.downloader().download(
                    CoreRuntime.RECOMMENDED_URL,
                    CoreRuntime.RECOMMENDED_FILE,
                    object : com.meridian.core.bridge.ModelDownloader.Callback {
                        override fun onProgress(downloaded: Long, total: Long) {
                            downloadProgress = downloaded to (if (total > 0) total else RecommendedModel.sizeBytes)
                        }
                        override fun onDone(info: com.meridian.core.model.ModelLibrary.ModelInfo) {
                            downloadProgress = null
                            CoreRuntime.reloadModels()
                            CoreRuntime.appendLog("Meridian Core", ElevatedAction.LOAD_MODEL)
                        }
                        override fun onError(message: String) {
                            downloadProgress = null
                            downloadError = message
                        }
                    }
                )
            },
            onDismiss = { confirmDownload = false }
        )
    }

    hfConfirm?.let { f ->
        val fit = HfController.fitOf(f.bytes)
        val warn = when (fit) {
            HfHub.TOO_BIG -> "\n\n" + stringResource(R.string.hf_warn_too_big)
            HfHub.TIGHT -> "\n\n" + stringResource(R.string.hf_warn_tight)
            else -> ""
        }
        ConfirmDialog(
            title = stringResource(R.string.hf_confirm_title),
            body = stringResource(R.string.hf_confirm_body, f.fileName(), formatSize(f.bytes), f.repo) + warn,
            confirmText = stringResource(if (fit == HfHub.TOO_BIG) R.string.hf_download_anyway else R.string.btn_download),
            onConfirm = { hfConfirm = null; HfController.download(f) },
            onDismiss = { hfConfirm = null }
        )
    }

    toDelete?.let { model ->
        ConfirmDialog(
            title = stringResource(R.string.models_delete_title),
            body = stringResource(R.string.models_delete_body),
            confirmText = stringResource(R.string.btn_delete),
            onConfirm = {
                CoreRuntime.library().deleteById(model.id)
                CoreRuntime.reloadModels()
                toDelete = null
            },
            onDismiss = { toDelete = null }
        )
    }
}

@Composable
private fun ModelCard(model: Model, onDelete: () -> Unit) {
    MCard {
        Text(model.name, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        LabeledValue(stringResource(R.string.models_size), formatSize(model.sizeBytes))
        LabeledValue(stringResource(R.string.models_quant), model.quant)
        LabeledValue(
            stringResource(R.string.models_used_by),
            if (model.usedBy.isEmpty()) stringResource(R.string.models_unused) else model.usedBy.joinToString()
        )
        Spacer(Modifier.height(4.dp))
        TextButton(onClick = onDelete, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(R.string.btn_delete), color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun HfFileCard(f: HfHub.GgufFile, onGet: () -> Unit) {
    val have = HfController.downloaded(f)
    val part = HfController.partialBytes(f)
    MCard {
        Text(f.fileName(), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp))
        LabeledValue(stringResource(R.string.models_size), formatSize(f.bytes))
        LabeledValue(stringResource(R.string.models_quant), f.quant)
        val (label, bad) = when (f.fit) {
            HfHub.FITS -> stringResource(R.string.hf_fit_fits) to false
            HfHub.TIGHT -> stringResource(R.string.hf_fit_tight) to false
            else -> stringResource(R.string.hf_fit_too_big) to true
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.hf_fit), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(label, style = MaterialTheme.typography.bodyMedium,
                color = if (bad) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
        }
        if (f.split) Text(stringResource(R.string.hf_split, f.parts), style = MaterialTheme.typography.bodySmall)
        if (f.recommended) Text(stringResource(R.string.hf_best), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        if (part > 0 && !have) Text(stringResource(R.string.hf_partial, formatSize(part)), style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                have -> Text(stringResource(R.string.hf_in_library), modifier = Modifier.weight(1f).align(Alignment.CenterVertically),
                    color = MaterialTheme.colorScheme.primary)
                else -> MButton(
                    stringResource(if (part > 0) R.string.hf_resume else R.string.btn_download) + " · " + formatSize(f.bytes),
                    onClick = onGet, modifier = Modifier.weight(1f), primary = f.recommended,
                    enabled = HfController.dlKey == null
                )
            }
            MButton(stringResource(R.string.hf_open_model), onClick = { HfController.open(f.pageUrl()) },
                modifier = Modifier.weight(1f), primary = false)
        }
    }
}
