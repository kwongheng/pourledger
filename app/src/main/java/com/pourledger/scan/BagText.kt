package com.pourledger.scan

import java.time.LocalDate

/** Bean details guessed from the text on a bag or card. Blank means not found. */
data class BagInfo(
    val roaster: String = "", val name: String = "", val country: String = "", val region: String = "",
    val farm: String = "", val varietal: String = "", val process: String = "", val notes: String = "",
    val roastDate: String = "",
)

object BagText {
    private val countries = listOf(
        "Ethiopia", "Kenya", "Colombia", "Brazil", "Guatemala", "Costa Rica", "Panama", "Honduras",
        "El Salvador", "Nicaragua", "Mexico", "Peru", "Bolivia", "Ecuador", "Rwanda", "Burundi", "Tanzania",
        "Uganda", "Congo", "Yemen", "Indonesia", "Papua New Guinea", "Vietnam", "Thailand", "Myanmar",
        "Laos", "China", "India", "Timor-Leste", "Philippines", "Taiwan", "Jamaica", "Hawaii",
    )
    // Well-known regions, which also tell us the country.
    private val regions = mapOf(
        "Yirgacheffe" to "Ethiopia", "Guji" to "Ethiopia", "Sidama" to "Ethiopia", "Sidamo" to "Ethiopia",
        "Huila" to "Colombia", "Nariño" to "Colombia", "Narino" to "Colombia", "Cauca" to "Colombia",
        "Tolima" to "Colombia", "Nyeri" to "Kenya", "Kirinyaga" to "Kenya", "Antigua" to "Guatemala",
        "Huehuetenango" to "Guatemala", "Tarrazu" to "Costa Rica", "Tarrazú" to "Costa Rica",
        "Boquete" to "Panama", "Cerrado" to "Brazil", "Sumatra" to "Indonesia", "Yunnan" to "China",
    )
    // Longer phrases first, so "Anaerobic Natural" wins over "Natural".
    private val processes = listOf(
        "Anaerobic Natural", "Anaerobic Washed", "Anaerobic Honey", "Carbonic Maceration", "Thermal Shock",
        "Co-fermented", "Wet Hulled", "Black Honey", "Red Honey", "Yellow Honey", "White Honey",
        "Anaerobic", "Washed", "Natural", "Honey",
    )
    private val varietals = listOf(
        "Pink Bourbon", "Red Bourbon", "Yellow Bourbon", "Gesha", "Geisha", "Bourbon", "Typica", "Caturra",
        "Catuai", "SL28", "SL-28", "SL34", "SL-34", "Pacamara", "Heirloom", "Sidra", "Maragogype",
        "Castillo", "Mundo Novo", "Wush Wush", "Catimor", "Chiroso", "Sudan Rume", "74110", "74112", "74158",
    )

    private val labels = mapOf(
        "country" to listOf("country of origin", "country", "origin"),
        "region" to listOf("region"),
        "farm" to listOf("washing station", "producer", "farm", "estate", "station"),
        "varietal" to listOf("varietal", "variety", "cultivar", "varietals"),
        "process" to listOf("processing", "process"),
        "notes" to listOf("tasting notes", "flavour notes", "flavor notes", "cup profile", "we taste", "notes"),
        "name" to listOf("coffee name", "name", "lot"),
        "roaster" to listOf("roasted by", "roaster"),
    )

    /** Finds "Label: value", or a label on its own line with the value on the next one. */
    private fun labelled(lines: List<String>, key: String): String {
        val names = labels.getValue(key)
        lines.forEachIndexed { i, line ->
            for (label in names) {
                if (!line.startsWith(label, ignoreCase = true)) continue
                val rest = line.substring(label.length)
                if (rest.isNotEmpty() && rest[0].isLetterOrDigit()) continue
                // "Farm fresh coffee" is not a label: these need a colon or their own line.
                val strict = key == "farm" || key == "name" || key == "notes" || key == "roaster"
                if (strict && rest.isNotBlank() && !rest.trimStart().startsWith(":") && label != "roasted by") continue
                var value = rest.trim().trimStart(':', '-', '|').trim()
                if (value.isEmpty()) value = lines.getOrNull(i + 1).orEmpty()
                if (key == "notes" && value.endsWith(",")) value += " " + lines.getOrNull(i + 2).orEmpty()
                if (value.isNotEmpty() && !isLabel(value)) return value
            }
        }
        return ""
    }

