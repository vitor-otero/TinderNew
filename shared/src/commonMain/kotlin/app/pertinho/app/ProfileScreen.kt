package app.pertinho.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.pertinho.core.*
import coil3.compose.AsyncImage

private val suggestions = listOf(
    "Música", "Cinema", "Viagens", "Culinária", "Café", "Livros", "Games", "Praia", "Trilhas", "Academia",
    "Dança", "Arte", "Fotografia", "Cachorros", "Gatos", "Futebol", "Churrasco", "Corrida",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(model: AppModel) {
    val me = model.me ?: return
    var form by remember(me.id) {
        mutableStateOf(
            UpdateProfileRequest(
                me.name, me.gender, me.interestedIn, me.bio, me.city, me.interests,
                me.minAge, me.maxAge, me.maxDistanceKm, me.visible,
            ),
        )
    }
    var error by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf(false) }
    val locate = rememberLocationReader(model::saveLocation) {
        model.notify("Não deu para ler sua localização. Confira a permissão nos ajustes do aparelho.")
    }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        Arrangement.spacedBy(16.dp),
    ) {
        Text("${me.name}, ${me.age}", style = MaterialTheme.typography.headlineSmall)
        Photos(model, me)

        OutlinedTextField(
            form.name, { form = form.copy(name = it.take(Rules.MAX_NAME)) }, Modifier.fillMaxWidth(),
            label = { Text("Nome") }, singleLine = true,
        )
        OutlinedTextField(
            form.bio, { form = form.copy(bio = it.take(Rules.MAX_BIO)) }, Modifier.fillMaxWidth(), label = { Text("Sobre mim") },
            minLines = 3, supportingText = { Text("${form.bio.length}/${Rules.MAX_BIO}") },
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
        )
        OutlinedTextField(
            form.city, { form = form.copy(city = it.take(Rules.MAX_CITY)) }, Modifier.fillMaxWidth(),
            label = { Text("Cidade") }, singleLine = true, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words),
        )

        Column {
            Text("Interesses (até ${Rules.MAX_INTERESTS})", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (suggestions + form.interests).distinct().forEach { interest ->
                    val selected = interest in form.interests
                    FilterChip(
                        selected,
                        { form = form.copy(interests = if (selected) form.interests - interest else form.interests + interest) },
                        { Text(interest) }, enabled = selected || form.interests.size < Rules.MAX_INTERESTS,
                    )
                }
            }
        }

        GenderChips("Eu sou", setOf(form.gender)) { form = form.copy(gender = it) }
        GenderChips("Quero conhecer", form.interestedIn, plural = true) { form = form.copy(interestedIn = form.interestedIn.toggle(it)) }
        Column {
            AgeAndDistance(
                form.minAge..form.maxAge, { form = form.copy(minAge = it.first, maxAge = it.last) },
                form.maxDistanceKm, { form = form.copy(maxDistanceKm = it) },
            )
        }
        OutlinedButton(locate, Modifier.fillMaxWidth(), enabled = !model.busy) {
            Icon(Icons.Filled.MyLocation, null, Modifier.padding(end = 8.dp))
            Text(if (me.hasLocation) "Atualizar minha localização" else "Usar minha localização")
        }
        Text(
            "Guardamos só a posição aproximada, e as outras pessoas veem apenas a distância.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Mostrar meu perfil")
                Text(
                    "Desligado, você some da busca, mas mantém suas conversas.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(form.visible, { form = form.copy(visible = it) })
        }

        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            { error = Rules.profileError(form); if (error == null) model.saveProfile(form) },
            Modifier.fillMaxWidth().height(52.dp), enabled = !model.busy,
        ) { Text("Salvar") }

        HorizontalDivider()
        TextButton(model::logout, enabled = !model.busy) { Text("Sair da conta") }
        TextButton({ deleting = true }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
            Text("Apagar minha conta")
        }
    }

    if (deleting) DeleteDialog({ deleting = false }, model::deleteAccount)
}

@Composable
private fun Photos(model: AppModel, me: MyProfile) {
    var selected by remember { mutableStateOf<Photo?>(null) }
    val pick = rememberPhotoPicker(model::addPhoto) { model.notify("Não deu para abrir essa foto. Tente outra.") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (me.photos.isEmpty()) Text("Perfis com foto recebem muito mais atenção. Adicione a primeira!")
        (0 until Rules.MAX_PHOTOS).chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { i ->
                    val photo = me.photos.getOrNull(i)
                    Box(
                        Modifier.weight(1f).aspectRatio(.8f).clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(enabled = !model.busy) { if (photo == null) pick() else selected = photo },
                        Alignment.Center,
                    ) {
                        when {
                            photo != null -> AsyncImage(model.api.photoUrl(photo), "Sua foto ${i + 1}", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            model.busy && i == me.photos.size -> CircularProgressIndicator()
                            else -> Icon(Icons.Filled.AddAPhoto, "Adicionar foto", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    selected?.let { photo ->
        AlertDialog(
            { selected = null },
            title = { Text("Sua foto") },
            text = { Text("A foto principal é a primeira que as pessoas veem.") },
            confirmButton = { TextButton({ selected = null; model.makeMainPhoto(photo) }) { Text("Tornar principal") } },
            dismissButton = { TextButton({ selected = null; model.deletePhoto(photo) }) { Text("Apagar") } },
        )
    }
}

@Composable
private fun DeleteDialog(dismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        dismiss,
        title = { Text("Apagar sua conta?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Perfil, fotos, matches e conversas serão apagados para sempre. Digite sua senha para confirmar.")
                OutlinedTextField(password, { password = it }, label = { Text("Senha") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
            }
        },
        confirmButton = { TextButton({ dismiss(); onConfirm(password) }, enabled = password.isNotEmpty()) { Text("Apagar para sempre") } },
        dismissButton = { TextButton(dismiss) { Text("Cancelar") } },
    )
}
