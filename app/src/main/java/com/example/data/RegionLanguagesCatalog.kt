package com.example.data

import java.util.Locale
import java.util.TimeZone

enum class LanguageOriginBadge(val label: String) {
    STATE("State"),
    COUNTRY("Country"),
    GLOBAL("Global"),
    REGIONAL("Popular")
}

data class LanguageOption(
    val id: String,
    val label: String,
    val nativeSubtitle: String,
    val startHex: Long,
    val endHex: Long,
    val badge: LanguageOriginBadge = LanguageOriginBadge.REGIONAL,
    val searchKeywords: List<String> = listOf(label)
)

data class StateLanguageInfo(
    val name: String,
    val homeLanguageIds: List<String>
)

data class CountryLanguageInfo(
    val code: String,
    val name: String,
    val countryLanguageIds: List<String>,
    val defaultState: String,
    val states: List<StateLanguageInfo>,
    val extraLanguageIds: List<String> = emptyList()
)

object RegionLanguagesCatalog {

    val allLanguages: List<LanguageOption> = listOf(
        LanguageOption("English", "English", "Global Hits", 0xFF06B6D4, 0xFF3B82F6, LanguageOriginBadge.GLOBAL, listOf("english", "pop", "global")),
        LanguageOption("Tamil", "Tamil", "தமிழ்", 0xFFFF6B9D, 0xFFF97316, LanguageOriginBadge.REGIONAL, listOf("tamil", "kollywood", "chennai")),
        LanguageOption("Malayalam", "Malayalam", "മലയാളം", 0xFF14B8A6, 0xFF0EA5E9, LanguageOriginBadge.REGIONAL, listOf("malayalam", "mollywood", "kerala")),
        LanguageOption("Kannada", "Kannada", "ಕನ್ನಡ", 0xFFF59E0B, 0xFFEF4444, LanguageOriginBadge.REGIONAL, listOf("kannada", "sandalwood", "bengaluru")),
        LanguageOption("Telugu", "Telugu", "తెలుగు", 0xFFEC4899, 0xFF8B5CF6, LanguageOriginBadge.REGIONAL, listOf("telugu", "tollywood", "hyderabad")),
        LanguageOption("Hindi", "Hindi", "हिन्दी", 0xFFA855F7, 0xFFEC4899, LanguageOriginBadge.REGIONAL, listOf("hindi", "bollywood", "desi")),
        LanguageOption("Punjabi", "Punjabi", "ਪੰਜਾਬੀ", 0xFFF97316, 0xFFEAB308, LanguageOriginBadge.REGIONAL, listOf("punjabi", "bhangra", "punjab")),
        LanguageOption("Marathi", "Marathi", "मराठी", 0xFFE11D48, 0xFFF97316, LanguageOriginBadge.REGIONAL, listOf("marathi", "maharashtra", "mumbai")),
        LanguageOption("Bengali", "Bengali", "বাংলা", 0xFF10B981, 0xFF14B8A6, LanguageOriginBadge.REGIONAL, listOf("bengali", "bangla", "kolkata")),
        LanguageOption("Gujarati", "Gujarati", "ગુજરાતી", 0xFF8B5CF6, 0xFF06B6D4, LanguageOriginBadge.REGIONAL, listOf("gujarati", "garba", "gujarat")),
        LanguageOption("Odia", "Odia", "ଓଡ଼ିଆ", 0xFF0EA5E9, 0xFF6366F1, LanguageOriginBadge.REGIONAL, listOf("odia", "oriya", "odisha")),
        LanguageOption("Assamese", "Assamese", "অসমীয়া", 0xFF22C55E, 0xFF0D9488, LanguageOriginBadge.REGIONAL, listOf("assamese", "assam", "bihu")),
        LanguageOption("Konkani", "Konkani", "कोंकणी", 0xFF06B6D4, 0xFF10B981, LanguageOriginBadge.REGIONAL, listOf("konkani", "goa")),
        LanguageOption("Urdu", "Urdu", "اردو", 0xFF6366F1, 0xFFA855F7, LanguageOriginBadge.REGIONAL, listOf("urdu", "ghazal", "sufi")),
        LanguageOption("Spanish", "Spanish", "Español", 0xFFEF4444, 0xFFF59E0B, LanguageOriginBadge.GLOBAL, listOf("spanish", "latin", "espanol")),
        LanguageOption("French", "French", "Français", 0xFF3B82F6, 0xFF8B5CF6, LanguageOriginBadge.GLOBAL, listOf("french", "francais")),
        LanguageOption("Korean", "Korean", "한국어 • K-Pop", 0xFFEC4899, 0xFF6366F1, LanguageOriginBadge.GLOBAL, listOf("korean", "kpop", "k-pop")),
        LanguageOption("Japanese", "Japanese", "日本語 • J-Pop", 0xFFE11D48, 0xFFFB7185, LanguageOriginBadge.GLOBAL, listOf("japanese", "jpop", "anime")),
        LanguageOption("Arabic", "Arabic", "العربية", 0xFF10B981, 0xFFF59E0B, LanguageOriginBadge.GLOBAL, listOf("arabic", "habibi", "oud")),
        LanguageOption("German", "German", "Deutsch", 0xFFF59E0B, 0xFF374151, LanguageOriginBadge.GLOBAL, listOf("german", "deutsch")),
        LanguageOption("Portuguese", "Portuguese", "Português", 0xFF22C55E, 0xFFFACC15, LanguageOriginBadge.GLOBAL, listOf("portuguese", "brazil", "bossa")),
        LanguageOption("Malay", "Malay", "Bahasa Melayu", 0xFF0EA5E9, 0xFFF59E0B, LanguageOriginBadge.GLOBAL, listOf("malay", "melayu", "malaysia")),
        LanguageOption("Mandarin", "Mandarin", "中文 • C-Pop", 0xFFEF4444, 0xFFF97316, LanguageOriginBadge.GLOBAL, listOf("mandarin", "chinese", "cpop")),
        LanguageOption("Welsh", "Welsh", "Cymraeg", 0xFF16A34A, 0xFFDC2626, LanguageOriginBadge.REGIONAL, listOf("welsh", "celtic", "wales")),
        LanguageOption("Irish", "Irish", "Gaeilge", 0xFF10B981, 0xFF065F46, LanguageOriginBadge.REGIONAL, listOf("irish", "celtic", "gaelic"))
    )

