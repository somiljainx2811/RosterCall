package com.somil.rostercall

import android.content.Intent
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicReference

private const val CAPTURE_TARGET = 5   // photos per registration, same as the desktop app

private class Frame(val bmp: Bitmap, val faces: Int)

// ------------------------------------------------------------------- Home
@Composable fun Home(s: AppState, go: (String) -> Unit) {
    val today = remember { LocalDate.now().toString() }
    val present = remember(s.rev) { s.store.recordsOn(today).map { it.name }.distinct().size }
    val total = s.gallery.people.size
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        T("RosterCall", 30, bold = true)
        T("Private face-recognition attendance. Everything stays on this phone.", 13, muted())
        Panel {
            T("PRESENT TODAY", 10, ink(), true)
            Row(verticalAlignment = Alignment.Bottom) {
                T("$present", 38, bold = true)
                T(" / $total registered", 14, muted(), m = Modifier.padding(bottom = 6.dp))
            }
            LinearProgressIndicator(progress = { if (total == 0) 0f else (present.toFloat() / total).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = MaterialTheme.colorScheme.primary, trackColor = soft())
            when {
                s.loading -> T("Loading faces…", 12, muted())
                total == 0 -> T("No one is registered yet. Register someone to get started.", 12, muted())
                else -> {}
            }
        }
        Tile("Scan attendance", "Point the camera at people", Icons.Filled.Face, Modifier.fillMaxWidth(), primary = true) { go("scan") }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile("Register", "Add a new person", Icons.Filled.Add, Modifier.weight(1f)) { go("register") }
            Tile("Attendance", "Today and past days", Icons.Filled.DateRange, Modifier.weight(1f)) { go("attendance") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile("People", "Manage registered faces", Icons.Filled.Person, Modifier.weight(1f)) { go("people") }
            Tile("Settings", "Theme, accuracy, camera", Icons.Filled.Settings, Modifier.weight(1f)) { go("settings") }
        }
        T("Limitation: there is no liveness check, so a printed photo can be accepted. Do not use it for access control.", 11, muted())
    }
}

// ------------------------------------------------------------------- Scan
@Composable fun Scan(s: AppState, back: () -> Unit) {
    var hits by remember { mutableStateOf(emptyList<FaceEngine.Hit>()) }
    var fw by remember { mutableIntStateOf(0) }
    var fh by remember { mutableIntStateOf(0) }
    var front by remember { mutableStateOf(s.front) }
    var status by remember { mutableStateOf(if (s.gallery.names.isEmpty()) "No one is registered yet." else "Looking for faces…") }
    val log = remember { mutableStateListOf<String>() }
    val main = remember { Handler(Looper.getMainLooper()) }
    val streak = remember { HashMap<String, Int>() }       // touched only on the analysis thread

    Column(Modifier.fillMaxSize()) {
        Bar("Scan", "Attendance is marked once per person per day", back) {
            IconButton({ front = !front; hits = emptyList() }) { Icon(Icons.Filled.Refresh, "Flip camera") }
        }
        CameraGate {
            Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp).clip(RoundedCornerShape(20.dp)).background(soft())) {
                CameraPreview(front, Modifier.fillMaxSize()) { bmp ->
                    val res = s.engine.recognize(bmp, s.gallery, s.threshold)
                    val seen = res.map { it.name }.filter { it != "Unknown" }.toSet()
                    streak.keys.retainAll(seen)
                    val newly = ArrayList<String>()
                    for (n in seen) {
                        val c = (streak[n] ?: 0) + 1
                        streak[n] = c
                        // a person must be matched in two consecutive frames before attendance is written
                        if (c >= 2 && s.store.markAttendance(n)) newly += n
                    }
                    main.post {
                        hits = res; fw = bmp.width; fh = bmp.height
                        status = when {
                            res.isEmpty() -> "Looking for faces…"
                            else -> "${res.size} face${if (res.size == 1) "" else "s"} in view"
                        }
                        for (n in newly) {
                            log.add(0, "${prettyName(n)} marked present at ${java.time.LocalTime.now().withNano(0)}")
                            status = "Marked present: ${prettyName(n)}"
                        }
                    }
                }
                FaceOverlay(hits, fw, fh, front)
            }
        }
        Panel(Modifier.padding(16.dp)) {
            T(status, 14, bold = true)
            if (log.isEmpty()) T("Nobody marked in this session yet.", 12, muted())
            else log.take(4).forEach { T(it, 12, muted()) }
        }
    }
}

