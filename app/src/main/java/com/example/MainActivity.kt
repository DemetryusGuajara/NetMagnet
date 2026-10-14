package com.example

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.example.data.model.AccountEntity
import com.example.data.model.WebAppEntity
import com.example.generator.apk.ApkGenerator
import com.example.ui.crop.CropDialog
import com.example.ui.dialogs.IconPickerDialog
import com.example.ui.icons.IconCatalog
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.NetMagnetTheme
import com.example.wrapper.WrapperActivity
import com.example.wrapper.components.SettingsDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.util.UUID

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = (application as NetMagnetApp).database
        val dao = db.webAppDao()

        setContent {
            var themeMode by remember { mutableStateOf(AppThemeMode.SYSTEM) }

            // Dev builds: if the previous run crashed, offer export right away.
            val pendingCrash = remember {
                if (BuildConfig.FILE_LOGGING) {
                    com.example.diag.LogCollector.install(application as NetMagnetApp)
                    com.example.diag.LogCollector.lastCrashReport()
                } else null
            }
            var showCrashDialog by remember { mutableStateOf(pendingCrash != null) }

            NetMagnetTheme(themeMode = themeMode) {
                GeneratorScreen(
                    onThemeChange = { themeMode = it },
                    onLaunchWebApp = { app ->
                        val intent = Intent(this, WrapperActivity::class.java).apply {
                            action = Intent.ACTION_VIEW
                            data = Uri.parse("netmagnet://webapp/${app.id}")
                            putExtra(WrapperActivity.EXTRA_APP_ID, app.id)
                            putExtra(WrapperActivity.EXTRA_INITIAL_URL, app.url)
                            putExtra(WrapperActivity.EXTRA_INITIAL_NAME, app.name)
                            // Crucial for split-screen and separate task card in Android Recents!
                            addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                        }
                        startActivity(intent)
                    }
                )
                if (showCrashDialog && pendingCrash != null) {
                    AlertDialog(
                        onDismissRequest = { showCrashDialog = false },
                        icon = {
                            Icon(
                                imageVector = Icons.Filled.BugReport,
                                contentDescription = null
                            )
                        },
                        title = { Text(stringResource(R.string.diag_crash_title)) },
                        text = {
                            Text(
                                stringResource(
                                    R.string.diag_crash_text,
                                    pendingCrash.name
                                )
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                showCrashDialog = false
                                com.example.diag.LogCollector.exportAndShare(
                                    this@MainActivity
                                )
                            }) { Text(stringResource(R.string.diag_export_now)) }
                        },
                        dismissButton = {
                            TextButton(onClick = { showCrashDialog = false }) {
                                Text(stringResource(R.string.diag_later))
                            }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeneratorScreen(
    onThemeChange: (AppThemeMode) -> Unit,
    onLaunchWebApp: (WebAppEntity) -> Unit
) {
    val context = LocalContext.current
    val dao = (context.applicationContext as NetMagnetApp).database.webAppDao()
    val scope = rememberCoroutineScope()

    val savedApps by dao.getAllWebApps().collectAsState(initial = emptyList())

    var urlInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }

    // Icon state
    var selectedIconFile by remember { mutableStateOf<File?>(null) }
    var selectedVectorName by remember { mutableStateOf("Public") }
    var selectedColorHex by remember { mutableStateOf("#80D8FF") }
    var isCustomFileIcon by remember { mutableStateOf(false) }

    // Dialogs & Pickers
    var showCropDialogForUri by remember { mutableStateOf<Uri?>(null) }
    var showIconCatalogDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var appToDelete by remember { mutableStateOf<WebAppEntity?>(null) }
    var appToEdit by remember { mutableStateOf<WebAppEntity?>(null) }
    var buildProgressMessage by remember { mutableStateOf<String?>(null) }

    // SAF: "save the .apk wherever the user wants"
    var pendingApkExport by remember { mutableStateOf<File?>(null) }
    val downloadApkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri: Uri? ->
        val apk = pendingApkExport
        if (uri != null && apk != null) {
            val ok = ApkGenerator.exportApkTo(context, apk, uri)
            Toast.makeText(
                context,
                if (ok) "APK salvo" else "Falha ao salvar o APK",
                Toast.LENGTH_LONG
            ).show()
        }
        pendingApkExport = null
    }

    // Image picker from Gallery/Storage/SD Card (preserves wide browsing capability)
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            showCropDialogForUri = uri
        }
    }

    // Auto-parse the site favicon as the URL is typed (and re-parses on every
    // insertion/removal). Stops as soon as the user picks a custom icon.
    LaunchedEffect(urlInput) {
        val trimmed = urlInput.trim()
        val looksComplete = trimmed.contains(".") && trimmed.length > 4 &&
            !trimmed.endsWith(".") && trimmed.count { it == '.' } >= 1
        if (!looksComplete) return@LaunchedEffect
        kotlinx.coroutines.delay(600) // debounce while typing
        fetchAndSetFavicon(context, trimmed) { file ->
            // Only auto-apply while the user has not chosen something else.
            if (!isCustomFileIcon) {
                selectedIconFile = file
                isCustomFileIcon = true
                Toast.makeText(context, "Ícone do site carregado", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Official app launcher icon (replaces the generic icon)
                        Image(
                            painter = painterResource(id = R.mipmap.ic_launcher),
                            contentDescription = "NetMagnet",
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "NetMagnet",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    IconButton(onClick = { showSettingsDialog = true }) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.settings_title),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // WebApp Creator Form Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.new_app_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        // URL input
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = {
                                // Hard guard: never let a space survive, even if the
                                // keyboard injects one after a typed ".".
                                urlInput = it.filter { c -> !c.isWhitespace() }
                                if (nameInput.isBlank() && it.contains(".")) {
                                    val guessed = it.replace("https://", "")
                                        .replace("http://", "")
                                        .substringBefore("/")
                                        .substringBefore(".")
                                        .replaceFirstChar { c -> c.uppercase() }
                                    if (guessed.isNotBlank()) nameInput = guessed
                                }
                            },
                            label = { Text(stringResource(R.string.url_input_label)) },
                            placeholder = { Text(stringResource(R.string.url_input_placeholder)) },
                            leadingIcon = {
                                Icon(imageVector = Icons.Filled.Link, contentDescription = null)
                            },
                            trailingIcon = {
                                if (urlInput.isNotBlank()) {
                                    IconButton(onClick = { urlInput = "" }) {
                                        Icon(imageVector = Icons.Filled.Clear, contentDescription = "Limpar")
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(
                                // Android keyboards only offer the auto-space after
                                // "." when autocorrect/capitalization is on: lock them.
                                autoCorrectEnabled = false,
                                capitalization = KeyboardCapitalization.None,
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Done
                            )
                        )

                        // App Name input
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text(stringResource(R.string.app_name_label)) },
                            placeholder = { Text(stringResource(R.string.app_name_placeholder)) },
                            leadingIcon = {
                                Icon(imageVector = Icons.Filled.Badge, contentDescription = null)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )

                        // Icon Selection Section
                        Text(
                            text = stringResource(R.string.choose_icon_label),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Icon Preview Box
                            val activeColor = IconCatalog.hexToColor(selectedColorHex)
                            val activeVector = IconCatalog.getVector(selectedVectorName)

                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isCustomFileIcon) Color.Transparent
                                        else activeColor.copy(alpha = 0.25f)
                                    )
                                    .border(
                                        2.dp,
                                        if (isCustomFileIcon) MaterialTheme.colorScheme.primary else activeColor,
                                        RoundedCornerShape(16.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isCustomFileIcon && selectedIconFile != null && selectedIconFile!!.exists()) {
                                    val bmp = remember(selectedIconFile) {
                                        BitmapFactory.decodeFile(selectedIconFile!!.absolutePath)
                                    }
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Custom Icon",
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = activeVector,
                                        contentDescription = "Vector Icon",
                                        tint = activeColor,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            // Icon Options Buttons
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { imagePickerLauncher.launch("image/*") },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(imageVector = Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.pick_from_gallery), fontSize = 12.sp)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { showIconCatalogDialog = true },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Icon(imageVector = Icons.Filled.Palette, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(stringResource(R.string.pick_from_pack), fontSize = 11.sp, maxLines = 1)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            if (urlInput.isNotBlank()) {
                                                scope.launch {
                                                    fetchAndSetFavicon(context, urlInput) { file ->
                                                        selectedIconFile = file
                                                        isCustomFileIcon = true
                                                        Toast.makeText(context, "Favicon obtido com sucesso!", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            } else {
                                                Toast.makeText(context, "Digite a URL primeiro", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Icon(imageVector = Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(stringResource(R.string.fetch_favicon), fontSize = 11.sp, maxLines = 1)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Export Standalone APK Button (only option now)
                        Button(
                            onClick = {
                                if (urlInput.isBlank()) {
                                    Toast.makeText(context, "Por favor insira a URL do site", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                val formattedUrl = if (!urlInput.startsWith("http://") && !urlInput.startsWith("https://")) {
                                    "https://$urlInput"
                                } else urlInput

                                val finalName = if (nameInput.isBlank()) "WebApp" else nameInput
                                val newAppId = UUID.randomUUID().toString()

                                val iconBitmap = getOrGenerateIconBitmap(
                                    context = context,
                                    iconFile = selectedIconFile,
                                    vectorName = selectedVectorName,
                                    colorHex = selectedColorHex,
                                    isCustom = isCustomFileIcon
                                )

                                val tempEntity = WebAppEntity(
                                    id = newAppId,
                                    name = finalName,
                                    url = formattedUrl,
                                    iconVectorName = selectedVectorName,
                                    iconColorHex = selectedColorHex,
                                    isCustomFileIcon = isCustomFileIcon
                                )

                                scope.launch {
                                    buildProgressMessage = "Gerando APK assinado..."
                                    val scripts =
                                        dao.getUserscriptsForWebApp(tempEntity.id).first()
                                    val css = dao.getCustomCssForWebApp(tempEntity.id).first()
                                    val result = withContext(Dispatchers.IO) {
                                        ApkGenerator.buildApk(
                                            context, tempEntity, iconBitmap, finalName,
                                            scripts, css
                                        ) { step -> buildProgressMessage = step }
                                    }
                                    buildProgressMessage = null

                                    result.onSuccess { apkFile ->
                                        // Persist the app no matter what the user answers
                                        // to the Android installer (install OR cancel).
                                        dao.insertWebApp(tempEntity)
                                        Toast.makeText(
                                            context,
                                            "App salvo: ${apkFile.name}",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        ApkGenerator.installApk(context, apkFile)
                                        urlInput = ""
                                        nameInput = ""
                                    }.onFailure { err ->
                                        Toast.makeText(
                                            context,
                                            "Erro na geração: ${err.message}",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(imageVector = Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.export_apk_button))
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }

            // Saved WebApps Section Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.my_apps_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Badge(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ) {
                        Text("${savedApps.size}")
                    }
                }
            }

            // Empty state: the list only receives apps after a generated APK.
            } else {
                items(savedApps) { app ->
                    SavedAppItemCard(
                        app = app,
                        onOpen = { onLaunchWebApp(app) },
                        onDownloadApk = {
                            val apk = ApkGenerator.findGeneratedApk(context, app)
                            if (apk == null) {
                                Toast.makeText(context, "APK ainda não gerado", Toast.LENGTH_SHORT).show()
                            } else {
                                downloadApkLauncher.launch("${app.name}.apk")
                                pendingApkExport = apk
                            }
                        },
                        onReinstall = {
                            val apk = ApkGenerator.findGeneratedApk(context, app)
                            if (apk == null) {
                                Toast.makeText(context, "APK ainda não gerado", Toast.LENGTH_SHORT).show()
                            } else {
                                ApkGenerator.installApk(context, apk)
                            }
                        },
                        onReconfigure = { appToEdit = app },
                        onDelete = { appToDelete = app }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }

    // Modal Crop Dialog (1:1 with 50% dark overlay, original aspect ratio, clamped pinch/zoom)
    showCropDialogForUri?.let { uri ->
        CropDialog(
            imageUri = uri,
            onDismiss = { showCropDialogForUri = null },
            onCropSuccess = { file ->
                selectedIconFile = file
                isCustomFileIcon = true
                showCropDialogForUri = null
            }
        )
    }

    // Modal Icon Catalog (50+ minimalist filled monochromatic icons and 12 pastel colors)
    if (showIconCatalogDialog) {
        IconPickerDialog(
            initialIconName = selectedVectorName,
            initialColorHex = selectedColorHex,
            onDismiss = { showIconCatalogDialog = false },
            onSelect = { vecName, colorHex ->
                selectedVectorName = vecName
                selectedColorHex = colorHex
                isCustomFileIcon = false
                showIconCatalogDialog = false
            }
        )
    }

    // Settings Modal
    if (showSettingsDialog) {
        val dummyApp = WebAppEntity(id = "global", name = "NetMagnet", url = "")
        SettingsDialog(
            webApp = dummyApp,
            accounts = emptyList(),
            bookmarks = emptyList(),
            scripts = emptyList(),
            cssList = emptyList(),
            onDismiss = { showSettingsDialog = false },
            onUpdateWebApp = {},
            onClearData = {},
            onImportScripts = {},
            onImportCss = {},
            onImportSiteConfig = { _, _ -> },
            onLanguageSelected = { lang ->
                Toast.makeText(context, "Idioma: $lang", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Build Progress Dialog
    buildProgressMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Gerando APK") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(msg)
                }
            },
            confirmButton = {}
        )
    }

    // Delete confirmation: removes the internal .apk + the record only.
    // It NEVER uninstalls anything from the system (that is the user's job).
    appToDelete?.let { app ->
        AlertDialog(
            onDismissRequest = { appToDelete = null },
            title = { Text("Excluir ${app.name}") },
            text = {
                Text(
                    "Isso apaga o arquivo .apk da pasta interna do NetMagnet e remove " +
                        "o app desta lista, liberando espaço.\n\n" +
                        "O app NÃO será desinstalado do sistema. Se quiser removê-lo " +
                        "do aparelho, desinstale manualmente nas configurações do Android."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            ApkGenerator.findGeneratedApk(context, app)?.delete()
                            dao.deleteWebApp(app)
                            dao.deleteAccountsForWebApp(app.id)
                            appToDelete = null
                            Toast.makeText(
                                context,
                                "Arquivo APK removido (app não desinstalado)",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { appToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Reconfigure (gear): edit name/url/icon, overwrite the .apk, offer install.
    appToEdit?.let { editing ->
        var editUrl by remember(editing.id) { mutableStateOf(editing.url) }
        var editName by remember(editing.id) { mutableStateOf(editing.name) }
        var editVector by remember(editing.id) { mutableStateOf(editing.iconVectorName) }
        var editColor by remember(editing.id) { mutableStateOf(editing.iconColorHex) }
        var editCustomIcon by remember(editing.id) { mutableStateOf(editing.isCustomFileIcon) }
        var editIconFile by remember(editing.id) { mutableStateOf<File?>(null) }
        var showEditCrop by remember { mutableStateOf<Uri?>(null) }
        var showEditCatalog by remember { mutableStateOf(false) }

        val editImagePicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent()
        ) { uri: Uri? -> if (uri != null) showEditCrop = uri }

        AlertDialog(
            onDismissRequest = { appToEdit = null },
            title = { Text("Reconfigurar") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    OutlinedTextField(
                        value = editUrl,
                        onValueChange = { editUrl = it.filter { c -> !c.isWhitespace() } },
                        label = { Text(stringResource(R.string.url_input_label)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(
                            autoCorrectEnabled = false,
                            capitalization = KeyboardCapitalization.None,
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text(stringResource(R.string.app_name_label)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val pvColor = IconCatalog.hexToColor(editColor)
                        val pvVector = IconCatalog.getVector(editVector)
                        if (editCustomIcon && editIconFile != null && editIconFile!!.exists()) {
                            val bmp = remember(editIconFile) {
                                BitmapFactory.decodeFile(editIconFile!!.absolutePath)
                            }
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(pvColor.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = pvVector,
                                    contentDescription = null,
                                    tint = pvColor,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            OutlinedButton(
                                onClick = { editImagePicker.launch("image/*") },
                                shape = RoundedCornerShape(10.dp)
                            ) { Text(stringResource(R.string.pick_from_gallery), fontSize = 12.sp) }
                            OutlinedButton(
                                onClick = { showEditCatalog = true },
                                shape = RoundedCornerShape(10.dp)
                            ) { Text(stringResource(R.string.pick_from_pack), fontSize = 12.sp) }
                            OutlinedButton(
                                onClick = {
                                    if (editUrl.isNotBlank()) {
                                        scope.launch {
                                            fetchAndSetFavicon(context, editUrl) { file ->
                                                editIconFile = file
                                                editCustomIcon = true
                                                Toast.makeText(
                                                    context,
                                                    "Ícone do site aplicado",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) { Text(stringResource(R.string.fetch_favicon), fontSize = 12.sp) }
                        }
                    }
                    Text(
                        text = "Ao salvar, o .apk anterior é substituído no diretório " +
                            "interno e a instalação é oferecida (mesma assinatura = atualização).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val finalUrl = if (!editUrl.startsWith("http://") && !editUrl.startsWith("https://")) {
                        "https://$editUrl"
                    } else editUrl
                    val updated = editing.copy(
                        name = editName.ifBlank { editing.name },
                        url = finalUrl,
                        iconVectorName = editVector,
                        iconColorHex = editColor,
                        isCustomFileIcon = editCustomIcon,
                        iconPath = editIconFile?.absolutePath ?: editing.iconPath
                    )
                    scope.launch {
                        dao.updateWebApp(updated)
                        appToEdit = null
                        val bmp = getOrGenerateIconBitmap(
                            context = context,
                            iconFile = if (updated.iconPath != null) File(updated.iconPath) else null,
                            vectorName = updated.iconVectorName,
                            colorHex = updated.iconColorHex,
                            isCustom = updated.isCustomFileIcon
                        )
                        val scripts = dao.getUserscriptsForWebApp(updated.id).first()
                        val css = dao.getCustomCssForWebApp(updated.id).first()
                        buildProgressMessage = "Regerando APK..."
                        val result = withContext(Dispatchers.IO) {
                            ApkGenerator.buildApk(
                                context, updated, bmp, updated.name, scripts, css
                            ) { step -> buildProgressMessage = step }
                        }
                        buildProgressMessage = null
                        result.onSuccess { apk ->
                            Toast.makeText(
                                context,
                                "APK atualizado: ${apk.name}",
                                Toast.LENGTH_LONG
                            ).show()
                            ApkGenerator.installApk(context, apk)
                        }.onFailure { err ->
                            Toast.makeText(
                                context,
                                "Erro ao regerar: ${err.message}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }) { Text("Salvar e Regerar") }
            },
            dismissButton = {
                OutlinedButton(onClick = { appToEdit = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )

        showEditCrop?.let { uri ->
            CropDialog(
                imageUri = uri,
                onDismiss = { showEditCrop = null },
                onCropSuccess = { file ->
                    editIconFile = file
                    editCustomIcon = true
                    showEditCrop = null
                }
            )
        }

        if (showEditCatalog) {
            IconPickerDialog(
                initialIconName = editVector,
                initialColorHex = editColor,
                onDismiss = { showEditCatalog = false },
                onSelect = { icon, color ->
                    editVector = icon
                    editColor = color
                    editCustomIcon = false
                    editIconFile = null
                    showEditCatalog = false
                }
            )
        }
    }
}

@Composable
fun SavedAppItemCard(
    app: WebAppEntity,
    onOpen: () -> Unit,
    onDownloadApk: () -> Unit,
    onReinstall: () -> Unit,
    onReconfigure: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // App Icon
            val activeColor = IconCatalog.hexToColor(app.iconColorHex)
            val activeVector = IconCatalog.getVector(app.iconVectorName)

            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (app.isCustomFileIcon) Color.Transparent
                        else activeColor.copy(alpha = 0.25f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (app.isCustomFileIcon && app.iconPath != null && File(app.iconPath).exists()) {
                    val bmp = remember(app.iconPath) {
                        BitmapFactory.decodeFile(app.iconPath)
                    }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = app.name,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    Icon(
                        imageVector = activeVector,
                        contentDescription = app.name,
                        tint = activeColor,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Quick Actions: download / reinstall / reconfigure / delete
            IconButton(onClick = onDownloadApk) {
                Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = "Salvar APK",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(onClick = onReinstall) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Instalar / Atualizar",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(onClick = onReconfigure) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "Reconfigurar",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Excluir",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

// Helpers
private fun getOrGenerateIconBitmap(
    context: android.content.Context,
    iconFile: File?,
    vectorName: String,
    colorHex: String,
    isCustom: Boolean
): Bitmap {
    if (isCustom && iconFile != null && iconFile.exists()) {
        try {
            val bmp = BitmapFactory.decodeFile(iconFile.absolutePath)
            if (bmp != null) {
                return Bitmap.createScaledBitmap(bmp, 512, 512, true)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // Synthesize 512x512 icon from chosen vector & pastel color
    val output = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    val bgColor = try {
        android.graphics.Color.parseColor(colorHex)
    } catch (e: Exception) {
        android.graphics.Color.parseColor("#80D8FF")
    }

    // Rounded background
    paint.color = bgColor
    canvas.drawRoundRect(0f, 0f, 512f, 512f, 110f, 110f, paint)

    // Center circle
    paint.color = android.graphics.Color.WHITE
    canvas.drawCircle(256f, 256f, 150f, paint)

    return output
}

private suspend fun fetchAndSetFavicon(
    context: android.content.Context,
    urlStr: String,
    onSuccess: (File) -> Unit
) = withContext(Dispatchers.IO) {
    try {
        val host = try {
            val uri = Uri.parse(if (urlStr.startsWith("http")) urlStr else "https://$urlStr")
            uri.host ?: urlStr
        } catch (e: Exception) {
            urlStr
        }
        val faviconUrl = "https://www.google.com/s2/favicons?domain=$host&sz=256"
        val connection = URL(faviconUrl).openConnection()
        connection.connectTimeout = 5000
        connection.readTimeout = 5000
        val inputStream = connection.getInputStream()
        val bitmap = BitmapFactory.decodeStream(inputStream)
        if (bitmap != null) {
            val scaled = Bitmap.createScaledBitmap(bitmap, 512, 512, true)
            val iconsDir = File(context.filesDir, "icons").apply { if (!exists()) mkdirs() }
            val file = File(iconsDir, "favicon_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            withContext(Dispatchers.Main) {
                onSuccess(file)
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
}
