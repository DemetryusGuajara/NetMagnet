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
    var buildProgressMessage by remember { mutableStateOf<String?>(null) }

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
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AllInclusive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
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
                Text(
                    text = stringResource(R.string.generator_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                            text = "Novo WebApp / APK",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        // URL input
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = {
                                urlInput = it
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

                        // Creation Action Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Create & Launch Standalone WebApp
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

                                    // Render 512x512 icon bitmap
                                    val iconBitmap = getOrGenerateIconBitmap(
                                        context = context,
                                        iconFile = selectedIconFile,
                                        vectorName = selectedVectorName,
                                        colorHex = selectedColorHex,
                                        isCustom = isCustomFileIcon
                                    )

                                    // Save icon to local files
                                    val iconsDir = File(context.filesDir, "icons").apply { if (!exists()) mkdirs() }
                                    val savedIconFile = File(iconsDir, "app_${newAppId}.png")
                                    FileOutputStream(savedIconFile).use { out ->
                                        iconBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                                    }

                                    val newEntity = WebAppEntity(
                                        id = newAppId,
                                        name = finalName,
                                        url = formattedUrl,
                                        iconPath = savedIconFile.absolutePath,
                                        iconVectorName = selectedVectorName,
                                        iconColorHex = selectedColorHex,
                                        isCustomFileIcon = isCustomFileIcon
                                    )

                                    scope.launch {
                                        dao.insertWebApp(newEntity)

                                        // Default account
                                        val defaultAcc = AccountEntity(
                                            id = UUID.randomUUID().toString(),
                                            webAppId = newAppId,
                                            name = "Principal",
                                            iconName = "Person",
                                            colorHex = selectedColorHex,
                                            isDefault = true
                                        )
                                        dao.insertAccount(defaultAcc)

                                        // Pin shortcut to Home Screen
                                        ApkGenerator.pinShortcutToHomeScreen(context, newEntity, iconBitmap)

                                        Toast.makeText(context, "WebApp criado com sucesso!", Toast.LENGTH_SHORT).show()
                                        onLaunchWebApp(newEntity)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                Icon(imageVector = Icons.Filled.Launch, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.generate_app_button))
                            }

                            // Export Standalone APK Button (inspired by APKTool M)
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
                                        val result = withContext(Dispatchers.IO) {
                                            ApkGenerator.buildApk(context, tempEntity, iconBitmap) { step ->
                                                buildProgressMessage = step
                                            }
                                        }
                                        buildProgressMessage = null

                                        result.onSuccess { apkFile ->
                                            Toast.makeText(context, "APK gerado: ${apkFile.name}", Toast.LENGTH_LONG).show()
                                            ApkGenerator.shareApk(context, apkFile)
                                        }.onFailure { err ->
                                            Toast.makeText(context, "Erro na geração: ${err.message}", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary
                                )
                            ) {
                                Icon(imageVector = Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.export_apk_button))
                            }
                        }

                        // Explanation hint about split-screen
                        Text(
                            text = stringResource(R.string.recent_apps_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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

            // Empty state
            if (savedApps.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.no_apps_yet),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(savedApps) { app ->
                    SavedAppItemCard(
                        app = app,
                        onOpen = { onLaunchWebApp(app) },
                        onPin = {
                            val bmp = getOrGenerateIconBitmap(
                                context = context,
                                iconFile = if (app.iconPath != null) File(app.iconPath) else null,
                                vectorName = app.iconVectorName,
                                colorHex = app.iconColorHex,
                                isCustom = app.isCustomFileIcon
                            )
                            val pinned = ApkGenerator.pinShortcutToHomeScreen(context, app, bmp)
                            if (pinned) {
                                Toast.makeText(context, "Atalho enviado para a Tela Inicial", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onExportApk = {
                            val bmp = getOrGenerateIconBitmap(
                                context = context,
                                iconFile = if (app.iconPath != null) File(app.iconPath) else null,
                                vectorName = app.iconVectorName,
                                colorHex = app.iconColorHex,
                                isCustom = app.isCustomFileIcon
                            )
                            scope.launch {
                                buildProgressMessage = "Exportando APK..."
                                val result = withContext(Dispatchers.IO) {
                                    ApkGenerator.buildApk(context, app, bmp) { step ->
                                        buildProgressMessage = step
                                    }
                                }
                                buildProgressMessage = null
                                result.onSuccess { apk ->
                                    ApkGenerator.shareApk(context, apk)
                                }
                            }
                        },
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

    // Delete confirmation
    appToDelete?.let { app ->
        AlertDialog(
            onDismissRequest = { appToDelete = null },
            title = { Text("Excluir WebApp") },
            text = { Text("Deseja realmente excluir \"${app.name}\" e todos os seus dados?") },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            dao.deleteWebApp(app)
                            dao.deleteAccountsForWebApp(app.id)
                            appToDelete = null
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
}

@Composable
fun SavedAppItemCard(
    app: WebAppEntity,
    onOpen: () -> Unit,
    onPin: () -> Unit,
    onExportApk: () -> Unit,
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

            // Quick Actions
            IconButton(onClick = onPin) {
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = "Fixar na Tela Inicial",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(onClick = onExportApk) {
                Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = "Exportar APK",
                    tint = MaterialTheme.colorScheme.secondary,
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
