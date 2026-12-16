package com.bilhaqtech.win11launcher.browser

import java.net.URLEncoder
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow

/** One row under the address bar. */
data class Suggestion(
    val kind: Kind,
    val title: String,
    val subtitle: String = "",
    /** Address to open; for [Kind.TAB] the tab to switch to is [tabId]. */
    val url: String = "",
    val tabId: Long = -1,
) {
    enum class Kind { ANSWER, TAB, FAVORITE, READING, HISTORY, SEARCH, AI }
}

/** `@` shortcuts that narrow what the address bar looks through, as in desktop browsers. */
enum class OmniboxScope(val keyword: String) {
    TABS("@tabs"), FAVORITES("@favorites"), HISTORY("@history"), READING("@reading"), GEMINI("@gemini"), CLAUDE("@claude");

    companion object {
        private val aliases = mapOf("@bookmarks" to FAVORITES, "@favorit" to FAVORITES, "@riwayat" to HISTORY, "@tab" to TABS)

        /** The scope typed at the start of [input] (followed by a space), or null. */
        fun parse(input: String): Pair<OmniboxScope, String>? {
            val word = input.substringBefore(' ')
            if (!word.startsWith("@") || !input.contains(' ')) return null
            val scope = entries.firstOrNull { it.keyword.equals(word, true) } ?: aliases[word.lowercase()] ?: return null
            return scope to input.substringAfter(' ').trimStart()
        }

        /** Scopes whose keyword starts with what was typed (for "@hi" → @history). */
        fun matching(input: String): List<OmniboxScope> =
            if (input.startsWith("@") && !input.contains(' ')) entries.filter { it.keyword.startsWith(input.lowercase()) } else emptyList()
    }
}

object Omnibox {
    private const val MAX_LOCAL = 6

    /** Where an AI scope sends its question. */
    fun aiUrl(scope: OmniboxScope, query: String): String {
        val q = URLEncoder.encode(query, "UTF-8")
        return when (scope) {
            // Google's AI Mode answers with Gemini
            OmniboxScope.GEMINI -> "https://www.google.com/search?udm=50&q=$q"
            else -> "https://claude.ai/new?q=$q"
        }
    }

    /**
     * Local suggestions for [input]: an instant answer (maths, unit conversion), open tabs,
     * favorites, reading list and history. Search suggestions from the engine are added by the caller.
     */
    fun suggest(
        input: String,
        tabs: List<BrowserTab>,
        favorites: List<Bookmark>,
        reading: List<ReadingItem>,
        history: List<HistoryEntry>,
        engine: SearchEngine,
        strings: BrowserStrings,
    ): List<Suggestion> {
        val text = input.trim()
        if (text.isEmpty()) return emptyList()
        val out = ArrayList<Suggestion>()

        val scoped = OmniboxScope.parse(input)
        if (scoped == null) {
            OmniboxScope.matching(text).forEach { s ->
                out += Suggestion(Suggestion.Kind.SEARCH, s.keyword, strings.scopeHint(s), url = "${s.keyword} ")
            }
            answer(text)?.let { out += Suggestion(Suggestion.Kind.ANSWER, it.first, it.second) }
        }
        val (scope, query) = scoped ?: (null to text)
        val q = query.lowercase()
        fun hit(vararg fields: String) = q.isEmpty() || fields.any { it.lowercase().contains(q) }

        when (scope) {
            OmniboxScope.GEMINI, OmniboxScope.CLAUDE -> {
                if (query.isNotBlank()) out += Suggestion(Suggestion.Kind.AI, query, strings.askAi(scope.keyword.drop(1).replaceFirstChar { it.uppercase() }), aiUrl(scope, query))
                return out
            }
            else -> Unit
        }
        val limit = if (scope == null) 3 else 12
        if (scope == null || scope == OmniboxScope.TABS) {
            tabs.filter { !it.isNewTab && hit(it.title, it.url) }.take(limit).forEach {
                out += Suggestion(Suggestion.Kind.TAB, it.title.ifBlank { displayHost(it.url) }, strings.switchToTab, it.url, it.id)
            }
        }
        if (scope == null || scope == OmniboxScope.FAVORITES) {
            favorites.filter { hit(it.title, it.url) }.take(limit).forEach {
                out += Suggestion(Suggestion.Kind.FAVORITE, it.title, displayHost(it.url), it.url)
            }
        }
        if (scope == OmniboxScope.READING || (scope == null && q.length >= 2)) {
            reading.filter { hit(it.title, it.url) }.take(limit).forEach {
                out += Suggestion(Suggestion.Kind.READING, it.title, displayHost(it.url), it.url)
            }
        }
        if (scope == null || scope == OmniboxScope.HISTORY) {
            val seen = out.map { it.url }.toMutableSet()
            history.asSequence()
                .filter { hit(it.title, it.url) && seen.add(it.url) }
                .take(if (scope == null) MAX_LOCAL else 30)
                .forEach { out += Suggestion(Suggestion.Kind.HISTORY, it.title.ifBlank { displayHost(it.url) }, displayHost(it.url), it.url) }
        }
        if (scope == null) {
            // What Enter does comes first, as in desktop browsers
            val url = addressToUrl(text, engine)
            val searching = url.startsWith(engine.queryUrl)
            out.add(0, Suggestion(Suggestion.Kind.SEARCH, text, if (searching) strings.searchWith(engine.label) else url, url))
        }
        return out
    }

