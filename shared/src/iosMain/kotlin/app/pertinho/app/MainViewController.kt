@file:OptIn(ExperimentalSettingsImplementation::class)

package app.pertinho.app

import androidx.compose.ui.window.ComposeUIViewController
import com.russhwolf.settings.ExperimentalSettingsImplementation
import com.russhwolf.settings.KeychainSettings
import platform.UIKit.UIView
import platform.UIKit.UIViewController

/** Implementado em Swift, onde a biblioteca do WebRTC é usada diretamente. */
interface IosCallEngine : CallEngine {
    fun makeVideoView(local: Boolean): UIView
}

/** Chamado pelo Swift em iosApp/iosApp/PertinhoApp.swift. O token de acesso fica no Keychain. */
@Suppress("unused", "FunctionName")
fun MainViewController(serverUrl: String, newCallEngine: () -> IosCallEngine): UIViewController {
    val settings = KeychainSettings("app.pertinho")
    return ComposeUIViewController { PertinhoApp(serverUrl, settings, newCallEngine) }
}
