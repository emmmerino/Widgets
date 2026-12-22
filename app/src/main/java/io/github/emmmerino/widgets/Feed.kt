package io.github.emmmerino.widgets

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * widgets.json from run-log (/api/widgets). The format lives in run-log's docs/widgets.md:
 * { version, updated, asOf, theme: { light, dark }, widgets: [ { id, title, blocks: [...] } ] }
 * Unknown blocks and fields are skipped, so run-log can grow the format without breaking the app.
 */
data class Feed(
    val updated: Instant?,
    val asOf: LocalDate?,
    val light: Palette,
    val dark: Palette,
    val widgets: List<WidgetSpec>,
) {
    fun widget(id: String?): WidgetSpec? = widgets.firstOrNull { it.id == id } ?: widgets.firstOrNull()

    /** "15:02" when synced today, else "Dec 20". */
    fun updatedLabel(): String? {
        val t = updated ?: return asOf?.format(DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH))
        val local = t.atZone(ZoneId.systemDefault())
        return if (local.toLocalDate() == LocalDate.now()) local.format(DateTimeFormatter.ofPattern("HH:mm"))
        else local.format(DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH))
    }

    companion object {
        fun parse(json: String): Feed {
            val o = JSONObject(json)
            val theme = o.optJSONObject("theme")
            return Feed(
                updated = o.optStringOrNull("updated")?.let { parseInstant(it) },
                asOf = o.optStringOrNull("asOf")?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                light = Palette.from(theme?.optJSONObject("light"), Palette.LIGHT),
                dark = Palette.from(theme?.optJSONObject("dark"), Palette.DARK),
                widgets = o.optJSONArray("widgets").objects().mapNotNull { WidgetSpec.from(it) },
            )
        }

        private fun parseInstant(s: String): Instant? =
            runCatching { OffsetDateTime.parse(s).toInstant() }.getOrNull()
                ?: runCatching { Instant.parse(s) }.getOrNull()
    }
}

/** [art] is the picture to draw; without it (or with a kind this version doesn't know) the [blocks] are shown. */
data class WidgetSpec(val id: String, val title: String, val blocks: List<Block>, val art: Art? = null) {
    companion object {
        fun from(o: JSONObject): WidgetSpec? {
            val id = o.optStringOrNull("id") ?: return null
            return WidgetSpec(id, o.optStringOrNull("title") ?: id, o.optJSONArray("blocks").objects().mapNotNull { Block.from(it) }, Art.from(o.optJSONObject("art")))
        }
    }
}

enum class Tone { NONE, ACCENT, GOOD, WARN, BAD;
    companion object {
        fun from(s: String?) = when (s?.lowercase()) {
            "accent" -> ACCENT; "good" -> GOOD; "warn" -> WARN; "bad" -> BAD; else -> NONE
        }
    }
}

sealed interface Block {
    val tone: Tone

    data class Stat(val label: String, val text: String, val unit: String?, val sub: String?, override val tone: Tone) : Block

    data class Compare(
        val label: String, val text: String, val unit: String?,
        val referenceText: String, val referenceLabel: String?,
        val ratio: Double?, override val tone: Tone,
    ) : Block

    data class Bars(
        val label: String?, val values: List<Double>, val labels: List<String>,
        val highlight: Int?, val unit: String?, override val tone: Tone,
    ) : Block

    data class Text(val text: String, override val tone: Tone) : Block

