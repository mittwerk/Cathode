/*
 * Copyright (c) 2025-2026 mittwerk
 *
 * This program is free software: you can redistribute it and/or modify it under
 * the terms of the GNU General Public License as published by the Free Software Foundation,
 * either version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.
 * If not, see <https://www.gnu.org/licenses/>.
 */

package dev.taureg.cathode

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.os.LocaleListCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bumble.appyx.core.integration.NodeHost
import com.bumble.appyx.core.integrationpoint.NodeActivity
import dagger.hilt.android.AndroidEntryPoint
import dev.taureg.cathode.core.common.PipHandler
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.theme.CathodeTheme
import dev.taureg.cathode.core.domain.SettingsRepository
import dev.taureg.cathode.core.domain.ThemeMode
import dev.taureg.cathode.data.proxy.ProxyManager
import dev.taureg.cathode.ui.navigation.RootNode
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : NodeActivity(), PipHandler {

    private val requestNotificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            // Notification permission handled
        }

    override var onUserLeaveHintCallback: (() -> Unit)? = null

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        onUserLeaveHintCallback?.invoke()
    }

    @Inject
    lateinit var proxyManager: ProxyManager

    @Inject
    lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val prefs = getSharedPreferences("cathode_ui_prefs", MODE_PRIVATE)
            val alreadyAsked = prefs.getBoolean("notification_permission_asked", false)
            if (!alreadyAsked && ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                prefs.edit { putBoolean("notification_permission_asked", true) }
                requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    settingsRepository.languageFlow.collect { languageCode ->
                        val currentLocales = AppCompatDelegate.getApplicationLocales()
                        val requestedLocales =
                            if (languageCode.isBlank()) {
                                LocaleListCompat.getEmptyLocaleList()
                            } else {
                                LocaleListCompat.forLanguageTags(languageCode)
                            }

                        if (currentLocales != requestedLocales) {
                            AppCompatDelegate.setApplicationLocales(requestedLocales)
                        }
                    }
                }

                launch {
                    proxyManager.fatalErrors.collect {
                        Toast.makeText(
                            this@MainActivity,
                            getString(R.string.tor_proxy_failed_toast),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }

        setContent {
            val themeMode by settingsRepository.themeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val systemInDark = isSystemInDarkTheme()
            val isDarkTheme = remember(themeMode, systemInDark) {
                when (themeMode) {
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                    ThemeMode.SYSTEM -> systemInDark
                }
            }

            LaunchedEffect(isDarkTheme) {
                val scrimLight = Color.argb(0x80, 0x1B, 0x1B, 0x1B)
                enableEdgeToEdge(
                    statusBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, scrimLight)
                    },
                    navigationBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, scrimLight)
                    },
                )
            }

            CathodeTheme(darkTheme = isDarkTheme) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    NodeHost(integrationPoint = appyxV1IntegrationPoint) { buildContext ->
                        RootNode(buildContext)
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        onUserLeaveHintCallback = null
    }
}
