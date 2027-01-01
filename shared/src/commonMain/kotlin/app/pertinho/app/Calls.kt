package app.pertinho.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.pertinho.core.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * O WebRTC de cada sistema. No Android é Kotlin; no iOS é Swift (iosApp/iosApp/WebRTCCallEngine.swift).
 * Só usa tipos simples para ser fácil de implementar em Swift.
 */
interface CallEngine {
    /** Liga microfone e câmera e prepara a conexão, sempre através do servidor TURN. */
    fun start(video: Boolean, urls: List<String>, username: String, credential: String, listener: CallListener)
    fun createOffer()
    /** Recebe a oferta do outro lado e responde por [CallListener.onLocalDescription]. */
    fun receiveOffer(sdp: String)
    fun receiveAnswer(sdp: String)
    fun addCandidate(sdp: String, sdpMid: String?, sdpMLineIndex: Int)
    fun setMicrophone(on: Boolean)
    fun setCamera(on: Boolean)
    fun flipCamera()
    fun setSpeaker(on: Boolean)
    fun close()
}

/** Pode ser chamado de qualquer thread. */
interface CallListener {
    fun onLocalDescription(sdp: String)
    fun onCandidate(sdp: String, sdpMid: String?, sdpMLineIndex: Int)
    fun onConnected()
    fun onFailed()
}

enum class CallPhase { RINGING, CALLING, CONNECTING, ACTIVE }

class Call(val id: String, val match: Match, val video: Boolean, val incoming: Boolean) {
    var phase by mutableStateOf(if (incoming) CallPhase.RINGING else CallPhase.CALLING)
    var microphone by mutableStateOf(true)
    var camera by mutableStateOf(video)
    var speaker by mutableStateOf(video)
    var engine by mutableStateOf<CallEngine?>(null)

    internal var answering = false
    internal var remoteReady = false
    internal val earlyCandidates = mutableListOf<CallSignal>()
    /** Uma fila garante que a oferta saia antes dos candidatos. */
    internal val outbox = Channel<CallSignal>(Channel.UNLIMITED)
    internal var sender: Job? = null
    internal var timeout: Job? = null
}