    /** "= 42" for maths, "3.28 ft" for conversions; title and subtitle of the answer row. */
    fun answer(text: String): Pair<String, String>? {
        UnitConverter.convert(text)?.let { return it }
        val expr = text.removePrefix("=").trim()
        // Only things that look like maths: an operator or a function, not a bare number
        if (!Regex("""[-+*/^%()×÷]|sqrt|sin|cos|tan|log|ln|pi""").containsMatchIn(expr.lowercase())) return null
        if (Regex("""^[\d.]+$""").matches(expr)) return null
        val value = Calculator.evaluate(expr) ?: return null
        return "= ${formatNumber(value)}" to expr
    }

    fun formatNumber(v: Double): String {
        if (v.isNaN() || v.isInfinite()) return v.toString()
        if (v != 0.0 && (abs(v) >= 1e15 || abs(v) < 1e-6)) return String.format(Locale.US, "%.6e", v)
        val f = DecimalFormat("#,##0.##########", DecimalFormatSymbols(Locale.US))
        return f.format(v)
    }
}

/** A small, safe arithmetic parser (no evaluation of page or user code). */
object Calculator {
    fun evaluate(input: String): Double? = runCatching {
        val p = Parser(input.lowercase().replace('×', '*').replace('÷', '/').replace(',', '.').replace(" ", ""))
        val v = p.expr()
        if (p.pos != p.s.length) null else v.takeIf { !it.isNaN() && !it.isInfinite() }
    }.getOrNull()

    private class Parser(val s: String) {
        var pos = 0
        private fun peek() = s.getOrNull(pos)
        private fun eat(c: Char): Boolean = if (peek() == c) { pos++; true } else false

        fun expr(): Double {
            var v = term()
            while (true) v = when {
                eat('+') -> v + term()
                eat('-') -> v - term()
                else -> return v
            }
        }

        fun term(): Double {
            var v = factor()
            while (true) v = when {
                eat('*') -> v * factor()
                eat('/') -> v / factor()
                eat('%') -> if (peek().let { it == null || it in "+-*/)" }) v / 100 else v % factor()
                else -> return v
            }
        }

        fun factor(): Double {
            val base = unary()
            return if (eat('^')) base.pow(factor()) else base
        }

        fun unary(): Double = when {
            eat('-') -> -unary()
            eat('+') -> unary()
            else -> primary()
        }

        fun primary(): Double {
            if (eat('(')) {
                val v = expr()
                require(eat(')'))
                return v
            }
            val start = pos
            if (peek()?.isLetter() == true) {
                while (peek()?.isLetter() == true) pos++
                val name = s.substring(start, pos)
                return when (name) {
                    "pi" -> Math.PI
                    "e" -> Math.E
                    else -> {
                        val arg = primaryOrUnary()
                        when (name) {
                            "sqrt" -> kotlin.math.sqrt(arg)
                            "sin" -> kotlin.math.sin(Math.toRadians(arg))
                            "cos" -> kotlin.math.cos(Math.toRadians(arg))
                            "tan" -> kotlin.math.tan(Math.toRadians(arg))
                            "log" -> kotlin.math.log10(arg)
                            "ln" -> kotlin.math.ln(arg)
                            "abs" -> abs(arg)
                            else -> error("unknown $name")
                        }
                    }
                }
            }
            while (peek()?.let { it.isDigit() || it == '.' } == true) pos++
            require(pos > start)
            return s.substring(start, pos).toDouble()
        }

        private fun primaryOrUnary() = unary()
    }
}

/** "10 km to mi", "100 f in c", "5 kg = lb", "2 gb ke mb". */
object UnitConverter {
    private enum class Dim { LENGTH, MASS, VOLUME, TEMP, TIME, DATA, SPEED, AREA }

    private class U(val dim: Dim, val factor: Double, val label: String)

