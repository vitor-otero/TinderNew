package app.pertinho.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Devolve uma função que abre a galeria. A foto chega em JPEG, já reduzida e na orientação certa. */
@Composable
expect fun rememberPhotoPicker(onPhoto: (ByteArray) -> Unit, onError: () -> Unit): () -> Unit

/** Devolve uma função que pede permissão e lê a posição aproximada uma única vez. */
@Composable
expect fun rememberLocationReader(onLocation: (Double, Double) -> Unit, onError: () -> Unit): () -> Unit

/** Botão ou gesto de voltar do Android. No iOS a volta é pelo botão da tela. */
@Composable
expect fun OnBack(enabled: Boolean = true, action: () -> Unit)

/** Hora se for hoje, senão dia e mês, no fuso do aparelho. */
expect fun shortTime(epochMillis: Long): String

/** Código do idioma do celular, como "pt". */
expect fun deviceLanguage(): String

/** Imagem da câmera de um dos lados da chamada. */
@Composable
expect fun CallVideo(engine: CallEngine, local: Boolean, modifier: Modifier)

/** Devolve uma função que pede microfone (e câmera, se [video]) e só então segue. */
@Composable
expect fun rememberCallPermission(video: Boolean, onGranted: () -> Unit, onDenied: () -> Unit): () -> Unit

/** Toca enquanto estiver na tela. */
@Composable
expect fun Ringing()

@Composable
expect fun KeepScreenOn()
