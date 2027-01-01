package app.pertinho.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pertinho.core.Rules

@Composable
fun MatchesScreen(model: AppModel) {
    LaunchedEffect(Unit) { model.loadMatches() }
    if (model.matches.isEmpty()) {
        Centered {
            Icon(Icons.Filled.Forum, null, Modifier.size(56.dp), MaterialTheme.colorScheme.primary)
            Message(t.noChatsTitle, t.noChatsText)
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        item { Text(t.tabMatches, Modifier.padding(16.dp), style = MaterialTheme.typography.titleLarge) }
        items(model.matches, key = { it.id }) { match ->
            Row(
                Modifier.fillMaxWidth().clickable { model.openChat(match.id) }.padding(horizontal = 16.dp, vertical = 10.dp),
                Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
            ) {
                ProfilePhoto(model, match.profile, Modifier.size(60.dp), round = true)
                Column(Modifier.weight(1f)) {
                    Text(match.profile.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val last = match.lastMessage
                    Text(
                        when {
                            last == null -> t.sayHi
                            last.senderId == model.me?.id -> t.youSaid(last.text)
                            else -> last.text
                        },
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (match.unread > 0) FontWeight.Bold else null,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(shortTime(match.lastMessage?.createdAt ?: match.createdAt), style = MaterialTheme.typography.labelSmall)
                    if (match.unread > 0) Badge { Text("${match.unread}") }
                }
            }
        }
    }
}

@Composable
fun ChatScreen(model: AppModel, matchId: String, close: () -> Unit) {
    val match = model.matches.find { it.id == matchId } ?: return
    val chat = model.chat(matchId)
    var draft by rememberSaveable(matchId) { mutableStateOf("") }
    val list = rememberLazyListState()
    val newest = chat.messages.lastOrNull()?.id
    LaunchedEffect(newest) { if (newest != null) list.animateScrollToItem(0) }

    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(close) { Icon(Icons.AutoMirrored.Filled.ArrowBack, t.back) }
            Row(
                Modifier.weight(1f).clickable { model.overlays += Overlay.Profile(match.profile, canSwipe = false) },
                Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
            ) {
                ProfilePhoto(model, match.profile, Modifier.size(40.dp), round = true)
                Text(match.profile.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val denied = { model.notify(model.strings.callPermission) }
            val voice = rememberCallPermission(false, { model.calls.dial(match, video = false) }, denied)
            val video = rememberCallPermission(true, { model.calls.dial(match, video = true) }, denied)
            IconButton(voice) { Icon(Icons.Filled.Call, t.voiceCall) }
            IconButton(video) { Icon(Icons.Filled.Videocam, t.videoCall) }
            SafetyMenu(model, match.profile, matchId)
        }
        HorizontalDivider()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (chat.messages.isEmpty()) {
                Centered {
                    if (chat.loaded) Message(t.startChatTitle, t.startChatText(match.profile.name))
                    else CircularProgressIndicator()
                }
            }
            LazyColumn(
                Modifier.fillMaxSize(), list, reverseLayout = true,
                contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
            ) {
                items(chat.messages.asReversed(), key = { it.id }) { message ->
                    val mine = message.senderId == model.me?.id
                    val colors = MaterialTheme.colorScheme
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                        Column(
                            Modifier.widthIn(max = 300.dp)
                                .background(if (mine) colors.primary else colors.surfaceContainerHigh, RoundedCornerShape(18.dp))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            val color = if (mine) colors.onPrimary else colors.onSurface
                            Text(message.text, color = color)
                            Text(shortTime(message.createdAt), Modifier.align(Alignment.End), color.copy(alpha = .75f), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (chat.hasOlder) item {
                    TextButton({ model.loadOlder(matchId) }, Modifier.fillMaxWidth()) { Text(t.olderMessages) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(8.dp), Arrangement.spacedBy(8.dp), Alignment.Bottom) {
            OutlinedTextField(
                draft, { draft = it.take(Rules.MAX_MESSAGE) }, Modifier.weight(1f),
                placeholder = { Text(t.message) }, maxLines = 5, shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
            )
            FilledIconButton(
                { model.sendMessage(matchId, draft) { draft = "" } },
                Modifier.padding(bottom = 4.dp).size(48.dp), enabled = draft.isNotBlank() && !model.busy,
            ) { Icon(Icons.AutoMirrored.Filled.Send, t.send) }
        }
    }
}