// --------------------------------------------------------------- Register
@Composable fun Register(s: AppState, preset: String?, back: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val main = remember { Handler(Looper.getMainLooper()) }
    var field by remember { mutableStateOf(preset?.let { prettyName(it) } ?: "") }
    var active by remember { mutableStateOf<String?>(null) }
    var count by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf(emptyList<FaceEngine.Hit>()) }
    var fw by remember { mutableIntStateOf(0) }
    var fh by remember { mutableIntStateOf(0) }
    var faces by remember { mutableIntStateOf(0) }
    var front by remember { mutableStateOf(s.front) }
    val latest = remember { AtomicReference<Frame?>(null) }

    fun finish(name: String, note: String) = scope.launch {
        busy = true
        s.reload()
        busy = false; active = null; count = 0
        status = note
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        val name = sanitizeName(field)
        if (uris.isEmpty() || name.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true; status = "Checking photos…"
            var saved = 0; var skipped = 0
            withContext(Dispatchers.Default) {
                for (u in uris) {
                    val bmp = loadBitmap { ctx.contentResolver.openInputStream(u) }
                    val ok = bmp != null && runCatching { s.engine.detect(bmp, accurate = true).size == 1 }.getOrDefault(false)
                    if (ok) { saveJpeg(bmp!!, s.store.nextPhotoFile(name)); saved++ } else skipped++
                }
            }
            busy = false
            finish(name, "Added $saved photo${if (saved == 1) "" else "s"} for ${prettyName(name)}" +
                if (skipped > 0) ". Skipped $skipped (each photo needs exactly one clear face)." else ".")
        }
    }

    Column(Modifier.fillMaxSize()) {
        Bar("Register", if (active == null) "Add a person" else "Registering ${prettyName(active!!)}", {
            if (active != null) { active = null; count = 0 } else back()
        })
        if (active == null) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(field, { field = it }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp),
                    label = { Text("Person's name") })
                val name = sanitizeName(field)
                Panel {
                    T("Take $CAPTURE_TARGET photos with the camera, varying angle and expression a little. Each photo must contain exactly one face.", 13, muted())
                    Button({ active = name; count = 0; status = ""; hits = emptyList(); latest.set(null) }, Modifier.fillMaxWidth(),
                        enabled = name.isNotEmpty() && !busy, shape = RoundedCornerShape(14.dp)) { Text("Use camera") }
                    FilledTonalButton({ picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.fillMaxWidth(),
                        enabled = name.isNotEmpty() && !busy, shape = RoundedCornerShape(14.dp)) { Text("Import photos from gallery") }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary, trackColor = soft())
                if (status.isNotEmpty()) T(status, 13, ink())
                T("Face photos are biometric data. Get each person's consent. They are stored only in this app's private storage.", 11, muted())
            }
        } else {
            val name = active!!
            CameraGate {
                Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp).clip(RoundedCornerShape(20.dp)).background(soft())) {
                    CameraPreview(front, Modifier.fillMaxSize(), minGapMs = 150) { bmp ->
                        val fs = s.engine.detect(bmp)
                        latest.set(Frame(bmp, fs.size))
                        val boxes = fs.map { FaceEngine.Hit(it.boundingBox, "", 0f) }
                        main.post { hits = boxes; fw = bmp.width; fh = bmp.height; faces = fs.size }
                    }
                    FaceOverlay(hits, fw, fh, front)
                }
                Panel(Modifier.padding(16.dp)) {
                    T("$count / $CAPTURE_TARGET photos", 16, bold = true)
                    T(when { status.isNotEmpty() -> status; faces == 1 -> "Ready. Tap Capture."; faces == 0 -> "No face in view."; else -> "$faces faces in view. Only one person at a time." }, 12, muted())
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button({
                            val fr = latest.get()
                            if (fr == null || fr.faces != 1) { status = "Need exactly one face in view. Try again."; return@Button }
                            status = ""
                            scope.launch {
                                withContext(Dispatchers.IO) { saveJpeg(fr.bmp, s.store.nextPhotoFile(name)) }
                                count++
                                if (count >= CAPTURE_TARGET) finish(name, "Registered ${prettyName(name)}. Photos added: $CAPTURE_TARGET.")
                            }
                        }, Modifier.weight(1f), enabled = faces == 1 && !busy, shape = RoundedCornerShape(14.dp)) { Text("Capture") }
                        IconButton({ front = !front; hits = emptyList() }) { Icon(Icons.Filled.Refresh, "Flip camera") }
                        TextButton({
                            // photos already taken in this session stay; the person is simply reloaded
                            val had = count
                            active = null; count = 0
                            if (had > 0) finish(name, "Stopped after $had photo${if (had == 1) "" else "s"}.") else status = "Registration cancelled."
                        }) { Text("Cancel") }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------- Attendance
@Composable fun Attendance(s: AppState, back: () -> Unit) {
    val ctx = LocalContext.current
    var date by remember { mutableStateOf(LocalDate.now()) }
    val d = date.toString()
    val recs = remember(d, s.rev) { s.store.recordsOn(d) }
    val present = recs.map { it.name }.toSet()
    val absent = s.gallery.people.filter { it !in present }
    val csvSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) runCatching {
            ctx.contentResolver.openOutputStream(uri)?.use { out -> s.store.csv.inputStream().use { it.copyTo(out) } }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        Bar("Attendance", d, back)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton({ date = date.minusDays(1) }) { Text("‹ Previous") }
                OutlinedButton({ date = date.plusDays(1) }, enabled = date < LocalDate.now()) { Text("Next ›") }
                if (date != LocalDate.now()) TextButton({ date = LocalDate.now() }) { Text("Today") }
            }
            Panel {
                T("PRESENT (${recs.size})", 10, ink(), true)
                if (recs.isEmpty()) T("No one marked yet.", 13, muted())
                recs.forEach { r ->
                    Row(Modifier.fillMaxWidth()) { T(prettyName(r.name), 15, m = Modifier.weight(1f)); T(r.time, 13, muted(), mono = true) }
                }
            }
            Panel {
                T("ABSENT (${absent.size})", 10, ink(), true)
                if (absent.isEmpty()) T(if (s.gallery.people.isEmpty()) "No one is registered." else "Everyone is present.", 13, muted())
                absent.forEach { T(prettyName(it), 15) }
            }
            Button({
                val md = s.store.exportDay(d, s.gallery.people)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Attendance $d")
                    putExtra(Intent.EXTRA_TEXT, md.readText())
                }
                ctx.startActivity(Intent.createChooser(send, "Share report"))
            }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Filled.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Export and share report")
            }
            FilledTonalButton({ csvSaver.launch("attendance.csv") }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Text("Save attendance.csv")
            }
            T("Reports are also saved as Markdown and JSON in the app's exports folder, the same format as the desktop app.", 11, muted())
        }
    }
}

