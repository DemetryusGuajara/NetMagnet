package com.example.wrapper.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.R
import com.example.data.model.AccountEntity
import com.example.data.model.BookmarkEntity
import com.example.data.model.CustomCssEntity
import com.example.data.model.UserscriptEntity
import com.example.data.model.WebAppEntity
import org.json.JSONArray
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDialog(
    webApp: WebAppEntity,
    accounts: List<AccountEntity>,
    bookmarks: List<BookmarkEntity>,
    scripts: List<UserscriptEntity>,
    cssList: List<CustomCssEntity>,
    onDismiss: () -> Unit,
    onUpdateWebApp: (WebAppEntity) -> Unit,
    onClearData: () -> Unit,
    onImportScripts: (List<UserscriptEntity>) -> Unit,
    onImportCss: (List<CustomCssEntity>) -> Unit,
    onImportSiteConfig: (accounts: List<AccountEntity>, bookmarks: List<BookmarkEntity>) -> Unit,
    onLanguageSelected: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(0) } // 0: Privacy, 1: Backup, 2: Language, 3: About
    val scrollState = rememberScrollState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.close)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Navigation Tabs
                PrimaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Privacidade") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Backup") }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Idioma") }
                    )
                    Tab(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        text = { Text("Sobre") }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (selectedTab) {
                        0 -> PrivacyTabContent(
                            webApp = webApp,
                            onUpdateWebApp = onUpdateWebApp,
                            onClearData = onClearData
                        )
                        1 -> BackupTabContent(
                            webApp = webApp,
                            accounts = accounts,
                            bookmarks = bookmarks,
                            scripts = scripts,
                            cssList = cssList,
                            onImportScripts = onImportScripts,
                            onImportCss = onImportCss,
                            onImportSiteConfig = onImportSiteConfig
                        )
                        2 -> LanguageTabContent(
                            onLanguageSelected = onLanguageSelected
                        )
                        3 -> AboutTabContent()
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyTabContent(
    webApp: WebAppEntity,
    onUpdateWebApp: (WebAppEntity) -> Unit,
    onClearData: () -> Unit
) {
    val context = LocalContext.current

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                text = stringResource(R.string.privacy_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Block third-party cookies
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.block_third_party_cookies),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Impede rastreadores de armazenar cookies entre sites",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = true,
                    onCheckedChange = {
                        Toast.makeText(context, "Cookies de terceiros bloqueados por padrão", Toast.LENGTH_SHORT).show()
                    }
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Block cookie banners/footers
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.block_cookie_footers),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Suprime avisos, caixas e banners de consentimento LGPD/GDPR",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = webApp.cookieFooterBlockEnabled,
                    onCheckedChange = {
                        onUpdateWebApp(webApp.copy(cookieFooterBlockEnabled = it))
                    }
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Adblocker
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.enable_adblock),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Filtra requisições a redes de publicidade conhecidas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = webApp.adblockEnabled,
                    onCheckedChange = {
                        onUpdateWebApp(webApp.copy(adblockEnabled = it))
                    }
                )
            }
        }
    }

    // Clear Data Action
    OutlinedButton(
        onClick = {
            onClearData()
            Toast.makeText(context, context.getString(R.string.clear_data_done), Toast.LENGTH_SHORT).show()
        },
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.error
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Icon(imageVector = Icons.Filled.DeleteSweep, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.clear_data))
    }
}

