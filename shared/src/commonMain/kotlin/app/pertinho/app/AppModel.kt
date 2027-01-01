package app.pertinho.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pertinho.core.*
import com.russhwolf.settings.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

enum class Phase { LOADING, OFFLINE, LOGGED_OUT, READY }
enum class Tab { DISCOVER, SEARCH, LIKES, MATCHES, PROFILE }

sealed interface Overlay {
    data class Profile(val profile: PublicProfile, val canSwipe: Boolean) : Overlay
    data class Chat(val matchId: String) : Overlay
}

class SearchState {
    var text by mutableStateOf("")
    var ages by mutableStateOf(Rules.MIN_AGE..Rules.MAX_AGE)
    var maxKm by mutableStateOf(Rules.MAX_DISTANCE_KM)
    var goal by mutableStateOf<Goal?>(null)
    var loading by mutableStateOf(false)
    var searched by mutableStateOf(false)
    var hasMore by mutableStateOf(false)
    val results = mutableStateListOf<PublicProfile>()
}

class ChatState {
    val messages = mutableStateListOf<Message>()
    var loaded by mutableStateOf(false)
    var hasOlder by mutableStateOf(false)
}

class AppModel(val api: Api, private val settings: Settings, newCallEngine: () -> CallEngine) : ViewModel() {
    /** Idioma escolhido no app; nulo segue o do celular. */
    var language by mutableStateOf(Language.entries.find { it.code == settings.getStringOrNull(LANGUAGE) })
        private set
    val strings: Strings get() = (language ?: Language.ofDevice()).strings

    val calls = Calls(api, viewModelScope, newCallEngine, { strings }, ::notify)

    var phase by mutableStateOf(Phase.LOADING)
        private set
    var busy by mutableStateOf(false)
        private set
    var tab by mutableStateOf(Tab.DISCOVER)
    val overlays = mutableStateListOf<Overlay>()
    var me by mutableStateOf<MyProfile?>(null)
        private set
    var newMatch by mutableStateOf<Match?>(null)

    val deck = mutableStateListOf<PublicProfile>()
    var deckLoading by mutableStateOf(false)
        private set
    val likes = mutableStateListOf<PublicProfile>()
    val matches = mutableStateListOf<Match>()
    var search by mutableStateOf(SearchState())
        private set
    private val chats = mutableStateMapOf<String, ChatState>()

    val notices = Channel<String>(Channel.BUFFERED)

    private val swiped = mutableSetOf<String>()
    private var live: Job? = null
    private var searchJob: Job? = null

    init {
        start()
    }

    fun start() {
        api.token = settings.getStringOrNull(TOKEN)
        if (api.token == null) {
            phase = Phase.LOGGED_OUT
            return
        }
        phase = Phase.LOADING
        viewModelScope.launch {
            try {
                enter(api.me())
            } catch (_: SessionExpired) {
                leave()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                phase = Phase.OFFLINE
            }
        }
    }

    // Conta

    fun login(email: String, password: String) = action { signedIn(api.login(LoginRequest(email.trim(), password))) }

    fun register(r: RegisterRequest) = action {
        signedIn(api.register(r))
        tab = Tab.PROFILE
        notices.send(strings.accountCreated)
    }

    fun logout() = action {
        try {
            api.logout()
        } catch (_: ApiFailure) {
            // Sem rede ainda dá para sair deste aparelho.
        }
        leave()
    }

    fun deleteAccount(password: String) = action {
        api.deleteAccount(password)
        leave()
        notices.send(strings.accountDeleted)
    }

    private fun signedIn(auth: AuthResponse) {
        api.token = auth.token
        settings.putString(TOKEN, auth.token)
        enter(auth.profile)
    }

    private fun enter(profile: MyProfile) {
        me = profile
        search = SearchState().apply {
            ages = profile.minAge..profile.maxAge
            maxKm = profile.maxDistanceKm
        }
        phase = Phase.READY
        loadDeck()
        live?.cancel()
        live = viewModelScope.launch { stayConnected() }
    }

    private fun leave() {
        calls.drop()
        live?.cancel()
        searchJob?.cancel()
        settings.remove(TOKEN)
        api.token = null
        me = null
        newMatch = null
        tab = Tab.DISCOVER
        overlays.clear(); deck.clear(); likes.clear(); matches.clear(); chats.clear(); swiped.clear()
        phase = Phase.LOGGED_OUT
    }

    // Perfil

    fun saveProfile(r: UpdateProfileRequest) = action {
        me = api.update(r)
        search.ages = r.minAge..r.maxAge
        search.maxKm = r.maxDistanceKm
        notices.send(strings.profileSaved)
        reloadDeck()
    }

