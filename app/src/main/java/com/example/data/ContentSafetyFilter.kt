package com.example.data

import com.example.model.LiveChartEntry
import com.example.model.Track
import org.json.JSONObject

/**
 * Family-safe content filter that blocks explicit, profane, sexual, or inappropriate
 * tracks, radio stations, and chart entries using API metadata flags and word-boundary rules.
 */
object ContentSafetyFilter {

    private val blockedKeywordsRegex: Regex = Regex(
        pattern = buildString {
            append("\\b(")
            append(
                listOf(
                    "fuck", "fucking", "fucked", "fucker", "motherfucker", "fck", "fuk",
                    "shit", "shitty", "bullshit", "bitch", "bitches", "bastard", "asshole",
                    "dick", "cock", "pussy", "cunt", "whore", "slut", "hoe", "hoes",
                    "porn", "porno", "hentai", "nsfw", "xxx", "nude", "nudes", "sex",
                    "sexual", "erotic", "stripclub", "explicit", "dirty\\s+talk",
                    "nigger", "nigga", "faggot", "retard", "cocaine", "heroin", "meth",
                    "weed", "ganja", "marijuana", "suicidal", "suicide", "kill\\s+yourself",
                    "rape", "rapist", "boobs", "tits", "blowjob", "cum", "orgasm"
                ).joinToString("|")
            )
            append(")\\b")
        },
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val blockedTagRegex: Regex = Regex(
        pattern = "(^|[^a-z0-9])(explicit|nsfw|parental\\s*advisory|18\\+|adult\\s*only|uncensored)($|[^a-z0-9])",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    fun isTextSafe(vararg fields: String?): Boolean {
        return fields.none { field ->
            !field.isNullOrBlank() && (
                blockedKeywordsRegex.containsMatchIn(field) ||
                    blockedTagRegex.containsMatchIn(field)
                )
        }
    }

    fun isAudiusJsonTrackSafe(obj: JSONObject): Boolean {
        if (obj.optBoolean("explicit", false)) return false
        if (obj.optBoolean("is_explicit", false)) return false
        val parental = obj.optString("parental_warning_type", "")
        if (parental.contains("Explicit", ignoreCase = true)) return false

        val title = obj.optString("title")
        val description = obj.optString("description")
        val genre = obj.optString("genre")
        val mood = obj.optString("mood")
        val tags = obj.optString("tags")
        val artist = obj.optJSONObject("user")?.optString("name").orEmpty()

        return isTextSafe(title, artist, genre, mood, tags, description)
    }

    fun isTrackSafe(track: Track): Boolean {
        return isTextSafe(track.title, track.artist, track.album, track.genre, track.moodTag)
    }

    fun isChartEntrySafe(entry: LiveChartEntry): Boolean {
        return isTextSafe(entry.title, entry.artist, entry.album, entry.genre)
    }
}
