package app.pertinho.app

import androidx.compose.runtime.Composable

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
