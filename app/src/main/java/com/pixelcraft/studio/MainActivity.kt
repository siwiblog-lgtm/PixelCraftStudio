package com.pixelcraft.studio

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.pixelcraft.studio.core.ads.AdManager
import com.pixelcraft.studio.core.datastore.AppSettings
import com.pixelcraft.studio.core.datastore.SettingsDataStore
import com.pixelcraft.studio.core.debug.CrashReportDialog
import com.pixelcraft.studio.core.debug.CrashReporter
import com.pixelcraft.studio.core.theme.PixelCraftTheme
import com.pixelcraft.studio.data.LocalStorageManager
import com.pixelcraft.studio.design.DesignProjectStore
import com.pixelcraft.studio.design.DesignScreen
import com.pixelcraft.studio.model.PixelCanvasDocument
import com.pixelcraft.studio.photo.PhotoEditorScreen
import com.pixelcraft.studio.ui.screens.EditorScreen
import com.pixelcraft.studio.ui.screens.HomeScreen
import com.pixelcraft.studio.ui.screens.SettingsScreen
import java.util.Locale

private enum class AppRoute {
    HOME,
    EDITOR,
    PHOTO,
    DESIGN,
    SETTINGS
}

class MainActivity : ComponentActivity() {

    private lateinit var settingsDataStore: SettingsDataStore
    private lateinit var storageManager: LocalStorageManager
    private lateinit var designStore: DesignProjectStore
    private lateinit var adManager: AdManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReporter.install(applicationContext)
        enableEdgeToEdge()

        settingsDataStore = SettingsDataStore(applicationContext)
        storageManager = LocalStorageManager(applicationContext)
        designStore = DesignProjectStore(applicationContext)
        adManager = AdManager(this)
        adManager.initializeSdk()

        setContent {
            PixelCraftApp(
                settingsDataStore = settingsDataStore,
                storageManager = storageManager,
                designStore = designStore,
                adManager = adManager
            )
        }
    }
}

@Composable
private fun PixelCraftApp(
    settingsDataStore: SettingsDataStore,
    storageManager: LocalStorageManager,
    designStore: DesignProjectStore,
    adManager: AdManager
) {
    val baseContext = LocalContext.current
    val activity = baseContext as? Activity
    val settings by settingsDataStore.settingsFlow.collectAsState(initial = AppSettings())

    // The route is saved, so rotating the phone keeps you on the same screen.
    var routeName by rememberSaveable { mutableStateOf(AppRoute.HOME.name) }
    val currentRoute = runCatching { AppRoute.valueOf(routeName) }.getOrDefault(AppRoute.HOME)

    var activeDocument by remember { mutableStateOf<PixelCanvasDocument?>(null) }
    var activeDesignId by rememberSaveable { mutableStateOf("") }
    var crashReport by rememberSaveable { mutableStateOf(CrashReporter.readAndClear(baseContext)) }

    // A full-screen ad may appear only when the user returns home from an
    // editor (a natural transition), never while editing, saving or exporting.
    var previousRouteName by remember { mutableStateOf(AppRoute.HOME.name) }
    LaunchedEffect(routeName) {
        val previous = previousRouteName
        previousRouteName = routeName
        val leftEditor = routeName == AppRoute.HOME.name && (
            previous == AppRoute.EDITOR.name ||
                previous == AppRoute.PHOTO.name ||
                previous == AppRoute.DESIGN.name
            )
        if (leftEditor && activity != null) {
            adManager.showInterstitialAtTransition(activity)
        }
    }

    val localizedContext = remember(baseContext, settings.languageCode) {
        createLocalizedContext(baseContext, settings.languageCode)
    }

    val isRtl = remember(localizedContext, settings.forceRtl) {
        settings.forceRtl ?: (
            localizedContext.resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
            )
    }

    BackHandler(enabled = currentRoute != AppRoute.HOME) {
        routeName = AppRoute.HOME.name
    }

    PixelCraftTheme {
        androidx.compose.runtime.CompositionLocalProvider(LocalContext provides localizedContext) {
            when (currentRoute) {
                AppRoute.HOME -> {
                    HomeScreen(
                        storageManager = storageManager,
                        adManager = adManager,
                        isRtl = isRtl,
                        onOpenDocument = { doc ->
                            activeDocument = doc
                            routeName = AppRoute.EDITOR.name
                        },
                        onOpenSettings = {
                            routeName = AppRoute.SETTINGS.name
                        },
                        onOpenPhotoEditor = {
                            routeName = AppRoute.PHOTO.name
                        },
                        onOpenDesign = { id ->
                            activeDesignId = id
                            routeName = AppRoute.DESIGN.name
                        },
                        designStore = designStore
                    )
                }

                AppRoute.EDITOR -> {
                    val doc = activeDocument
                    if (doc != null) {
                        EditorScreen(
                            initialDocument = doc,
                            settings = settings,
                            settingsDataStore = settingsDataStore,
                            storageManager = storageManager,
                            adManager = adManager,
                            isRtl = isRtl,
                            onNavigateBack = {
                                routeName = AppRoute.HOME.name
                            }
                        )
                    } else {
                        routeName = AppRoute.HOME.name
                    }
                }

                AppRoute.PHOTO -> {
                    PhotoEditorScreen(
                        isRtl = isRtl,
                        onNavigateBack = {
                            routeName = AppRoute.HOME.name
                        }
                    )
                }

                AppRoute.DESIGN -> {
                    if (activeDesignId.isBlank()) {
                        routeName = AppRoute.HOME.name
                    } else {
                        DesignScreen(
                            projectId = activeDesignId,
                            store = designStore,
                            isRtl = isRtl,
                            onNavigateBack = {
                                routeName = AppRoute.HOME.name
                            }
                        )
                    }
                }

                AppRoute.SETTINGS -> {
                    SettingsScreen(
                        settings = settings,
                        settingsDataStore = settingsDataStore,
                        adManager = adManager,
                        isRtl = isRtl,
                        onNavigateBack = {
                            routeName = AppRoute.HOME.name
                        }
                    )
                }
            }

            val report = crashReport
            if (report != null) {
                CrashReportDialog(
                    report = report,
                    onDismiss = { crashReport = null }
                )
            }
        }
    }
}

private fun createLocalizedContext(context: Context, languageCode: String): Context {
    if (languageCode == "system" || languageCode.isBlank()) {
        return context
    }
    val locale = Locale(languageCode)
    Locale.setDefault(locale)
    val config = Configuration(context.resources.configuration).apply {
        setLocale(locale)
        setLayoutDirection(locale)
    }
    return context.createConfigurationContext(config)
}
