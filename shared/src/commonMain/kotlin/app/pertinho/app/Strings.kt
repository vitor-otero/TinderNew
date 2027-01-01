package app.pertinho.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import app.pertinho.core.*

/** O nome que aparece nas telas. Veja "Trocar o nome" no README para os outros lugares. */
const val APP_NAME = "Sparkaboo"

enum class Language(val code: String, val label: String, val strings: Strings) {
    PORTUGUESE("pt", "Português", Portuguese),
    ENGLISH("en", "English", English),
    SPANISH("es", "Español", Spanish);

    companion object {
        /** Idioma do celular; inglês quando o app não tem aquele idioma. */
        fun ofDevice(): Language = entries.find { it.code == deviceLanguage() } ?: ENGLISH
    }
}

val LocalStrings = staticCompositionLocalOf<Strings> { English }

/** Textos no idioma atual. */
val t: Strings
    @Composable get() = LocalStrings.current

/** Um texto novo entra aqui e o compilador cobra a tradução nos três idiomas. */
interface Strings {
    /** Datas digitadas com o mês antes do dia. */
    val monthFirst: Boolean
    val tagline: String
    val offlineTitle: String
    val offlineText: String
    val offline: String
    val tryAgain: String
    val tabDiscover: String
    val tabSearch: String
    val tabLikes: String
    val tabMatches: String
    val tabProfile: String
    val matchTitle: String
    fun matchText(name: String): String
    val writeMessage: String
    val notNow: String
    val email: String
    val password: String
    fun passwordHint(min: Int): String
    val enterPassword: String
    val name: String
    val birthDate: String
    val birthDateFormat: String
    val birthDateHint: String
    val birthDateWrong: String
    val chooseGender: String
    val iAm: String
    val wantToMeet: String
    val signIn: String
    val createAccount: String
    val createAnAccount: String
    val haveAccount: String
    val seenAllTitle: String
    val seenAllText: String
    val searchAgain: String
    val undo: String
    val pass: String
    val like: String
    val stampLike: String
    val stampPass: String
    val viewProfile: String
    fun photoOf(name: String): String
    fun distance(km: Int): String
    val searchHint: String
    val filters: String
    fun ageRange(from: Int, to: Int): String
    fun maxDistance(km: Int): String
    val applyFilters: String
    val nobodyTitle: String
    val nobodyText: String
    val seeMore: String
    val noLikesTitle: String
    val noLikesText: String
    val whoLikedYou: String
    val back: String
    val moreOptions: String
    val unmatch: String
    val unmatchTitle: String
    val unmatchText: String
    val block: String
    fun blockTitle(name: String): String
    val blockText: String
    val report: String
    val reportTitle: String
    val cancel: String
    val noChatsTitle: String
    val noChatsText: String
    val sayHi: String
    fun youSaid(text: String): String
    val startChatTitle: String
    fun startChatText(name: String): String
    val olderMessages: String
    val message: String
    val send: String
    val aboutMe: String
    val city: String
    fun interests(max: Int): String
    val photoTip: String
    val addPhoto: String
    val yourPhoto: String
    val mainPhotoText: String
    val makeMain: String
    val delete: String
    val photoFailed: String
    val useLocation: String
    val updateLocation: String
    val locationPrivacy: String
    val locationFailed: String
    val showProfile: String
    val showProfileText: String
    val language: String
    val phoneLanguage: String
    val save: String
    val signOut: String
    val deleteAccount: String
    val deleteTitle: String
    val deleteText: String
    val deleteForever: String
    val accountCreated: String
    val accountDeleted: String
    val profileSaved: String
    val locationUpdated: String
    fun blocked(name: String): String
    val reported: String
    val goal: String
    val anyGoal: String
    val voiceCall: String
    val videoCall: String
    val calling: String
    val connecting: String
    val incomingVoice: String
    val incomingVideo: String
    val answer: String
    val decline: String
    val hangUp: String
    val microphone: String
    val camera: String
    val flipCamera: String
    val speaker: String
    val callEnded: String
    fun callDeclined(name: String): String
    fun noAnswer(name: String): String
    fun missedCall(name: String): String
    val callFailed: String
    val callPermission: String
    fun gender(value: Gender, plural: Boolean): String
    fun goal(value: Goal): String
    fun reason(value: ReportReason): String
    fun problem(value: Problem): String

    /** Interesses que não estão na lista aparecem como a pessoa escreveu. */
    fun interest(key: String): String
}

