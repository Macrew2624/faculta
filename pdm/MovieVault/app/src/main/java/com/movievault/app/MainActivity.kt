package com.movievault.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import com.movievault.app.data.preferences.PreferencesRepository
import com.movievault.app.navigation.MovieVaultApp
import com.movievault.app.ui.theme.MovieVaultTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val preferencesRepository = PreferencesRepository(applicationContext)
        setContent {
            val darkThemeEnabled by preferencesRepository.darkThemeEnabled.collectAsStateWithLifecycle(initialValue = true)
            MovieVaultTheme(darkTheme = darkThemeEnabled) {
                MovieVaultApp(preferencesRepository)
            }
        }
    }
}