    private val languageById: Map<String, LanguageOption> = allLanguages.associateBy { it.id }

    val countries: List<CountryLanguageInfo> = listOf(
        CountryLanguageInfo(
            code = "IN",
            name = "India",
            countryLanguageIds = listOf("Hindi"),
            defaultState = "Tamil Nadu",
            states = listOf(
                StateLanguageInfo("Kerala", listOf("Malayalam")),
                StateLanguageInfo("Tamil Nadu", listOf("Tamil")),
                StateLanguageInfo("Karnataka", listOf("Kannada")),
                StateLanguageInfo("Telangana", listOf("Telugu")),
                StateLanguageInfo("Andhra Pradesh", listOf("Telugu")),
                StateLanguageInfo("Maharashtra", listOf("Marathi")),
                StateLanguageInfo("Goa", listOf("Konkani", "Marathi")),
                StateLanguageInfo("West Bengal", listOf("Bengali")),
                StateLanguageInfo("Gujarat", listOf("Gujarati")),
                StateLanguageInfo("Punjab", listOf("Punjabi")),
                StateLanguageInfo("Odisha", listOf("Odia")),
                StateLanguageInfo("Assam", listOf("Assamese")),
                StateLanguageInfo("Delhi", listOf("Hindi", "Punjabi")),
                StateLanguageInfo("Uttar Pradesh", listOf("Hindi", "Urdu")),
                StateLanguageInfo("Rajasthan", listOf("Hindi")),
                StateLanguageInfo("Madhya Pradesh", listOf("Hindi")),
                StateLanguageInfo("Bihar", listOf("Hindi")),
                StateLanguageInfo("Jammu & Kashmir", listOf("Urdu", "Hindi")),
                StateLanguageInfo("Puducherry", listOf("Tamil", "French"))
            ),
            extraLanguageIds = listOf("Tamil", "Malayalam", "Kannada", "Telugu", "Punjabi", "Marathi", "Bengali", "Korean", "Spanish", "Arabic")
        ),
        CountryLanguageInfo(
            code = "US",
            name = "United States",
            countryLanguageIds = listOf("English"),
            defaultState = "California",
            states = listOf(
                StateLanguageInfo("California", listOf("Spanish")),
                StateLanguageInfo("Texas", listOf("Spanish")),
                StateLanguageInfo("Florida", listOf("Spanish")),
                StateLanguageInfo("New York", listOf("Spanish")),
                StateLanguageInfo("New Jersey", listOf("Hindi", "Gujarati")),
                StateLanguageInfo("Illinois", listOf("Spanish")),
                StateLanguageInfo("Washington", listOf("Mandarin", "Hindi")),
                StateLanguageInfo("Other US State", listOf("English"))
            ),
            extraLanguageIds = listOf("Spanish", "Korean", "Japanese", "French", "Hindi", "Tamil", "Malayalam", "Portuguese")
        ),
        CountryLanguageInfo(
            code = "GB",
            name = "United Kingdom",
            countryLanguageIds = listOf("English"),
            defaultState = "England",
            states = listOf(
                StateLanguageInfo("England", listOf("English")),
                StateLanguageInfo("Scotland", listOf("English")),
                StateLanguageInfo("Wales", listOf("Welsh")),
                StateLanguageInfo("Northern Ireland", listOf("Irish"))
            ),
            extraLanguageIds = listOf("Punjabi", "Hindi", "Tamil", "Malayalam", "Urdu", "French", "Spanish", "Arabic")
        ),
        CountryLanguageInfo(
            code = "AE",
            name = "UAE",
            countryLanguageIds = listOf("Arabic"),
            defaultState = "Dubai",
            states = listOf(
                StateLanguageInfo("Dubai", listOf("Arabic", "Malayalam", "Hindi")),
                StateLanguageInfo("Abu Dhabi", listOf("Arabic", "Hindi")),
                StateLanguageInfo("Sharjah", listOf("Arabic", "Malayalam", "Tamil")),
                StateLanguageInfo("Ajman", listOf("Arabic", "Urdu"))
            ),
            extraLanguageIds = listOf("Malayalam", "Tamil", "Hindi", "Urdu", "Korean", "French")
        ),
        CountryLanguageInfo(
            code = "CA",
            name = "Canada",
            countryLanguageIds = listOf("English", "French"),
            defaultState = "Ontario",
            states = listOf(
                StateLanguageInfo("Ontario", listOf("Punjabi", "Hindi")),
                StateLanguageInfo("Quebec", listOf("French")),
                StateLanguageInfo("British Columbia", listOf("Punjabi", "Mandarin")),
                StateLanguageInfo("Alberta", listOf("English"))
            ),
            extraLanguageIds = listOf("Punjabi", "Tamil", "Malayalam", "Hindi", "Mandarin", "Spanish", "Korean")
        ),
        CountryLanguageInfo(
            code = "SG",
            name = "Singapore",
            countryLanguageIds = listOf("Mandarin", "Malay", "Tamil"),
            defaultState = "Central",
            states = listOf(
                StateLanguageInfo("Central", listOf("Tamil", "Mandarin", "Malay")),
                StateLanguageInfo("East", listOf("Malay", "Mandarin")),
                StateLanguageInfo("West", listOf("Tamil", "Mandarin"))
            ),
            extraLanguageIds = listOf("Malayalam", "Hindi", "Korean", "Japanese")
        ),
        CountryLanguageInfo(
            code = "MY",
            name = "Malaysia",
            countryLanguageIds = listOf("Malay"),
            defaultState = "Kuala Lumpur",
            states = listOf(
                StateLanguageInfo("Kuala Lumpur", listOf("Malay", "Tamil", "Mandarin")),
                StateLanguageInfo("Penang", listOf("Mandarin", "Malay")),
                StateLanguageInfo("Selangor", listOf("Malay", "Tamil")),
                StateLanguageInfo("Johor", listOf("Malay"))
            ),
            extraLanguageIds = listOf("Tamil", "Malayalam", "Mandarin", "Korean", "Japanese")
        ),
        CountryLanguageInfo(
            code = "AU",
            name = "Australia",
            countryLanguageIds = listOf("English"),
            defaultState = "Victoria",
            states = listOf(
                StateLanguageInfo("New South Wales", listOf("English")),
                StateLanguageInfo("Victoria", listOf("Punjabi", "Hindi")),
                StateLanguageInfo("Queensland", listOf("English")),
                StateLanguageInfo("Western Australia", listOf("English"))
            ),
            extraLanguageIds = listOf("Hindi", "Malayalam", "Tamil", "Mandarin", "Korean", "Japanese")
        ),
        CountryLanguageInfo(
            code = "JP",
            name = "Japan",
            countryLanguageIds = listOf("Japanese"),
            defaultState = "Tokyo",
            states = listOf(
                StateLanguageInfo("Tokyo", listOf("Japanese")),
                StateLanguageInfo("Osaka", listOf("Japanese")),
                StateLanguageInfo("Kyoto", listOf("Japanese"))
            ),
            extraLanguageIds = listOf("Korean", "Mandarin", "Spanish", "French")
        ),
        CountryLanguageInfo(
            code = "KR",
            name = "South Korea",
            countryLanguageIds = listOf("Korean"),
            defaultState = "Seoul",
            states = listOf(
                StateLanguageInfo("Seoul", listOf("Korean")),
                StateLanguageInfo("Busan", listOf("Korean")),
                StateLanguageInfo("Incheon", listOf("Korean"))
            ),
            extraLanguageIds = listOf("Japanese", "Mandarin", "Spanish", "French")
        ),
        CountryLanguageInfo(
            code = "DE",
            name = "Germany",
            countryLanguageIds = listOf("German"),
            defaultState = "Berlin",
            states = listOf(
                StateLanguageInfo("Berlin", listOf("German")),
                StateLanguageInfo("Bavaria", listOf("German")),
                StateLanguageInfo("Hesse", listOf("German"))
            ),
            extraLanguageIds = listOf("French", "Spanish", "Arabic", "Hindi")
        ),
        CountryLanguageInfo(
            code = "FR",
            name = "France",
            countryLanguageIds = listOf("French"),
            defaultState = "Île-de-France",
            states = listOf(
                StateLanguageInfo("Île-de-France", listOf("French")),
                StateLanguageInfo("Provence", listOf("French")),
                StateLanguageInfo("Brittany", listOf("French"))
            ),
            extraLanguageIds = listOf("Arabic", "Spanish", "German", "Portuguese")
        ),
        CountryLanguageInfo(
            code = "ES",
            name = "Spain",
            countryLanguageIds = listOf("Spanish"),
            defaultState = "Madrid",
            states = listOf(
                StateLanguageInfo("Madrid", listOf("Spanish")),
                StateLanguageInfo("Catalonia", listOf("Spanish")),
                StateLanguageInfo("Andalusia", listOf("Spanish"))
            ),
            extraLanguageIds = listOf("Portuguese", "French", "Arabic", "Korean")
        ),
        CountryLanguageInfo(
            code = "BR",
            name = "Brazil",
            countryLanguageIds = listOf("Portuguese"),
            defaultState = "São Paulo",
            states = listOf(
                StateLanguageInfo("São Paulo", listOf("Portuguese")),
                StateLanguageInfo("Rio de Janeiro", listOf("Portuguese")),
                StateLanguageInfo("Bahia", listOf("Portuguese"))
            ),
            extraLanguageIds = listOf("Spanish", "French", "Korean", "Japanese")
        )
    )

