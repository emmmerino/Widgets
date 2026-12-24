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

    /** På håret: today's games as raised blocks, pressed down when played, and the streak's fire. */
    data class Tiles(val text: String, val label: String, val tiles: List<Tile>, val streak: Streak?, val place: Place?) : Art

    data class Tile(val title: String, val icon: String?, val color: Long, val edge: Long, val state: State)
    enum class State { LEFT, WON, LOST, DONE }
    data class Streak(val text: String, val unit: String, val icon: String?, val color: Tint)
    data class Place(val text: String, val n: Int, val label: String, val sub: String?)

    /** På håret: the week's top three on a podium, and your wins as cubes stacked per day. */
    data class Podium(val top: List<Spot>, val place: Place?, val streak: Streak?, val wins: List<Int>, val labels: List<String>, val today: Int) : Art

    data class Spot(val name: String, val text: String, val me: Boolean)

    /** A colour that differs between light and dark mode. */
    data class Tint(val light: Long, val dark: Long) { fun of(night: Boolean) = if (night) dark else light }

    companion object {
        fun from(o: JSONObject?): Art? = when (o?.optString("kind")) {
            "track" -> track(o)
            "tiles" -> tiles(o)
            "podium" -> podium(o)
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

        private fun tiles(o: JSONObject): Art? {
            val tiles = o.optJSONArray("tiles").objects().map {
                val c = Palette.parseColor(it.optString("color")) ?: 0xFFF2A477
                Tile(
                    it.optString("title"), it.optStringOrNull("icon"), c, Palette.parseColor(it.optString("edge")) ?: c,
                    when (it.optString("state")) { "won" -> State.WON; "lost" -> State.LOST; "done" -> State.DONE; else -> State.LEFT },
                )
            }
            if (tiles.isEmpty()) return null
            return Tiles(o.optStringOrNull("text") ?: return null, o.optString("label"), tiles, streak(o.optJSONObject("streak")), place(o.optJSONObject("place")))
        }

        private fun podium(o: JSONObject): Art? {
            val top = o.optJSONArray("top").objects().take(3).map { Spot(it.optString("name"), it.optString("text"), it.optBoolean("me")) }
            val wins = o.optJSONArray("wins")
            val labels = o.optJSONArray("labels")
            return Podium(
                top, place(o.optJSONObject("place")), streak(o.optJSONObject("streak")),
                List(minOf(wins?.length() ?: 0, 7)) { wins!!.optInt(it) },
                List(labels?.length() ?: 0) { labels!!.optString(it) },
                o.optInt("today", -1),
            )
        }

        private fun streak(o: JSONObject?): Streak? {
            val text = o?.optStringOrNull("text") ?: return null
            return Streak(text, o.optString("unit"), o.optStringOrNull("icon"), tint(o.optJSONObject("color")) ?: Tint(0xFFF08A4B, 0xFFF08A4B))
        }

        private fun place(o: JSONObject?): Place? {
            val text = o?.optStringOrNull("text") ?: return null
            return Place(text, o.optInt("n"), o.optString("label"), o.optStringOrNull("sub"))
        }

        private fun tint(o: JSONObject?): Tint? {
            val light = Palette.parseColor(o?.optStringOrNull("light") ?: return null) ?: return null
            return Tint(light, o.optStringOrNull("dark")?.let { Palette.parseColor(it) } ?: light)
        }
    }
}