object Portuguese : Strings {
    override val monthFirst = false
    override val tagline = "Conheça gente de verdade, de graça."
    override val offlineTitle = "Não conseguimos falar com o servidor"
    override val offlineText = "Confira sua internet e tente de novo."
    override val offline = "Sem conexão com o servidor."
    override val tryAgain = "Tentar de novo"
    override val tabDiscover = "Descobrir"
    override val tabSearch = "Buscar"
    override val tabLikes = "Curtidas"
    override val tabMatches = "Conversas"
    override val tabProfile = "Perfil"
    override val matchTitle = "Vocês se curtiram!"
    override fun matchText(name: String) = "$name também quer conhecer você."
    override val writeMessage = "Mandar mensagem"
    override val notNow = "Agora não"
    override val email = "E-mail"
    override val password = "Senha"
    override fun passwordHint(min: Int) = "Pelo menos $min caracteres"
    override val enterPassword = "Digite sua senha."
    override val name = "Nome"
    override val birthDate = "Data de nascimento"
    override val birthDateFormat = "DD/MM/AAAA"
    override val birthDateHint = "Só a sua idade aparece no perfil. É preciso ter 18 anos ou mais."
    override val birthDateWrong = "Digite a data de nascimento como dia/mês/ano."
    override val chooseGender = "Escolha como você se identifica."
    override val iAm = "Eu sou"
    override val wantToMeet = "Quero conhecer"
    override val signIn = "Entrar"
    override val createAccount = "Criar conta"
    override val createAnAccount = "Criar uma conta"
    override val haveAccount = "Já tenho conta"
    override val seenAllTitle = "Você viu todo mundo por aqui"
    override val seenAllText = "Aumente a distância ou a faixa de idade no seu perfil, ou volte mais tarde."
    override val searchAgain = "Procurar de novo"
    override val undo = "Desfazer"
    override val pass = "Passar"
    override val like = "Curtir"
    override val stampLike = "CURTI"
    override val stampPass = "PASSO"
    override val viewProfile = "Ver perfil"
    override fun photoOf(name: String) = "Foto de $name"
    override fun distance(km: Int) = "a $km km"
    override val searchHint = "Nome, cidade ou interesse"
    override val filters = "Filtros"
    override fun ageRange(from: Int, to: Int) = "Idade: $from a $to anos"
    override fun maxDistance(km: Int) = "Distância: até $km km"
    override val applyFilters = "Aplicar filtros"
    override val nobodyTitle = "Ninguém encontrado"
    override val nobodyText = "Tente outra palavra ou mude os filtros."
    override val seeMore = "Ver mais"
    override val noLikesTitle = "Nenhuma curtida por enquanto"
    override val noLikesText = "Quem curtir você aparece aqui, sem pagar nada para ver."
    override val whoLikedYou = "Quem curtiu você"
    override val back = "Voltar"
    override val moreOptions = "Mais opções"
    override val unmatch = "Desfazer match"
    override val unmatchTitle = "Desfazer match?"
    override val unmatchText = "A conversa some para os dois e vocês não se veem mais no app."
    override val block = "Bloquear"
    override fun blockTitle(name: String) = "Bloquear $name?"
    override val blockText = "Vocês não vão mais se ver no app. A pessoa não é avisada."
    override val report = "Denunciar"
    override val reportTitle = "Por que você quer denunciar?"
    override val cancel = "Cancelar"
    override val noChatsTitle = "Nenhuma conversa ainda"
    override val noChatsText = "Quando você e outra pessoa se curtirem, a conversa começa aqui."
    override val sayHi = "Vocês se curtiram. Diga oi!"
    override fun youSaid(text: String) = "Você: $text"
    override val startChatTitle = "Comece a conversa"
    override fun startChatText(name: String) = "Que tal perguntar sobre algo do perfil de $name?"
    override val olderMessages = "Ver mensagens anteriores"
    override val message = "Mensagem"
    override val send = "Enviar"
    override val aboutMe = "Sobre mim"
    override val city = "Cidade"
    override fun interests(max: Int) = "Interesses (até $max)"
    override val photoTip = "Perfis com foto recebem muito mais atenção. Adicione a primeira!"
    override val addPhoto = "Adicionar foto"
    override val yourPhoto = "Sua foto"
    override val mainPhotoText = "A foto principal é a primeira que as pessoas veem."
    override val makeMain = "Tornar principal"
    override val delete = "Apagar"
    override val photoFailed = "Não deu para abrir essa foto. Tente outra."
    override val useLocation = "Usar minha localização"
    override val updateLocation = "Atualizar minha localização"
    override val locationPrivacy = "Guardamos só a posição aproximada, e as outras pessoas veem apenas a distância."
    override val locationFailed = "Não deu para ler sua localização. Confira a permissão nos ajustes do aparelho."
    override val showProfile = "Mostrar meu perfil"
    override val showProfileText = "Desligado, você some da busca, mas mantém suas conversas."
    override val language = "Idioma"
    override val phoneLanguage = "Do celular"
    override val save = "Salvar"
    override val signOut = "Sair da conta"
    override val deleteAccount = "Apagar minha conta"
    override val deleteTitle = "Apagar sua conta?"
    override val deleteText = "Perfil, fotos, matches e conversas serão apagados para sempre. Digite sua senha para confirmar."
    override val deleteForever = "Apagar para sempre"
    override val accountCreated = "Conta criada! Adicione uma foto e conte um pouco sobre você."
    override val accountDeleted = "Sua conta foi apagada."
    override val profileSaved = "Perfil salvo."
    override val locationUpdated = "Localização atualizada."
    override fun blocked(name: String) = "$name não vai mais aparecer para você."
    override val reported = "Denúncia enviada. Essa pessoa também foi bloqueada."
    override val goal = "O que eu busco"
    override val anyGoal = "Tanto faz"
    override val voiceCall = "Chamada de voz"
    override val videoCall = "Chamada de vídeo"
    override val calling = "Chamando…"
    override val connecting = "Conectando…"
    override val incomingVoice = "Chamada de voz recebida"
    override val incomingVideo = "Chamada de vídeo recebida"
    override val answer = "Atender"
    override val decline = "Recusar"
    override val hangUp = "Desligar"
    override val microphone = "Microfone"
    override val camera = "Câmera"
    override val flipCamera = "Trocar câmera"
    override val speaker = "Alto-falante"
    override val callEnded = "Chamada encerrada."
    override fun callDeclined(name: String) = "$name não pode atender agora."
    override fun noAnswer(name: String) = "$name não atendeu."
    override fun missedCall(name: String) = "Chamada perdida de $name."
    override val callFailed = "A chamada caiu. Confira sua internet."
    override val callPermission = "Para ligar, permita o uso do microfone e da câmera nos ajustes do aparelho."

