package com.example.data.settings

import android.content.Context
import android.content.SharedPreferences
import android.webkit.WebView
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import java.util.concurrent.CopyOnWriteArrayList

val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "theme_preferences")

enum class ThemeMode(val storageKey: String, val displayName: String) {
    SYSTEM("SYSTEM", "System Default"),
    LIGHT("LIGHT", "Light Mode ☀️"),
    DARK("DARK", "Dark Mode 🌙");

    companion object {
        fun fromKey(key: String?): ThemeMode {
            if (key.isNullOrBlank()) return SYSTEM
            return entries.firstOrNull { it.storageKey.equals(key.trim(), ignoreCase = true) } ?: SYSTEM
        }
    }
}

enum class TextureType(val storageKey: String, val displayName: String) {
    NONE("NONE", "Clean Smooth Surface"),
    HEXAGONAL_MESH("HEXAGONAL_MESH", "Hexagonal Molecular Mesh"),
    ORGANIC_GRAIN("ORGANIC_GRAIN", "Lab Filter-Paper Grain"),
    ENGINEERING_DOT_GRID("ENGINEERING_DOT_GRID", "Engineering Dot-Grid"),
    CROSS_LINKED_MICRO_GRID("CROSS_LINKED_MICRO_GRID", "Cross-Linked Micro-Grid");

    companion object {
        fun fromKey(key: String?): TextureType {
            if (key.isNullOrBlank()) return NONE
            return entries.firstOrNull { it.storageKey.equals(key.trim(), ignoreCase = true) } ?: NONE
        }
    }
}

enum class AppScientificPalette(
    val storageKey: String,
    val title: String,
    val subtitle: String,
    val defaultTexture: TextureType
) {
    CLASSIC_LABCALC(
        storageKey = "CLASSIC_LABCALC",
        title = "Classic LabCalc",
        subtitle = "Royal Purple",
        defaultTexture = TextureType.NONE
    ),
    BIOTECHNOLOGY(
        storageKey = "BIOTECHNOLOGY",
        title = "Biotechnology",
        subtitle = "Bio-Cyan & Teal",
        defaultTexture = TextureType.HEXAGONAL_MESH
    ),
    GREEN_CHEMISTRY(
        storageKey = "GREEN_CHEMISTRY",
        title = "Green Chemistry",
        subtitle = "Emerald & Sage",
        defaultTexture = TextureType.ORGANIC_GRAIN
    ),
    ANALYTICAL_SPECTROSCOPY(
        storageKey = "ANALYTICAL_SPECTROSCOPY",
        title = "Analytical & Spectroscopy",
        subtitle = "Cobalt & Indigo",
        defaultTexture = TextureType.ENGINEERING_DOT_GRID
    ),
    POLYMER_MATERIALS(
        storageKey = "POLYMER_MATERIALS",
        title = "Polymer & Materials",
        subtitle = "Amber & Slate",
        defaultTexture = TextureType.CROSS_LINKED_MICRO_GRID
    );

    companion object {
        fun fromKey(key: String?): AppScientificPalette {
            if (key.isNullOrBlank()) return CLASSIC_LABCALC
            return entries.firstOrNull { it.storageKey.equals(key.trim(), ignoreCase = true) } ?: CLASSIC_LABCALC
        }
    }
}

/**
 * Manages the dynamic application theme state:
 * - [themeMode]: System Default, Light Mode, Dark Mode
 * - [selectedPalette]: Scientific Color Palette (`AppScientificPalette`)
 * - [enableSurfaceTexture]: Subtle background canvas micro-texture toggle (default `true`)
 *
 * Backed by both DataStore and SharedPreferences for instant cold-start reads,
 * universal backup/restore compatibility, and real-time reactive UI updates across
 * Jetpack Compose and active WebViews.
 */
class ThemePreferencesRepository private constructor(context: Context) {

