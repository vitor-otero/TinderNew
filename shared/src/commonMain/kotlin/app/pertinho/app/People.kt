package app.pertinho.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pertinho.core.*
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlin.math.abs

private val Yes = Color(0xFF2E9E6B)
private val No = Color(0xFFD0453B)

// Descobrir

@Composable
fun DiscoverScreen(model: AppModel) {
    val top = model.deck.firstOrNull()
    Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).widthIn(max = 560.dp).fillMaxWidth()) {
            when {
                top != null -> {
                    model.deck.getOrNull(1)?.let { next ->
                        key(next.id) { ProfileCard(model, next, Modifier.fillMaxSize().graphicsLayer { scaleX = .96f; scaleY = .96f }) }
                    }
                    key(top.id) { SwipeCard(model, top) }
                }
                model.deckLoading -> Centered { CircularProgressIndicator() }
                else -> Centered {
                    Icon(Icons.Filled.TravelExplore, null, Modifier.size(56.dp), MaterialTheme.colorScheme.primary)
                    Message("Você viu todo mundo por aqui", "Aumente a distância ou a faixa de idade no seu perfil, ou volte mais tarde.")
                    Button(onClick = model::loadDeck) { Text("Procurar de novo") }
                }
            }
        }
        Row(
            Modifier.padding(top = 12.dp), Arrangement.spacedBy(20.dp), Alignment.CenterVertically,
        ) {
            RoundAction(Icons.AutoMirrored.Filled.Undo, "Desfazer", MaterialTheme.colorScheme.secondary, 48, !model.busy, model::undo)
            RoundAction(Icons.Filled.Close, "Passar", No, 64, top != null) { top?.let { model.swipe(it, SwipeAction.PASS) } }
            RoundAction(Icons.Filled.Favorite, "Curtir", Yes, 64, top != null) { top?.let { model.swipe(it, SwipeAction.LIKE) } }
            RoundAction(Icons.Filled.Info, "Ver perfil", MaterialTheme.colorScheme.primary, 48, top != null) {
                top?.let { model.overlays += Overlay.Profile(it, canSwipe = true) }
            }
        }
    }
}

@Composable
private fun RoundAction(icon: ImageVector, label: String, color: Color, size: Int, enabled: Boolean, onClick: () -> Unit) {
    FilledIconButton(
        onClick, Modifier.size(size.dp), enabled,
        colors = IconButtonDefaults.filledIconButtonColors(MaterialTheme.colorScheme.surfaceContainerHigh, color),
    ) { Icon(icon, label, Modifier.size((size / 2).dp)) }
}

@Composable
private fun SwipeCard(model: AppModel, profile: PublicProfile) {
    val offset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val scope = rememberCoroutineScope()
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer {
                translationX = offset.value.x
                translationY = offset.value.y
                rotationZ = offset.value.x / size.width * 12f
            }
            .pointerInput(profile.id) {
                detectDragGestures(
                    onDragEnd = {
                        val x = offset.value.x
                        scope.launch {
                            if (abs(x) > size.width * .28f) {
                                offset.animateTo(Offset(if (x > 0) size.width * 1.5f else -size.width * 1.5f, offset.value.y), tween(180))
                                model.swipe(profile, if (x > 0) SwipeAction.LIKE else SwipeAction.PASS)
                            } else {
                                offset.animateTo(Offset.Zero, spring())
                            }
                        }
                    },
                    onDragCancel = { scope.launch { offset.animateTo(Offset.Zero, spring()) } },
                ) { change, drag ->
                    change.consume()
                    scope.launch { offset.snapTo(offset.value + drag) }
                }
            },
    ) {
        ProfileCard(model, profile, Modifier.fillMaxSize())
        Stamp("CURTI", Yes, Modifier.align(Alignment.TopStart).graphicsLayer { alpha = (offset.value.x / 250f).coerceIn(0f, 1f); rotationZ = -12f })
        Stamp("PASSO", No, Modifier.align(Alignment.TopEnd).graphicsLayer { alpha = (-offset.value.x / 250f).coerceIn(0f, 1f); rotationZ = 12f })
    }
}

@Composable
private fun Stamp(text: String, color: Color, modifier: Modifier) = Text(
    text,
    modifier.padding(36.dp).background(Color.White, RoundedCornerShape(10.dp)).border(4.dp, color, RoundedCornerShape(10.dp))
        .padding(horizontal = 14.dp, vertical = 6.dp),
    color = color, fontSize = 28.sp, fontWeight = FontWeight.Black,
)