    fun saveLocation(lat: Double, lon: Double) = action {
        api.setLocation(lat, lon)
        me = api.me()
        notices.send(strings.locationUpdated)
        reloadDeck()
    }

    fun addPhoto(jpeg: ByteArray) = action { me = api.addPhoto(jpeg) }
    fun makeMainPhoto(photo: Photo) = action { me = api.makeMainPhoto(photo.id) }
    fun deletePhoto(photo: Photo) = action { me = api.deletePhoto(photo.id) }

    // Descobrir

    fun loadDeck() {
        if (deckLoading) return
        deckLoading = true
        task(onEnd = { deckLoading = false }) {
            val known = deck.mapTo(mutableSetOf()) { it.id }
            deck += api.discover().filter { it.id !in known && it.id !in swiped }
        }
    }

    private fun reloadDeck() {
        deck.clear()
        loadDeck()
    }

    fun swipe(profile: PublicProfile, action: SwipeAction) {
        if (!swiped.add(profile.id)) return
        deck.removeAll { it.id == profile.id }
        val wasLike = likes.removeAll { it.id == profile.id }
        if (action == SwipeAction.LIKE) search.results.removeAll { it.id == profile.id }
        overlays.removeAll { it is Overlay.Profile && it.profile.id == profile.id }
        task {
            try {
                api.swipe(profile.id, action)?.let(::celebrate)
            } catch (e: Offline) {
                swiped -= profile.id
                deck.add(0, profile)
                if (wasLike) likes.add(0, profile)
                throw e
            }
            // Passar na busca não é definitivo: dá para mudar de ideia e curtir depois.
            if (action == SwipeAction.PASS) search.results.find { it.id == profile.id }?.let { swiped -= profile.id }
            if (deck.size < 5) loadDeck()
        }
    }

    fun undo() = action {
        val profile = api.undo()
        swiped -= profile.id
        deck.removeAll { it.id == profile.id }
        deck.add(0, profile)
        loadLikes()
    }

    private fun celebrate(match: Match) {
        upsert(match)
        likes.removeAll { it.id == match.profile.id }
        newMatch = match
    }

    // Busca

    fun runSearch(more: Boolean = false) {
        val s = search
        searchJob?.cancel()
        s.loading = true
        searchJob = task(onEnd = { s.loading = false }) {
            // "música" também encontra quem marcou "music" usando o app em outro idioma.
            val word = s.text.trim()
            val interests = if (word.length < 2) emptyList() else Interests.keys.filter { strings.interest(it).contains(word, ignoreCase = true) }
            val page = api.search(word, interests, s.goal, s.ages.first, s.ages.last, s.maxKm, if (more) s.results.size else 0)
            if (!more) s.results.clear()
            val known = s.results.mapTo(mutableSetOf()) { it.id }
            s.results += page.filter { it.id !in known }
            s.hasMore = page.size == SEARCH_PAGE
            s.searched = true
        }
    }

    fun loadLikes() = task { likes.replaceWith(api.likes()) }

    // Matches e chat

    fun loadMatches() = task { matches.replaceWith(api.matches()) }

    fun chat(matchId: String): ChatState = chats.getOrPut(matchId) { ChatState() }

    fun openChat(matchId: String) {
        newMatch = null
        overlays.removeAll { it is Overlay.Chat }
        overlays += Overlay.Chat(matchId)
        // Criado aqui e não durante o desenho da tela.
        chat(matchId)
        refreshChat(matchId)
    }

    private fun refreshChat(matchId: String) = task {
        val page = api.messages(matchId)
        val state = chat(matchId)
        val fresh = page.mapTo(mutableSetOf()) { it.id }
        val overlaps = state.messages.any { it.id in fresh }
        if (page.size == CHAT_PAGE && !overlaps) {
            // Primeira carga, ou chegou mais do que uma página: recomeça para não deixar buracos.
            state.messages.replaceWith(page)
            state.hasOlder = true
        } else {
            state.messages.replaceWith((state.messages.filter { it.id !in fresh } + page).sortedBy { it.id })
        }
        state.loaded = true
        read(matchId)
    }

    fun loadOlder(matchId: String) = task {
        val state = chat(matchId)
        val first = state.messages.firstOrNull() ?: return@task
        val page = api.messages(matchId, first.id)
        val known = state.messages.mapTo(mutableSetOf()) { it.id }
        state.messages.addAll(0, page.filter { it.id !in known })
        state.hasOlder = page.size == CHAT_PAGE
    }