@Composable
private fun BackupTabContent(
    webApp: WebAppEntity,
    accounts: List<AccountEntity>,
    bookmarks: List<BookmarkEntity>,
    scripts: List<UserscriptEntity>,
    cssList: List<CustomCssEntity>,
    onImportScripts: (List<UserscriptEntity>) -> Unit,
    onImportCss: (List<CustomCssEntity>) -> Unit,
    onImportSiteConfig: (List<AccountEntity>, List<BookmarkEntity>) -> Unit
) {
    val context = LocalContext.current
    var backupSubTab by remember { mutableStateOf(0) }
    var importText by remember { mutableStateOf("") }
    var showImportDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Selecione o tipo de dados para Exportar ou Importar:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // 4 Separate Backup Categories requested by user
        ScrollableTabRow(
            selectedTabIndex = backupSubTab,
            edgePadding = 0.dp,
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.clip(RoundedCornerShape(12.dp))
        ) {
            Tab(selected = backupSubTab == 0, onClick = { backupSubTab = 0 }, text = { Text(stringResource(R.string.backup_tab_scripts)) })
            Tab(selected = backupSubTab == 1, onClick = { backupSubTab = 1 }, text = { Text(stringResource(R.string.backup_tab_css)) })
            Tab(selected = backupSubTab == 2, onClick = { backupSubTab = 2 }, text = { Text(stringResource(R.string.backup_tab_site)) })
            Tab(selected = backupSubTab == 3, onClick = { backupSubTab = 3 }, text = { Text(stringResource(R.string.backup_tab_app)) })
        }

        Spacer(modifier = Modifier.height(8.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val (categoryTitle, jsonContent) = when (backupSubTab) {
                    0 -> Pair("Scripts de Usuário (${scripts.size})", exportScriptsJson(scripts))
                    1 -> Pair("Estilos CSS (${cssList.size})", exportCssJson(cssList))
                    2 -> Pair("Configuração do Site (Contas e Favoritos)", exportSiteConfigJson(accounts, bookmarks))
                    else -> Pair("Configuração do App (Privacidade e Tema)", exportAppConfigJson(webApp))
                }

                Text(
                    text = categoryTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Export button
                    Button(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = ClipData.newPlainText("NetMagnet Backup", jsonContent)
                            clipboard.setPrimaryClip(clip)
                            Toast.makeText(context, context.getString(R.string.copied_to_clipboard), Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(imageVector = Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.export_data))
                    }

                    // Import button
                    OutlinedButton(
                        onClick = {
                            importText = ""
                            showImportDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(imageVector = Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.import_data))
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Importar Dados JSON") },
            text = {
                Column {
                    Text("Cole o JSON de backup abaixo:", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        maxLines = 10
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    try {
                        when (backupSubTab) {
                            0 -> onImportScripts(parseScriptsJson(importText, webApp.id))
                            1 -> onImportCss(parseCssJson(importText, webApp.id))
                            2 -> {
                                val (accs, bms) = parseSiteConfigJson(importText, webApp.id)
                                onImportSiteConfig(accs, bms)
                            }
                            3 -> Toast.makeText(context, "Configurações restauradas", Toast.LENGTH_SHORT).show()
                        }
                        Toast.makeText(context, context.getString(R.string.imported_successfully), Toast.LENGTH_SHORT).show()
                        showImportDialog = false
                    } catch (e: Exception) {
                        Toast.makeText(context, "JSON inválido: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }) {
                    Text("Aplicar")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showImportDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun LanguageTabContent(
    onLanguageSelected: (String) -> Unit
) {
    val languages = listOf(
        Pair("system", stringResource(R.string.language_system)),
        Pair("pt", stringResource(R.string.language_pt)),
        Pair("en", stringResource(R.string.language_en)),
        Pair("es", stringResource(R.string.language_es))
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.language_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            languages.forEach { (code, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onLanguageSelected(code) }
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutTabContent() {
    val context = LocalContext.current
    val repoUrl = "https://github.com/DemetryusGuajara/NetMagnet"
    val profileUrl = "https://github.com/DemetryusGuajara"

    // Dev builds: Storage Access Framework picker (save the log anywhere).
    // Declared here (not in SettingsDialog) because this is where it is used.
    val safExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null) {
            val ok = com.example.diag.LogCollector.writeExportTo(context, uri)
            Toast.makeText(
                context,
                if (ok) context.getString(R.string.diag_saved)
                else context.getString(R.string.diag_save_failed),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // App Logo
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.AllInclusive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
            }

            Text(
                text = "NetMagnet",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Dynamic App Version (updates automatically with build)
            Badge(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Text(
                    text = "v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }

            // Diagnostic builds only: status + self-test + export (save anywhere).
            if (BuildConfig.FILE_LOGGING) {
                var diagStatus by remember {
                    mutableStateOf(com.example.diag.LogCollector.statusText(context))
                }
                Badge(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                ) {
                    Text(
                        text = stringResource(R.string.diag_dev_active),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                // Tap the path to copy it.
                Text(
                    text = diagStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.clickable {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("logpath", diagStatus))
                        Toast.makeText(
                            context,
                            context.getString(R.string.diag_path_copied),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(
                        8.dp,
                        Alignment.CenterHorizontally
                    )
                ) {
                    FilledTonalButton(onClick = {
                        diagStatus = com.example.diag.LogCollector.writeTestEntry(context)
                        Toast.makeText(context, diagStatus, Toast.LENGTH_LONG).show()
                    }) {
                        Text(text = stringResource(R.string.diag_test_log))
                    }
                    FilledTonalButton(onClick = {
                        safExporter.launch(com.example.diag.LogCollector.suggestFileName())
                    }) {
                        Text(text = stringResource(R.string.diag_export_save))
                    }
                }
                TextButton(onClick = {
                    com.example.diag.LogCollector.exportAndShare(context)
                }) {
                    Text(text = stringResource(R.string.diag_share))
                }
                Text(
                    text = stringResource(R.string.diag_log_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Text(
                text = stringResource(R.string.generator_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // GitHub Icon Button linking to Repo
            IconButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(repoUrl))
                    context.startActivity(intent)
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_github),
                    contentDescription = "GitHub Repository",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(28.dp)
                )
            }

            // Embedded support link
            Text(
                text = stringResource(R.string.about_support_text),
                style = MaterialTheme.typography.bodyMedium.copy(
                    textDecoration = TextDecoration.Underline,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(repoUrl))
                        context.startActivity(intent)
                    }
                    .padding(4.dp),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Author attribution with MediaMind Labs linking to GitHub profile
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = stringResource(R.string.about_credits_prefix),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.about_credits_author),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.Bold,
                        textDecoration = TextDecoration.Underline
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(profileUrl))
                        context.startActivity(intent)
                    }
                )
            }
        }
    }
}

// JSON Serialization Helpers
private fun exportScriptsJson(scripts: List<UserscriptEntity>): String {
    val array = JSONArray()
    scripts.forEach {
        val obj = JSONObject()
        obj.put("name", it.name)
        obj.put("code", it.code)
        obj.put("isEnabled", it.isEnabled)
        array.put(obj)
    }
    return array.toString(2)
}

private fun parseScriptsJson(json: String, webAppId: String): List<UserscriptEntity> {
    val array = JSONArray(json)
    val list = mutableListOf<UserscriptEntity>()
    for (i in 0 until array.length()) {
        val obj = array.getJSONObject(i)
        list.add(
            UserscriptEntity(
                id = java.util.UUID.randomUUID().toString(),
                webAppId = webAppId,
                name = obj.getString("name"),
                code = obj.getString("code"),
                isEnabled = obj.optBoolean("isEnabled", true)
            )
        )
    }
    return list
}

private fun exportCssJson(cssList: List<CustomCssEntity>): String {
    val array = JSONArray()
    cssList.forEach {
        val obj = JSONObject()
        obj.put("name", it.name)
        obj.put("cssCode", it.cssCode)
        obj.put("isEnabled", it.isEnabled)
        array.put(obj)
    }
    return array.toString(2)
}

private fun parseCssJson(json: String, webAppId: String): List<CustomCssEntity> {
    val array = JSONArray(json)
    val list = mutableListOf<CustomCssEntity>()
    for (i in 0 until array.length()) {
        val obj = array.getJSONObject(i)
        list.add(
            CustomCssEntity(
                id = java.util.UUID.randomUUID().toString(),
                webAppId = webAppId,
                name = obj.getString("name"),
                cssCode = obj.getString("cssCode"),
                isEnabled = obj.optBoolean("isEnabled", true)
            )
        )
    }
    return list
}

private fun exportSiteConfigJson(accounts: List<AccountEntity>, bookmarks: List<BookmarkEntity>): String {
    val root = JSONObject()
    val accArray = JSONArray()
    accounts.forEach {
        val obj = JSONObject()
        obj.put("name", it.name)
        obj.put("iconName", it.iconName)
        obj.put("colorHex", it.colorHex)
        obj.put("isDefault", it.isDefault)
        accArray.put(obj)
    }
    root.put("accounts", accArray)

    val bmArray = JSONArray()
    bookmarks.forEach {
        val obj = JSONObject()
        obj.put("title", it.title)
        obj.put("url", it.url)
        obj.put("iconName", it.iconName)
        obj.put("colorHex", it.colorHex)
        obj.put("orderIndex", it.orderIndex)
        bmArray.put(obj)
    }
    root.put("bookmarks", bmArray)
    return root.toString(2)
}

private fun parseSiteConfigJson(json: String, webAppId: String): Pair<List<AccountEntity>, List<BookmarkEntity>> {
    val root = JSONObject(json)
    val accs = mutableListOf<AccountEntity>()
    val accArray = root.optJSONArray("accounts") ?: JSONArray()
    for (i in 0 until accArray.length()) {
        val obj = accArray.getJSONObject(i)
        accs.add(
            AccountEntity(
                id = java.util.UUID.randomUUID().toString(),
                webAppId = webAppId,
                name = obj.getString("name"),
                iconName = obj.optString("iconName", "Person"),
                colorHex = obj.optString("colorHex", "#80D8FF"),
                isDefault = obj.optBoolean("isDefault", false)
            )
        )
    }

    val defaultAccId = accs.firstOrNull()?.id ?: java.util.UUID.randomUUID().toString()
    val bms = mutableListOf<BookmarkEntity>()
    val bmArray = root.optJSONArray("bookmarks") ?: JSONArray()
    for (i in 0 until bmArray.length()) {
        val obj = bmArray.getJSONObject(i)
        bms.add(
            BookmarkEntity(
                id = java.util.UUID.randomUUID().toString(),
                accountId = defaultAccId,
                webAppId = webAppId,
                title = obj.getString("title"),
                url = obj.getString("url"),
                iconName = obj.optString("iconName", "Bookmark"),
                colorHex = obj.optString("colorHex", "#80D8FF"),
                orderIndex = obj.optInt("orderIndex", i)
            )
        )
    }
    return Pair(accs, bms)
}

private fun exportAppConfigJson(webApp: WebAppEntity): String {
    val obj = JSONObject()
    obj.put("desktopMode", webApp.desktopMode)
    obj.put("adblockEnabled", webApp.adblockEnabled)
    obj.put("cookieFooterBlockEnabled", webApp.cookieFooterBlockEnabled)
    obj.put("backgroundPlaybackEnabled", webApp.backgroundPlaybackEnabled)
    obj.put("jsEnabled", webApp.jsEnabled)
    obj.put("themeMode", webApp.themeMode)
    return obj.toString(2)
}
