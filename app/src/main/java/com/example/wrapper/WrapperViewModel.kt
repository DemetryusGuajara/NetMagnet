package com.example.wrapper

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.NetMagnetApp
import com.example.data.model.AccountEntity
import com.example.data.model.BookmarkEntity
import com.example.data.model.CustomCssEntity
import com.example.data.model.UserscriptEntity
import com.example.data.model.WebAppEntity
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

enum class DrawerState {
    NONE,
    LEFT,
    RIGHT
}

data class ReaderModeState(
    val isOpen: Boolean = false,
    val title: String = "",
    val content: String = ""
)

class WrapperViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = (application as NetMagnetApp).database.webAppDao()

    private val _webApp = MutableStateFlow<WebAppEntity?>(null)
    val webApp: StateFlow<WebAppEntity?> = _webApp.asStateFlow()

    private val _accounts = MutableStateFlow<List<AccountEntity>>(emptyList())
    val accounts: StateFlow<List<AccountEntity>> = _accounts.asStateFlow()

    private val _activeAccount = MutableStateFlow<AccountEntity?>(null)
    val activeAccount: StateFlow<AccountEntity?> = _activeAccount.asStateFlow()

    private val _bookmarks = MutableStateFlow<List<BookmarkEntity>>(emptyList())
    val bookmarks: StateFlow<List<BookmarkEntity>> = _bookmarks.asStateFlow()

    private val _userscripts = MutableStateFlow<List<UserscriptEntity>>(emptyList())
    val userscripts: StateFlow<List<UserscriptEntity>> = _userscripts.asStateFlow()

    private val _customCss = MutableStateFlow<List<CustomCssEntity>>(emptyList())
    val customCss: StateFlow<List<CustomCssEntity>> = _customCss.asStateFlow()

    private val _drawerState = MutableStateFlow(DrawerState.NONE)
    val drawerState: StateFlow<DrawerState> = _drawerState.asStateFlow()

    private val _readerMode = MutableStateFlow(ReaderModeState())
    val readerMode: StateFlow<ReaderModeState> = _readerMode.asStateFlow()

    private val _themeMode = MutableStateFlow(AppThemeMode.SYSTEM)
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _currentUrl = MutableStateFlow("")
    val currentUrl: StateFlow<String> = _currentUrl.asStateFlow()

    private val _currentTitle = MutableStateFlow("")
    val currentTitle: StateFlow<String> = _currentTitle.asStateFlow()

    private val _canGoBack = MutableStateFlow(false)
    val canGoBack: StateFlow<Boolean> = _canGoBack.asStateFlow()

    private val _canGoForward = MutableStateFlow(false)
    val canGoForward: StateFlow<Boolean> = _canGoForward.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _loadingProgress = MutableStateFlow(0)
    val loadingProgress: StateFlow<Int> = _loadingProgress.asStateFlow()

    private val _isFullscreen = MutableStateFlow(false)
    val isFullscreen: StateFlow<Boolean> = _isFullscreen.asStateFlow()

    fun init(appId: String, initialUrl: String? = null, initialName: String? = null) {
        viewModelScope.launch {
            var entity = dao.getWebAppById(appId)
            if (entity == null) {
                // Create new default WebApp
                entity = WebAppEntity(
                    id = appId,
                    name = initialName ?: "WebApp",
                    url = initialUrl ?: "https://google.com"
                )
                dao.insertWebApp(entity)

                // Create default account
                val defaultAccount = AccountEntity(
                    id = UUID.randomUUID().toString(),
                    webAppId = appId,
                    name = "Principal",
                    iconName = "Person",
                    colorHex = "#80D8FF",
                    isDefault = true
                )
                dao.insertAccount(defaultAccount)
            }

            _webApp.value = entity
            _themeMode.value = try {
                AppThemeMode.valueOf(entity.themeMode)
            } catch (e: Exception) {
                AppThemeMode.SYSTEM
            }

            // Observe accounts
            launch {
                dao.getAccountsForWebApp(appId).collect { accList ->
                    _accounts.value = accList
                    if (_activeAccount.value == null || accList.none { it.id == _activeAccount.value?.id }) {
                        _activeAccount.value = accList.firstOrNull { it.isDefault } ?: accList.firstOrNull()
                    }
                }
            }

            // Observe userscripts
            launch {
                dao.getUserscriptsForWebApp(appId).collect {
                    _userscripts.value = it
                }
            }

            // Observe custom css
            launch {
                dao.getCustomCssForWebApp(appId).collect {
                    _customCss.value = it
                }
            }

            // Observe bookmarks for the currently active account. Using
            // collectLatest means switching accounts re-subscribes cleanly,
            // and any DB change (add/edit/delete/reorder) refreshes the UI.
            launch {
                _activeAccount.collectLatest { acc ->
                    if (acc == null) {
                        _bookmarks.value = emptyList()
                    } else {
                        dao.getBookmarksForAccount(acc.id).collect {
                            _bookmarks.value = it
                        }
                    }
                }
            }
        }
    }

    fun setActiveAccount(account: AccountEntity) {
        _activeAccount.value = account
    }

    // Drawer Controls
    fun openLeftDrawer() {
        _drawerState.value = DrawerState.LEFT
    }

    fun openRightDrawer() {
        _drawerState.value = DrawerState.RIGHT
    }

    fun closeDrawers() {
        _drawerState.value = DrawerState.NONE
    }

    // 1-Click Theme Cycle (System -> Light -> Dark -> System)
    fun cycleTheme() {
        val next = when (_themeMode.value) {
            AppThemeMode.SYSTEM -> AppThemeMode.LIGHT
            AppThemeMode.LIGHT -> AppThemeMode.DARK
            AppThemeMode.DARK -> AppThemeMode.SYSTEM
        }
        _themeMode.value = next
        _webApp.value?.let { app ->
            val updated = app.copy(themeMode = next.name)
            _webApp.value = updated
            viewModelScope.launch { dao.updateWebApp(updated) }
        }
    }

    fun updateWebApp(updated: WebAppEntity) {
        _webApp.value = updated
        viewModelScope.launch {
            dao.updateWebApp(updated)
        }
    }

    fun toggleDesktopMode() {
        _webApp.value?.let { app ->
            val updated = app.copy(desktopMode = !app.desktopMode)
            updateWebApp(updated)
        }
    }

    fun toggleAdblock() {
        _webApp.value?.let { app ->
            val updated = app.copy(adblockEnabled = !app.adblockEnabled)
            updateWebApp(updated)
        }
    }

    fun toggleCookieBlocker() {
        _webApp.value?.let { app ->
            val updated = app.copy(cookieFooterBlockEnabled = !app.cookieFooterBlockEnabled)
            updateWebApp(updated)
        }
    }

    fun toggleBackgroundPlayback() {
        _webApp.value?.let { app ->
            val updated = app.copy(backgroundPlaybackEnabled = !app.backgroundPlaybackEnabled)
            updateWebApp(updated)
        }
    }

    fun toggleJs() {
        _webApp.value?.let { app ->
            val updated = app.copy(jsEnabled = !app.jsEnabled)
            updateWebApp(updated)
        }
    }

    fun toggleFullscreen() {
        _isFullscreen.value = !_isFullscreen.value
    }

    // Reader Mode
    fun setReaderMode(open: Boolean, title: String = "", content: String = "") {
        _readerMode.value = ReaderModeState(open, title, content)
    }

    // Web navigation states
    fun updateWebState(url: String, title: String, back: Boolean, forward: Boolean, loading: Boolean, progress: Int) {
        _currentUrl.value = url
        _currentTitle.value = title
        _canGoBack.value = back
        _canGoForward.value = forward
        _isLoading.value = loading
        _loadingProgress.value = progress
    }

    // Bookmarks operations
    fun addBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch {
            dao.insertBookmark(bookmark)
        }
    }

    /**
     * Saves the currently open page as a favorite on the active account,
     * creating a default account first if none exists yet.
     */
    fun addCurrentPageToFavorites(title: String, url: String) {
        viewModelScope.launch {
            val app = _webApp.value ?: return@launch
            var account = _activeAccount.value
            if (account == null) {
                account = dao.getAccountsForWebApp(app.id).first().firstOrNull()
                    ?: AccountEntity(
                        id = UUID.randomUUID().toString(),
                        webAppId = app.id,
                        name = "Principal",
                        iconName = "Person",
                        colorHex = "#80D8FF",
                        isDefault = true
                    ).also { dao.insertAccount(it) }
                _activeAccount.value = account
            }
            val safeUrl = url.ifBlank { app.url }
            dao.insertBookmark(
                BookmarkEntity(
                    id = UUID.randomUUID().toString(),
                    accountId = account.id,
                    webAppId = app.id,
                    title = title.ifBlank { safeUrl },
                    url = safeUrl,
                    iconName = "Bookmark",
                    colorHex = account.colorHex,
                    orderIndex = _bookmarks.value.size
                )
            )
        }
    }

    fun deleteBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch {
            dao.deleteBookmark(bookmark)
        }
    }

    fun reorderBookmarks(reordered: List<BookmarkEntity>) {
        _bookmarks.value = reordered
        viewModelScope.launch {
            reordered.forEach { dao.updateBookmark(it) }
        }
    }

    // Accounts operations
    fun saveAccount(account: AccountEntity) {
        viewModelScope.launch {
            dao.insertAccount(account)
        }
    }

    fun deleteAccount(account: AccountEntity) {
        viewModelScope.launch {
            dao.deleteAccount(account)
            dao.deleteBookmarksForAccount(account.id)
            if (_activeAccount.value?.id == account.id) {
                _activeAccount.value = _accounts.value.firstOrNull { it.id != account.id }
            }
        }
    }

    // Userscript operations
    fun saveUserscript(script: UserscriptEntity) {
        viewModelScope.launch {
            dao.insertUserscript(script)
        }
    }

    fun deleteUserscript(script: UserscriptEntity) {
        viewModelScope.launch {
            dao.deleteUserscript(script)
        }
    }

    // Custom CSS operations
    fun saveCustomCss(css: CustomCssEntity) {
        viewModelScope.launch {
            dao.insertCustomCss(css)
        }
    }

    fun deleteCustomCss(css: CustomCssEntity) {
        viewModelScope.launch {
            dao.deleteCustomCss(css)
        }
    }
}
