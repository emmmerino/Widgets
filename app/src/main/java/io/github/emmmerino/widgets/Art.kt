package io.github.emmmerino.widgets

import org.json.JSONObject

/**
 * A widget drawn as one picture instead of rows of text: "art" next to "blocks" in widgets.json
 * (run-log's docs/widgets.md). The site picks the kind and sends what goes in it, icons and colours
 * included; ArtPainter draws it for the widget's size. An unknown kind falls back to the blocks.
 */
sealed interface Art {
    /** Run Log: the widget is a running track, one lap is a usual week, the days stand on the infield. */
    data class Track(
        val text: String, val unit: String?, val label: String?,
        val ratio: Double?, val ratioText: String?, val ratioLabel: String?, val load: String?, val ski: String?,
        val over: Boolean, val days: List<Day>,
    ) : Art

    /** [ski]: there was skiing that day; without a run too, text and colour are the skiing's. */
    data class Day(val label: String, val text: String?, val color: Tint?, val ski: Boolean)

    /** A colour that differs between light and dark mode. */
    data class Tint(val light: Long, val dark: Long) { fun of(night: Boolean) = if (night) dark else light }

    companion object {
        fun from(o: JSONObject?): Art? = when (o?.optString("kind")) {
            "track" -> track(o)
            else -> null
        }

        private fun track(o: JSONObject): Art? {
            return Track(
                text = o.optStringOrNull("text") ?: return null,
                unit = o.optStringOrNull("unit"),
                label = o.optStringOrNull("label"),
                ratio = o.optDoubleOrNull("ratio"),
                ratioText = o.optStringOrNull("ratioText"),
                ratioLabel = o.optStringOrNull("ratioLabel"),
                load = o.optStringOrNull("load"),
                ski = o.optStringOrNull("ski"),
                over = o.optBoolean("over"),
                days = o.optJSONArray("days").objects().take(7).map { Day(it.optString("label"), it.optStringOrNull("text"), tint(it.optJSONObject("color")), it.optBoolean("ski")) },
            )
        }

        private fun tint(o: JSONObject?): Tint? {
            val light = Palette.parseColor(o?.optStringOrNull("light") ?: return null) ?: return null
            return Tint(light, o.optStringOrNull("dark")?.let { Palette.parseColor(it) } ?: light)
        }
    }
}
