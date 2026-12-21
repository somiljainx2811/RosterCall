package com.somil.rostercall

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Everything the screens share: storage, the face engine, and saved settings. */
class AppState(ctx: Context) {
    private val app = ctx.applicationContext
    val store = Store(File(app.filesDir, "rostercall"))
    val engine: FaceEngine by lazy { FaceEngine(app) }
    private val prefs = app.getSharedPreferences("rostercall", Context.MODE_PRIVATE)

    var accent by mutableIntStateOf(prefs.getInt("accent", 0).coerceIn(0, Accents.lastIndex)); private set
    var dark by mutableStateOf(prefs.getBoolean("dark", true)); private set
    var threshold by mutableFloatStateOf(prefs.getFloat("threshold", 0.60f).coerceIn(0.40f, 0.80f)); private set
    var front by mutableStateOf(prefs.getBoolean("front", true)); private set

    @Volatile var gallery: Gallery = Gallery.EMPTY
    var loading by mutableStateOf(false); private set
    var rev by mutableIntStateOf(0); private set          // bumped whenever people or photos change

    @JvmName("updateAccent") fun setAccent(i: Int) { accent = i; prefs.edit().putInt("accent", i).apply() }
    @JvmName("updateDark") fun setDark(v: Boolean) { dark = v; prefs.edit().putBoolean("dark", v).apply() }
    @JvmName("updateThreshold") fun setThreshold(v: Float) { threshold = v }
    fun saveThreshold() { prefs.edit().putFloat("threshold", threshold).apply() }
    @JvmName("updateFront") fun setFront(v: Boolean) { front = v; prefs.edit().putBoolean("front", v).apply() }

    /** Re-reads known_faces/ and re-embeds anything new. */
    suspend fun reload() {
        loading = true
        try { gallery = withContext(Dispatchers.Default) { engine.loadGallery(store) } }
        finally { loading = false; rev++ }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val state = AppState(this)
        setContent { Root(state) }
    }
}

@Composable fun Root(s: AppState) {
    val pal = if (s.dark) DarkPal else LightPal
    val act = LocalContext.current.activity()
    DisposableEffect(s.dark) {
        val clear = android.graphics.Color.TRANSPARENT
        val style = if (s.dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
        act.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        onDispose { }
    }
    var route by rememberSaveable { mutableStateOf("home") }
    var preset by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { s.reload() }

    CompositionLocalProvider(LocalPal provides pal) {
        MaterialTheme(colorScheme = scheme(Accents[s.accent], pal)) {
            Surface(Modifier.fillMaxSize(), color = pal.bg) {
                Box(Modifier.systemBarsPadding().imePadding()) {
                    AnimatedContent(route, transitionSpec = {
                        if (targetState != "home") (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 } + fadeOut())
                        else (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { it / 3 } + fadeOut())
                    }, label = "nav") { r ->
                        val home = { route = "home" }
                        when (r) {
                            "scan" -> Scan(s, home)
                            "register" -> Register(s, preset, home)
                            "attendance" -> Attendance(s, home)
                            "people" -> People(s, home) { name -> preset = name; route = "register" }
                            "settings" -> SettingsScreen(s, home)
                            else -> Home(s) { dest -> if (dest == "register") preset = null; route = dest }
                        }
                    }
                }
            }
            BackHandler(route != "home") { route = "home" }
        }
    }
}