    override fun gender(value: Gender, plural: Boolean) = when (value) {
        Gender.WOMAN -> if (plural) "Mulheres" else "Mulher"
        Gender.MAN -> if (plural) "Homens" else "Homem"
        Gender.NON_BINARY -> if (plural) "Pessoas não binárias" else "Pessoa não binária"
    }

    override fun goal(value: Goal) = when (value) {
        Goal.SERIOUS -> "Namoro sério"
        Goal.CASUAL -> "Algo casual"
        Goal.FRIENDSHIP -> "Novas amizades"
        Goal.UNDECIDED -> "Ainda não sei"
    }

    override fun reason(value: ReportReason) = when (value) {
        ReportReason.FAKE_PROFILE -> "Perfil falso"
        ReportReason.INAPPROPRIATE -> "Conteúdo impróprio"
        ReportReason.HARASSMENT -> "Assédio ou ofensa"
        ReportReason.UNDERAGE -> "Parece menor de idade"
        ReportReason.SPAM -> "Golpe ou propaganda"
        ReportReason.OTHER -> "Outro motivo"
    }

    override fun problem(value: Problem) = when (value) {
        Problem.UNKNOWN -> "Algo deu errado. Tente de novo."
        Problem.INVALID_REQUEST -> "Algo deu errado. Tente de novo."
        Problem.NOT_FOUND -> "Isso não existe mais."
        Problem.TOO_MANY_ATTEMPTS -> "Muitas tentativas. Espere um minuto."
        Problem.SIGNED_OUT -> "Entre de novo na sua conta."
        Problem.INVALID_EMAIL -> "Digite um e-mail válido."
        Problem.EMAIL_TAKEN -> "Já existe uma conta com esse e-mail."
        Problem.WRONG_CREDENTIALS -> "E-mail ou senha incorretos."
        Problem.WRONG_PASSWORD -> "Senha incorreta."
        Problem.PASSWORD_TOO_SHORT -> "A senha precisa ter pelo menos ${Rules.MIN_PASSWORD} caracteres."
        Problem.PASSWORD_TOO_LONG -> "A senha é longa demais."
        Problem.NAME_REQUIRED -> "Digite seu nome."
        Problem.NAME_TOO_LONG -> "O nome pode ter até ${Rules.MAX_NAME} caracteres."
        Problem.BIRTH_DATE_INVALID -> "Data de nascimento inválida."
        Problem.UNDERAGE -> "É preciso ter ${Rules.MIN_AGE} anos ou mais."
        Problem.INTERESTED_IN_REQUIRED -> "Escolha quem você quer conhecer."
        Problem.BIO_TOO_LONG -> "A bio pode ter até ${Rules.MAX_BIO} caracteres."
        Problem.CITY_TOO_LONG -> "O nome da cidade é longo demais."
        Problem.TOO_MANY_INTERESTS -> "Escolha até ${Rules.MAX_INTERESTS} interesses."
        Problem.INTEREST_TOO_LONG -> "Cada interesse pode ter até ${Rules.MAX_INTEREST_LENGTH} caracteres."
        Problem.AGE_RANGE_INVALID -> "Faixa de idade inválida."
        Problem.DISTANCE_INVALID -> "Distância inválida."
        Problem.LOCATION_INVALID -> "Localização inválida."
        Problem.PHOTO_INVALID -> "Não deu para ler essa foto. Tente outra."
        Problem.PHOTO_TOO_LARGE -> "A foto é grande demais."
        Problem.TOO_MANY_PHOTOS -> "Você já tem ${Rules.MAX_PHOTOS} fotos."
        Problem.PROFILE_UNAVAILABLE -> "Esse perfil não está mais disponível."
        Problem.OWN_PROFILE -> "Esse é o seu próprio perfil."
        Problem.NOTHING_TO_UNDO -> "Não há nada para desfazer."
        Problem.ALREADY_MATCHED -> "Vocês já deram match."
        Problem.MATCH_GONE -> "Essa conversa não existe mais."
        Problem.MESSAGE_EMPTY -> "Escreva uma mensagem."
        Problem.MESSAGE_TOO_LONG -> "A mensagem pode ter até ${Rules.MAX_MESSAGE} caracteres."
        Problem.NOT_ONLINE -> "Essa pessoa não está com o app aberto agora."
        Problem.CALLS_UNAVAILABLE -> "As chamadas não estão disponíveis agora."
    }

