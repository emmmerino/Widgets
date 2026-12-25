package io.github.emmmerino.widgets

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate

/**
 * Köksplanen has no server of its own: the week lies in Firebase (Firestore), readable by the household's
 * members. The key from the site's "Koppla widgeten" is "<household>.<refresh token>", the same sign-in the
 * web app has. This trades it for a short-lived token, reads the coming days and their dishes, and
 * makes the widgets.json the shared widget code draws. It only ever reads.
 */
object MenuSource {
    private const val PROJECT = "koksplanen"
    /** From koksplanen's config.js. Not a secret: firestore.rules decide who may read. */
    private const val API_KEY = "AIzaSyCn4d2VvPoEYjwjF8I-tAJEd_VKIybHZMs"
    private const val DOCS = "projects/$PROJECT/databases/(default)/documents"
    /** A few days more than the widget shows, so it stays right for a while without a network. */
    private const val DAYS = 10L

    fun fetch(key: String): String {
        val household = key.substringBefore('.')
        val token = idToken(key.substringAfter('.', ""))
        val today = LocalDate.now()
        val dates = (0 until DAYS).map { today.plusDays(it).toString() }
        val dinners = read(token, household, "days", dates).mapValues { it.value.optJSONObject("dinner") }
        val ids = dinners.values.filterNotNull().flatMap { m -> listOf("dishId", "proteinId", "carbId").mapNotNull { m.optStringOrNull(it) } }.distinct()
        val dishes = if (ids.isEmpty()) emptyMap() else read(token, household, "dishes", ids)
        return widgets(dates, dinners, dishes)
    }

    /** The same wording as mealLabel() in the web app. */
    internal fun widgets(dates: List<String>, dinners: Map<String, JSONObject?>, dishes: Map<String, JSONObject>): String {
        fun name(id: String?) = id?.let { dishes[it]?.optStringOrNull("name") }
        val days = JSONArray()
        for (date in dates) {
            val m = dinners[date] ?: continue
            val (title, plate) = when (m.optString("type")) {
                "rester" -> "Rester" to Plates.LEFTOVERS
                "out" -> "Äta borta" to Plates.OUT
                "combo" -> {
                    val protein = m.optStringOrNull("proteinId"); val side = m.optStringOrNull("carbId")
                    val both = listOfNotNull(protein, side).joinToString(" + ") { name(it) ?: "?" }
                    both.ifBlank { "Borttagen rätt" } to Plates.combo(name(protein), name(side))
                }
                else -> {
                    val id = m.optStringOrNull("dishId")
                    val title = name(id) ?: m.optStringOrNull("text") ?: if (id != null) "Borttagen rätt" else continue
                    title to Plates.of(title, id?.let { dishes[it] }?.optJSONArray("ingredients").objects().map { it.optString("n") })
                }
            }
            days.put(JSONObject().put("date", date).put("title", title).put("plate", plate).put("speed", m.optBoolean("speed")))
        }
        val tonight = days.objects().firstOrNull { it.optString("date") == dates.first() }?.optString("title") ?: "Inget valt"
        val week = JSONObject().put("id", "week").put("title", "Veckomeny")
            .put("blocks", JSONArray().put(JSONObject().put("type", "text").put("text", "Ikväll: $tonight")))
            .put("art", JSONObject().put("kind", "menu").put("days", days))
        return JSONObject().put("version", 1).put("updated", Instant.now().toString()).put("widgets", JSONArray().put(week)).toString()
    }

    private fun idToken(refreshToken: String): String {
        val form = "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(refreshToken, "UTF-8")
        val (code, body) = post("https://securetoken.googleapis.com/v1/token?key=$API_KEY", form, "application/x-www-form-urlencoded", null)
        if (code == 200) return JSONObject(body).getString("id_token")
        val why = runCatching { JSONObject(body).getJSONObject("error").getString("message") }.getOrDefault("")
        val gone = listOf("TOKEN_EXPIRED", "USER_DISABLED", "USER_NOT_FOUND", "INVALID_REFRESH_TOKEN", "MISSING_REFRESH_TOKEN").any { why.startsWith(it) }
        throw if (gone) SourceError(widgetBrand.wrongKey, signedOut = true) else SourceError("Köksplanens inloggning svarade $code")
    }

    /** The documents that exist, by id. */
    private fun read(token: String, household: String, collection: String, ids: List<String>): Map<String, JSONObject> {
        val names = JSONArray(ids.map { "$DOCS/households/$household/$collection/$it" })
        val (code, body) = post("https://firestore.googleapis.com/v1/$DOCS:batchGet", JSONObject().put("documents", names).toString(), "application/json", token)
        if (code == 403) throw SourceError("Ditt konto har inte tillgång till den här veckomenyn. Koppla widgeten igen i Köksplanen.")
        if (code != 200) throw SourceError("Köksplanen svarade $code")
        return JSONArray(body).objects().mapNotNull { it.optJSONObject("found") }
            .associate { it.getString("name").substringAfterLast('/') to plain(it.optJSONObject("fields")) }
    }

    /** Firestore wraps every value in its type ({"stringValue": "Tacos"}): takes them out. */
    internal fun plain(fields: JSONObject?): JSONObject {
        val out = JSONObject()
        fields?.keys()?.forEach { k -> out.put(k, value(fields.getJSONObject(k))) }
        return out
    }

    private fun value(v: JSONObject): Any = when (val type = v.keys().next()) {
        "mapValue" -> plain(v.getJSONObject(type).optJSONObject("fields"))
        "arrayValue" -> JSONArray(v.getJSONObject(type).optJSONArray("values").objects().map { value(it) })
        "nullValue" -> JSONObject.NULL
        else -> v.get(type)
    }

    private fun post(url: String, body: String, type: String, token: String?): Pair<Int, String> {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Content-Type", type)
            if (token != null) setRequestProperty("Authorization", "Bearer $token")
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            val stream = if (code < 400) conn.inputStream else conn.errorStream
            return code to stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        } finally {
            conn.disconnect()
        }
    }
}