    private val countryByCode: Map<String, CountryLanguageInfo> = countries.associateBy { it.code }

    fun getCountry(code: String): CountryLanguageInfo {
        return countryByCode[code.uppercase(Locale.US)] ?: countryByCode.getValue("IN")
    }

    fun detectDefaultCountryCode(
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val locCountry = locale.country.uppercase(Locale.US)
        if (locCountry in countryByCode) return locCountry
        val tzId = timeZone.id
        return when {
            tzId.contains("Kolkata", true) || tzId.contains("Calcutta", true) -> "IN"
            tzId.contains("Dubai", true) -> "AE"
            tzId.contains("Singapore", true) -> "SG"
            tzId.contains("Kuala_Lumpur", true) -> "MY"
            tzId.contains("Tokyo", true) -> "JP"
            tzId.contains("Seoul", true) -> "KR"
            tzId.contains("London", true) -> "GB"
            tzId.contains("Berlin", true) -> "DE"
            tzId.contains("Paris", true) -> "FR"
            tzId.contains("Madrid", true) -> "ES"
            tzId.contains("Sao_Paulo", true) -> "BR"
            tzId.contains("Toronto", true) || tzId.contains("Vancouver", true) -> "CA"
            tzId.contains("Sydney", true) || tzId.contains("Melbourne", true) -> "AU"
            tzId.startsWith("America/", true) -> "US"
            else -> "IN"
        }
    }

