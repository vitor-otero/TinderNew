package app.pertinho.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.russhwolf.settings.Settings

@Composable
fun PertinhoApp(serverUrl: String, settings: Settings) {
    val model = viewModel { AppModel(Api(serverUrl), settings) }
    PertinhoTheme { Root(model) }
}

@Composable
private fun Root(model: AppModel) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(model) { for (text in model.notices) snackbar.showSnackbar(text) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box {
            when (model.phase) {
                Phase.LOADING -> Centered { CircularProgressIndicator() }
                Phase.OFFLINE -> Centered {
                    Message("Não conseguimos falar com o servidor", "Confira sua internet e tente de novo.")
                    Button(onClick = model::start) { Text("Tentar de novo") }
                }
                Phase.LOGGED_OUT -> AuthScreen(model)
                Phase.READY -> Home(model)
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 72.dp))
        }
    }
}

private class TabItem(val tab: Tab, val label: String, val icon: ImageVector)

private val tabs = listOf(
    TabItem(Tab.DISCOVER, "Descobrir", Icons.Filled.Style),
    TabItem(Tab.SEARCH, "Buscar", Icons.Filled.Search),
    TabItem(Tab.LIKES, "Curtidas", Icons.Filled.Favorite),
    TabItem(Tab.MATCHES, "Conversas", Icons.Filled.Forum),
    TabItem(Tab.PROFILE, "Perfil", Icons.Filled.Person),
)

@Composable
private fun Home(model: AppModel) {
    OnBack(model.tab != Tab.DISCOVER) { model.tab = Tab.DISCOVER }
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            NavigationBar {
                tabs.forEach { item ->
                    val count = when (item.tab) {
                        Tab.LIKES -> model.likes.size
                        Tab.MATCHES -> model.matches.sumOf { it.unread }
                        else -> 0
                    }
                    NavigationBarItem(
                        selected = model.tab == item.tab,
                        onClick = { model.tab = item.tab },
                        icon = {
                            BadgedBox(badge = { if (count > 0) Badge { Text(if (count > 99) "99+" else "$count") } }) {
                                Icon(item.icon, null)
                            }
                        },
                        label = { Text(item.label, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {
            when (model.tab) {
                Tab.DISCOVER -> DiscoverScreen(model)
                Tab.SEARCH -> SearchScreen(model)
                Tab.LIKES -> LikesScreen(model)
                Tab.MATCHES -> MatchesScreen(model)
                Tab.PROFILE -> ProfileScreen(model)
            }
        }
    }

    model.overlays.lastOrNull()?.let { overlay ->
        val close = { model.overlays.removeAll { it == overlay }; Unit }
        OnBack(action = close)
        Surface(Modifier.fillMaxSize()) {
            when (overlay) {
                is Overlay.Chat -> ChatScreen(model, overlay.matchId, close)
                is Overlay.Profile -> ProfileDetail(model, overlay, close)
            }
        }
    }

    model.newMatch?.let { match -> MatchDialog(model, match) }
}

@Composable
private fun MatchDialog(model: AppModel, match: app.pertinho.core.Match) {
    Dialog(onDismissRequest = { model.newMatch = null }) {
        Surface(shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                ProfilePhoto(model, match.profile, Modifier.size(140.dp), round = true)
                Text("Vocês se curtiram!", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(
                    "${match.profile.name} também quer conhecer você.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                )
                Button(onClick = { model.openChat(match.id) }, Modifier.fillMaxWidth()) { Text("Mandar mensagem") }
                TextButton(onClick = { model.newMatch = null }) { Text("Agora não") }
            }
        }
    }
}

/** A marca: dois círculos que se aproximam até se encontrar. */
@Composable
fun Logo(modifier: Modifier = Modifier) {
    Canvas(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val r = size.height / 2
        drawCircle(Color(0xFFF2A541), r, Offset(r, r))
        drawCircle(Color(0xFFC65B8E), r, Offset(size.width - r, r), blendMode = BlendMode.Multiply)
        drawCircle(Color(0xFFC65B8E), r, Offset(size.width - r, r), blendMode = BlendMode.DstOver)
    }
}

@Composable
fun Centered(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().padding(32.dp),
    Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    Alignment.CenterHorizontally,
    content,
)

@Composable
fun Message(title: String, text: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}
