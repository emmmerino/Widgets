package io.github.emmmerino.widgets

/** Whether any of the words is in the dish. */
private typealias Has = (Array<out String>) -> Boolean

/**
 * Which plate (PlatePainter) a dish gets, from its name and its ingredients. The name decides first; the
 * first rule that fits wins, so the more special ones come first. A dish nothing fits gets an empty
 * plate with a knife and fork.
 */
object Plates {
    const val LEFTOVERS = "rester"
    const val OUT = "out"
    const val PLAIN = "plain"

    fun of(name: String, ingredients: List<String> = emptyList()): String {
        val n = name.lowercase()
        val all = n + " " + ingredients.joinToString(" ").lowercase()
        fun name(vararg w: String) = w.any { it in n }
        fun any(vararg w: String) = w.any { it in all }

        val pasta = name("pasta", "spag", "tagliatelle", "penne", "carbonara", "bolognese", "gnocchi", "tortellini", "ravioli", "makaron")
        val rice = any("ris ", "ris+") || all.endsWith("ris") || any("jasminris", "basmati")
        val chicken = any("kyckling", "kalkon")

        return when {
            name("pizza") -> "pizza"
            name("burgare", "burger") -> if (any("halloumi")) "burger:halloumi" else "burger"
            name("taco") -> "tacos"
            name("quesadilla", "fajita", "burrito", "enchilada", "wrap", "tortilla") -> "wrap"
            name("ugnspannkaka", "omelett", "paj", "quiche") -> "pie"
            name("raggmunk", "plättar", "våffl", "pannkak", "crêpe", "crepe") -> if (any("fläsk")) "split:bacon+potatoes" else "pancakes"
            name("soppa", "ramen", "pho") -> "soup:" + when {
                any("nudl") -> "noodle"
                name("gulasch") -> "goulash"
                any("lins", "morot", "morötter", "pumpa") -> "lentil"
                any("tomat") -> "tomato"
                else -> "cream"
            }
            name("lasagne", "gratäng", "pudding", "moussaka", "cannelloni") -> when {
                any("ananas") -> "gratin:pineapple"; any("kål") -> "gratin:cabbage"; else -> "gratin"
            }
            name("sallad") -> if (pasta) "salad:pasta" else "salad"
            name("wok", "pad thai", "nudlar") -> "noodles"
            name("nasi", "stekt ris", "paella", "risotto") -> "noodles:rice"
            name("chili con", "chili sin", "chiligryta") -> bowl("chili", rice)
            name("stroganoff") -> bowl("stroganoff", rice)
            name("fiskgryta", "räkgryta", "fiskgratäng") -> bowl("fish", rice)
            name("sötsur") -> bowl("sweetsour", rice)
            name("röd curry", "vegetarisk curry") -> bowl("redcurry", rice || any("curry"))
            name("curry", "gryta", "tikka", "korma", "masala") -> bowl(if (any("röd curry")) "redcurry" else "curry", rice)
            name("pytt") -> "split:hash"
            pasta && name("korv") && !name("chorizo") -> "macaroni:sausage"
            pasta -> pasta(::name, ::any, chicken)
            name("köttfärssås") -> "pasta:meatsauce"
            else -> split(::name, ::any, rice)
        }
    }

    /** A protein and a side the household picked separately. */
    fun combo(protein: String?, side: String?): String {
        val p = protein?.lowercase()?.let { main { w -> w.any { x -> x in it } } }
        val s = side?.lowercase()?.let { side({ w -> w.any { x -> x in it } }, "ris" in it) }
        return if (p == null && s == null) PLAIN else "split:" + listOf(p ?: "none", s ?: "none", "salad").joinToString("+")
    }

    private fun bowl(kind: String, rice: Boolean) = if (rice) "bowl:$kind+rice" else "bowl:$kind"

