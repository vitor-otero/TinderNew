@file:OptIn(ExperimentalSettingsImplementation::class)

package app.pertinho.app

import androidx.compose.ui.window.ComposeUIViewController
import com.russhwolf.settings.ExperimentalSettingsImplementation
import com.russhwolf.settings.KeychainSettings
import platform.UIKit.UIViewController

/** Chamado pelo Swift em iosApp/iosApp/PertinhoApp.swift. O token de acesso fica no Keychain. */
@Suppress("unused", "FunctionName")
fun MainViewController(serverUrl: String): UIViewController {
    val settings = KeychainSettings("app.pertinho")
    return ComposeUIViewController { PertinhoApp(serverUrl, settings) }
}
