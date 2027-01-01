package app.pertinho.android

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.pertinho.app.AndroidCallEngine
import app.pertinho.app.PertinhoApp
import com.russhwolf.settings.SharedPreferencesSettings

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val settings = SharedPreferencesSettings(getSharedPreferences("pertinho", Context.MODE_PRIVATE))
        setContent { PertinhoApp(BuildConfig.SERVER_URL, settings) { AndroidCallEngine(applicationContext) } }
    }
}