// ----------------------------------------------------------------- People
@Composable fun People(s: AppState, back: () -> Unit, addPhotos: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val people = remember(s.rev) { s.store.people() }
    var confirm by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        Bar("People", "${people.size} registered", back)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (people.isEmpty()) T("No one is registered yet.", 13, muted())
            people.forEach { name ->
                val photos = remember(s.rev, name) { s.store.photos(name) }
                val thumb by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, name, s.rev) {
                    value = withContext(Dispatchers.IO) { photos.firstOrNull()?.let { loadBitmapFile(it, 160)?.asImageBitmap() } }
                }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(surface1()).padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(52.dp).clip(CircleShape).background(soft()), contentAlignment = Alignment.Center) {
                        val t = thumb
                        if (t != null) Image(t, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Icon(Icons.Filled.Person, null, tint = muted())
                    }
                    Column(Modifier.weight(1f)) {
                        T(prettyName(name), 16, bold = true)
                        T("${photos.size} photo${if (photos.size == 1) "" else "s"}", 12, muted())
                    }
                    TextButton({ addPhotos(name) }) { Text("Add photos") }
                    IconButton({ confirm = name }) { Icon(Icons.Filled.Delete, "Delete", tint = Bad) }
                }
            }
        }
    }
    confirm?.let { name ->
        AlertDialog(onDismissRequest = { confirm = null },
            title = { Text("Delete ${prettyName(name)}?") },
            text = { Text("This removes their face photos from this phone. Past attendance records are kept.") },
            confirmButton = { TextButton({ s.store.deletePerson(name); confirm = null; scope.launch { s.reload() } }) { Text("Delete", color = Bad) } },
            dismissButton = { TextButton({ confirm = null }) { Text("Cancel") } })
    }
}

// --------------------------------------------------------------- Settings
@Composable fun SettingsScreen(s: AppState, back: () -> Unit) {
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        Bar("Settings", null, back)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T("Dark theme", 15, m = Modifier.weight(1f)); Switch(s.dark, { s.setDark(it) })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    T("Accent", 12, muted())
                    Accents.forEachIndexed { i, c ->
                        val size by animateDpAsState(if (i == s.accent) 30.dp else 22.dp, spring(0.5f, 500f), label = "sw")
                        Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(size).clip(CircleShape).background(c).clickable { s.setAccent(i) })
                        }
                    }
                }
            }
            Panel {
                T("Match strictness: ${"%.2f".format(s.threshold)}", 15, bold = true)
                Slider(s.threshold, { s.setThreshold(it) }, valueRange = 0.40f..0.80f, steps = 7, onValueChangeFinished = { s.saveThreshold() })
                T("Higher means fewer wrong matches but more missed people. Lower the value if someone registered is shown as Unknown; raise it if the wrong name appears.", 12, muted())
            }
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T("Use front camera", 15, m = Modifier.weight(1f)); Switch(s.front, { s.setFront(it) })
                }
                T("Applies the next time you open Scan or Register.", 12, muted())
            }
            Panel {
                T("Known faces", 15, bold = true)
                T("${s.gallery.vecs.size} photos for ${s.gallery.people.size} people loaded.", 12, muted())
                FilledTonalButton({ scope.launch { s.reload() } }, enabled = !s.loading, shape = RoundedCornerShape(14.dp)) {
                    Text(if (s.loading) "Loading…" else "Reload known faces")
                }
            }
            Panel {
                T("Privacy", 15, bold = true)
                T("Recognition runs on this phone and nothing is uploaded. Face photos are biometric data: get each person's consent. There is no liveness check, so a printed photo can be accepted. Do not use RosterCall for access control.", 12, muted())
                T("Copyright © 2026 Somil Jain. All rights reserved. Face model: MobileFaceNet (TensorFlow Lite), see third_party/.", 11, muted())
            }
        }
    }
}