    fun detectDefaultState(countryCode: String, locale: Locale = Locale.getDefault()): String {
        val country = getCountry(countryCode)
        val lang = locale.language.lowercase(Locale.US)
        if (country.code == "IN") {
            return when (lang) {
                "ml" -> "Kerala"
                "ta" -> "Tamil Nadu"
                "kn" -> "Karnataka"
                "te" -> "Telangana"
                "mr" -> "Maharashtra"
                "bn" -> "West Bengal"
                "gu" -> "Gujarat"
                "pa" -> "Punjab"
                "or" -> "Odisha"
                "as" -> "Assam"
                "hi" -> "Delhi"
                else -> country.defaultState
            }
        }
        return country.defaultState
    }

    /**
     * Always returns:
     * 1. State home language(s) (badged STATE)
     * 2. Home country language(s) (badged COUNTRY)
     * 3. English (badged GLOBAL)
     * 4. Popular regional & global languages
     */
    fun languagesForCountryAndState(
        countryCode: String,
        stateName: String
    ): List<LanguageOption> {
        val country = getCountry(countryCode)
        val state = country.states.firstOrNull { it.name.equals(stateName, ignoreCase = true) }
            ?: country.states.firstOrNull()

        val ordered = LinkedHashMap<String, LanguageOption>()

        fun addWithBadge(id: String, badge: LanguageOriginBadge) {
            if (id in ordered) return
            languageById[id]?.let { opt ->
                ordered[id] = opt.copy(badge = badge)
            }
        }

        // 1. State home language(s)
        state?.homeLanguageIds?.forEach { addWithBadge(it, LanguageOriginBadge.STATE) }
        // 2. Country home language(s)
        country.countryLanguageIds.forEach { addWithBadge(it, LanguageOriginBadge.COUNTRY) }
        // 3. Always include English
        addWithBadge("English", LanguageOriginBadge.GLOBAL)
        // 4. Country-specific extras
        country.extraLanguageIds.forEach { addWithBadge(it, LanguageOriginBadge.REGIONAL) }
        // 5. Remaining languages so user can browse many more
        allLanguages.forEach { addWithBadge(it.id, it.badge) }

        return ordered.values.toList()
    }

    /**
     * Default auto-selected languages for a country + state:
     * always English + country home language + state home language.
     */
    fun defaultSelectedLanguages(countryCode: String, stateName: String): Set<String> {
        val country = getCountry(countryCode)
        val state = country.states.firstOrNull { it.name.equals(stateName, ignoreCase = true) }
        return buildSet {
            add("English")
            addAll(country.countryLanguageIds)
            state?.homeLanguageIds?.let { addAll(it) }
        }
    }

    fun keywordsForLanguage(langId: String): List<String> {
        return languageById[langId]?.searchKeywords ?: listOf(langId.lowercase())
    }
}