/** Uma chamada por vez: toca, conecta e desliga. */
class Calls(
    private val api: Api,
    private val scope: CoroutineScope,
    private val newEngine: () -> CallEngine,
    private val strings: () -> Strings,
    private val notify: (String) -> Unit,
) {
    var current by mutableStateOf<Call?>(null)
        private set

    fun dial(match: Match, video: Boolean) {
        if (current != null) return
        val call = Call(Random.nextLong().toULong().toString(16) + Random.nextLong().toULong().toString(16), match, video, incoming = false)
        open(call)
        scope.launch {
            try {
                api.signal(match.id, CallSignal(call.id, CallStep.INVITE, video))
            } catch (e: Exception) {
                finish(call, problemText(e))
            }
        }
    }

    fun answer() {
        val call = current?.takeIf { it.phase == CallPhase.RINGING && !it.answering } ?: return
        call.answering = true
        scope.launch {
            if (start(call)) call.outbox.send(CallSignal(call.id, CallStep.ACCEPT))
        }
    }

    fun hangUp() {
        val call = current ?: return
        finish(call, null, if (call.phase == CallPhase.RINGING) CallStep.DECLINE else CallStep.HANG_UP)
    }

    fun toggleMicrophone() = change { microphone = !microphone; engine?.setMicrophone(microphone) }
    fun toggleCamera() = change { camera = !camera; engine?.setCamera(camera) }
    fun toggleSpeaker() = change { speaker = !speaker; engine?.setSpeaker(speaker) }
    fun flipCamera() = change { engine?.flipCamera() }

    /** O match foi desfeito ou a pessoa saiu da conta. */
    fun drop(matchId: String? = null) {
        current?.takeIf { matchId == null || it.match.id == matchId }?.let { finish(it, null, CallStep.HANG_UP) }
    }

    fun receive(event: CallEvent, match: Match?, myId: String) {
        val signal = event.signal
        val call = current
        if (signal.step == CallStep.INVITE) {
            if (match == null || call?.id == signal.callId) return
            if (call != null) {
                scope.launch { runCatching { api.signal(event.matchId, CallSignal(signal.callId, CallStep.BUSY)) } }
                return
            }
            open(Call(signal.callId, match, signal.video, incoming = true))
            return
        }
        if (call == null || call.id != signal.callId || call.match.id != event.matchId) return
        if (event.fromUserId == myId) {
            // Atendida ou recusada em outro aparelho meu.
            if (call.phase == CallPhase.RINGING && !call.answering) finish(call, null)
            return
        }
        val name = call.match.profile.name
        when (signal.step) {
            CallStep.INVITE -> Unit
            CallStep.ACCEPT -> if (!call.incoming && call.phase == CallPhase.CALLING) scope.launch {
                if (start(call)) call.engine?.createOffer()
            }
            CallStep.DECLINE, CallStep.BUSY -> if (!call.incoming) finish(call, strings().callDeclined(name))
            CallStep.HANG_UP ->
                finish(call, if (call.phase == CallPhase.RINGING) strings().missedCall(name) else strings().callEnded)
            CallStep.OFFER -> if (call.incoming) signal.sdp?.let {
                call.engine?.receiveOffer(it)
                releaseCandidates(call)
            }
            CallStep.ANSWER -> if (!call.incoming) signal.sdp?.let {
                call.engine?.receiveAnswer(it)
                releaseCandidates(call)
            }
            CallStep.CANDIDATE -> if (call.remoteReady) addCandidate(call, signal) else call.earlyCandidates += signal
        }
    }

    private fun open(call: Call) {
        current = call
        call.sender = scope.launch {
            for (signal in call.outbox) {
                try {
                    api.signal(call.match.id, signal)
                } catch (e: Exception) {
                    finish(call, problemText(e))
                }
            }
        }
        // Quem recebe espera um pouco mais, para o aviso de desistência chegar primeiro.
        call.timeout = scope.launch {
            delay(if (call.incoming) 50_000 else 40_000)
            if (call.phase == CallPhase.ACTIVE) return@launch
            val name = call.match.profile.name
            val text = when {
                call.phase == CallPhase.CONNECTING -> strings().callFailed
                call.incoming -> strings().missedCall(name)
                else -> strings().noAnswer(name)
            }
            finish(call, text, CallStep.HANG_UP)
        }
    }

    private suspend fun start(call: Call): Boolean {
        val config = try {
            api.callConfig()
        } catch (e: Exception) {
            finish(call, problemText(e), CallStep.HANG_UP)
            return false
        }
        if (current !== call) return false
        call.phase = CallPhase.CONNECTING
        val engine = newEngine()
        engine.start(call.video, config.urls, config.username, config.credential, object : CallListener {
            override fun onLocalDescription(sdp: String) {
                call.outbox.trySend(CallSignal(call.id, if (call.incoming) CallStep.ANSWER else CallStep.OFFER, sdp = sdp))
            }
            override fun onCandidate(sdp: String, sdpMid: String?, sdpMLineIndex: Int) {
                call.outbox.trySend(CallSignal(call.id, CallStep.CANDIDATE, sdp = sdp, sdpMid = sdpMid, sdpMLineIndex = sdpMLineIndex))
            }
            override fun onConnected() {
                scope.launch { if (current === call) call.phase = CallPhase.ACTIVE }
            }
            override fun onFailed() {
                scope.launch { finish(call, strings().callFailed, CallStep.HANG_UP) }
            }
        })
        engine.setSpeaker(call.speaker)
        call.engine = engine
        return true
    }

    private fun releaseCandidates(call: Call) {
        call.remoteReady = true
        call.earlyCandidates.forEach { addCandidate(call, it) }
        call.earlyCandidates.clear()
    }

    private fun addCandidate(call: Call, signal: CallSignal) {
        call.engine?.addCandidate(signal.sdp ?: return, signal.sdpMid, signal.sdpMLineIndex)
    }

    private fun finish(call: Call, text: String?, tell: CallStep? = null) {
        if (current !== call) return
        current = null
        call.timeout?.cancel()
        call.sender?.cancel()
        call.engine?.close()
        call.engine = null
        if (tell != null) scope.launch { runCatching { api.signal(call.match.id, CallSignal(call.id, tell)) } }
        if (text != null) notify(text)
    }

    private fun change(block: Call.() -> Unit) {
        current?.block()
    }

    private fun problemText(e: Exception) = (e as? ApiFailure)?.text(strings()) ?: strings().problem(Problem.UNKNOWN)
}