    private fun isLabel(text: String) = labels.values.flatten().any { text.trimEnd(':').equals(it, ignoreCase = true) }

    private fun has(text: String, word: String) =
        Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(word) + "(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE).containsMatchIn(text)

    fun parse(text: String, knownRoasters: List<String>, today: LocalDate): BagInfo {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val all = lines.joinToString("\n")

        val region = labelled(lines, "region").ifEmpty { regions.keys.firstOrNull { has(all, it) }.orEmpty() }
        val country = countries.firstOrNull { has(labelled(lines, "country"), it) }
            ?: countries.firstOrNull { has(all, it) }
            ?: regions.entries.firstOrNull { has(region, it.key) }?.value.orEmpty()
        val labelledVarietal = labelled(lines, "varietal")
        val labelledProcess = labelled(lines, "process")
        val varietal = labelledVarietal.ifEmpty {
            // Remove each match, so "Pink Bourbon" is not also listed as "Bourbon".
            var remaining = all
            varietals.filter { v ->
                val found = has(remaining, v)
                if (found) remaining = remaining.replace(v, " ", ignoreCase = true)
                found
            }.joinToString(", ")
        }
        val process = labelledProcess.ifEmpty { processes.firstOrNull { has(all, it) }.orEmpty() }
        val farm = labelled(lines, "farm")
        val roaster = knownRoasters.filter { it.isNotBlank() }.firstOrNull { has(all, it) }
            ?: labelled(lines, "roaster").ifEmpty {
                lines.firstOrNull {
                    Regex("\\b(roasters?|roastery|coffee co|coffee company)\\b", RegexOption.IGNORE_CASE).containsMatchIn(it)
                }.orEmpty()
            }
        // Bags rarely label the name, so fall back to what usually makes one up.
        val name = labelled(lines, "name").ifEmpty {
            listOf(country, farm.ifEmpty { region }, process).filter { it.isNotEmpty() }.joinToString(" ")
        }
        return BagInfo(
            roaster, name, country, region, farm, varietal, process,
            labelled(lines, "notes"), roastDate(lines, today),
        )
    }

    private const val MONTH = "(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*"
    private val iso = Regex("(20\\d{2})[-/.](\\d{1,2})[-/.](\\d{1,2})")
    private val dayFirst = Regex("(?<!\\d)(\\d{1,2})[-/.](\\d{1,2})[-/.](20\\d{2}|\\d{2})(?!\\d)")
    private val dayMonth = Regex("(?<!\\d)(\\d{1,2})(?:st|nd|rd|th)?\\s*$MONTH\\.?,?\\s*(20\\d{2}|\\d{2})(?!\\d)", RegexOption.IGNORE_CASE)
    private val monthDay = Regex("$MONTH\\.?\\s*(\\d{1,2})(?:st|nd|rd|th)?,?\\s*(20\\d{2})", RegexOption.IGNORE_CASE)

    private fun year(text: String) = text.toInt().let { if (it < 100) 2000 + it else it }
    private fun month(text: String) =
        "janfebmaraprmayjunjulaugsepoctnovdec".indexOf(text.lowercase().take(3)) / 3 + 1

    private fun dateIn(line: String): LocalDate? {
        fun date(y: Int, m: Int, d: Int) = runCatching { LocalDate.of(y, m, d) }.getOrNull()
        iso.find(line)?.destructured?.let { (y, m, d) -> return date(y.toInt(), m.toInt(), d.toInt()) }
        dayFirst.find(line)?.destructured?.let { (d, m, y) -> return date(year(y), m.toInt(), d.toInt()) }
        dayMonth.find(line)?.destructured?.let { (d, m, y) -> return date(year(y), month(m), d.toInt()) }
        monthDay.find(line)?.destructured?.let { (m, d, y) -> return date(y.toInt(), month(m), d.toInt()) }
        return null
    }

    /** Only a date next to the word "roast" counts, so best-before dates are not picked up. */
    private fun roastDate(lines: List<String>, today: LocalDate): String {
        lines.forEachIndexed { i, line ->
            if (line.contains("roast", ignoreCase = true)) {
                val date = dateIn(line) ?: lines.getOrNull(i + 1)?.let(::dateIn)
                if (date != null && !date.isAfter(today)) return date.toString()
            }
        }
        return ""
    }
}