    private val appContext: Context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(SHARED_PREFS_NAME, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(loadInitialThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _selectedPalette = MutableStateFlow(loadInitialScientificPalette())
    val selectedPalette: StateFlow<AppScientificPalette> = _selectedPalette.asStateFlow()

    private val _enableSurfaceTexture = MutableStateFlow(loadInitialEnableSurfaceTexture())
    val enableSurfaceTexture: StateFlow<Boolean> = _enableSurfaceTexture.asStateFlow()

    private val activeWebViews = CopyOnWriteArrayList<WeakReference<WebView>>()

    init {
        val hadModeInPrefs = prefs.contains(KEY_THEME_MODE)
        val hadPaletteInPrefs = prefs.contains(KEY_SCIENTIFIC_PALETTE)
        val hadTextureInPrefs = prefs.contains(KEY_ENABLE_SURFACE_TEXTURE)

        // Ensure SharedPreferences has initial keys seeded so BackupRestoreManager always exports them
        val editor = prefs.edit()
        if (!hadModeInPrefs) {
            editor.putString(KEY_THEME_MODE, _themeMode.value.storageKey)
        }
        if (!hadPaletteInPrefs) {
            editor.putString(KEY_SCIENTIFIC_PALETTE, _selectedPalette.value.storageKey)
        }
        if (!hadTextureInPrefs) {
            editor.putBoolean(KEY_ENABLE_SURFACE_TEXTURE, _enableSurfaceTexture.value)
        }
        if (!hadModeInPrefs || !hadPaletteInPrefs || !hadTextureInPrefs) {
            editor.apply()
        }

        scope.launch {
            try {
                val preferences = appContext.themeDataStore.data.first()
                val storedMode = preferences[THEME_MODE_PREF_KEY]
                val storedPalette = preferences[SCIENTIFIC_PALETTE_PREF_KEY]
                val storedTexture = preferences[ENABLE_SURFACE_TEXTURE_PREF_KEY]

                if (!hadModeInPrefs && storedMode != null) {
                    val parsedMode = ThemeMode.fromKey(storedMode)
                    _themeMode.value = parsedMode
                    prefs.edit().putString(KEY_THEME_MODE, parsedMode.storageKey).apply()
                }
                if (!hadPaletteInPrefs && storedPalette != null) {
                    val parsedPalette = AppScientificPalette.fromKey(storedPalette)
                    _selectedPalette.value = parsedPalette
                    prefs.edit().putString(KEY_SCIENTIFIC_PALETTE, parsedPalette.storageKey).apply()
                }
                if (!hadTextureInPrefs && storedTexture != null) {
                    _enableSurfaceTexture.value = storedTexture
                    prefs.edit().putBoolean(KEY_ENABLE_SURFACE_TEXTURE, storedTexture).apply()
                }

                // Ensure DataStore is synced with current state
                appContext.themeDataStore.edit { mutablePrefs ->
                    mutablePrefs[THEME_MODE_PREF_KEY] = _themeMode.value.storageKey
                    mutablePrefs[SCIENTIFIC_PALETTE_PREF_KEY] = _selectedPalette.value.storageKey
                    mutablePrefs[ENABLE_SURFACE_TEXTURE_PREF_KEY] = _enableSurfaceTexture.value
                }
            } catch (_: Exception) {
                // Fallback to SharedPreferences values already loaded in StateFlows
            }
        }
    }

    private fun loadInitialThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.storageKey)
        return ThemeMode.fromKey(raw)
    }

    private fun loadInitialScientificPalette(): AppScientificPalette {
        val raw = prefs.getString(KEY_SCIENTIFIC_PALETTE, AppScientificPalette.CLASSIC_LABCALC.storageKey)
        return AppScientificPalette.fromKey(raw)
    }

    private fun loadInitialEnableSurfaceTexture(): Boolean {
        return prefs.getBoolean(KEY_ENABLE_SURFACE_TEXTURE, true)
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        prefs.edit().putString(KEY_THEME_MODE, mode.storageKey).apply()
        scope.launch {
            try {
                appContext.themeDataStore.edit { mutablePrefs ->
                    mutablePrefs[THEME_MODE_PREF_KEY] = mode.storageKey
                }
            } catch (_: Exception) {}
        }
        notifyActiveWebViews(mode, _selectedPalette.value)
    }

    fun setScientificPalette(palette: AppScientificPalette) {
        _selectedPalette.value = palette
        prefs.edit().putString(KEY_SCIENTIFIC_PALETTE, palette.storageKey).apply()
        scope.launch {
            try {
                appContext.themeDataStore.edit { mutablePrefs ->
                    mutablePrefs[SCIENTIFIC_PALETTE_PREF_KEY] = palette.storageKey
                }
            } catch (_: Exception) {}
        }
        notifyActiveWebViews(_themeMode.value, palette)
    }

    fun setEnableSurfaceTexture(enabled: Boolean) {
        _enableSurfaceTexture.value = enabled
        prefs.edit().putBoolean(KEY_ENABLE_SURFACE_TEXTURE, enabled).apply()
        scope.launch {
            try {
                appContext.themeDataStore.edit { mutablePrefs ->
                    mutablePrefs[ENABLE_SURFACE_TEXTURE_PREF_KEY] = enabled
                }
            } catch (_: Exception) {}
        }
    }

