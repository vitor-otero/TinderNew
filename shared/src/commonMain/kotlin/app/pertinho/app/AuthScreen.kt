package app.pertinho.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import app.pertinho.core.*

@Composable
fun AuthScreen(model: AppModel) {
    var creating by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var birth by rememberSaveable { mutableStateOf("") }
    var gender by rememberSaveable { mutableStateOf<Gender?>(null) }
    var wants by remember { mutableStateOf(emptySet<Gender>()) }
    var error by remember { mutableStateOf<String?>(null) }
    val t = t

    fun submit() {
        error = Rules.emailError(email)?.let(t::problem)
        if (!creating) {
            if (error == null && password.isEmpty()) error = t.enterPassword
            if (error == null) model.login(email, password)
            return
        }
        val date = Rules.parseDate(birth.asDate(), t.monthFirst)
        val chosen = gender
        error = error ?: (Rules.passwordError(password) ?: Rules.nameError(name))?.let(t::problem) ?: when {
            date == null -> t.birthDateWrong
            chosen == null -> t.chooseGender
            wants.isEmpty() -> t.problem(Problem.INTERESTED_IN_REQUIRED)
            else -> null
        }
        if (error == null) model.register(RegisterRequest(email.trim(), password, name.trim(), date!!, chosen!!, wants))
    }

    OnBack(creating) { creating = false; error = null }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(if (creating) 8.dp else 64.dp))
        Logo(Modifier.size(96.dp, 60.dp))
        Text(APP_NAME, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
        Text(t.tagline, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))

        val field = Modifier.fillMaxWidth().widthIn(max = 480.dp)
        OutlinedTextField(
            email, { email = it }, field, label = { Text(t.email) }, singleLine = true,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
        )
        OutlinedTextField(
            password, { password = it }, field, label = { Text(t.password) }, singleLine = true,
            supportingText = if (creating) ({ Text(t.passwordHint(Rules.MIN_PASSWORD)) }) else null,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
        )
        if (creating) {
            OutlinedTextField(
                name, { name = it.take(Rules.MAX_NAME) }, field, label = { Text(t.name) }, singleLine = true,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            )
            OutlinedTextField(
                birth, { birth = it.filter(Char::isDigit).take(8) }, field,
                label = { Text(t.birthDate) }, placeholder = { Text(t.birthDateFormat) }, singleLine = true,
                supportingText = { Text(t.birthDateHint) },
                visualTransformation = DateTransformation,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            GenderChips(t.iAm, setOfNotNull(gender), field) { gender = it }
            GenderChips(t.wantToMeet, wants, field, plural = true) { wants = wants.toggle(it) }
        }
        error?.let { Text(it, field, color = MaterialTheme.colorScheme.error) }
        Button(::submit, field.height(52.dp), enabled = !model.busy) {
            if (model.busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            else Text(if (creating) t.createAccount else t.signIn)
        }
        TextButton(onClick = { creating = !creating; error = null }) {
            Text(if (creating) t.haveAccount else t.createAnAccount)
        }
        LanguageChips(model)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GenderChips(title: String, selected: Set<Gender>, modifier: Modifier = Modifier, plural: Boolean = false, onClick: (Gender) -> Unit) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Gender.entries.forEach {
                FilterChip(it in selected, { onClick(it) }, { Text(t.gender(it, plural)) })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LanguageChips(model: AppModel) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(model.language == null, { model.choose(null) }, { Text(t.phoneLanguage) })
        Language.entries.forEach { FilterChip(model.language == it, { model.choose(it) }, { Text(it.label) }) }
    }
}

/** Com [any], a primeira opção é não filtrar. Sem ela, tocar de novo desmarca. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalChips(selected: Goal?, any: Boolean = false, onChange: (Goal?) -> Unit) {
    Column {
        Text(t.goal, style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (any) FilterChip(selected == null, { onChange(null) }, { Text(t.anyGoal) })
            Goal.entries.forEach { FilterChip(it == selected, { onChange(if (it == selected) null else it) }, { Text(t.goal(it)) }) }
        }
    }
}

fun <T> Set<T>.toggle(item: T) = if (item in this) this - item else this + item

/** "31121990" vira "31/12/1990". */
private fun String.asDate() = buildString {
    this@asDate.forEachIndexed { i, c -> if (i == 2 || i == 4) append('/'); append(c) }
}

private object DateTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString) = TransformedText(
        AnnotatedString(text.text.asDate()),
        object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = offset + if (offset > 4) 2 else if (offset > 2) 1 else 0
            override fun transformedToOriginal(offset: Int) = offset - if (offset > 5) 2 else if (offset > 2) 1 else 0
        },
    )
}
