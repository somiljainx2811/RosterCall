package com.somil.rostercall

import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Same on-disk layout as the desktop RosterCall: known_faces/<Name>/N.jpg, attendance.csv, exports/. */
data class Record(val name: String, val date: String, val time: String)

/** Mirrors the desktop rule: keep word characters and "-", everything else becomes "_". */
fun sanitizeName(raw: String): String =
    raw.trim().replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").trim('_', '-').take(64)

fun prettyName(n: String): String = n.replace('_', ' ')

class Store(val root: File, private val clock: () -> LocalDateTime = { LocalDateTime.now() }) {
    val facesDir = File(root, "known_faces")
    val csv = File(root, "attendance.csv")
    val exportsDir = File(root, "exports")

    private val dateF = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val timeF = DateTimeFormatter.ofPattern("HH:mm:ss")
    private var cacheDay = ""
    private val cacheNames = HashSet<String>()

    init {
        root.mkdirs(); facesDir.mkdirs()
        if (!csv.exists()) csv.writeText("Name,Date,Time\r\n")
    }

    // ------------------------------------------------------------ attendance
    @Synchronized fun records(): List<Record> =
        csv.readLines().drop(1).mapNotNull { line ->
            val p = line.trim().split(",")
            if (p.size >= 3 && p[0].isNotEmpty()) Record(p[0], p[1], p[2]) else null
        }

    @Synchronized fun recordsOn(date: String): List<Record> = records().filter { it.date == date }

    fun today(): String = dateF.format(clock())

    /** True only the first time a person is marked on a given day. */
    @Synchronized fun markAttendance(name: String): Boolean {
        if (name.isBlank() || name == "Unknown") return false
        val now = clock()
        val day = dateF.format(now)
        if (day != cacheDay) {
            cacheNames.clear()
            records().filter { it.date == day }.forEach { cacheNames.add(it.name) }
            cacheDay = day
        }
        if (name in cacheNames) return false
        val prefix = if (csv.length() > 0 && !csv.readText().endsWith("\n")) "\r\n" else ""
        csv.appendText("$prefix$name,$day,${timeF.format(now)}\r\n")
        cacheNames.add(name)
        return true
    }

    // ---------------------------------------------------------------- people
    fun people(): List<String> =
        (facesDir.listFiles() ?: emptyArray()).filter { it.isDirectory }.map { it.name }.sorted()

    fun photos(name: String): List<File> =
        (File(facesDir, name).listFiles() ?: emptyArray())
            .filter { it.isFile && it.extension.lowercase() in setOf("jpg", "jpeg", "png") }
            .sortedBy { it.name }

    fun nextPhotoFile(name: String): File {
        val dir = File(facesDir, name).also { it.mkdirs() }
        val n = (photos(name).mapNotNull { it.nameWithoutExtension.toIntOrNull() }.maxOrNull() ?: 0) + 1
        return File(dir, "$n.jpg")
    }

    fun deletePerson(name: String) {
        if (name in people()) File(facesDir, name).deleteRecursively()
    }

    // --------------------------------------------------------------- reports
    fun reportMarkdown(date: String, knownNames: Collection<String>): String {
        val recs = recordsOn(date)
        val absent = (knownNames.toSet() - recs.map { it.name }.toSet()).sorted()
        val lines = mutableListOf("# Attendance $date", "", "| Name | Time |", "| --- | --- |")
        lines += recs.map { "| ${it.name} | ${it.time} |" }
        lines += listOf("", "## Absent", "")
        lines += absent.map { "- $it" }
        return lines.joinToString("\n") + "\n"
    }

    private fun js(s: String) = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    fun reportJson(date: String, knownNames: Collection<String>): String {
        val recs = recordsOn(date)
        val absent = (knownNames.toSet() - recs.map { it.name }.toSet()).sorted()
        val present = if (recs.isEmpty()) "[]" else recs.joinToString(",\n", "[\n", "\n  ]") {
            "    {\n      \"Name\": ${js(it.name)},\n      \"Date\": ${js(it.date)},\n      \"Time\": ${js(it.time)}\n    }"
        }
        val abs = if (absent.isEmpty()) "[]" else absent.joinToString(",\n", "[\n", "\n  ]") { "    ${js(it)}" }
        return "{\n  \"date\": ${js(date)},\n  \"present\": $present,\n  \"absent\": $abs\n}"
    }

    /** Writes attendance-<date>.md and .json to exports/ and returns the markdown file. */
    fun exportDay(date: String, knownNames: Collection<String>): File {
        exportsDir.mkdirs()
        val base = File(exportsDir, "attendance-$date")
        File(base.path + ".json").writeText(reportJson(date, knownNames))
        val md = File(base.path + ".md")
        md.writeText(reportMarkdown(date, knownNames))
        return md
    }
}