    private val units: Map<String, U> = buildMap {
        fun add(dim: Dim, factor: Double, label: String, vararg names: String) = names.forEach { put(it, U(dim, factor, label)) }
        add(Dim.LENGTH, 0.001, "mm", "mm", "millimeter", "millimeters", "milimeter")
        add(Dim.LENGTH, 0.01, "cm", "cm", "centimeter", "centimeters", "sentimeter")
        add(Dim.LENGTH, 1.0, "m", "m", "meter", "meters", "metre")
        add(Dim.LENGTH, 1000.0, "km", "km", "kilometer", "kilometers")
        add(Dim.LENGTH, 0.0254, "in", "in", "inch", "inches", "inci")
        add(Dim.LENGTH, 0.3048, "ft", "ft", "foot", "feet", "kaki")
        add(Dim.LENGTH, 0.9144, "yd", "yd", "yard", "yards")
        add(Dim.LENGTH, 1609.344, "mi", "mi", "mile", "miles", "mil")
        add(Dim.MASS, 0.001, "g", "g", "gram", "grams")
        add(Dim.MASS, 0.000001, "mg", "mg", "milligram")
        add(Dim.MASS, 1.0, "kg", "kg", "kilogram", "kilograms", "kilo")
        add(Dim.MASS, 1000.0, "t", "t", "ton", "tonne")
        add(Dim.MASS, 0.45359237, "lb", "lb", "lbs", "pound", "pounds")
        add(Dim.MASS, 0.028349523125, "oz", "oz", "ounce", "ounces", "ons")
        add(Dim.VOLUME, 0.001, "ml", "ml", "milliliter", "mililiter")
        add(Dim.VOLUME, 1.0, "L", "l", "liter", "litre", "liters")
        add(Dim.VOLUME, 3.785411784, "gal", "gal", "gallon", "gallons", "galon")
        add(Dim.VOLUME, 0.2365882365, "cup", "cup", "cups")
        add(Dim.TEMP, 0.0, "°C", "c", "°c", "celsius")
        add(Dim.TEMP, 0.0, "°F", "f", "°f", "fahrenheit")
        add(Dim.TEMP, 0.0, "K", "k", "kelvin")
        add(Dim.TIME, 1.0, "s", "s", "sec", "second", "seconds", "detik")
        add(Dim.TIME, 60.0, "min", "min", "minute", "minutes", "menit")
        add(Dim.TIME, 3600.0, "h", "h", "hr", "hour", "hours", "jam")
        add(Dim.TIME, 86400.0, "days", "d", "day", "days", "hari")
        add(Dim.TIME, 604800.0, "weeks", "week", "weeks", "minggu")
        add(Dim.DATA, 1.0, "B", "b", "byte", "bytes")
        add(Dim.DATA, 1024.0, "KB", "kb", "kilobyte")
        add(Dim.DATA, 1024.0.pow(2), "MB", "mb", "megabyte")
        add(Dim.DATA, 1024.0.pow(3), "GB", "gb", "gigabyte")
        add(Dim.DATA, 1024.0.pow(4), "TB", "tb", "terabyte")
        add(Dim.SPEED, 1 / 3.6, "km/h", "km/h", "kmh", "kph")
        add(Dim.SPEED, 0.44704, "mph", "mph")
        add(Dim.SPEED, 1.0, "m/s", "m/s", "mps")
        add(Dim.AREA, 1.0, "m²", "m2", "m²", "sqm")
        add(Dim.AREA, 10_000.0, "ha", "ha", "hectare", "hektar")
        add(Dim.AREA, 4046.8564224, "acre", "acre", "acres")
        add(Dim.AREA, 0.09290304, "ft²", "ft2", "sqft")
    }

    private val pattern = Regex("""^(-?[\d.,]+)\s*([a-z°/²0-9]+)\s+(?:to|in|into|ke|dalam|=)\s+([a-z°/²0-9]+)$""", RegexOption.IGNORE_CASE)

    fun convert(text: String): Pair<String, String>? {
        val m = pattern.matchEntire(text.trim()) ?: return null
        val amount = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val from = units[m.groupValues[2].lowercase()] ?: return null
        val to = units[m.groupValues[3].lowercase()] ?: return null
        if (from.dim != to.dim || from === to) return null
        val result = if (from.dim == Dim.TEMP) {
            val c = when (from.label) { "°F" -> (amount - 32) * 5 / 9; "K" -> amount - 273.15; else -> amount }
            when (to.label) { "°F" -> c * 9 / 5 + 32; "K" -> c + 273.15; else -> c }
        } else amount * from.factor / to.factor
        val rounded = if (abs(result) >= 1) Math.round(result * 10_000) / 10_000.0 else result
        return "${Omnibox.formatNumber(rounded)} ${to.label}" to "${Omnibox.formatNumber(amount)} ${from.label}"
    }
}
