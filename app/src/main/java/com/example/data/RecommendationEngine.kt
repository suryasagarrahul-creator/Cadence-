package com.example.data

import com.example.model.AudioRouteType
import com.example.model.RecommendedTrack
import com.example.model.SmartMix
import com.example.model.Track
import com.example.model.TrackSource
import java.util.Calendar

class RecommendationEngine {

    fun generateRecommendations(
        allTracks: List<Track>,
        usageList: List<TrackUsageEntity>,
        currentRoute: AudioRouteType,
        currentHour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ): List<RecommendedTrack> {
        if (allTracks.isEmpty()) return emptyList()

        val usageById = usageList.associateBy { it.trackId }
        val currentBucket = hourBucket(currentHour)

        val genreAffinity = mutableMapOf<String, Int>()
        val artistAffinity = mutableMapOf<String, Int>()
        val routeAffinity = mutableMapOf<String, Int>()

        for (u in usageList) {
            val weight = (u.playCount * 10) - (u.skipCount * 6) + (u.totalListenMs / 10_000L).toInt()
            if (u.genre.isNotBlank()) {
                genreAffinity[u.genre] = (genreAffinity[u.genre] ?: 0) + weight
            }
            if (u.artist.isNotBlank()) {
                artistAffinity[u.artist] = (artistAffinity[u.artist] ?: 0) + weight
            }
            if (u.lastRouteType == currentRoute.name) {
                routeAffinity[u.trackId] = 18
            }
        }

        val hasHistory = usageList.isNotEmpty()

        return allTracks.map { track ->
            val u = usageById[track.id]
            var score = 40
            var reason = ""
            var badge = when (track.source) {
                TrackSource.AUDIUS_FULL -> "Full Stream"
                TrackSource.LIVE_RADIO -> "Live FM"
                TrackSource.ITUNES_PREVIEW -> "Top Chart"
                TrackSource.DEVICE_LOCAL -> "On Phone"
            }

            if (track.source == TrackSource.AUDIUS_FULL) {
                score += 10
            }

            val routeBonus = routeAffinity[track.id] ?: 0
            if (routeBonus > 0) {
                score += routeBonus
                reason = "Often played on ${currentRoute.shortLabel}"
                badge = currentRoute.shortLabel
            }

            if (u != null) {
                val replayScore = (u.playCount * 9) - (u.skipCount * 12)
                score += replayScore
                if (u.playCount >= 2 && u.skipCount == 0) {
                    reason = "Replayed ${u.playCount}× with zero skips"
                    badge = "Heavy Rotation"
                } else if (u.lastHourBucket == currentBucket && u.playCount > 0) {
                    reason = "Matches your ${timeLabel(currentBucket).lowercase()} habit"
                }
            } else if (hasHistory) {
                val gScore = (genreAffinity[track.genre] ?: 0).coerceIn(-10, 35)
                val aScore = (artistAffinity[track.artist] ?: 0).coerceIn(-10, 35)
                score += gScore + aScore
                if (gScore >= 10) {
                    reason = "Because you listen to ${track.genre}"
                    badge = "Taste Match"
                } else if (aScore >= 10) {
                    reason = "More from ${track.artist}"
                    badge = "Artist Match"
                }
            }

            if (reason.isEmpty()) {
                reason = when {
                    track.genre.contains("Funk", ignoreCase = true) ->
                        "Trending Funk for ${currentRoute.shortLabel}"
                    track.source == TrackSource.DEVICE_LOCAL ->
                        "Full song from your phone"
                    else ->
                        "Full-length ad-free song • Trending now"
                }
            }

            RecommendedTrack(
                track = track,
                reason = reason,
                badge = badge,
                score = score.coerceIn(10, 99) + (track.playCountHint / 5000).coerceAtMost(15)
            )
        }.sortedByDescending { it.score }
    }

    fun buildSmartMixes(
        allTracks: List<Track>,
        usageList: List<TrackUsageEntity>,
        currentRoute: AudioRouteType
    ): List<SmartMix> {
        if (allTracks.isEmpty()) return emptyList()
        val usageMap = usageList.associateBy { it.trackId }

        val mixes = mutableListOf<SmartMix>()

        val fullStreams = allTracks.filter { it.source != TrackSource.ITUNES_PREVIEW }
        if (fullStreams.isNotEmpty()) {
            mixes.add(
                SmartMix(
                    id = "mix_full_streams",
                    title = "${currentRoute.shortLabel} Full Mix",
                    subtitle = "${fullStreams.size} full-length tracks",
                    reason = "Ad-free full songs tuned for ${currentRoute.fullLabel.lowercase()}",
                    tracks = fullStreams,
                    accentHex = if (currentRoute == AudioRouteType.BLUETOOTH_EARBUDS) 0xFF60A5FA else 0xFF2EE6D6
                )
            )
        }

        val funkTracks = allTracks.filter {
            it.genre.contains("Funk", ignoreCase = true) ||
                it.title.contains("Funk", ignoreCase = true)
        }
        if (funkTracks.isNotEmpty()) {
            mixes.add(
                SmartMix(
                    id = "mix_funk",
                    title = "Funk & Nu-Disco",
                    subtitle = "${funkTracks.size} real groove tracks",
                    reason = "High-energy basslines for your EQ curve",
                    tracks = funkTracks,
                    accentHex = 0xFF9C8CFF
                )
            )
        }

        val rotation = allTracks.sortedByDescending { t ->
            val u = usageMap[t.id]
            (u?.playCount ?: 0) * 10 - (u?.skipCount ?: 0) * 5
        }
        mixes.add(
            SmartMix(
                id = "mix_rotation",
                title = "Your Daily Rotation",
                subtitle = "${rotation.size} tracks ready",
                reason = if (usageList.isEmpty()) "Built from today's charts & trending streams" else "Ranked by your replays & listen time",
                tracks = rotation,
                accentHex = 0xFFFFB347
            )
        )

        return mixes
    }

    fun hourBucket(hour: Int): Int = when (hour) {
        in 5..11 -> 0
        in 12..16 -> 1
        in 17..21 -> 2
        else -> 3
    }

    private fun timeLabel(bucket: Int): String = when (bucket) {
        0 -> "Morning"
        1 -> "Afternoon"
        2 -> "Evening"
        else -> "Night"
    }
}