    companion object {
        fun from(o: JSONObject): Block? {
            val tone = Tone.from(o.optStringOrNull("tone"))
            return when (o.optString("type")) {
                "stat" -> Stat(o.optString("label"), o.shown("text", "value") ?: return null, o.optStringOrNull("unit"), o.optStringOrNull("sub"), tone)
                "compare" -> {
                    val value = o.optDoubleOrNull("value")
                    val ref = o.optDoubleOrNull("reference")
                    Compare(
                        label = o.optString("label"),
                        text = o.shown("text", "value") ?: return null,
                        unit = o.optStringOrNull("unit"),
                        referenceText = o.shown("referenceText", "reference") ?: "",
                        referenceLabel = o.optStringOrNull("referenceLabel"),
                        ratio = o.optDoubleOrNull("ratio") ?: if (value != null && ref != null && ref > 0) value / ref else null,
                        tone = tone,
                    )
                }
                "bars" -> {
                    val values = o.optJSONArray("values")?.let { a -> (0 until a.length()).map { a.optDouble(it, 0.0).let { v -> if (v.isNaN()) 0.0 else v } } } ?: return null
                    Bars(
                        label = o.optStringOrNull("label"),
                        values = values,
                        labels = o.optJSONArray("labels")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
                        highlight = if (o.has("highlight")) o.optInt("highlight") else null,
                        unit = o.optStringOrNull("unit"),
                        tone = tone,
                    )
                }
                "text" -> Text(o.optStringOrNull("text") ?: return null, tone)
                else -> null
            }
        }
    }
}

/** run-log's colours (web/index.html :root). widgets.json can send its own in "theme". */
data class Palette(
    val bg: Long, val surface: Long, val sunk: Long, val ink: Long, val muted: Long, val line: Long,
    val accent: Long, val good: Long, val warn: Long, val bad: Long,
    /** A paler accent (run-log's track), and the other end of the page's gradient (På håret's field). */
    val accentSoft: Long = sunk, val bg2: Long = bg,
) {
    fun tone(t: Tone, fallback: Long = ink) = when (t) {
        Tone.ACCENT -> accent; Tone.GOOD -> good; Tone.WARN -> warn; Tone.BAD -> bad; Tone.NONE -> fallback
    }

    companion object {
        val LIGHT = Palette(0xFFEEF1F4, 0xFFFFFFFF, 0xFFE4E8ED, 0xFF15202B, 0xFF5D6976, 0xFFD6DCE3, 0xFFC8410B, 0xFF1F7A4D, 0xFFA86300, 0xFFB3261E, accentSoft = 0xFFFBE5DA)
        val DARK = Palette(0xFF0F151B, 0xFF17202A, 0xFF1E2833, 0xFFE6EBF0, 0xFF94A1AE, 0xFF2A3644, 0xFFFF7A3D, 0xFF4CC38A, 0xFFE7A33E, 0xFFFF6B5E, accentSoft = 0xFF3A2116)

        fun from(o: JSONObject?, d: Palette): Palette {
            if (o == null) return d
            fun c(k: String, def: Long) = o.optStringOrNull(k)?.let { parseColor(it) } ?: def
            return Palette(
                c("bg", d.bg), c("surface", d.surface), c("sunk", d.sunk), c("ink", d.ink), c("muted", d.muted), c("line", d.line),
                c("accent", d.accent), c("good", d.good), c("warn", d.warn), c("bad", d.bad),
                c("accentSoft", d.accentSoft), c("bg2", c("bg", d.bg2)),
            )
        }

        internal fun parseColor(s: String): Long? {
            val h = s.trim().removePrefix("#")
            return when (h.length) {
                6 -> h.toLongOrNull(16)?.let { 0xFF000000 or it }
                3 -> h.map { "$it$it" }.joinToString("").toLongOrNull(16)?.let { 0xFF000000 or it }
                8 -> h.toLongOrNull(16)
                else -> null
            }
        }
    }
}

internal fun JSONObject.optStringOrNull(k: String): String? =
    if (has(k) && !isNull(k)) optString(k).takeIf { it.isNotBlank() } else null

internal fun JSONObject.optDoubleOrNull(k: String): Double? =
    if (has(k) && !isNull(k)) optDouble(k).takeIf { !it.isNaN() } else null

/** The ready-made text if there is one, else the number without a needless ".0". */
private fun JSONObject.shown(textKey: String, valueKey: String): String? =
    optStringOrNull(textKey) ?: optDoubleOrNull(valueKey)?.let { v ->
        if (v == Math.rint(v) && kotlin.math.abs(v) < 1e9) v.toLong().toString() else String.format(Locale.ENGLISH, "%.1f", v)
    } ?: optStringOrNull(valueKey)

internal fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