    /** Chama [onSent] só quando o servidor confirma, para o texto não se perder se falhar. */
    fun sendMessage(matchId: String, text: String, onSent: () -> Unit) = action {
        received(api.sendMessage(matchId, text))
        onSent()
    }

    private suspend fun read(matchId: String) {
        api.markRead(matchId)
        val i = matches.indexOfFirst { it.id == matchId }
        if (i >= 0) matches[i] = matches[i].copy(unread = 0)
    }

    fun unmatch(matchId: String) = action {
        api.unmatch(matchId)
        removeMatch(matchId)
    }

    fun block(profile: PublicProfile) = action {
        api.block(profile.id)
        forget(profile.id)
        notices.send(strings.blocked(profile.name))
    }

    fun report(profile: PublicProfile, reason: ReportReason) = action {
        api.report(profile.id, reason)
        forget(profile.id)
        notices.send(strings.reported)
    }

    private fun forget(userId: String) {
        deck.removeAll { it.id == userId }
        likes.removeAll { it.id == userId }
        search.results.removeAll { it.id == userId }
        overlays.removeAll { it is Overlay.Profile && it.profile.id == userId }
        matches.find { it.profile.id == userId }?.let { removeMatch(it.id) }
    }

    private fun removeMatch(id: String) {
        calls.drop(id)
        overlays.removeAll { it is Overlay.Chat && it.matchId == id }
        matches.removeAll { it.id == id }
        chats.remove(id)
        if (newMatch?.id == id) newMatch = null
    }

    private fun upsert(match: Match) {
        matches.removeAll { it.id == match.id }
        matches.add(0, match)
    }

    private fun received(message: Message) {
        chats[message.matchId]?.messages?.let { list ->
            if (list.none { it.id == message.id }) list += message
        }
        val match = matches.find { it.id == message.matchId } ?: return
        if (match.lastMessage?.id == message.id) return
        val mine = message.senderId == me?.id
        upsert(match.copy(lastMessage = message, unread = if (mine) match.unread else match.unread + 1))
    }

    private suspend fun stayConnected() {
        var wait = 1_000L
        while (true) {
            try {
                api.listen(
                    onConnected = {
                        wait = 1_000L
                        // Recupera o que chegou enquanto a conexão estava fechada.
                        loadMatches()
                        loadLikes()
                        openChatId()?.let(::refreshChat)
                    },
                    onEvent = ::handle,
                )
            } catch (_: Exception) {
                // O Ktor também lança CancellationException quando a conexão fecha.
                // Só para se foi o app que cancelou; senão tenta de novo abaixo.
                currentCoroutineContext().ensureActive()
            }
            delay(wait)
            wait = (wait * 2).coerceAtMost(30_000L)
        }
    }

    private suspend fun handle(event: LiveEvent) {
        event.newMatch?.let(::celebrate)
        event.matchRemoved?.let(::removeMatch)
        event.call?.let { call ->
            val myId = me?.id ?: return@let
            if (matches.none { it.id == call.matchId }) matches.replaceWith(api.matches())
            calls.receive(call, matches.find { it.id == call.matchId }, myId)
        }
        event.message?.let {
            received(it)
            if (it.senderId != me?.id && openChatId() == it.matchId) {
                try {
                    read(it.matchId)
                } catch (_: ApiFailure) {
                    // Será marcada como lida na próxima vez que o chat abrir.
                }
            }
        }
    }

    private fun openChatId() = (overlays.lastOrNull() as? Overlay.Chat)?.matchId

    fun choose(language: Language?) {
        this.language = language
        if (language == null) settings.remove(LANGUAGE) else settings.putString(LANGUAGE, language.code)
    }

    override fun onCleared() = calls.drop()

    fun notify(text: String) {
        notices.trySend(text)
    }

    /** Ação pedida por um botão: uma de cada vez, com indicador de progresso. */
    private fun action(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        task(onEnd = { busy = false }, block = block)
    }

    private fun task(onEnd: () -> Unit = {}, block: suspend () -> Unit): Job = viewModelScope.launch {
        try {
            block()
        } catch (_: SessionExpired) {
            if (phase == Phase.READY) {
                leave()
                notices.send(strings.problem(Problem.SIGNED_OUT))
            }
        } catch (e: ApiFailure) {
            notices.send(e.text(strings))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            notices.send(strings.problem(Problem.UNKNOWN))
        } finally {
            onEnd()
        }
    }

    private companion object {
        const val TOKEN = "token"
        const val LANGUAGE = "language"
        const val SEARCH_PAGE = 30
        const val CHAT_PAGE = 50
    }
}

private fun <T> MutableList<T>.replaceWith(items: List<T>) {
    clear()
    addAll(items)
}