    override fun interest(key: String) = when (key) {
        "music" -> "Música"
        "cinema" -> "Cinema"
        "travel" -> "Viagens"
        "cooking" -> "Culinária"
        "coffee" -> "Café"
        "books" -> "Livros"
        "games" -> "Games"
        "beach" -> "Praia"
        "hiking" -> "Trilhas"
        "gym" -> "Academia"
        "dance" -> "Dança"
        "art" -> "Arte"
        "photography" -> "Fotografia"
        "dogs" -> "Cachorros"
        "cats" -> "Gatos"
        "football" -> "Futebol"
        "barbecue" -> "Churrasco"
        "running" -> "Corrida"
        "wine" -> "Vinho"
        "surfing" -> "Surfe"
        "plants" -> "Plantas"
        else -> key
    }
}

object English : Strings {
    override val monthFirst = true
    override val tagline = "Meet real people, for free."
    override val offlineTitle = "We can't reach the server"
    override val offlineText = "Check your internet and try again."
    override val offline = "No connection to the server."
    override val tryAgain = "Try again"
    override val tabDiscover = "Discover"
    override val tabSearch = "Search"
    override val tabLikes = "Likes"
    override val tabMatches = "Chats"
    override val tabProfile = "Profile"
    override val matchTitle = "It's a spark!"
    override fun matchText(name: String) = "$name wants to meet you too."
    override val writeMessage = "Send a message"
    override val notNow = "Not now"
    override val email = "Email"
    override val password = "Password"
    override fun passwordHint(min: Int) = "At least $min characters"
    override val enterPassword = "Enter your password."
    override val name = "Name"
    override val birthDate = "Date of birth"
    override val birthDateFormat = "MM/DD/YYYY"
    override val birthDateHint = "Only your age shows on your profile. You must be 18 or older."
    override val birthDateWrong = "Enter your date of birth as month/day/year."
    override val chooseGender = "Choose how you identify."
    override val iAm = "I am"
    override val wantToMeet = "I want to meet"
    override val signIn = "Sign in"
    override val createAccount = "Create account"
    override val createAnAccount = "Create an account"
    override val haveAccount = "I already have an account"
    override val seenAllTitle = "You've seen everyone around here"
    override val seenAllText = "Increase the distance or age range in your profile, or come back later."
    override val searchAgain = "Look again"
    override val undo = "Undo"
    override val pass = "Pass"
    override val like = "Like"
    override val stampLike = "LIKE"
    override val stampPass = "PASS"
    override val viewProfile = "View profile"
    override fun photoOf(name: String) = "Photo of $name"
    override fun distance(km: Int) = "$km km away"
    override val searchHint = "Name, city or interest"
    override val filters = "Filters"
    override fun ageRange(from: Int, to: Int) = "Age: $from to $to"
    override fun maxDistance(km: Int) = "Distance: up to $km km"
    override val applyFilters = "Apply filters"
    override val nobodyTitle = "No one found"
    override val nobodyText = "Try another word or change the filters."
    override val seeMore = "See more"
    override val noLikesTitle = "No likes yet"
    override val noLikesText = "People who like you show up here, free to see."
    override val whoLikedYou = "Who liked you"
    override val back = "Back"
    override val moreOptions = "More options"
    override val unmatch = "Unmatch"
    override val unmatchTitle = "Unmatch?"
    override val unmatchText = "The chat disappears for both of you and you won't see each other in the app again."
    override val block = "Block"
    override fun blockTitle(name: String) = "Block $name?"
    override val blockText = "You won't see each other in the app again. They won't be told."
    override val report = "Report"
    override val reportTitle = "Why are you reporting?"
    override val cancel = "Cancel"
    override val noChatsTitle = "No chats yet"
    override val noChatsText = "When you and someone else like each other, the chat starts here."
    override val sayHi = "You like each other. Say hi!"
    override fun youSaid(text: String) = "You: $text"
    override val startChatTitle = "Start the chat"
    override fun startChatText(name: String) = "How about asking about something on $name's profile?"
    override val olderMessages = "See earlier messages"
    override val message = "Message"
    override val send = "Send"
    override val aboutMe = "About me"
    override val city = "City"
    override fun interests(max: Int) = "Interests (up to $max)"
    override val photoTip = "Profiles with photos get much more attention. Add your first one!"
    override val addPhoto = "Add photo"
    override val yourPhoto = "Your photo"
    override val mainPhotoText = "Your main photo is the first one people see."
    override val makeMain = "Make main"
    override val delete = "Delete"
    override val photoFailed = "We couldn't open that photo. Try another one."
    override val useLocation = "Use my location"
    override val updateLocation = "Update my location"
    override val locationPrivacy = "We store only an approximate position, and other people see only the distance."
    override val locationFailed = "We couldn't read your location. Check the permission in your device settings."
    override val showProfile = "Show my profile"
    override val showProfileText = "When off, you disappear from search but keep your chats."
    override val language = "Language"
    override val phoneLanguage = "Phone language"
    override val save = "Save"
    override val signOut = "Sign out"
    override val deleteAccount = "Delete my account"
    override val deleteTitle = "Delete your account?"
    override val deleteText = "Your profile, photos, matches and chats will be deleted forever. Enter your password to confirm."
    override val deleteForever = "Delete forever"
    override val accountCreated = "Account created! Add a photo and tell people about yourself."
    override val accountDeleted = "Your account was deleted."
    override val profileSaved = "Profile saved."
    override val locationUpdated = "Location updated."
    override fun blocked(name: String) = "You won't see $name anymore."
    override val reported = "Report sent. That person was also blocked."
    override val goal = "What I'm looking for"
    override val anyGoal = "Anything"
    override val voiceCall = "Voice call"
    override val videoCall = "Video call"
    override val calling = "Calling…"
    override val connecting = "Connecting…"
    override val incomingVoice = "Incoming voice call"
    override val incomingVideo = "Incoming video call"
    override val answer = "Answer"
    override val decline = "Decline"
    override val hangUp = "Hang up"
    override val microphone = "Microphone"
    override val camera = "Camera"
    override val flipCamera = "Flip camera"
    override val speaker = "Speaker"
    override val callEnded = "Call ended."
    override fun callDeclined(name: String) = "$name can't answer right now."
    override fun noAnswer(name: String) = "$name didn't answer."
    override fun missedCall(name: String) = "Missed call from $name."
    override val callFailed = "The call dropped. Check your internet."
    override val callPermission = "To make calls, allow microphone and camera access in your device settings."

