package io.github.emmmerino.widgets

import org.json.JSONObject
import java.time.LocalDate

/**
 * A widget drawn as one picture instead of rows of text: "art" next to "blocks" in widgets.json
 * (run-log's docs/widgets.md). The site picks the kind and sends what goes in it, icons and colours
 * included; ArtPainter draws it for the widget's size. An unknown kind falls back to the blocks.
 */
sealed interface Art {
    /**
     * Run Log: the last seven days on a running track's infield, and a lane for each of the week's goals.
     * [text] and [unit]: the distance, [label] the days it covers, [ski] the skiing, [next] what's planned.
     */
    data class Week(
        val text: String, val unit: String, val label: String?, val ski: String?, val next: String?,
        val goals: List<Goal>, val days: List<Day>,
        /** Night glass: run-log's new look, dark navy glass whatever the phone's mode ("look": "glass"). */
        val glass: Boolean = false,
        /** A run still without its effort: the site's path for "How was it?" (e.g. /?log=2027-01-02), opened by a tap. */
        val ask: String? = null,
    ) : Art

    /** [color]: the workout type's, null on a day without training. [ski], [strength]: marks on the tile. */
    data class Day(val label: String, val text: String?, val color: Tint?, val ski: Boolean, val strength: Boolean)

    /** [now] of [want]; the inside lane first. */
    data class Goal(val now: Int, val want: Int, val unit: String, val color: Tint) {
        val share get() = if (want > 0) (now.toFloat() / want).coerceIn(0f, 1f) else 1f
        val done get() = now >= want
    }

    /** A colour that differs between light and dark mode. */
    data class Tint(val light: Long, val dark: Long) { fun of(night: Boolean) = if (night) dark else light }

    /** Köksplanen: the week's dinners as plates. Days are looked up by date, so the picture is right after midnight too. */
    data class Menu(val days: Map<LocalDate, Meal>) : Art {
        /** Today and the six days after it; a day without a dinner is an empty place. */
        fun week(today: LocalDate): List<Meal> = List(7) { i ->
            val d = today.plusDays(i.toLong())
            (days[d] ?: Meal("Inget valt", null, false)).copy(weekday = WEEKDAYS[d.dayOfWeek.value - 1], date = d)
        }

        fun spoken(today: LocalDate): String =
            "Veckomeny. " + week(today).mapIndexed { i, m -> "${if (i == 0) "Ikväll" else m.weekday}: ${m.title}" }.joinToString(". ")
    }

    /** [plate]: what PlatePainter draws, null when nothing is chosen. [speed]: the household's speed dinner. */
    data class Meal(val title: String, val plate: String?, val speed: Boolean, val weekday: String = "", val date: LocalDate? = null)

    companion object {
        private val WEEKDAYS = listOf("Mån", "Tis", "Ons", "Tor", "Fre", "Lör", "Sön")

        fun from(o: JSONObject?): Art? = when (o?.optString("kind")) {
            "week" -> week(o)
            "menu" -> menu(o)
            else -> null
        }

        private fun week(o: JSONObject): Art? {
            return Week(
                text = o.optStringOrNull("text") ?: return null,
                unit = o.optStringOrNull("unit").orEmpty(),
                label = o.optStringOrNull("label"),
                ski = o.optStringOrNull("ski"),
                next = o.optStringOrNull("next"),
                goals = o.optJSONArray("goals").objects().take(3).map { Goal(it.optInt("now"), it.optInt("want"), it.optString("unit"), tint(it.optJSONObject("color")) ?: return null) },
                days = o.optJSONArray("days").objects().take(7).map { d ->
                    Day(d.optString("label"), d.optStringOrNull("text"), tint(d.optJSONObject("color")), d.optBoolean("ski"), d.optBoolean("strength"))
                },
                glass = o.optString("look") == "glass",
                ask = o.optStringOrNull("ask")?.takeIf { it.startsWith("/") && !it.startsWith("//") },
            )
        }

        /** Each day has its "date"; the example data has "day" instead, counted from today. */
        private fun menu(o: JSONObject): Art = Menu(o.optJSONArray("days").objects().mapNotNull { d ->
            val date = d.optStringOrNull("date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: if (d.has("day")) LocalDate.now().plusDays(d.optLong("day")) else return@mapNotNull null
            date to Meal(d.optStringOrNull("title") ?: return@mapNotNull null, d.optStringOrNull("plate"), d.optBoolean("speed"))
        }.toMap())

        private fun tint(o: JSONObject?): Tint? {
            val light = Palette.parseColor(o?.optStringOrNull("light") ?: return null) ?: return null
            return Tint(light, o.optStringOrNull("dark")?.let { Palette.parseColor(it) } ?: light)
        }
    }
}