    /**
     * Reloads theme mode, scientific palette, and surface texture toggle from
     * SharedPreferences/DataStore after a backup restore.
     */
    fun reloadFromPreferences() {
        val updatedMode = loadInitialThemeMode()
        val updatedPalette = loadInitialScientificPalette()
        val updatedTexture = loadInitialEnableSurfaceTexture()

        _themeMode.value = updatedMode
        _selectedPalette.value = updatedPalette
        _enableSurfaceTexture.value = updatedTexture

        scope.launch {
            try {
                appContext.themeDataStore.edit { mutablePrefs ->
                    mutablePrefs[THEME_MODE_PREF_KEY] = updatedMode.storageKey
                    mutablePrefs[SCIENTIFIC_PALETTE_PREF_KEY] = updatedPalette.storageKey
                    mutablePrefs[ENABLE_SURFACE_TEXTURE_PREF_KEY] = updatedTexture
                }
            } catch (_: Exception) {}
        }
        notifyActiveWebViews(updatedMode, updatedPalette)
    }

    /**
     * Registers a WebView to receive automatic dark/light and palette theme synchronization.
     */
    fun registerWebView(webView: WebView, isSystemDark: Boolean = false) {
        cleanupDeadWebViews()
        if (activeWebViews.none { it.get() === webView }) {
            activeWebViews.add(WeakReference(webView))
        }
        syncThemeToWebView(webView, _themeMode.value, isSystemDark, _selectedPalette.value)
    }

    fun unregisterWebView(webView: WebView) {
        activeWebViews.removeAll { it.get() == null || it.get() === webView }
    }

    private fun cleanupDeadWebViews() {
        activeWebViews.removeAll { it.get() == null }
    }

    private fun notifyActiveWebViews(
        mode: ThemeMode,
        palette: AppScientificPalette = _selectedPalette.value
    ) {
        cleanupDeadWebViews()
        activeWebViews.forEach { ref ->
            ref.get()?.let { webView ->
                webView.post {
                    syncThemeToWebView(webView, mode, isSystemDark = false, palette = palette)
                }
            }
        }
    }

    /**
     * Injects the current theme state into a WebView's localStorage, DOM attributes,
     * and dispatches a custom event so embedded web apps can react immediately.
     */
    fun syncThemeToWebView(
        webView: WebView,
        mode: ThemeMode = _themeMode.value,
        isSystemDark: Boolean = false,
        palette: AppScientificPalette = _selectedPalette.value
    ) {
        val isDark = when (mode) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> isSystemDark
        }
        val modeValue = mode.storageKey.lowercase()
        val paletteValue = palette.storageKey.lowercase()
        val jsScript = """
            (function() {
                try {
                    localStorage.setItem('labcalc_theme_mode', '$modeValue');
                    localStorage.setItem('labcalc_dark_mode', '${if (isDark) "true" else "false"}');
                    localStorage.setItem('labcalc_scientific_palette', '$paletteValue');
                    if (document && document.documentElement) {
                        document.documentElement.setAttribute('data-theme', '${if (isDark) "dark" else "light"}');
                        document.documentElement.setAttribute('data-palette', '$paletteValue');
                        document.documentElement.classList.toggle('dark', $isDark);
                    }
                    if (document && document.body) {
                        document.body.setAttribute('data-theme', '${if (isDark) "dark" else "light"}');
                        document.body.setAttribute('data-palette', '$paletteValue');
                        document.body.classList.toggle('dark', $isDark);
                    }
                    window.dispatchEvent(new CustomEvent('labcalc-theme-changed', {
                        detail: { themeMode: '$modeValue', isDark: $isDark, palette: '$paletteValue' }
                    }));
                } catch (e) {}
            })();
        """.trimIndent()
        try {
            webView.evaluateJavascript(jsScript, null)
        } catch (_: Exception) {}
    }

    companion object {
        const val SHARED_PREFS_NAME = "app_theme_prefs"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_SCIENTIFIC_PALETTE = "scientific_palette"
        const val KEY_ENABLE_SURFACE_TEXTURE = "enable_surface_texture"

        val THEME_MODE_PREF_KEY = stringPreferencesKey("theme_mode")
        val SCIENTIFIC_PALETTE_PREF_KEY = stringPreferencesKey("scientific_palette")
        val ENABLE_SURFACE_TEXTURE_PREF_KEY = booleanPreferencesKey("enable_surface_texture")

        @Volatile
        private var INSTANCE: ThemePreferencesRepository? = null

        fun getInstance(context: Context): ThemePreferencesRepository {
            val appCtx = context.applicationContext
            val existing = INSTANCE
            if (existing != null && existing.appContext === appCtx) {
                return existing
            }
            return synchronized(this) {
                val current = INSTANCE
                if (current != null && current.appContext === appCtx) {
                    current
                } else {
                    ThemePreferencesRepository(appCtx).also { INSTANCE = it }
                }
            }
        }
    }
}
