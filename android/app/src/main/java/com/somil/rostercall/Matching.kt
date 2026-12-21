package com.somil.rostercall

import kotlin.math.sqrt

data class Match(val name: String, val sim: Float)

fun l2(v: FloatArray): FloatArray {
    var s = 0.0
    for (x in v) s += x * x
    val n = sqrt(s).toFloat().coerceAtLeast(1e-9f)
    return FloatArray(v.size) { v[it] / n }
}

fun dot(a: FloatArray, b: FloatArray): Float {
    var s = 0f
    for (i in a.indices) s += a[i] * b[i]
    return s
}

/** Known face embeddings (L2-normalised), one entry per registered photo. */
class Gallery(val names: List<String>, val vecs: List<FloatArray>) {
    val people: List<String> get() = names.distinct().sorted()

    /** Best cosine similarity over every stored photo, like the desktop's "closest encoding" rule. */
    fun match(e: FloatArray): Match? {
        var best = -2f; var bi = -1
        for (i in vecs.indices) {
            val s = dot(vecs[i], e)
            if (s > best) { best = s; bi = i }
        }
        return if (bi >= 0) Match(names[bi], best) else null
    }

    companion object { val EMPTY = Gallery(emptyList(), emptyList()) }
}

/** Name to show for a match, or "Unknown" below the threshold. */
fun decide(m: Match?, threshold: Float): String = if (m != null && m.sim >= threshold) m.name else "Unknown"
