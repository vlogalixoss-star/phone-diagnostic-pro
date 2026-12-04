package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ThemeMode
import com.example.ui.SpeedCleanApp
import com.example.ui.theme.SpeedCleanTheme
import com.example.ui.viewmodel.FileManagerViewModel
import com.example.ui.viewmodel.MainScannerViewModel
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val appContainer by lazy { (application as SpeedCleanApplication).container }

    private val mainViewModel: MainScannerViewModel by viewModels {
        MainScannerViewModel.Factory(appContainer)
    }

    private val fileManagerViewModel: FileManagerViewModel by viewModels {
        FileManagerViewModel.Factory(appContainer)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val themeMode by mainViewModel.themeMode.collectAsStateWithLifecycle()
            val languageCode by mainViewModel.languageCode.collectAsStateWithLifecycle()
            val adConsentMode by mainViewModel.adConsentMode.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                appContainer.adManager.requestConsentAndInitialize(this@MainActivity, adConsentMode)
            }

            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LocalizedCompositionWrapper(languageCode = languageCode) { isArabic ->
                SpeedCleanTheme(
                    darkTheme = darkTheme,
                    isArabic = isArabic
                ) {
                    SpeedCleanApp(
                        mainViewModel = mainViewModel,
                        fileManagerViewModel = fileManagerViewModel,
                        adManager = appContainer.adManager
                    )
                }
            }
        }
    }
}

@Composable
private fun LocalizedCompositionWrapper(
    languageCode: String,
    content: @Composable (isArabic: Boolean) -> Unit
) {
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val resultRegistryOwner = LocalActivityResultRegistryOwner.current
    val backDispatcherOwner = LocalOnBackPressedDispatcherOwner.current

    val targetLocale = remember(languageCode, baseConfig) {
        if (languageCode == "system") {
            baseConfig.locales[0] ?: Locale.getDefault()
        } else {
            Locale.forLanguageTag(languageCode)
        }
    }

    val (wrappedContext, localizedConfig) = remember(baseContext, targetLocale, baseConfig) {
        createLocalizedActivityContext(baseContext, targetLocale, baseConfig)
    }

    val isArabic = targetLocale.language == "ar"
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    val providedValues = buildList {
        add(LocalContext provides wrappedContext)
        add(LocalConfiguration provides localizedConfig)
        add(LocalLayoutDirection provides layoutDirection)
        if (resultRegistryOwner != null) {
            add(LocalActivityResultRegistryOwner provides resultRegistryOwner)
        }
        if (backDispatcherOwner != null) {
            add(LocalOnBackPressedDispatcherOwner provides backDispatcherOwner)
        }
    }.toTypedArray()

    CompositionLocalProvider(*providedValues) {
        content(isArabic)
    }
}

private class LocalizedContextWrapper(
    base: Context,
    private val localizedResources: Resources
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
    override fun getAssets(): AssetManager = localizedResources.assets
}

private fun createLocalizedActivityContext(
    baseContext: Context,
    locale: Locale,
    baseConfig: Configuration
): Pair<Context, Configuration> {
    Locale.setDefault(locale)
    val config = Configuration(baseConfig).apply {
        setLocale(locale)
        setLayoutDirection(locale)
    }
    val configContext = baseContext.createConfigurationContext(config)
    val wrapped = LocalizedContextWrapper(baseContext, configContext.resources)
    return wrapped to configContext.resources.configuration
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