    override fun gender(value: Gender, plural: Boolean) = when (value) {
        Gender.WOMAN -> if (plural) "Women" else "Woman"
        Gender.MAN -> if (plural) "Men" else "Man"
        Gender.NON_BINARY -> if (plural) "Non-binary people" else "Non-binary"
    }

    override fun goal(value: Goal) = when (value) {
        Goal.SERIOUS -> "A relationship"
        Goal.CASUAL -> "Something casual"
        Goal.FRIENDSHIP -> "New friends"
        Goal.UNDECIDED -> "Not sure yet"
    }

    override fun reason(value: ReportReason) = when (value) {
        ReportReason.FAKE_PROFILE -> "Fake profile"
        ReportReason.INAPPROPRIATE -> "Inappropriate content"
        ReportReason.HARASSMENT -> "Harassment or abuse"
        ReportReason.UNDERAGE -> "Seems underage"
        ReportReason.SPAM -> "Scam or advertising"
        ReportReason.OTHER -> "Something else"
    }

    override fun problem(value: Problem) = when (value) {
        Problem.UNKNOWN -> "Something went wrong. Try again."
        Problem.INVALID_REQUEST -> "Something went wrong. Try again."
        Problem.NOT_FOUND -> "That no longer exists."
        Problem.TOO_MANY_ATTEMPTS -> "Too many attempts. Wait a minute."
        Problem.SIGNED_OUT -> "Please sign in again."
        Problem.INVALID_EMAIL -> "Enter a valid email."
        Problem.EMAIL_TAKEN -> "An account with that email already exists."
        Problem.WRONG_CREDENTIALS -> "Wrong email or password."
        Problem.WRONG_PASSWORD -> "Wrong password."
        Problem.PASSWORD_TOO_SHORT -> "Your password needs at least ${Rules.MIN_PASSWORD} characters."
        Problem.PASSWORD_TOO_LONG -> "That password is too long."
        Problem.NAME_REQUIRED -> "Enter your name."
        Problem.NAME_TOO_LONG -> "Names can have up to ${Rules.MAX_NAME} characters."
        Problem.BIRTH_DATE_INVALID -> "That date of birth isn't valid."
        Problem.UNDERAGE -> "You must be ${Rules.MIN_AGE} or older."
        Problem.INTERESTED_IN_REQUIRED -> "Choose who you want to meet."
        Problem.BIO_TOO_LONG -> "Your bio can have up to ${Rules.MAX_BIO} characters."
        Problem.CITY_TOO_LONG -> "That city name is too long."
        Problem.TOO_MANY_INTERESTS -> "Choose up to ${Rules.MAX_INTERESTS} interests."
        Problem.INTEREST_TOO_LONG -> "Each interest can have up to ${Rules.MAX_INTEREST_LENGTH} characters."
        Problem.AGE_RANGE_INVALID -> "That age range isn't valid."
        Problem.DISTANCE_INVALID -> "That distance isn't valid."
        Problem.LOCATION_INVALID -> "That location isn't valid."
        Problem.PHOTO_INVALID -> "We couldn't read that photo. Try another one."
        Problem.PHOTO_TOO_LARGE -> "That photo is too large."
        Problem.TOO_MANY_PHOTOS -> "You already have ${Rules.MAX_PHOTOS} photos."
        Problem.PROFILE_UNAVAILABLE -> "That profile is no longer available."
        Problem.OWN_PROFILE -> "That's your own profile."
        Problem.NOTHING_TO_UNDO -> "There's nothing to undo."
        Problem.ALREADY_MATCHED -> "You've already matched."
        Problem.MATCH_GONE -> "That chat no longer exists."
        Problem.MESSAGE_EMPTY -> "Write a message."
        Problem.MESSAGE_TOO_LONG -> "Messages can have up to ${Rules.MAX_MESSAGE} characters."
        Problem.NOT_ONLINE -> "They don't have the app open right now."
        Problem.CALLS_UNAVAILABLE -> "Calls aren't available right now."
    }