    private fun pasta(name: Has, any: Has, chicken: Boolean): String {
        fun n(vararg w: String) = name(w)
        fun a(vararg w: String) = any(w)
        val shape = if (n("makaron", "penne", "gnocchi", "tortellini", "ravioli")) "macaroni" else "pasta"
        return "$shape:" + when {
            n("köttfärs", "bolognese") -> "meatsauce"
            n("carbonara", "bacon") -> "bacon"
            a("lax") -> "salmon"
            n("pesto") -> "pesto"
            a("chorizo") -> "tomatosauce+chorizo"
            a("mozzarella") -> "tomatosauce+mozzarella"
            a("köttfärs", "nötfärs") -> "meatsauce"
            chicken -> "chicken"
            a("korv") -> "sausage"
            else -> "tomatosauce+mozzarella"
        }
    }

    private fun split(name: Has, any: Has, rice: Boolean): String {
        // The name says what the dish is; the ingredients only fill in what it leaves out.
        val main = main { name(it) } ?: main { any(it) }
        val side = side({ name(it) }, false) ?: side({ any(it) }, rice)
        if (main == null && side == null) return PLAIN
        val green = when {
            any(arrayOf("ärtor", "ärter")) -> "peas"
            any(arrayOf("haricots", "gröna bönor", "sparris")) -> "beans"
            any(arrayOf("broccoli")) -> "broccoli"
            any(arrayOf("dill")) -> "dill"
            any(arrayOf("tomat")) && !any(arrayOf("krossade")) -> "tomato"
            any(arrayOf("sallad", "gurka", "tzatziki")) -> "salad"
            side == "roots" -> "none"
            else -> "salad"
        }
        return listOf(main ?: "none", side ?: "none", green).joinToString("+", "split:")
    }

    private fun main(has: Has): String? = when {
        has(arrayOf("köttbull")) -> "meatballs"
        has(arrayOf("fiskpinn")) -> "fishsticks"
        has(arrayOf("grillkorv", "bratwurst", "varmkorv")) -> "grillsausage"
        has(arrayOf("korv")) -> "sausage"
        has(arrayOf("kycklingklubb", "ugnsrostad kyckling", "kycklinglår med", "grillad kyckling", "hel kyckling")) -> "drumstick"
        has(arrayOf("kyckling", "kalkon")) -> "chicken"
        has(arrayOf("lax", "röding")) -> "salmon"
        has(arrayOf("torsk", "fisk", "sej", "kolja", "rödspätta", "strömming", "sill")) -> "whitefish"
        has(arrayOf("kebab", "gyros")) -> "kebab"
        has(arrayOf("köttfärslimpa")) -> "meatloaf"
        has(arrayOf("pannbiff", "wallenbergare", "biffar", "färsbiff")) -> "patty"
        has(arrayOf("halloumi", "tofu")) -> "halloumi"
        has(arrayOf("bacon", "stekt fläsk")) -> "bacon"
        has(arrayOf("fläsk", "kotlett", "kassler", "schnitzel", "karré", "skinka", "biff", "entrecote", "oxfil", "stek", "kött")) -> "pork"
        has(arrayOf("ägg")) -> "egg"
        has(arrayOf("nötfärs", "färs")) -> "patty"
        else -> null
    }

    private fun side(has: Has, rice: Boolean): String? = when {
        has(arrayOf("mos")) -> "mash"
        has(arrayOf("pommes")) -> "fries"
        has(arrayOf("klyft")) -> "wedges"
        has(arrayOf("rotfrukt", "rotsak")) -> "roots"
        has(arrayOf("makaron")) -> "macaroni"
        has(arrayOf("spag", "pasta")) -> "spaghetti"
        has(arrayOf("nudl")) -> "noodles"
        rice || has(arrayOf(" ris", "med ris")) -> "rice"
        has(arrayOf("bulgur", "couscous", "quinoa", "matvete")) -> "bulgur"
        has(arrayOf("pita", "bröd")) -> "bread"
        has(arrayOf("potatis")) -> "potatoes"
        else -> null
    }
}
