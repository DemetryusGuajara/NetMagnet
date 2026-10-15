package com.example

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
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
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.painter.toImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

    override fun attachBaseContext(newBase: android.content.Context) {
        // Honour the language chosen in Settings (System / pt / en / es).
        super.attachBaseContext(localizedContext(newBase))
    }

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
    var buildProgressMessage by remember { mutableStateOf<String?>(null) }

    // Gear reconfiguration: when set, "Criar App" updates this app (same id,
    // so the system offers an update) instead of creating a new one.
    var editingAppId by remember { mutableStateOf<String?>(null) }

    // SAF file saver for exporting stored APKs anywhere the user wants.
    var pendingDownloadFile by remember { mutableStateOf<File?>(null) }
    val apkSaver = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri: Uri? ->
        val src = pendingDownloadFile
        pendingDownloadFile = null
        if (src != null && uri != null && src.exists()) {
            scope.launch(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        src.inputStream().use { inp -> inp.copyTo(out) }
                    }
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "APK salvo!", Toast.LENGTH_LONG).show()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Falha ao salvar: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    // Favicon auto-parse: refetch (debounced) on every URL keystroke, so the
    // icon always tracks the typed site. Not applied while reconfiguring.
    var lastAutoFaviconUrl by remember { mutableStateOf("") }
    LaunchedEffect(urlInput) {
        if (editingAppId != null) return@LaunchedEffect
        val candidate = urlInput.trim()
        if (candidate.length > 8 && candidate != lastAutoFaviconUrl && '.' in candidate) {
            lastAutoFaviconUrl = candidate
            kotlinx.coroutines.delay(700)
            if (urlInput.trim() != candidate) return@LaunchedEffect
            fetchAndSetFavicon(context, candidate) { file ->
                selectedIconFile = file
                isCustomFileIcon = true
            }
        }
    }

    // Image picker from Gallery/Storage/SD Card (preserves wide browsing capability)
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            showCropDialogForUri = uri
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
                        Image(
                            painter = painterResource(id = R.drawable.netmagnet_icon),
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
            // Generous spacing at top requested by user ("tá muito colado lá em cima")
            item {
                Spacer(modifier = Modifier.height(8.dp))
            }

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
                            text = "Novo App",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        // URL input (spaces are stripped: Android keyboards
                        // auto-insert a space after dots, breaking URLs)
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = {
                                val cleaned = it.replace(" ", "").replace("\t", "")
                                urlInput = cleaned
                                if (nameInput.isBlank() && cleaned.contains(".")) {
                                    val guessed = cleaned.replace("https://", "")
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
                            shape = RoundedCornerShape(12.dp)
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

                        // Create App button: generates the .apk, fires the
                        // installer, and ALWAYS saves the app to the list below
                        // (install or cancel). In gear mode it updates the same
                        // app id, overwriting the previous internal file.
                        Button(
                            onClick = {
                                if (urlInput.isBlank()) {
                                    Toast.makeText(context, "Por favor insira a URL do site", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                val formattedUrl = if (!urlInput.startsWith("http://") && !urlInput.startsWith("https://")) {
                                    "https://$urlInput"
                                } else urlInput

                                val finalName = if (nameInput.isBlank()) "App" else nameInput
                                val editingId = editingAppId
                                val appId = editingId ?: UUID.randomUUID().toString()
                                val existing = editingId?.let { eid ->
                                    savedApps.firstOrNull { it.id == eid }
                                }
                                val prevApkPath = existing?.apkPath

                                val iconBitmap = getOrGenerateIconBitmap(
                                    context = context,
                                    iconFile = selectedIconFile,
                                    vectorName = selectedVectorName,
                                    colorHex = selectedColorHex,
                                    isCustom = isCustomFileIcon
                                )

                                // Reconfiguring keeps everything the user tuned
                                // inside the app (createdAt, toggles, theme).
                                val entity = WebAppEntity(
                                    id = appId,
                                    name = finalName,
                                    url = formattedUrl,
                                    createdAt = existing?.createdAt
                                        ?: System.currentTimeMillis(),
                                    desktopMode = existing?.desktopMode ?: false,
                                    adblockEnabled = existing?.adblockEnabled ?: true,
                                    cookieFooterBlockEnabled = existing?.cookieFooterBlockEnabled ?: true,
                                    backgroundPlaybackEnabled = existing?.backgroundPlaybackEnabled ?: false,
                                    jsEnabled = existing?.jsEnabled ?: true,
                                    themeMode = existing?.themeMode ?: "SYSTEM",
                                    iconVectorName = selectedVectorName,
                                    iconColorHex = selectedColorHex,
                                    isCustomFileIcon = isCustomFileIcon,
                                    iconPath = if (isCustomFileIcon) selectedIconFile?.absolutePath else null
                                )

                                scope.launch {
                                    buildProgressMessage = "Gerando APK assinado..."
                                    val scripts = dao.getUserscriptsForWebApp(appId).first()
                                    val css = dao.getCustomCssForWebApp(appId).first()
                                    val result = withContext(Dispatchers.IO) {
                                        ApkGenerator.buildApk(context, entity, iconBitmap, finalName,
                                            scripts, css) { step ->
                                            buildProgressMessage = step
                                        }
                                    }
                                    buildProgressMessage = null

                                    result.onSuccess { apkFile ->
                                        if (prevApkPath != null && prevApkPath != apkFile.absolutePath) {
                                            try {
                                                File(prevApkPath).delete()
                                            } catch (_: Exception) {
                                            }
                                        }
                                        dao.insertWebApp(entity.copy(apkPath = apkFile.absolutePath))
                                        Toast.makeText(context, "APK gerado: ${apkFile.name}", Toast.LENGTH_LONG).show()
                                        ApkGenerator.installApk(context, apkFile)
                                        // Reset the form for the next app.
                                        urlInput = ""
                                        nameInput = ""
                                        selectedIconFile = null
                                        selectedVectorName = "Public"
                                        selectedColorHex = "#80D8FF"
                                        isCustomFileIcon = false
                                        editingAppId = null
                                        lastAutoFaviconUrl = ""
                                    }.onFailure { err ->
                                        Toast.makeText(context, "Erro na geração: ${err.message}", Toast.LENGTH_LONG).show()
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

            // Saved Apps list (every generated APK is saved here automatically)
            items(savedApps) { app ->
                SavedAppItemCard(
                    app = app,
                    onOpen = { onLaunchWebApp(app) },
                    onDownload = {
                        val f = app.apkPath?.let { File(it) }
                        if (f != null && f.exists()) {
                            pendingDownloadFile = f
                            apkSaver.launch(f.name)
                        } else {
                            Toast.makeText(
                                context,
                                "Arquivo .apk não encontrado. Gere novamente.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    onReinstall = {
                        val f = app.apkPath?.let { File(it) }
                        if (f != null && f.exists()) {
                            ApkGenerator.installApk(context, f)
                        } else {
                            Toast.makeText(
                                context,
                                "Arquivo .apk não encontrado. Gere novamente.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    onGear = {
                        // Prefill the form to reconfigure (same id on generate).
                        urlInput = app.url
                        nameInput = app.name
                        val customFile = if (app.isCustomFileIcon && app.iconPath != null) {
                            File(app.iconPath)
                        } else null
                        if (customFile != null && customFile.exists()) {
                            selectedIconFile = customFile
                            isCustomFileIcon = true
                        } else {
                            selectedVectorName = app.iconVectorName
                            selectedColorHex = app.iconColorHex
                            isCustomFileIcon = false
                        }
                        editingAppId = app.id
                        Toast.makeText(
                            context,
                            "Editando \"${app.name}\". Ajuste e toque em Criar App.",
                            Toast.LENGTH_LONG
                        ).show()
                    },
                    onTrash = {
                        scope.launch {
                            val path = app.apkPath
                            if (path == null || !File(path).exists()) {
                                Toast.makeText(
                                    context,
                                    "Nenhum arquivo .apk guardado para este App.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                // Delete ONLY the internal file. Never uninstalls.
                                withContext(Dispatchers.IO) {
                                    try {
                                        File(path).delete()
                                    } catch (_: Exception) {
                                    }
                                }
                                dao.updateWebApp(app.copy(apkPath = null))
                                Toast.makeText(
                                    context,
                                    "Arquivo .apk excluído. O app instalado foi mantido.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                )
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

    // Modal Icon Catalog (60 minimalist icons + 12 pastel colors)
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
        SettingsDialog(
            onDismiss = { showSettingsDialog = false },
            onLanguageSelected = { lang ->
                applyLanguage(context, lang)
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
}

@Composable
fun SavedAppItemCard(
    app: WebAppEntity,
    onOpen: () -> Unit,
    onDownload: () -> Unit,
    onReinstall: () -> Unit,
    onGear: () -> Unit,
    onTrash: () -> Unit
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

            // Quick Actions: download, reinstall, reconfigure, delete file
            IconButton(onClick = onDownload) {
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
                    contentDescription = "Instalar novamente",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(onClick = onGear) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "Reconfigurar",
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(onClick = onTrash) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Excluir arquivo",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

// Helpers

/** Persists the chosen language. Applied on next attachBaseContext. */
private fun applyLanguage(context: android.content.Context, lang: String) {
    context.getSharedPreferences("nm_prefs", android.content.Context.MODE_PRIVATE)
        .edit()
        .putString("language", lang)
        .apply()
    try {
        context.recreate()
    } catch (_: Exception) {
    }
}

/** Wraps [base] so resources resolve in the language chosen in Settings. */
fun localizedContext(base: android.content.Context): android.content.Context {
    val lang = base.getSharedPreferences("nm_prefs", android.content.Context.MODE_PRIVATE)
        .getString("language", "") ?: ""
    val tag = when (lang) {
        "pt" -> "pt-BR"
        "en" -> "en"
        "es" -> "es"
        else -> return base
    }
    return try {
        val locale = java.util.Locale.forLanguageTag(tag)
        java.util.Locale.setDefault(locale)
        val cfg = android.content.res.Configuration(base.resources.configuration)
        cfg.setLocale(locale)
        base.createConfigurationContext(cfg)
    } catch (_: Exception) {
        base
    }
}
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

    // Synthesize a 512x512 launcher icon from the chosen pastel color + vector.
    val output = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    val bgColor = try {
        android.graphics.Color.parseColor(colorHex)
    } catch (e: Exception) {
        android.graphics.Color.parseColor("#80D8FF")
    }

    // Rounded background (matches the preview shown in the generator UI).
    paint.color = bgColor
    canvas.drawRoundRect(0f, 0f, 512f, 512f, 110f, 110f, paint)

    // Draw the actual selected icon, tinted white, centered.
    try {
        val size = androidx.compose.ui.unit.Dp(512f, androidx.compose.ui.unit.Dp.Unspecified)
        val vector = IconCatalog.getVector(vectorName)
        val imageVector = androidx.compose.ui.graphics.vector.VectorPainter(vector)
        // Compose painter -> Android Bitmap via ImageBitmap conversion.
        val img = imageVector.toImageBitmap(size, androidx.compose.ui.unit.Dp(300f))
        val androidBmp = img.asAndroidBitmap()
        val left = (512 - androidBmp.width) / 2f
        val top = (512 - androidBmp.height) / 2f
        canvas.drawBitmap(androidBmp, left, top, null)
    } catch (e: Exception) {
        // If the vector can't be rasterised, fall back to the white disc so the
        // icon is never blank.
        paint.color = android.graphics.Color.WHITE
        canvas.drawCircle(256f, 256f, 150f, paint)
    }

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