    override fun interest(key: String) = when (key) {
        "music" -> "Music"
        "cinema" -> "Movies"
        "travel" -> "Travel"
        "cooking" -> "Cooking"
        "coffee" -> "Coffee"
        "books" -> "Books"
        "games" -> "Games"
        "beach" -> "Beach"
        "hiking" -> "Hiking"
        "gym" -> "Gym"
        "dance" -> "Dance"
        "art" -> "Art"
        "photography" -> "Photography"
        "dogs" -> "Dogs"
        "cats" -> "Cats"
        "football" -> "Soccer"
        "barbecue" -> "Barbecue"
        "running" -> "Running"
        "wine" -> "Wine"
        "surfing" -> "Surfing"
        "plants" -> "Plants"
        else -> key
    }
}

object Spanish : Strings {
    override val monthFirst = false
    override val tagline = "Conoce gente de verdad, gratis."
    override val offlineTitle = "No podemos conectar con el servidor"
    override val offlineText = "Revisa tu conexión e inténtalo de nuevo."
    override val offline = "Sin conexión con el servidor."
    override val tryAgain = "Reintentar"
    override val tabDiscover = "Descubrir"
    override val tabSearch = "Buscar"
    override val tabLikes = "Me gusta"
    override val tabMatches = "Chats"
    override val tabProfile = "Perfil"
    override val matchTitle = "¡Hay chispa!"
    override fun matchText(name: String) = "$name también quiere conocerte."
    override val writeMessage = "Enviar mensaje"
    override val notNow = "Ahora no"
    override val email = "Correo electrónico"
    override val password = "Contraseña"
    override fun passwordHint(min: Int) = "Al menos $min caracteres"
    override val enterPassword = "Escribe tu contraseña."
    override val name = "Nombre"
    override val birthDate = "Fecha de nacimiento"
    override val birthDateFormat = "DD/MM/AAAA"
    override val birthDateHint = "En tu perfil solo aparece tu edad. Debes tener 18 años o más."
    override val birthDateWrong = "Escribe tu fecha de nacimiento como día/mes/año."
    override val chooseGender = "Elige cómo te identificas."
    override val iAm = "Soy"
    override val wantToMeet = "Quiero conocer"
    override val signIn = "Entrar"
    override val createAccount = "Crear cuenta"
    override val createAnAccount = "Crear una cuenta"
    override val haveAccount = "Ya tengo cuenta"
    override val seenAllTitle = "Ya viste a todos por aquí"
    override val seenAllText = "Aumenta la distancia o el rango de edad en tu perfil, o vuelve más tarde."
    override val searchAgain = "Buscar de nuevo"
    override val undo = "Deshacer"
    override val pass = "Pasar"
    override val like = "Me gusta"
    override val stampLike = "ME GUSTA"
    override val stampPass = "PASO"
    override val viewProfile = "Ver perfil"
    override fun photoOf(name: String) = "Foto de $name"
    override fun distance(km: Int) = "a $km km"
    override val searchHint = "Nombre, ciudad o interés"
    override val filters = "Filtros"
    override fun ageRange(from: Int, to: Int) = "Edad: de $from a $to años"
    override fun maxDistance(km: Int) = "Distancia: hasta $km km"
    override val applyFilters = "Aplicar filtros"
    override val nobodyTitle = "No se encontró a nadie"
    override val nobodyText = "Prueba otra palabra o cambia los filtros."
    override val seeMore = "Ver más"
    override val noLikesTitle = "Aún no hay me gusta"
    override val noLikesText = "Quien te dé me gusta aparece aquí, sin pagar nada por verlo."
    override val whoLikedYou = "A quién le gustas"
    override val back = "Volver"
    override val moreOptions = "Más opciones"
    override val unmatch = "Deshacer match"
    override val unmatchTitle = "¿Deshacer el match?"
    override val unmatchText = "El chat desaparece para los dos y no volverán a verse en la app."
    override val block = "Bloquear"
    override fun blockTitle(name: String) = "¿Bloquear a $name?"
    override val blockText = "No volverán a verse en la app. La persona no recibe ningún aviso."
    override val report = "Denunciar"
    override val reportTitle = "¿Por qué quieres denunciar?"
    override val cancel = "Cancelar"
    override val noChatsTitle = "Aún no hay chats"
    override val noChatsText = "Cuando tú y otra persona se gusten, el chat empieza aquí."
    override val sayHi = "Se gustan. ¡Saluda!"
    override fun youSaid(text: String) = "Tú: $text"
    override val startChatTitle = "Empieza la conversación"
    override fun startChatText(name: String) = "¿Qué tal si preguntas por algo del perfil de $name?"
    override val olderMessages = "Ver mensajes anteriores"
    override val message = "Mensaje"
    override val send = "Enviar"
    override val aboutMe = "Sobre mí"
    override val city = "Ciudad"
    override fun interests(max: Int) = "Intereses (hasta $max)"
    override val photoTip = "Los perfiles con foto reciben mucha más atención. ¡Añade la primera!"
    override val addPhoto = "Añadir foto"
    override val yourPhoto = "Tu foto"
    override val mainPhotoText = "La foto principal es la primera que ve la gente."
    override val makeMain = "Hacer principal"
    override val delete = "Eliminar"
    override val photoFailed = "No pudimos abrir esa foto. Prueba con otra."
    override val useLocation = "Usar mi ubicación"
    override val updateLocation = "Actualizar mi ubicación"
    override val locationPrivacy = "Guardamos solo la posición aproximada, y los demás ven únicamente la distancia."
    override val locationFailed = "No pudimos leer tu ubicación. Revisa el permiso en los ajustes del dispositivo."
    override val showProfile = "Mostrar mi perfil"
    override val showProfileText = "Si lo desactivas, desapareces de la búsqueda, pero conservas tus chats."
    override val language = "Idioma"
    override val phoneLanguage = "Del teléfono"
    override val save = "Guardar"
    override val signOut = "Cerrar sesión"
    override val deleteAccount = "Eliminar mi cuenta"
    override val deleteTitle = "¿Eliminar tu cuenta?"
    override val deleteText = "Tu perfil, fotos, matches y chats se eliminarán para siempre. Escribe tu contraseña para confirmar."
    override val deleteForever = "Eliminar para siempre"
    override val accountCreated = "¡Cuenta creada! Añade una foto y cuenta algo sobre ti."
    override val accountDeleted = "Tu cuenta se eliminó."
    override val profileSaved = "Perfil guardado."
    override val locationUpdated = "Ubicación actualizada."
    override fun blocked(name: String) = "$name ya no te aparecerá."
    override val reported = "Denuncia enviada. Esa persona también quedó bloqueada."
    override val goal = "Qué busco"
    override val anyGoal = "Cualquiera"
    override val voiceCall = "Llamada de voz"
    override val videoCall = "Videollamada"
    override val calling = "Llamando…"
    override val connecting = "Conectando…"
    override val incomingVoice = "Llamada de voz entrante"
    override val incomingVideo = "Videollamada entrante"
    override val answer = "Contestar"
    override val decline = "Rechazar"
    override val hangUp = "Colgar"
    override val microphone = "Micrófono"
    override val camera = "Cámara"
    override val flipCamera = "Cambiar cámara"
    override val speaker = "Altavoz"
    override val callEnded = "Llamada finalizada."
    override fun callDeclined(name: String) = "$name no puede contestar ahora."
    override fun noAnswer(name: String) = "$name no contestó."
    override fun missedCall(name: String) = "Llamada perdida de $name."
    override val callFailed = "Se cortó la llamada. Revisa tu conexión."
    override val callPermission = "Para llamar, permite el micrófono y la cámara en los ajustes del dispositivo."

