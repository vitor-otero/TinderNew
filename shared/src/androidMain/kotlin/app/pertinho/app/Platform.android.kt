package app.pertinho.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.location.Location
import android.location.LocationManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Looper
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import java.io.ByteArrayOutputStream
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.max

@Composable
actual fun rememberPhotoPicker(onPhoto: (ByteArray) -> Unit, onError: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val jpeg = withContext(Dispatchers.IO) { runCatching { readAsJpeg(context, uri) }.getOrNull() }
            if (jpeg != null) onPhoto(jpeg) else onError()
        }
    }
    return { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

/** O ImageDecoder já aplica a rotação da câmera e lê HEIC e WebP. */
private fun readAsJpeg(context: Context, uri: Uri): ByteArray {
    val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
        val largest = max(info.size.width, info.size.height)
        if (largest > 1440) {
            val scale = 1440f / largest
            decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
        }
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
    return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }.toByteArray()
}

@Composable
actual fun rememberLocationReader(onLocation: (Double, Double) -> Unit, onError: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun read() {
        scope.launch {
            val location = withTimeoutOrNull(20_000) { currentLocation(context) }
            if (location != null) onLocation(location.latitude, location.longitude) else onError()
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) read() else onError()
    }
    return {
        val permission = Manifest.permission.ACCESS_COARSE_LOCATION
        if (context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) read() else launcher.launch(permission)
    }
}

@SuppressLint("MissingPermission") // Só é chamada depois da permissão concedida.
private suspend fun currentLocation(context: Context): Location? {
    val manager = context.getSystemService(LocationManager::class.java)
    val provider = listOf("fused", LocationManager.NETWORK_PROVIDER)
        .firstOrNull { it in manager.allProviders && manager.isProviderEnabled(it) } ?: return null
    val fresh = suspendCancellableCoroutine<Location?> { done ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            manager.getCurrentLocation(provider, null, context.mainExecutor) { done.resume(it) }
        } else {
            @Suppress("DEPRECATION")
            manager.requestSingleUpdate(provider, { if (done.isActive) done.resume(it) }, Looper.getMainLooper())
        }
    }
    return fresh ?: manager.getLastKnownLocation(provider)
}

@Composable
actual fun OnBack(enabled: Boolean, action: () -> Unit) = BackHandler(enabled, action)

actual fun shortTime(epochMillis: Long): String =
    if (DateUtils.isToday(epochMillis)) DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(epochMillis))
    else SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(epochMillis))

actual fun deviceLanguage(): String = Locale.getDefault().language

@Composable
actual fun CallVideo(engine: CallEngine, local: Boolean, modifier: Modifier) {
    val android = engine as AndroidCallEngine
    AndroidView(
        factory = { context ->
            SurfaceViewRenderer(context).apply {
                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                // Sem isto a câmera local fica escondida atrás do vídeo da outra pessoa.
                if (local) setZOrderMediaOverlay(true)
                android.attach(this, local)
            }
        },
        modifier = modifier,
        onRelease = { android.detach(it, local) },
    )
}

@Composable
actual fun rememberCallPermission(video: Boolean, onGranted: () -> Unit, onDenied: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val wanted = listOfNotNull(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA.takeIf { video })
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) onGranted() else onDenied()
    }
    return {
        val missing = wanted.filter { context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) onGranted() else launcher.launch(missing.toTypedArray())
    }
}

@Composable
actual fun Ringing() {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val ringtone = RingtoneManager.getRingtone(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE))
        ringtone?.isLooping = true
        ringtone?.play()
        onDispose { ringtone?.stop() }
    }
}

@Composable
actual fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}
