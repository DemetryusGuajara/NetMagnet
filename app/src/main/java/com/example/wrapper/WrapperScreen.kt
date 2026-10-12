package com.example.wrapper

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.view.ViewGroup
import android.webkit.*
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.model.AccountEntity
import com.example.data.model.BookmarkEntity
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.NetMagnetTheme
import com.example.wrapper.components.*
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WrapperScreen(
    viewModel: WrapperViewModel,
    onNavigateBackToHub: () -> Unit
) {
    val context = LocalContext.current
    val webApp by viewModel.webApp.collectAsState()
    val accounts by viewModel.accounts.collectAsState()
    val activeAccount by viewModel.activeAccount.collectAsState()
    val bookmarks by viewModel.bookmarks.collectAsState()
    val userscripts by viewModel.userscripts.collectAsState()
    val customCss by viewModel.customCss.collectAsState()
    val drawerState by viewModel.drawerState.collectAsState()
    val readerMode by viewModel.readerMode.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()

    val currentUrl by viewModel.currentUrl.collectAsState()
    val currentTitle by viewModel.currentTitle.collectAsState()
    val canGoBack by viewModel.canGoBack.collectAsState()
    val canGoForward by viewModel.canGoForward.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val loadingProgress by viewModel.loadingProgress.collectAsState()
    val isFullscreen by viewModel.isFullscreen.collectAsState()

    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    // Dialogs
    var showAccountsDialog by remember { mutableStateOf(false) }
    var showFavoritesDialog by remember { mutableStateOf(false) }
    var showUserscriptsDialog by remember { mutableStateOf(false) }
    var showCustomCssDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    // File Chooser state for handling single and multiple file picker
    var fileChooserCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val intent = result.data
            val results = mutableListOf<Uri>()
            if (intent != null) {
                // Check clip data for multiple files
                val clipData = intent.clipData
                if (clipData != null) {
                    for (i in 0 until clipData.itemCount) {
                        results.add(clipData.getItemAt(i).uri)
                    }
                } else if (intent.data != null) {
                    results.add(intent.data!!)
                }
            }
            fileChooserCallback?.onReceiveValue(results.toTypedArray())
        } else {
            fileChooserCallback?.onReceiveValue(null)
        }
        fileChooserCallback = null
    }

    // Android Hardware Back button handling:
    // 1. Close open reader mode
    // 2. Close open drawers
    // 3. Navigate WebView back
    // 4. Return to generator hub
    BackHandler {
        when {
            readerMode.isOpen -> viewModel.setReaderMode(false)
            drawerState != DrawerState.NONE -> viewModel.closeDrawers()
            canGoBack && webViewRef?.canGoBack() == true -> webViewRef?.goBack()
            else -> onNavigateBackToHub()
        }
    }

    NetMagnetTheme(themeMode = themeMode) {
        val isDark = when (themeMode) {
            AppThemeMode.SYSTEM -> isSystemInDarkTheme()
            AppThemeMode.LIGHT -> false
            AppThemeMode.DARK -> true
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Navigation Bar (Hidden in Fullscreen)
                if (!isFullscreen) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Left Drawer toggle (Bookmarks & Accounts)
                                IconButton(onClick = { viewModel.openLeftDrawer() }) {
                                    Icon(
                                        imageVector = Icons.Filled.Bookmarks,
                                        contentDescription = "Favoritos e Contas",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }

                                // Address & Title bar
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable {
                                            // Click address bar to reload
                                            webViewRef?.reload()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Column {
                                        Text(
                                            text = if (currentTitle.isNotBlank()) currentTitle else (webApp?.name ?: "NetMagnet"),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (currentUrl.isNotBlank()) currentUrl else (webApp?.url ?: ""),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontSize = 11.sp
                                        )
                                    }
                                }

                                // Back/Forward
                                IconButton(
                                    onClick = { webViewRef?.goBack() },
                                    enabled = canGoBack
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ArrowBack,
                                        contentDescription = "Voltar",
                                        tint = if (canGoBack) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                    )
                                }

                                // Right Drawer toggle (Quick Controls)
                                IconButton(onClick = { viewModel.openRightDrawer() }) {
                                    Icon(
                                        imageVector = Icons.Filled.Tune,
                                        contentDescription = "Controles Rápidos",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            // Progress Indicator
                            if (isLoading) {
                                LinearProgressIndicator(
                                    progress = { loadingProgress / 100f },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = Color.Transparent
                                )
                            }
                        }
                    }
                }

                // WebView Container with Edge Drag Gestures for Drawers
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { change, dragAmount ->
                                val x = change.position.x
                                // Generous 56dp gesture zones from edges
                                if (dragAmount > 25 && x < 150) {
                                    viewModel.openLeftDrawer()
                                } else if (dragAmount < -25 && x > size.width - 150) {
                                    viewModel.openRightDrawer()
                                }
                            }
                        }
                ) {
                    webApp?.let { app ->
                        WebViewComponent(
                            app = app,
                            isDarkTheme = isDark,
                            userscripts = userscripts.filter { it.isEnabled },
                            customCssList = customCss.filter { it.isEnabled },
                            onWebViewCreated = { webViewRef = it },
                            onWebStateUpdated = { url, title, back, fwd, loading, prog ->
                                viewModel.updateWebState(url, title, back, fwd, loading, prog)
                            },
                            onOpenFileChooser = { callback, allowMultiple, mimeType ->
                                fileChooserCallback = callback
                                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                                    type = mimeType.ifBlank { "*/*" }
                                    if (allowMultiple) {
                                        putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                                    }
                                }
                                filePickerLauncher.launch(Intent.createChooser(intent, "Selecionar Arquivo"))
                            },
                            onReaderExtracted = { title, content ->
                                viewModel.setReaderMode(true, title, content)
                            }
                        )
                    }
                }
            }

            // Scrim Overlay when any Drawer is open
            if (drawerState != DrawerState.NONE) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.5f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            viewModel.closeDrawers()
                        }
                )
            }

            // Left Drawer (Bookmarks & Multi-Account Switcher)
            AnimatedVisibility(
                visible = drawerState == DrawerState.LEFT,
                enter = slideInHorizontally(initialOffsetX = { -it }, animationSpec = tween(220)),
                exit = slideOutHorizontally(targetOffsetX = { -it }, animationSpec = tween(200)),
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                LeftDrawerContent(
                    activeAccount = activeAccount,
                    bookmarks = bookmarks,
                    onSelectBookmark = { bm ->
                        webViewRef?.loadUrl(bm.url)
                        viewModel.closeDrawers()
                    },
                    onOpenAccounts = { showAccountsDialog = true },
                    onAddCurrentPageToFavorites = {
                        val currentAccId = activeAccount?.id ?: ""
                        if (currentAccId.isNotBlank()) {
                            viewModel.addBookmark(
                                BookmarkEntity(
                                    id = UUID.randomUUID().toString(),
                                    accountId = currentAccId,
                                    webAppId = webApp?.id ?: "",
                                    title = if (currentTitle.isNotBlank()) currentTitle else currentUrl,
                                    url = currentUrl,
                                    iconName = "Bookmark",
                                    colorHex = activeAccount?.colorHex ?: "#80D8FF",
                                    orderIndex = bookmarks.size
                                )
                            )
                            Toast.makeText(context, "Favorito adicionado!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onOpenManageFavorites = { showFavoritesDialog = true }
                )
            }

            // Right Drawer (Quick Settings & Tools)
            AnimatedVisibility(
                visible = drawerState == DrawerState.RIGHT,
                enter = slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(220)),
                exit = slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(200)),
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                webApp?.let { app ->
                    RightDrawerContent(
                        themeMode = themeMode,
                        onCycleTheme = { viewModel.cycleTheme() },
                        onToggleReaderMode = {
                            viewModel.closeDrawers()
                            webViewRef?.evaluateJavascript(ReaderModeExtractor.EXTRACTOR_JS, null)
                        },
                        desktopMode = app.desktopMode,
                        onToggleDesktopMode = { viewModel.toggleDesktopMode() },
                        adblockEnabled = app.adblockEnabled,
                        onToggleAdblock = { viewModel.toggleAdblock() },
                        cookieBlockerEnabled = app.cookieFooterBlockEnabled,
                        onToggleCookieBlocker = { viewModel.toggleCookieBlocker() },
                        backgroundPlaybackEnabled = app.backgroundPlaybackEnabled,
                        onToggleBackgroundPlayback = { viewModel.toggleBackgroundPlayback() },
                        jsEnabled = app.jsEnabled,
                        onToggleJs = { viewModel.toggleJs() },
                        isFullscreen = isFullscreen,
                        onToggleFullscreen = { viewModel.toggleFullscreen() },
                        onOpenExternal = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl))
                            context.startActivity(intent)
                        },
                        onOpenUserscripts = { showUserscriptsDialog = true },
                        onOpenCustomCss = { showCustomCssDialog = true },
                        onOpenSettings = { showSettingsDialog = true }
                    )
                }
            }

            // Reader Mode Overlay
            if (readerMode.isOpen) {
                ReaderModeView(
                    title = readerMode.title,
                    rawHtmlContent = readerMode.content,
                    onClose = { viewModel.setReaderMode(false) }
                )
            }
        }

        // Modals
        if (showAccountsDialog && webApp != null) {
            ManageAccountsDialog(
                accounts = accounts,
                activeAccountId = activeAccount?.id ?: "",
                webAppId = webApp!!.id,
                onDismiss = { showAccountsDialog = false },
                onSelectAccount = { acc ->
                    viewModel.setActiveAccount(acc)
                    showAccountsDialog = false
                    Toast.makeText(context, "Conta '${acc.name}' ativada", Toast.LENGTH_SHORT).show()
                },
                onSaveAccount = { viewModel.saveAccount(it) },
                onDeleteAccount = { viewModel.deleteAccount(it) }
            )
        }

        if (showFavoritesDialog && webApp != null && activeAccount != null) {
            ManageFavoritesDialog(
                bookmarks = bookmarks,
                accountId = activeAccount!!.id,
                webAppId = webApp!!.id,
                currentPageTitle = currentTitle,
                currentPageUrl = currentUrl,
                onDismiss = { showFavoritesDialog = false },
                onSaveBookmark = { viewModel.addBookmark(it) },
                onDeleteBookmark = { viewModel.deleteBookmark(it) },
                onReorderBookmarks = { viewModel.reorderBookmarks(it) }
            )
        }

        if (showUserscriptsDialog && webApp != null) {
            UserscriptsDialog(
                scripts = userscripts,
                webAppId = webApp!!.id,
                onDismiss = { showUserscriptsDialog = false },
                onSaveScript = { viewModel.saveUserscript(it) },
                onDeleteScript = { viewModel.deleteUserscript(it) }
            )
        }

        if (showCustomCssDialog && webApp != null) {
            CustomCssDialog(
                cssList = customCss,
                webAppId = webApp!!.id,
                onDismiss = { showCustomCssDialog = false },
                onSaveCss = { viewModel.saveCustomCss(it) },
                onDeleteCss = { viewModel.deleteCustomCss(it) }
            )
        }

        if (showSettingsDialog && webApp != null) {
            SettingsDialog(
                webApp = webApp!!,
                accounts = accounts,
                bookmarks = bookmarks,
                scripts = userscripts,
                cssList = customCss,
                onDismiss = { showSettingsDialog = false },
                onUpdateWebApp = { viewModel.updateWebApp(it) },
                onClearData = {
                    webViewRef?.clearCache(true)
                    CookieManager.getInstance().removeAllCookies(null)
                    WebStorage.getInstance().deleteAllData()
                },
                onImportScripts = { list -> list.forEach { viewModel.saveUserscript(it) } },
                onImportCss = { list -> list.forEach { viewModel.saveCustomCss(it) } },
                onImportSiteConfig = { accs, bms ->
                    accs.forEach { viewModel.saveAccount(it) }
                    bms.forEach { viewModel.addBookmark(it) }
                },
                onLanguageSelected = { langCode ->
                    Toast.makeText(context, "Idioma configurado: $langCode", Toast.LENGTH_SHORT).show()
                }
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebViewComponent(
    app: com.example.data.model.WebAppEntity,
    isDarkTheme: Boolean,
    userscripts: List<com.example.data.model.UserscriptEntity>,
    customCssList: List<com.example.data.model.CustomCssEntity>,
    onWebViewCreated: (WebView) -> Unit,
    onWebStateUpdated: (url: String, title: String, back: Boolean, forward: Boolean, loading: Boolean, progress: Int) -> Unit,
    onOpenFileChooser: (callback: ValueCallback<Array<Uri>>, allowMultiple: Boolean, mimeType: String) -> Unit,
    onReaderExtracted: (title: String, content: String) -> Unit
) {
    val context = LocalContext.current

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )

                settings.apply {
                    javaScriptEnabled = app.jsEnabled
                    domStorageEnabled = true
                    databaseEnabled = true
                    allowFileAccess = true
                    mediaPlaybackRequiresUserGesture = false
                    setSupportZoom(true)
                    builtInZoomControls = true
                    displayZoomControls = false
                    useWideViewPort = true
                    loadWithOverviewMode = true

                    // Desktop mode user-agent switch
                    if (app.desktopMode) {
                        userAgentString = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
                    }
                }

                // Force dark mode on web content if supported
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && isDarkTheme) {
                    try {
                        settings.forceDark = WebSettings.FORCE_DARK_ON
                    } catch (e: Exception) {
                        // Ignore if device ROM lacks dark algorithm
                    }
                }

                // JavaScript Bridges for Blobs and Reader Mode
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun saveBlob(base64Data: String, fileName: String) {
                            try {
                                val cleanData = if (base64Data.contains(",")) base64Data.substringAfter(",") else base64Data
                                val bytes = Base64.decode(cleanData, Base64.DEFAULT)
                                saveFileToDownloads(ctx, fileName, bytes)
                                (ctx as? Activity)?.runOnUiThread {
                                    Toast.makeText(ctx, "Download concluído: $fileName", Toast.LENGTH_LONG).show()
                                }
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }
                    },
                    "NetMagnetBlobBridge"
                )

                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onContentExtracted(title: String, content: String) {
                            (ctx as? Activity)?.runOnUiThread {
                                onReaderExtracted(title, content)
                            }
                        }
                    },
                    "NetMagnetReaderBridge"
                )

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        onWebStateUpdated(
                            view?.url ?: "",
                            view?.title ?: "",
                            view?.canGoBack() ?: false,
                            view?.canGoForward() ?: false,
                            newProgress < 100,
                            newProgress
                        )
                    }

                    override fun onReceivedTitle(view: WebView?, title: String?) {
                        onWebStateUpdated(
                            view?.url ?: "",
                            title ?: "",
                            view?.canGoBack() ?: false,
                            view?.canGoForward() ?: false,
                            false,
                            100
                        )
                    }

                    // MULTIPLE FILE CHOOSER: solves Hermit's limitation!
                    override fun onShowFileChooser(
                        webView: WebView?,
                        filePathCallback: ValueCallback<Array<Uri>>?,
                        fileChooserParams: FileChooserParams?
                    ): Boolean {
                        if (filePathCallback == null) return false
                        val allowMultiple = fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE
                        val mimeTypes = fileChooserParams?.acceptTypes?.firstOrNull() ?: "*/*"
                        onOpenFileChooser(filePathCallback, allowMultiple, mimeTypes)
                        return true
                    }

                    // Auto-suppress cookie alerts
                    override fun onJsAlert(
                        view: WebView?,
                        url: String?,
                        message: String?,
                        result: JsResult?
                    ): Boolean {
                        if (app.cookieFooterBlockEnabled && (message?.contains("cookie", ignoreCase = true) == true || message?.contains("consent", ignoreCase = true) == true)) {
                            result?.confirm()
                            return true
                        }
                        return super.onJsAlert(view, url, message, result)
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val url = request?.url?.toString() ?: return false
                        if (url.startsWith("http://") || url.startsWith("https://")) {
                            return false
                        }
                        // Handle external app links
                        return try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            ctx.startActivity(intent)
                            true
                        } catch (e: Exception) {
                            true
                        }
                    }

                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val url = request?.url?.toString() ?: return null

                        if (app.adblockEnabled && AdBlocker.isAdOrTracker(url)) {
                            return AdBlocker.createEmptyResponse()
                        }
                        if (app.cookieFooterBlockEnabled && AdBlocker.isCookieConsentRequest(url)) {
                            return AdBlocker.createEmptyResponse()
                        }
                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        onWebStateUpdated(
                            url ?: "",
                            view?.title ?: "",
                            view?.canGoBack() ?: false,
                            view?.canGoForward() ?: false,
                            false,
                            100
                        )

                        // 1. Inject Cookie Banner Cleaner
                        if (app.cookieFooterBlockEnabled) {
                            view?.evaluateJavascript(AdBlocker.COOKIE_BANNER_REMOVER_JS, null)
                        }

                        // 2. Inject Blob Bridge
                        view?.evaluateJavascript(AdBlocker.BLOB_DOWNLOAD_BRIDGE_JS, null)

                        // 3. Inject Forced Dark CSS if Dark Theme
                        if (isDarkTheme) {
                            view?.evaluateJavascript(AdBlocker.getForceDarkCss(), null)
                        }

                        // 4. Inject Userscripts
                        userscripts.forEach { script ->
                            view?.evaluateJavascript(script.code, null)
                        }

                        // 5. Inject Custom CSS
                        customCssList.forEach { cssItem ->
                            val safeCss = cssItem.cssCode.replace("`", "\\`")
                            val injectCssJs = """
                                (function() {
                                    var style = document.createElement('style');
                                    style.textContent = `$safeCss`;
                                    (document.head || document.documentElement).appendChild(style);
                                })();
                            """.trimIndent()
                            view?.evaluateJavascript(injectCssJs, null)
                        }
                    }
                }

                loadUrl(app.url)
                onWebViewCreated(this)
            }
        },
        update = { webView ->
            // Keep background audio playing without pausing webview if enabled
            webView.settings.javaScriptEnabled = app.jsEnabled
        },
        modifier = Modifier.fillMaxSize()
    )
}

private fun saveFileToDownloads(context: Context, fileName: String, bytes: ByteArray) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val resolver = context.contentResolver
        val contentValues = android.content.ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
        uri?.let {
            resolver.openOutputStream(it)?.use { os ->
                os.write(bytes)
            }
        }
    } else {
        @Suppress("DEPRECATION")
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val file = File(downloadsDir, fileName)
        FileOutputStream(file).use { os ->
            os.write(bytes)
        }
    }
}