    override fun gender(value: Gender, plural: Boolean) = when (value) {
        Gender.WOMAN -> if (plural) "Mujeres" else "Mujer"
        Gender.MAN -> if (plural) "Hombres" else "Hombre"
        Gender.NON_BINARY -> if (plural) "Personas no binarias" else "Persona no binaria"
    }

    override fun goal(value: Goal) = when (value) {
        Goal.SERIOUS -> "Una relación seria"
        Goal.CASUAL -> "Algo casual"
        Goal.FRIENDSHIP -> "Nuevas amistades"
        Goal.UNDECIDED -> "Aún no lo sé"
    }

    override fun reason(value: ReportReason) = when (value) {
        ReportReason.FAKE_PROFILE -> "Perfil falso"
        ReportReason.INAPPROPRIATE -> "Contenido inapropiado"
        ReportReason.HARASSMENT -> "Acoso u ofensas"
        ReportReason.UNDERAGE -> "Parece menor de edad"
        ReportReason.SPAM -> "Estafa o publicidad"
        ReportReason.OTHER -> "Otro motivo"
    }

    override fun problem(value: Problem) = when (value) {
        Problem.UNKNOWN -> "Algo salió mal. Inténtalo de nuevo."
        Problem.INVALID_REQUEST -> "Algo salió mal. Inténtalo de nuevo."
        Problem.NOT_FOUND -> "Eso ya no existe."
        Problem.TOO_MANY_ATTEMPTS -> "Demasiados intentos. Espera un minuto."
        Problem.SIGNED_OUT -> "Vuelve a entrar en tu cuenta."
        Problem.INVALID_EMAIL -> "Escribe un correo válido."
        Problem.EMAIL_TAKEN -> "Ya existe una cuenta con ese correo."
        Problem.WRONG_CREDENTIALS -> "Correo o contraseña incorrectos."
        Problem.WRONG_PASSWORD -> "Contraseña incorrecta."
        Problem.PASSWORD_TOO_SHORT -> "La contraseña debe tener al menos ${Rules.MIN_PASSWORD} caracteres."
        Problem.PASSWORD_TOO_LONG -> "La contraseña es demasiado larga."
        Problem.NAME_REQUIRED -> "Escribe tu nombre."
        Problem.NAME_TOO_LONG -> "El nombre puede tener hasta ${Rules.MAX_NAME} caracteres."
        Problem.BIRTH_DATE_INVALID -> "La fecha de nacimiento no es válida."
        Problem.UNDERAGE -> "Debes tener ${Rules.MIN_AGE} años o más."
        Problem.INTERESTED_IN_REQUIRED -> "Elige a quién quieres conocer."
        Problem.BIO_TOO_LONG -> "La descripción puede tener hasta ${Rules.MAX_BIO} caracteres."
        Problem.CITY_TOO_LONG -> "El nombre de la ciudad es demasiado largo."
        Problem.TOO_MANY_INTERESTS -> "Elige hasta ${Rules.MAX_INTERESTS} intereses."
        Problem.INTEREST_TOO_LONG -> "Cada interés puede tener hasta ${Rules.MAX_INTEREST_LENGTH} caracteres."
        Problem.AGE_RANGE_INVALID -> "El rango de edad no es válido."
        Problem.DISTANCE_INVALID -> "La distancia no es válida."
        Problem.LOCATION_INVALID -> "La ubicación no es válida."
        Problem.PHOTO_INVALID -> "No pudimos leer esa foto. Prueba con otra."
        Problem.PHOTO_TOO_LARGE -> "La foto es demasiado grande."
        Problem.TOO_MANY_PHOTOS -> "Ya tienes ${Rules.MAX_PHOTOS} fotos."
        Problem.PROFILE_UNAVAILABLE -> "Ese perfil ya no está disponible."
        Problem.OWN_PROFILE -> "Ese es tu propio perfil."
        Problem.NOTHING_TO_UNDO -> "No hay nada que deshacer."
        Problem.ALREADY_MATCHED -> "Ya hicieron match."
        Problem.MATCH_GONE -> "Ese chat ya no existe."
        Problem.MESSAGE_EMPTY -> "Escribe un mensaje."
        Problem.MESSAGE_TOO_LONG -> "El mensaje puede tener hasta ${Rules.MAX_MESSAGE} caracteres."
        Problem.NOT_ONLINE -> "Esa persona no tiene la app abierta ahora."
        Problem.CALLS_UNAVAILABLE -> "Las llamadas no están disponibles ahora."
    }

    override fun interest(key: String) = when (key) {
        "music" -> "Música"
        "cinema" -> "Cine"
        "travel" -> "Viajes"
        "cooking" -> "Cocina"
        "coffee" -> "Café"
        "books" -> "Libros"
        "games" -> "Videojuegos"
        "beach" -> "Playa"
        "hiking" -> "Senderismo"
        "gym" -> "Gimnasio"
        "dance" -> "Baile"
        "art" -> "Arte"
        "photography" -> "Fotografía"
        "dogs" -> "Perros"
        "cats" -> "Gatos"
        "football" -> "Fútbol"
        "barbecue" -> "Asado"
        "running" -> "Correr"
        "wine" -> "Vino"
        "surfing" -> "Surf"
        "plants" -> "Plantas"
        else -> key
    }
}
