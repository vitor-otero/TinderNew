@file:OptIn(ExperimentalForeignApi::class)

package app.pertinho.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.uikit.LocalUIViewController
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.delay
import platform.AVFoundation.*
import platform.AudioToolbox.AudioServicesPlayAlertSound
import platform.AudioToolbox.kSystemSoundID_Vibrate
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.CoreLocation.*
import platform.Foundation.*
import platform.PhotosUI.*
import platform.UIKit.*
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.posix.memcpy

@Composable
actual fun rememberPhotoPicker(onPhoto: (ByteArray) -> Unit, onError: () -> Unit): () -> Unit {
    val controller = LocalUIViewController.current
    val photo by rememberUpdatedState(onPhoto)
    val error by rememberUpdatedState(onError)
    // O iOS guarda só uma referência fraca ao delegate, por isso ele fica no remember.
    val delegate = remember { PickerDelegate({ photo(it) }, { error() }) }
    return {
        val config = PHPickerConfiguration().apply {
            filter = PHPickerFilter.imagesFilter
            selectionLimit = 1
        }
        val picker = PHPickerViewController(config)
        picker.delegate = delegate
        controller.presentViewController(picker, animated = true, completion = null)
    }
}

private class PickerDelegate(
    private val onPhoto: (ByteArray) -> Unit,
    private val onError: () -> Unit,
) : NSObject(), PHPickerViewControllerDelegateProtocol {
    override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
        picker.dismissViewControllerAnimated(true, null)
        val result = didFinishPicking.firstOrNull() as? PHPickerResult ?: return
        result.itemProvider.loadDataRepresentationForTypeIdentifier("public.image") { data, _ ->
            val jpeg = data?.let { UIImage.imageWithData(it) }?.let(::toJpeg)
            dispatch_async(dispatch_get_main_queue()) { if (jpeg != null) onPhoto(jpeg) else onError() }
        }
    }
}

/** Desenhar a imagem de novo aplica a rotação da câmera e reduz o tamanho. */
private fun toJpeg(image: UIImage): ByteArray? {
    val (width, height) = image.size.useContents { width to height }
    val scale = minOf(1.0, 1440.0 / maxOf(width, height))
    val (w, h) = width * scale to height * scale
    UIGraphicsBeginImageContextWithOptions(CGSizeMake(w, h), true, 1.0)
    image.drawInRect(CGRectMake(0.0, 0.0, w, h))
    val small = UIGraphicsGetImageFromCurrentImageContext()
    UIGraphicsEndImageContext()
    return small?.let { UIImageJPEGRepresentation(it, 0.88) }?.toByteArray()
}

private fun NSData.toByteArray(): ByteArray {
    val bytes = ByteArray(length.toInt())
    if (bytes.isNotEmpty()) bytes.usePinned { memcpy(it.addressOf(0), this.bytes, length) }
    return bytes
}

@Composable
actual fun rememberLocationReader(onLocation: (Double, Double) -> Unit, onError: () -> Unit): () -> Unit {
    val location by rememberUpdatedState(onLocation)
    val error by rememberUpdatedState(onError)
    val reader = remember { LocationReader({ lat, lon -> location(lat, lon) }, { error() }) }
    return reader::start
}

private class LocationReader(
    private val onLocation: (Double, Double) -> Unit,
    private val onError: () -> Unit,
) : NSObject(), CLLocationManagerDelegateProtocol {
    private val manager = CLLocationManager()
    private var waiting = false

    fun start() {
        waiting = true
        manager.delegate = this
        manager.desiredAccuracy = kCLLocationAccuracyKilometer
        proceed()
    }

    private fun proceed() {
        if (!waiting) return
        when (manager.authorizationStatus) {
            kCLAuthorizationStatusNotDetermined -> manager.requestWhenInUseAuthorization()
            kCLAuthorizationStatusAuthorizedWhenInUse, kCLAuthorizationStatusAuthorizedAlways -> manager.requestLocation()
            else -> fail()
        }
    }

    override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
        // O iOS também chama isto ao definir o delegate, antes de a pessoa responder.
        if (manager.authorizationStatus != kCLAuthorizationStatusNotDetermined) proceed()
    }

    override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
        val place = didUpdateLocations.lastOrNull() as? CLLocation ?: return
        if (!waiting) return
        waiting = false
        place.coordinate.useContents { onLocation(latitude, longitude) }
    }

    override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) = fail()

    private fun fail() {
        if (!waiting) return
        waiting = false
        onError()
    }
}

@Composable
actual fun OnBack(enabled: Boolean, action: () -> Unit) = Unit

actual fun shortTime(epochMillis: Long): String {
    val date = NSDate.dateWithTimeIntervalSince1970(epochMillis / 1000.0)
    return NSDateFormatter().apply {
        if (NSCalendar.currentCalendar.isDateInToday(date)) timeStyle = NSDateFormatterShortStyle
        else setLocalizedDateFormatFromTemplate("ddMM")
    }.stringFromDate(date)
}

actual fun deviceLanguage(): String = (NSLocale.preferredLanguages.firstOrNull() as? String).orEmpty().substringBefore('-')

@Composable
actual fun CallVideo(engine: CallEngine, local: Boolean, modifier: Modifier) =
    UIKitView(factory = { (engine as IosCallEngine).makeVideoView(local) }, modifier = modifier)

@Composable
actual fun rememberCallPermission(video: Boolean, onGranted: () -> Unit, onDenied: () -> Unit): () -> Unit {
    val granted by rememberUpdatedState(onGranted)
    val denied by rememberUpdatedState(onDenied)
    return {
        askFor(AVMediaTypeAudio) { microphone ->
            if (!microphone || !video) {
                if (microphone) granted() else denied()
            } else {
                askFor(AVMediaTypeVideo) { camera -> if (camera) granted() else denied() }
            }
        }
    }
}

private fun askFor(type: AVMediaType, onResult: (Boolean) -> Unit) =
    AVCaptureDevice.requestAccessForMediaType(type) { ok ->
        dispatch_async(dispatch_get_main_queue()) { onResult(ok) }
    }

@Composable
actual fun Ringing() {
    LaunchedEffect(Unit) {
        while (true) {
            AudioServicesPlayAlertSound(1005u) // Som de alerta do próprio iOS.
            AudioServicesPlayAlertSound(kSystemSoundID_Vibrate)
            delay(2_000)
        }
    }
}

@Composable
actual fun KeepScreenOn() {
    DisposableEffect(Unit) {
        UIApplication.sharedApplication.idleTimerDisabled = true
        onDispose { UIApplication.sharedApplication.idleTimerDisabled = false }
    }
}