@Composable
private fun ProfileCard(model: AppModel, profile: PublicProfile, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        PhotoPager(model, profile, Modifier.fillMaxSize())
        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .8f))))
                .padding(start = 20.dp, end = 20.dp, top = 64.dp, bottom = 20.dp),
            Arrangement.spacedBy(6.dp),
        ) {
            Text("${profile.name}, ${profile.age}", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            profile.place()?.let { Text(it, color = Color.White) }
            if (profile.bio.isNotBlank()) Text(profile.bio, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (profile.interests.isNotEmpty()) {
                Text(profile.interests.take(4).joinToString(" · "), color = Color(0xFFFFD08A), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

fun PublicProfile.place(): String? =
    listOfNotNull(city.ifBlank { null }, distanceKm?.let { "a $it km" }).joinToString(", ").ifBlank { null }

/** Tocar no lado direito ou esquerdo troca a foto. */
@Composable
fun PhotoPager(model: AppModel, profile: PublicProfile, modifier: Modifier) {
    var index by remember(profile.id) { mutableIntStateOf(0) }
    val count = profile.photos.size
    Box(modifier.pointerInput(profile.id, count) {
        detectTapGestures { tap ->
            index = if (tap.x > size.width / 2) (index + 1).coerceAtMost((count - 1).coerceAtLeast(0)) else (index - 1).coerceAtLeast(0)
        }
    }) {
        ProfilePhoto(model, profile, Modifier.fillMaxSize(), index = index)
        if (count > 1) {
            Row(Modifier.fillMaxWidth().padding(12.dp), Arrangement.spacedBy(4.dp)) {
                repeat(count) {
                    Box(Modifier.weight(1f).height(4.dp).background(Color.White.copy(alpha = if (it == index) 1f else .45f), CircleShape))
                }
            }
        }
    }
}

@Composable
fun ProfilePhoto(model: AppModel, profile: PublicProfile, modifier: Modifier, round: Boolean = false, index: Int = 0) {
    Box(
        modifier.clip(if (round) CircleShape else RoundedCornerShape(0.dp)).background(MaterialTheme.colorScheme.primaryContainer),
        Alignment.Center,
    ) {
        val photo = profile.photos.getOrNull(index)
        if (photo == null) {
            Text(profile.name.take(1).uppercase(), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
        } else {
            AsyncImage(model.api.photoUrl(photo), "Foto de ${profile.name}", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

// Busca

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(model: AppModel) {
    val s = model.search
    val focus = LocalFocusManager.current
    var filters by remember { mutableStateOf(false) }
    LaunchedEffect(s) { if (!s.searched) model.runSearch() }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            s.text, { s.text = it.take(100) }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text("Nome, cidade ou interesse") }, singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = { IconButton({ filters = !filters }) { Icon(Icons.Filled.Tune, "Filtros") } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); model.runSearch() }),
        )
        if (filters) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                AgeAndDistance(s.ages, { s.ages = it }, s.maxKm, { s.maxKm = it })
                Button({ filters = false; focus.clearFocus(); model.runSearch() }, Modifier.fillMaxWidth()) { Text("Aplicar filtros") }
            }
        }
        when {
            s.results.isNotEmpty() -> PeopleGrid(model, s.results, if (s.hasMore) ({ model.runSearch(more = true) }) else null)
            s.loading -> Centered { CircularProgressIndicator() }
            s.searched -> Centered { Message("Ninguém encontrado", "Tente outra palavra ou mude os filtros.") }
        }
    }
}

@Composable
fun AgeAndDistance(ages: IntRange, onAges: (IntRange) -> Unit, km: Int, onKm: (Int) -> Unit) {
    Text("Idade: ${ages.first} a ${ages.last} anos", style = MaterialTheme.typography.labelLarge)
    RangeSlider(
        value = ages.first.toFloat()..ages.last.toFloat(),
        onValueChange = { onAges(it.start.toInt()..it.endInclusive.toInt()) },
        valueRange = Rules.MIN_AGE.toFloat()..Rules.MAX_AGE.toFloat(),
    )
    Text("Distância: até $km km", style = MaterialTheme.typography.labelLarge)
    Slider(km.toFloat(), { onKm(it.toInt()) }, valueRange = 1f..Rules.MAX_DISTANCE_KM.toFloat())
}

@Composable
private fun PeopleGrid(model: AppModel, people: List<PublicProfile>, onMore: (() -> Unit)?) {
    LazyVerticalGrid(
        GridCells.Adaptive(156.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(people, key = { it.id }) { person ->
            Column(
                Modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable { model.overlays += Overlay.Profile(person, canSwipe = true) },
            ) {
                ProfilePhoto(model, person, Modifier.fillMaxWidth().aspectRatio(.85f))
                Column(Modifier.padding(12.dp)) {
                    Text("${person.name}, ${person.age}", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        person.place() ?: " ", style = MaterialTheme.typography.bodySmall, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (onMore != null) item(span = { GridItemSpan(maxLineSpan) }) {
            TextButton(onMore) { Text("Ver mais") }
        }
    }
}

// Curtidas

@Composable
fun LikesScreen(model: AppModel) {
    LaunchedEffect(Unit) { model.loadLikes() }
    if (model.likes.isEmpty()) {
        Centered {
            Icon(Icons.Filled.Favorite, null, Modifier.size(56.dp), MaterialTheme.colorScheme.primary)
            Message("Nenhuma curtida por enquanto", "Quem curtir você aparece aqui, sem pagar nada para ver.")
        }
    } else Column {
        Text("Quem curtiu você", Modifier.padding(start = 16.dp, top = 16.dp), style = MaterialTheme.typography.titleLarge)
        PeopleGrid(model, model.likes, null)
    }
}

// Perfil de outra pessoa

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileDetail(model: AppModel, overlay: Overlay.Profile, close: () -> Unit) {
    val p = overlay.profile
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(close) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
            Spacer(Modifier.weight(1f))
            SafetyMenu(model, p, matchId = null)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            PhotoPager(model, p, Modifier.fillMaxWidth().aspectRatio(.85f))
            Column(Modifier.padding(20.dp), Arrangement.spacedBy(12.dp)) {
                Text("${p.name}, ${p.age}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(listOfNotNull(p.gender.label(), p.place()).joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (p.bio.isNotBlank()) Text(p.bio, style = MaterialTheme.typography.bodyLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val mine = model.me?.interests.orEmpty().map { it.lowercase() }
                    p.interests.forEach { FilterChip(it.lowercase() in mine, {}, { Text(it) }) }
                }
            }
        }
        if (overlay.canSwipe) {
            Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(12.dp)) {
                OutlinedButton({ model.swipe(p, SwipeAction.PASS); close() }, Modifier.weight(1f)) { Text("Passar") }
                Button({ model.swipe(p, SwipeAction.LIKE) }, Modifier.weight(1f)) { Text("Curtir") }
            }
        }
    }
}

private val reasons = listOf(
    ReportReason.FAKE_PROFILE to "Perfil falso",
    ReportReason.INAPPROPRIATE to "Conteúdo impróprio",
    ReportReason.HARASSMENT to "Assédio ou ofensa",
    ReportReason.UNDERAGE to "Parece menor de idade",
    ReportReason.SPAM to "Golpe ou propaganda",
    ReportReason.OTHER to "Outro motivo",
)

@Composable
fun SafetyMenu(model: AppModel, profile: PublicProfile, matchId: String?) {
    var open by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<String?>(null) }
    Box {
        IconButton({ open = true }) { Icon(Icons.Filled.MoreVert, "Mais opções") }
        DropdownMenu(open, { open = false }) {
            if (matchId != null) DropdownMenuItem({ Text("Desfazer match") }, { open = false; dialog = "unmatch" })
            DropdownMenuItem({ Text("Bloquear") }, { open = false; dialog = "block" })
            DropdownMenuItem({ Text("Denunciar") }, { open = false; dialog = "report" })
        }
    }
    val dismiss = { dialog = null }
    when (dialog) {
        "unmatch" -> Confirm("Desfazer match?", "A conversa some para os dois e vocês não se veem mais no app.", "Desfazer", dismiss) {
            model.unmatch(matchId!!)
        }
        "block" -> Confirm("Bloquear ${profile.name}?", "Vocês não vão mais se ver no app. A pessoa não é avisada.", "Bloquear", dismiss) {
            model.block(profile)
        }
        "report" -> AlertDialog(
            dismiss, confirmButton = { TextButton(dismiss) { Text("Cancelar") } },
            title = { Text("Por que você quer denunciar?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    reasons.forEach { (reason, label) ->
                        Text(label, Modifier.fillMaxWidth().clickable { dismiss(); model.report(profile, reason) }.padding(vertical = 14.dp))
                    }
                }
            },
        )
    }
}

@Composable
fun Confirm(title: String, text: String, action: String, dismiss: () -> Unit, onConfirm: () -> Unit) = AlertDialog(
    dismiss,
    confirmButton = { TextButton({ dismiss(); onConfirm() }) { Text(action) } },
    dismissButton = { TextButton(dismiss) { Text("Cancelar") } },
    title = { Text(title) }, text = { Text(text) },
)
