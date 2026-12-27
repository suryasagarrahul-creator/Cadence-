package com.example.data

import com.example.model.OnlinePlaylist
import com.example.model.Track
import com.example.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class RequestedSongSpotlight(
    val id: String,
    val title: String,
    val artist: String,
    val subtitle: String,
    val language: String,
    val query: String,
    val startHex: Long,
    val endHex: Long,
    val labelInfo: String = "Licensed Label Release"
)

data class ArtistSpotlightPlaylist(
    val id: String,
    val title: String,
    val subtitle: String,
    val language: String,
    val searchQuery: String,
    val startHex: Long,
    val endHex: Long,
    val songs: List<RequestedSongSpotlight>
)

val FeaturedSongSpotlights: List<RequestedSongSpotlight> = listOf(
    RequestedSongSpotlight(
        id = "spot_veezha_veera",
        title = "Veezha Veera",
        artist = "Tippu & Sai Abhyankkar",
        subtitle = "OM – Chapter 1 (Operation Mole) • Tamil",
        language = "Tamil",
        query = "Veezha Veera Sai Abhyankkar Tippu",
        startHex = 0xFFFF6B9D,
        endHex = 0xFFE11D48,
        labelInfo = "Divo Music / Warner Music India"
    ),
    RequestedSongSpotlight(
        id = "spot_katchi_sera",
        title = "Katchi Sera",
        artist = "Sai Abhyankkar",
        subtitle = "Think Indie • Tamil",
        language = "Tamil",
        query = "Katchi Sera Sai Abhyankkar",
        startHex = 0xFFEC4899,
        endHex = 0xFF8B5CF6,
        labelInfo = "Think Music Indie"
    ),
    RequestedSongSpotlight(
        id = "spot_aasa_kooda",
        title = "Aasa Kooda",
        artist = "Sai Abhyankkar & Sai Smriti",
        subtitle = "Think Indie • Tamil",
        language = "Tamil",
        query = "Aasa Kooda Sai Abhyankkar",
        startHex = 0xFFF97316,
        endHex = 0xFFEC4899
    ),
    RequestedSongSpotlight(
        id = "spot_still_love_you",
        title = "still love you",
        artist = "GLM-RST",
        subtitle = "English • Trending",
        language = "English",
        query = "still love you GLM RST",
        startHex = 0xFF06B6D4,
        endHex = 0xFF3B82F6
    ),
    RequestedSongSpotlight(
        id = "spot_cha_cha",
        title = "Cha Cha Chi Chi Choo",
        artist = "Vagu Mazan & Vishnu Vijay",
        subtitle = "Bethlehem Kudumba Unit • Malayalam",
        language = "Malayalam",
        query = "Cha Cha Chi Chi Choo Bethlehem Kudumba Unit",
        startHex = 0xFF14B8A6,
        endHex = 0xFF10B981
    ),
    RequestedSongSpotlight(
        id = "spot_maanthrikam",
        title = "Maanthrikam",
        artist = "Vishnu Vijay",
        subtitle = "Bethlehem Kudumba Unit • Malayalam",
        language = "Malayalam",
        query = "Maanthrikam Bethlehem Kudumba Unit",
        startHex = 0xFF22C55E,
        endHex = 0xFF0EA5E9
    ),
    RequestedSongSpotlight(
        id = "spot_ithinno_aadame",
        title = "Ithinno Aadame",
        artist = "Manikandan Ayyappa & Rocky Fuoco",
        subtitle = "Disco • Malayalam",
        language = "Malayalam",
        query = "Ithinno Aadame Disco Malayalam",
        startHex = 0xFFA855F7,
        endHex = 0xFFEC4899
    ),
    RequestedSongSpotlight(
        id = "spot_disco_title",
        title = "Disco (Title Track)",
        artist = "Tone Da Boss & James Gatsby",
        subtitle = "Disco • Malayalam",
        language = "Malayalam",
        query = "Disco Malayalam Manikandan Ayyappa",
        startHex = 0xFFF59E0B,
        endHex = 0xFFEF4444
    ),
    RequestedSongSpotlight(
        id = "spot_illuminati",
        title = "Illuminati",
        artist = "Dabzee & Sushin Shyam",
        subtitle = "Aavesham • Malayalam",
        language = "Malayalam",
        query = "Illuminati Aavesham Sushin Shyam",
        startHex = 0xFFEF4444,
        endHex = 0xFFF97316
    ),
    RequestedSongSpotlight(
        id = "spot_kudukku",
        title = "Kudukku",
        artist = "Vishnu Vijay",
        subtitle = "Love Action Drama • Malayalam",
        language = "Malayalam",
        query = "Kudukku Vishnu Vijay",
        startHex = 0xFF10B981,
        endHex = 0xFF06B6D4
    )
)

val CuratedArtistPlaylists: List<ArtistSpotlightPlaylist> = listOf(
    ArtistSpotlightPlaylist(
        id = "artist_sai_abhyankkar",
        title = "Sai Abhyankkar Essentials",
        subtitle = "9 Viral Hits • Tamil",
        language = "Tamil",
        searchQuery = "Sai Abhyankkar playlist",
        startHex = 0xFFFF6B9D,
        endHex = 0xFF8B5CF6,
        songs = listOf(
            RequestedSongSpotlight("sai_1", "Veezha Veera", "Tippu & Sai Abhyankkar", "OM – Chapter 1", "Tamil", "Veezha Veera Sai Abhyankkar", 0xFFFF6B9D, 0xFFE11D48),
            RequestedSongSpotlight("sai_2", "Katchi Sera", "Sai Abhyankkar", "Think Indie", "Tamil", "Katchi Sera Sai Abhyankkar", 0xFFEC4899, 0xFF8B5CF6),
            RequestedSongSpotlight("sai_3", "Aasa Kooda", "Sai Abhyankkar & Sai Smriti", "Think Indie", "Tamil", "Aasa Kooda Sai Abhyankkar", 0xFFF97316, 0xFFEC4899),
            RequestedSongSpotlight("sai_4", "Pavazha Malli", "Sai Abhyankkar & Shruti Haasan", "Think Indie", "Tamil", "Pavazha Malli Sai Abhyankkar", 0xFFA855F7, 0xFFEC4899),
            RequestedSongSpotlight("sai_5", "God Mode", "Sai Abhyankkar", "Karuppu", "Tamil", "God Mode Sai Abhyankkar", 0xFFEF4444, 0xFFF97316),
            RequestedSongSpotlight("sai_6", "Vizhi Veekura", "Sai Abhyankkar & Sai Smriti", "Think Indie", "Tamil", "Vizhi Veekura Sai Abhyankkar", 0xFF06B6D4, 0xFF8B5CF6),
            RequestedSongSpotlight("sai_7", "Radhimaa", "Sai Abhyankkar", "Think Indie", "Tamil", "Radhimaa Sai Abhyankkar", 0xFFEC4899, 0xFFF97316),
            RequestedSongSpotlight("sai_8", "Nallaru Po", "Sai Abhyankkar, Tippu & Mohit", "Dude", "Tamil", "Nallaru Po Sai Abhyankkar", 0xFF14B8A6, 0xFF3B82F6),
            RequestedSongSpotlight("sai_9", "Kannukulla", "Sai Abhyankkar & Jonita Gandhi", "Dude", "Tamil", "Kannukulla Sai Abhyankkar", 0xFFF59E0B, 0xFFEC4899)
        )
    ),
    ArtistSpotlightPlaylist(
        id = "artist_vishnu_vijay",
        title = "Vishnu Vijay Vibes",
        subtitle = "8 Hits • Bethlehem & More",
        language = "Malayalam",
        searchQuery = "Vishnu Vijay Malayalam playlist",
        startHex = 0xFF14B8A6,
        endHex = 0xFF0EA5E9,
        songs = listOf(
            RequestedSongSpotlight("vv_1", "Cha Cha Chi Chi Choo", "Vagu Mazan & Vishnu Vijay", "Bethlehem Kudumba Unit", "Malayalam", "Cha Cha Chi Chi Choo Bethlehem Kudumba Unit", 0xFF14B8A6, 0xFF10B981),
            RequestedSongSpotlight("vv_2", "Maanthrikam", "Vishnu Vijay", "Bethlehem Kudumba Unit", "Malayalam", "Maanthrikam Bethlehem Kudumba Unit", 0xFF22C55E, 0xFF0EA5E9),
            RequestedSongSpotlight("vv_3", "Illey Illa", "Vishnu Vijay", "Bethlehem Kudumba Unit", "Malayalam", "Illey Illa Bethlehem Kudumba Unit", 0xFF06B6D4, 0xFF3B82F6),
            RequestedSongSpotlight("vv_4", "Varnajaalam", "Vishnu Vijay", "Bethlehem Kudumba Unit", "Malayalam", "Varnajaalam Bethlehem Kudumba Unit", 0xFFA855F7, 0xFF06B6D4),
            RequestedSongSpotlight("vv_5", "Muttayi Vandi", "Vishnu Vijay", "Bethlehem Kudumba Unit", "Malayalam", "Muttayi Vandi Bethlehem Kudumba Unit", 0xFFF59E0B, 0xFF10B981),
            RequestedSongSpotlight("vv_6", "Kudukku", "Vishnu Vijay", "Love Action Drama", "Malayalam", "Kudukku Vishnu Vijay", 0xFF10B981, 0xFF06B6D4),
            RequestedSongSpotlight("vv_7", "Jathikka Thottam", "Vishnu Vijay", "Thanneer Mathan Dinangal", "Malayalam", "Jathikka Thottam Vishnu Vijay", 0xFFEC4899, 0xFF14B8A6),
            RequestedSongSpotlight("vv_8", "Neelambari", "Vishnu Vijay", "Sulaikha Manzil", "Malayalam", "Neelambari Sulaikha Manzil Vishnu Vijay", 0xFF8B5CF6, 0xFF0EA5E9)
        )
    ),
    ArtistSpotlightPlaylist(
        id = "artist_disco_malayalam",
        title = "Disco (Malayalam) OST",
        subtitle = "7 Tracks • Manikandan Ayyappa",
        language = "Malayalam",
        searchQuery = "Disco Malayalam movie songs jukebox",
        startHex = 0xFFA855F7,
        endHex = 0xFFEF4444,
        songs = listOf(
            RequestedSongSpotlight("disco_1", "Ithinno Aadame", "Manikandan Ayyappa & Rocky Fuoco", "Disco OST", "Malayalam", "Ithinno Aadame Disco Malayalam", 0xFFA855F7, 0xFFEC4899),
            RequestedSongSpotlight("disco_2", "Disco (Title Track)", "Tone Da Boss & James Gatsby", "Disco OST", "Malayalam", "Disco Title Track Malayalam", 0xFFF59E0B, 0xFFEF4444),
            RequestedSongSpotlight("disco_3", "Kaunka", "Veno Miss", "Disco OST", "Malayalam", "Kaunka Disco Malayalam", 0xFFEC4899, 0xFF8B5CF6),
            RequestedSongSpotlight("disco_4", "By Your Side", "Jubilman & Manikandan Ayyappa", "Disco OST", "Malayalam", "By Your Side Disco Malayalam", 0xFF06B6D4, 0xFF3B82F6),
            RequestedSongSpotlight("disco_5", "Kunjayamma Pennu", "Malu & Jubilman", "Disco OST", "Malayalam", "Kunjayamma Pennu Disco Malayalam", 0xFFF97316, 0xFFEF4444),
            RequestedSongSpotlight("disco_6", "Ulthelivin", "Himna & Hinitha Hilari", "Disco OST", "Malayalam", "Ulthelivin Disco Malayalam", 0xFF14B8A6, 0xFFA855F7),
            RequestedSongSpotlight("disco_7", "Maadan", "Manikandan Ayyappa & Manly Brown", "Disco OST", "Malayalam", "Maadan Disco Malayalam", 0xFFEF4444, 0xFF8B5CF6)
        )
    ),
    ArtistSpotlightPlaylist(
        id = "artist_sushin_shyam",
        title = "Sushin Shyam Hits",
        subtitle = "6 Essentials • Malayalam",
        language = "Malayalam",
        searchQuery = "Sushin Shyam essentials playlist",
        startHex = 0xFFEF4444,
        endHex = 0xFFF59E0B,
        songs = listOf(
            RequestedSongSpotlight("ss_1", "Illuminati", "Dabzee & Sushin Shyam", "Aavesham", "Malayalam", "Illuminati Aavesham Sushin Shyam", 0xFFEF4444, 0xFFF97316),
            RequestedSongSpotlight("ss_2", "Cherathukal", "Sithara & Sushin Shyam", "Kumbalangi Nights", "Malayalam", "Cherathukal Kumbalangi Nights", 0xFF06B6D4, 0xFF10B981),
            RequestedSongSpotlight("ss_3", "Uyiril Thodum", "Sushin Shyam", "Kumbalangi Nights", "Malayalam", "Uyiril Thodum Kumbalangi Nights", 0xFF3B82F6, 0xFF8B5CF6),
            RequestedSongSpotlight("ss_4", "Pakaliravukal", "Sushin Shyam", "Kurup", "Malayalam", "Pakaliravukal Kurup Sushin Shyam", 0xFF8B5CF6, 0xFFEC4899),
            RequestedSongSpotlight("ss_5", "Athmave Po", "Sushin Shyam", "Ezra", "Malayalam", "Athmave Po Ezra Sushin Shyam", 0xFF6366F1, 0xFF06B6D4),
            RequestedSongSpotlight("ss_6", "Thalatherichavar", "Sushin Shyam", "Romancham", "Malayalam", "Thalatherichavar Romancham", 0xFFF59E0B, 0xFFEF4444)
        )
    ),
    ArtistSpotlightPlaylist(
        id = "artist_glm_rst",
        title = "GLM-RST & Slowed Global",
        subtitle = "Viral Reverb & Indie • English",
        language = "English",
        searchQuery = "still love you GLM RST slowed reverb playlist",
        startHex = 0xFF06B6D4,
        endHex = 0xFF6366F1,
        songs = listOf(
            RequestedSongSpotlight("glm_1", "still love you", "GLM-RST", "Original Mix", "English", "still love you GLM RST", 0xFF06B6D4, 0xFF3B82F6),
            RequestedSongSpotlight("glm_2", "still love you (Slowed)", "GLM-RST", "Slowed + Reverb", "English", "still love you GLM RST slowed reverb", 0xFF6366F1, 0xFFA855F7),
            RequestedSongSpotlight("glm_3", "still love you (Super Slowed)", "GLM-RST", "Late Night Mix", "English", "still love you GLM RST super slowed", 0xFF3B82F6, 0xFF14B8A6)
        )
    ),
    ArtistSpotlightPlaylist(
        id = "artist_anirudh_mass",
        title = "Anirudh & Tamil Mass",
        subtitle = "High-Energy Kollywood Hits",
        language = "Tamil",
        searchQuery = "Anirudh Ravichander hits playlist Tamil",
        startHex = 0xFFF97316,
        endHex = 0xFFEC4899,
        songs = listOf(
            RequestedSongSpotlight("ani_1", "Badass", "Anirudh Ravichander", "Leo • Tamil", "Tamil", "Badass Leo Anirudh", 0xFFEF4444, 0xFFF97316),
            RequestedSongSpotlight("ani_2", "Hukum", "Anirudh Ravichander", "Jailer • Tamil", "Tamil", "Hukum Jailer Anirudh", 0xFFF59E0B, 0xFFEF4444),
            RequestedSongSpotlight("ani_3", "Arabic Kuthu", "Anirudh & Jonita Gandhi", "Beast • Tamil", "Tamil", "Arabic Kuthu Anirudh", 0xFFEC4899, 0xFFA855F7),
            RequestedSongSpotlight("ani_4", "Vaathi Coming", "Anirudh Ravichander", "Master • Tamil", "Tamil", "Vaathi Coming Anirudh", 0xFF06B6D4, 0xFF3B82F6),
            RequestedSongSpotlight("ani_5", "Naa Ready", "Vijay & Anirudh", "Leo • Tamil", "Tamil", "Naa Ready Leo Anirudh", 0xFF10B981, 0xFFF59E0B)
        )
    )
)

class OnlineMusicService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(7, TimeUnit.SECONDS)
        .build()

    private val requestSemaphore = Semaphore(4)

    @Volatile
    private var activeAudiusHost: String = "https://api.audius.co"

    private val fallbackAudiusHosts = listOf(
        "https://api.audius.co",
        "https://discoveryprovider.audius.co",
        "https://discoveryprovider2.audius.co",
        "https://discoveryprovider3.audius.co"
    )

    suspend fun fetchFullLengthCatalogBundle(): OnlineCatalogBundle = coroutineScope {
        // Fast core batch so Home paints immediately with real high-res cover artwork & fresh trending songs
        val trendingDeferred = async { fetchAudiusTrending(genre = null, limit = 36, time = "week") }
        val monthTrendingDeferred = async { fetchAudiusTrending(genre = null, limit = 24, time = "month") }
        val undergroundDeferred = async { fetchAudiusUnderground(limit = 20) }
        val tamilDeferred = async { fetchTamilSongsFast() }
        val malayalamDeferred = async { fetchMalayalamSongsFast() }
        val funkDeferred = async { fetchAudiusTrending(genre = "Funk", limit = 16, time = "month") }
        val popDeferred = async { fetchAudiusTrending(genre = "Pop", limit = 20, time = "week") }
        val playlistsDeferred = async { fetchAudiusPlaylistsFast() }

        val trending = sortTrendingFreshFirst(trendingDeferred.await() + undergroundDeferred.await())
        val monthTrending = monthTrendingDeferred.await().prioritizeWithArtwork()
        val tamil = tamilDeferred.await().prioritizeWithArtwork()
        val malayalam = malayalamDeferred.await().prioritizeWithArtwork()
        val funk = funkDeferred.await().prioritizeWithArtwork()
        val pop = popDeferred.await().prioritizeWithArtwork()
        val audiusPlaylists = playlistsDeferred.await()

        val diverseTop = interleaveDiverse(listOf(trending, pop, tamil, malayalam, monthTrending, funk))
            .prioritizeWithArtwork()
        val allFullTracks = (diverseTop + trending + monthTrending + tamil + malayalam + pop + funk)
            .distinctBy { it.id }
            .prioritizeWithArtwork()

        val playlists = buildList {
            if (malayalam.isNotEmpty()) {
                add(
                    OnlinePlaylist(
                        id = "playlist_malayalam_full",
                        title = "Malayalam Full Hits",
                        curator = "Mollywood • Disco & Bethlehem",
                        description = "Full-length Malayalam streams, Disco & Bethlehem Kudumba Unit vibes",
                        genre = "Malayalam",
                        artworkUri = malayalam.firstOrNull()?.artworkUri,
                        trackCount = malayalam.size,
                        tracks = malayalam,
                        isAudiusPlaylist = false,
                        accentHex = 0xFF14B8A6
                    )
                )
            }
            if (tamil.isNotEmpty()) {
                add(
                    OnlinePlaylist(
                        id = "playlist_tamil_full",
                        title = "Tamil Full Hits",
                        curator = "Kollywood & Tamil Streams",
                        description = "Full-length Tamil songs, remixes & lo-fi",
                        genre = "Tamil",
                        artworkUri = tamil.firstOrNull()?.artworkUri,
                        trackCount = tamil.size,
                        tracks = tamil,
                        isAudiusPlaylist = false,
                        accentHex = 0xFFFF6B9D
                    )
                )
            }
            if (trending.isNotEmpty()) {
                add(
                    OnlinePlaylist(
                        id = "playlist_trending_full",
                        title = "Trending Full Songs",
                        curator = "Audius Live Charts",
                        description = "Top trending full-length tracks — zero 30s clips",
                        genre = "Trending",
                        artworkUri = trending.firstOrNull()?.artworkUri,
                        trackCount = trending.size,
                        tracks = trending,
                        isAudiusPlaylist = false,
                        accentHex = 0xFF2EF29B
                    )
                )
            }
            if (funk.isNotEmpty()) {
                add(
                    OnlinePlaylist(
                        id = "playlist_funk_full",
                        title = "Funk & Groove Full",
                        curator = "Live Audius Funk",
                        description = "Full-length ad-free Funk & Nu-Disco tracks",
                        genre = "Funk",
                        artworkUri = funk.firstOrNull()?.artworkUri,
                        trackCount = funk.size,
                        tracks = funk,
                        isAudiusPlaylist = false,
                        accentHex = 0xFFA78BFA
                    )
                )
            }
            if (pop.isNotEmpty()) {
                add(
                    OnlinePlaylist(
                        id = "playlist_pop_full",
                        title = "Pop Hits Full",
                        curator = "Live Audius Pop",
                        description = "Full-length Pop streams ready to play",
                        genre = "Pop",
                        artworkUri = pop.firstOrNull()?.artworkUri,
                        trackCount = pop.size,
                        tracks = pop,
                        isAudiusPlaylist = false,
                        accentHex = 0xFFFF6B9D
                    )
                )
            }
            addAll(audiusPlaylists)
        }

        OnlineCatalogBundle(
            tracks = allFullTracks,
            playlists = playlists,
            topCharts = diverseTop.take(24),
            fullStreamTracks = allFullTracks
        )
    }

    suspend fun fetchExtendedCatalogExtras(): OnlineCatalogBundle = coroutineScope {
        val kannadaDeferred = async { searchOnline("Kannada") }
        val hindiDeferred = async { searchOnline("Hindi Bollywood") }
        val teluguDeferred = async { searchOnline("Telugu") }
        val punjabiDeferred = async { searchOnline("Punjabi trending") }
        val afrobeatsDeferred = async { searchOnline("Afrobeats chill") }
        val kpopDeferred = async { searchOnline("K-Pop Korean") }
        val latinDeferred = async { searchOnline("Latin Pop Spanish") }
        val indieDeferred = async { fetchAudiusTrending(genre = "Alternative", limit = 18, time = "month") }
        val electronicDeferred = async { fetchAudiusTrending(genre = "Electronic", limit = 22, time = "week") }
        val hipHopDeferred = async { fetchAudiusTrending(genre = "Hip-Hop/Rap", limit = 18, time = "week") }
        val rnbDeferred = async { fetchAudiusTrending(genre = "R&B/Soul", limit = 18, time = "month") }
        val rockDeferred = async { fetchAudiusTrending(genre = "Rock", limit = 14, time = "month") }
        val acousticDeferred = async { searchOnline("acoustic instrumental chill") }
        val lofiDeferred = async { searchOnline("lofi chill beats") }
        val phonkDeferred = async { searchOnline("phonk drift") }

        val kannada = kannadaDeferred.await().prioritizeWithArtwork()
        val hindi = hindiDeferred.await().prioritizeWithArtwork()
        val telugu = teluguDeferred.await().prioritizeWithArtwork()
        val punjabi = punjabiDeferred.await().prioritizeWithArtwork()
        val afrobeats = afrobeatsDeferred.await().prioritizeWithArtwork()
        val kpop = kpopDeferred.await().prioritizeWithArtwork()
        val latin = latinDeferred.await().prioritizeWithArtwork()
        val indie = indieDeferred.await().prioritizeWithArtwork()
        val electronic = electronicDeferred.await().prioritizeWithArtwork()
        val hipHop = hipHopDeferred.await().prioritizeWithArtwork()
        val rnb = rnbDeferred.await().prioritizeWithArtwork()
        val rock = rockDeferred.await().prioritizeWithArtwork()
        val acoustic = acousticDeferred.await().prioritizeWithArtwork()
        val lofi = lofiDeferred.await().prioritizeWithArtwork()
        val phonk = phonkDeferred.await().prioritizeWithArtwork()

        val allTracks = sortTrendingFreshFirst(
            afrobeats + kpop + latin + indie + electronic + hipHop + rnb + acoustic + lofi + phonk + rock + hindi + kannada + telugu + punjabi
        )

        val extraPlaylists = buildList {
            if (electronic.isNotEmpty()) {
                add(
                    OnlinePlaylist(
                        id = "playlist_electronic_full",
                        title = "Electronic & EDM Full",
                        curator = "Audius Live Electronic",
                        description = "High-energy full-length electronic & dance streams",
                        genre = "Electronic",
                        artworkUri = electronic.firstOrNull()?.artworkUri,
                        trackCount = electronic.size,
                        tracks = electronic,
                        isAudiusPlaylist = false,
                        accentHex = 0xFF06B6D4
                    )
                )
            }
            if (lofi.isNotEmpty()) {
                add(
                    OnlinePlaylist(
                        id = "playlist_lofi_full",
                        title = "Lo-Fi & Late Night Chill",
                        curator = "Full Chill Beats",
                        description = "Study, drive & late-night full-length lo-fi streams",
                        genre = "Lo-Fi",
                        artworkUri = lofi.firstOrNull()?.artworkUri,
                        trackCount = lofi.size,
                        tracks = lofi,
                        isAudiusPlaylist = false,
                        accentHex = 0xFF6366F1
                    )
                )
            }
            if (phonk.isNotEmpty()) {
                add(
                    OnlinePlaylist(
                        id = "playlist_phonk_full",
                        title = "Phonk & Heavy Bass",
                        curator = "Drift & Workout",
                        description = "Hard-hitting full-length phonk & bass-boosted tracks",
                        genre = "Phonk",
                        artworkUri = phonk.firstOrNull()?.artworkUri,
                        trackCount = phonk.size,
                        tracks = phonk,
                        isAudiusPlaylist = false,
                        accentHex = 0xFFEF4444
                    )
                )
            }
            if (rnb.isNotEmpty()) {
                add(
                    OnlinePlaylist(
                        id = "playlist_rnb_full",
                        title = "R&B & Soul Full",
                        curator = "Live R&B Vibes",
                        description = "Smooth full-length R&B & soul songs",
                        genre = "R&B/Soul",
                        artworkUri = rnb.firstOrNull()?.artworkUri,
                        trackCount = rnb.size,
                        tracks = rnb,
                        isAudiusPlaylist = false,
                        accentHex = 0xFF10B981
                    )
                )
            }
            if (hipHop.isNotEmpty()) {
                add(
                    OnlinePlaylist(
                        id = "playlist_hiphop_full",
                        title = "Hip-Hop & Rap Full",
                        curator = "Live Audius Hip-Hop",
                        description = "Full-length beats and rap tracks",
                        genre = "Hip-Hop/Rap",
                        artworkUri = hipHop.firstOrNull()?.artworkUri,
                        trackCount = hipHop.size,
                        tracks = hipHop,
                        isAudiusPlaylist = false,
                        accentHex = 0xFFFF8A50
                    )
                )
            }
            if (rock.isNotEmpty()) {
                add(
                    OnlinePlaylist(
                        id = "playlist_rock_full",
                        title = "Rock & Indie Anthems",
                        curator = "Full-Length Guitars",
                        description = "Full rock, alt & indie anthems ready to play",
                        genre = "Rock",
                        artworkUri = rock.firstOrNull()?.artworkUri,
                        trackCount = rock.size,
                        tracks = rock,
                        isAudiusPlaylist = false,
                        accentHex = 0xFFE11D48
                    )
                )
            }
            if (hindi.isNotEmpty()) {
                add(
                    OnlinePlaylist(
                        id = "playlist_hindi_full",
                        title = "Hindi & Bollywood Full",
                        curator = "Live Hindi Streams",
                        description = "Full-length Hindi & Bollywood vibes",
                        genre = "Hindi",
                        artworkUri = hindi.firstOrNull()?.artworkUri,
                        trackCount = hindi.size,
                        tracks = hindi,
                        isAudiusPlaylist = false,
                        accentHex = 0xFFA78BFA
                    )
                )
            }
            if (kannada.isNotEmpty()) {
                add(
                    OnlinePlaylist(
                        id = "playlist_kannada_full",
                        title = "Kannada Full Songs",
                        curator = "Sandalwood & Indie Kannada",
                        description = "Full-length Kannada music & vibes",
                        genre = "Kannada",
                        artworkUri = kannada.firstOrNull()?.artworkUri,
                        trackCount = kannada.size,
                        tracks = kannada,
                        isAudiusPlaylist = false,
                        accentHex = 0xFFFFB347
                    )
                )
            }
            if (telugu.isNotEmpty()) {
                add(
                    OnlinePlaylist(
                        id = "playlist_telugu_full",
                        title = "Telugu Full Songs",
                        curator = "Tollywood & Indie Telugu",
                        description = "Full-length Telugu streams & remixes",
                        genre = "Telugu",
                        artworkUri = telugu.firstOrNull()?.artworkUri,
                        trackCount = telugu.size,
                        tracks = telugu,
                        isAudiusPlaylist = false,
                        accentHex = 0xFFEC4899
                    )
                )
            }
            if (punjabi.isNotEmpty()) {
                add(
                    OnlinePlaylist(
                        id = "playlist_punjabi_full",
                        title = "Punjabi Trending Full",
                        curator = "Bhangra & Punjabi Pop",
                        description = "Fresh full-length Punjabi hits & beats",
                        genre = "Punjabi",
                        artworkUri = punjabi.firstOrNull()?.artworkUri,
                        trackCount = punjabi.size,
                        tracks = punjabi,
                        isAudiusPlaylist = false,
                        accentHex = 0xFFF97316
                    )
                )
            }
            if (afrobeats.isNotEmpty()) {
                add(
                    OnlinePlaylist(
                        id = "playlist_afrobeats_full",
                        title = "Afrobeats & Global Groove",
                        curator = "Global Trending",
                        description = "Fresh full-length Afrobeats & dance grooves",
                        genre = "Afrobeats",
                        artworkUri = afrobeats.firstOrNull()?.artworkUri,
                        trackCount = afrobeats.size,
                        tracks = afrobeats,
                        isAudiusPlaylist = false,
                        accentHex = 0xFF22C55E
                    )
                )
            }
            if (kpop.isNotEmpty()) {
                add(
                    OnlinePlaylist(
                        id = "playlist_kpop_full",
                        title = "K-Pop & Korean Hits",
                        curator = "Seoul Live Waves",
                        description = "Clean full-length K-Pop & indie Korean songs",
                        genre = "K-Pop",
                        artworkUri = kpop.firstOrNull()?.artworkUri,
                        trackCount = kpop.size,
                        tracks = kpop,
                        isAudiusPlaylist = false,
                        accentHex = 0xFFE879F9
                    )
                )
            }
        }
        OnlineCatalogBundle(
            tracks = allTracks,
            playlists = extraPlaylists,
            topCharts = allTracks.take(18),
            fullStreamTracks = allTracks
        )
    }

    /**
     * Fetches ONLY official album cover artwork image URLs (600x600bb) via iTunes Search metadata.
     * NEVER reads, stores, or plays any audio previewUrl — strictly cover imagery for song cards.
     */
    suspend fun fetchOfficialCoverArtMap(
        spotlights: List<RequestedSongSpotlight>
    ): Map<String, String> = withContext(Dispatchers.IO) {
        coroutineScope {
            spotlights.map { spot ->
                async {
                    val art = fetchSingleCoverArtworkUrl("${spot.title} ${spot.artist.substringBefore("&").substringBefore(",")}")
                        ?: fetchSingleCoverArtworkUrl(spot.title)
                    if (!art.isNullOrBlank()) spot.id to art else null
                }
            }.mapNotNull { it.await() }.toMap()
        }
    }

    private suspend fun fetchSingleCoverArtworkUrl(query: String): String? = requestSemaphore.withPermit {
        runCatching {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val url = "https://itunes.apple.com/search?term=$encoded&entity=song&limit=1&country=IN"
            val body = getJson(url) ?: return@runCatching null
            val results = JSONObject(body).optJSONArray("results") ?: return@runCatching null
            val first = results.optJSONObject(0) ?: return@runCatching null
            val rawArt = first.optString("artworkUrl100")
            rawArt.takeIf { it.startsWith("https://", ignoreCase = true) }
                ?.replace("100x100bb", "600x600bb")
        }.getOrNull()
    }

    private fun List<Track>.prioritizeWithArtwork(): List<Track> =
        sortedByDescending { !it.artworkUri.isNullOrBlank() }

    suspend fun searchOnline(query: String): List<Track> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext emptyList()
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val body = getAudiusJson("/v1/tracks/search?query=$encoded&limit=30") ?: return@withContext emptyList()
        parseAudiusTracks(body).distinctBy { it.id }
    }

    suspend fun fetchGenreTracks(genreName: String, audiusGenre: String?): List<Track> = withContext(Dispatchers.IO) {
        coroutineScope {
            val trendingDeferred = async {
                if (!audiusGenre.isNullOrBlank()) {
                    fetchAudiusTrending(genre = audiusGenre, limit = 20)
                } else {
                    emptyList()
                }
            }
            val searchDeferred = async { searchOnline(audiusGenre ?: genreName) }
            (trendingDeferred.await() + searchDeferred.await()).distinctBy { it.id }
        }
    }

    suspend fun fetchAudiusPlaylistTracks(playlistId: String): List<Track> = withContext(Dispatchers.IO) {
        val body = getAudiusJson("/v1/playlists/$playlistId/tracks") ?: return@withContext emptyList()
        parseAudiusTracks(body).distinctBy { it.id }
    }

    private suspend fun fetchTamilSongsFast(): List<Track> = coroutineScope {
        val tamilMain = async { searchOnline("Tamil") }
        val kollywood = async { searchOnline("Veezha Veera Sai Abhyankkar") }
        (kollywood.await() + tamilMain.await())
            .distinctBy { it.id }
            .take(24)
    }

    private suspend fun fetchMalayalamSongsFast(): List<Track> = coroutineScope {
        val main = async { searchOnline("Malayalam") }
        val bethlehem = async { searchOnline("Bethlehem Kudumba Unit") }
        (bethlehem.await() + main.await())
            .distinctBy { it.id }
            .take(24)
    }

    suspend fun fetchTamilSongs(): List<Track> = withContext(Dispatchers.IO) {
        coroutineScope {
            val veezha = async { searchOnline("Veezha Veera") }
            val tamilMain = async { searchOnline("Tamil") }
            val kollywood = async { searchOnline("Kollywood Anirudh Sai Abhyankkar") }
            (veezha.await() + tamilMain.await() + kollywood.await())
                .distinctBy { it.id }
                .take(30)
        }
    }

    suspend fun fetchMalayalamSongs(): List<Track> = withContext(Dispatchers.IO) {
        coroutineScope {
            val main = async { searchOnline("Malayalam") }
            val bethlehem = async { searchOnline("Bethlehem Kudumba Unit") }
            val disco = async { searchOnline("Disco Malayalam") }
            (bethlehem.await() + disco.await() + main.await())
                .distinctBy { it.id }
                .take(28)
        }
    }

    suspend fun fetchLanguageTracks(languages: Set<String>): List<Track> = withContext(Dispatchers.IO) {
        if (languages.isEmpty()) return@withContext emptyList()
        coroutineScope {
            val jobs = languages.map { lang ->
                async {
                    when (lang.lowercase()) {
                        "tamil" -> fetchTamilSongs()
                        "malayalam" -> fetchMalayalamSongs()
                        "kannada" -> searchOnline("Kannada")
                        "hindi" -> searchOnline("Hindi Bollywood")
                        "telugu" -> searchOnline("Telugu")
                        "punjabi" -> searchOnline("Punjabi Bhangra")
                        "marathi" -> searchOnline("Marathi")
                        "bengali" -> searchOnline("Bengali Bangla")
                        "gujarati" -> searchOnline("Gujarati Garba")
                        "odia" -> searchOnline("Odia Oriya")
                        "assamese" -> searchOnline("Assamese")
                        "konkani" -> searchOnline("Konkani Goa")
                        "urdu" -> searchOnline("Urdu Sufi Ghazal")
                        "korean" -> searchOnline("K-Pop Korean")
                        "japanese" -> searchOnline("J-Pop Japanese")
                        "spanish" -> searchOnline("Spanish Latin Pop")
                        "french" -> searchOnline("French Pop")
                        "arabic" -> searchOnline("Arabic Chill Pop")
                        "german" -> searchOnline("German Pop")
                        "portuguese" -> searchOnline("Brazilian Portuguese Bossa")
                        "malay" -> searchOnline("Malay Melayu")
                        "mandarin" -> searchOnline("C-Pop Mandarin")
                        "welsh" -> searchOnline("Welsh Celtic")
                        "irish" -> searchOnline("Irish Celtic Folk")
                        "english" -> (fetchAudiusTrending(genre = "Pop", limit = 18) + searchOnline("acoustic pop chill")).distinctBy { it.id }
                        else -> searchOnline(lang)
                    }.filter { ContentSafetyFilter.isTrackSafe(it) }
                }
            }
            jobs.flatMap { it.await() }.distinctBy { it.id }.prioritizeWithArtwork()
        }
    }

    fun buildStreamUrlsForTrackId(trackId: String): List<String> {
        val rawId = trackId.removePrefix("audius_")
        val orderedHosts = (listOf(activeAudiusHost) + fallbackAudiusHosts).distinct()
        return orderedHosts.map { host -> "$host/v1/tracks/$rawId/stream?app_name=CadenceMusicPlayer" }
    }

    private suspend fun fetchAudiusTrending(
        genre: String?,
        limit: Int,
        time: String = "week",
        offset: Int = 0
    ): List<Track> = withContext(Dispatchers.IO) {
        val genreParam = if (genre.isNullOrBlank()) "" else "&genre=${URLEncoder.encode(genre, "UTF-8")}"
        val timeParam = if (time.isBlank()) "" else "&time=$time"
        val offsetParam = if (offset > 0) "&offset=$offset" else ""
        val body = getAudiusJson("/v1/tracks/trending?limit=$limit$timeParam$offsetParam$genreParam") ?: return@withContext emptyList()
        parseAudiusTracks(body)
    }

    private suspend fun fetchAudiusUnderground(limit: Int = 20, offset: Int = 0): List<Track> = withContext(Dispatchers.IO) {
        val offsetParam = if (offset > 0) "&offset=$offset" else ""
        val body = getAudiusJson("/v1/tracks/trending/underground?limit=$limit$offsetParam") ?: return@withContext emptyList()
        parseAudiusTracks(body)
    }

    private suspend fun fetchAudiusPlaylistsFast(): List<OnlinePlaylist> = coroutineScope {
        val tamilSearch = async { getAudiusJson("/v1/playlists/search?query=Tamil&limit=4") }
        val malayalamSearch = async { getAudiusJson("/v1/playlists/search?query=Malayalam&limit=4") }
        val trending = async { getAudiusJson("/v1/playlists/trending?limit=5") }

        val list = mutableListOf<OnlinePlaylist>()
        tamilSearch.await()?.let { list.addAll(parseAudiusPlaylists(it, fallbackGenre = "Tamil")) }
        malayalamSearch.await()?.let { list.addAll(parseAudiusPlaylists(it, fallbackGenre = "Malayalam")) }
        trending.await()?.let { list.addAll(parseAudiusPlaylists(it, fallbackGenre = "Trending")) }
        list.distinctBy { it.id }
    }

    private fun interleaveDiverse(lists: List<List<Track>>): List<Track> {
        val result = mutableListOf<Track>()
        val maxLen = lists.maxOfOrNull { it.size } ?: 0
        for (i in 0 until maxLen) {
            for (l in lists) {
                if (i < l.size) result.add(l[i])
            }
        }
        return result.distinctBy { it.id }
    }

    private fun parseAudiusTracks(json: String): List<Track> {
        val list = mutableListOf<Track>()
        try {
            val root = JSONObject(json)
            val data = root.optJSONArray("data") ?: return emptyList()
            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val title = obj.optString("title")
                if (id.isBlank() || title.isBlank()) continue
                if (obj.optBoolean("is_stream_gated", false)) continue
                if (obj.optBoolean("is_delete", false)) continue
                if (obj.optBoolean("is_unlisted", false)) continue
                if (!ContentSafetyFilter.isAudiusJsonTrackSafe(obj)) continue

                // Skip short snippets/teasers so every playable song is a full-length track
                val durationSec = obj.optLong("duration", 0L)
                if (durationSec in 1L..39L) continue
                val effectiveDurationSec = if (durationSec >= 40L) durationSec else 180L

                val user = obj.optJSONObject("user")
                val artist = user?.optString("name").orEmpty().ifBlank { "Artist" }
                val genre = obj.optString("genre").ifBlank { "Electronic" }
                val mood = obj.optString("mood").ifBlank { genre }
                val playCount = obj.optInt("play_count", 0)
                val releaseDate = obj.optString("release_date").takeIf { it.isNotBlank() }
                val permalink = obj.optString("permalink").takeIf { it.isNotBlank() }
                val artworkObj = obj.optJSONObject("artwork")
                val artworkUrl = artworkObj?.optString("1000x1000")?.takeIf { it.isNotBlank() }
                    ?: artworkObj?.optString("480x480")?.takeIf { it.isNotBlank() }
                    ?: artworkObj?.optString("150x150")?.takeIf { it.isNotBlank() }
                    ?: user?.optJSONObject("profile_picture")?.optString("480x480")

                val accent = when {
                    genre.contains("Funk", ignoreCase = true) -> 0xFFA78BFA
                    genre.contains("Hip", ignoreCase = true) -> 0xFFFF8A50
                    genre.contains("Pop", ignoreCase = true) -> 0xFFFF6B9D
                    genre.contains("Rock", ignoreCase = true) -> 0xFFE11D48
                    genre.contains("R&B", ignoreCase = true) || genre.contains("Soul", ignoreCase = true) -> 0xFF10B981
                    else -> 0xFF2EF29B
                }

                list.add(
                    Track(
                        id = "audius_$id",
                        title = title,
                        artist = artist,
                        album = genre,
                        genre = genre,
                        durationMs = effectiveDurationSec * 1000L,
                        uriString = "$activeAudiusHost/v1/tracks/$id/stream?app_name=CadenceMusicPlayer",
                        artworkUri = artworkUrl,
                        source = TrackSource.AUDIUS_FULL,
                        externalUrl = permalink?.let { "https://audius.co$it" },
                        releaseDate = releaseDate,
                        playCountHint = playCount,
                        moodTag = mood,
                        accentHex = accent
                    )
                )
            }
        } catch (_: Throwable) {
        }
        return list
    }

    private fun parseAudiusPlaylists(json: String, fallbackGenre: String): List<OnlinePlaylist> {
        val list = mutableListOf<OnlinePlaylist>()
        try {
            val root = JSONObject(json)
            val data = root.optJSONArray("data") ?: return emptyList()
            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val name = obj.optString("playlist_name")
                if (id.isBlank() || name.isBlank()) continue
                val user = obj.optJSONObject("user")
                val curator = user?.optString("name").orEmpty().ifBlank { "Curator" }
                val description = obj.optString("description").ifBlank { "Full-length streaming playlist" }
                val artworkObj = obj.optJSONObject("artwork")
                val artworkUrl = artworkObj?.optString("1000x1000")?.takeIf { it.isNotBlank() }
                    ?: artworkObj?.optString("480x480")?.takeIf { it.isNotBlank() }
                    ?: artworkObj?.optString("150x150")?.takeIf { it.isNotBlank() }
                val contents = obj.optJSONArray("playlist_contents")
                val count = contents?.length() ?: 10

                list.add(
                    OnlinePlaylist(
                        id = id,
                        title = name,
                        curator = curator,
                        description = description,
                        genre = fallbackGenre,
                        artworkUri = artworkUrl,
                        trackCount = count,
                        isAudiusPlaylist = true,
                        accentHex = if (fallbackGenre == "Funk") 0xFFA78BFA else 0xFF2EF29B
                    )
                )
            }
        } catch (_: Throwable) {
        }
        return list
    }

    private suspend fun getAudiusJson(pathAndQuery: String): String? = requestSemaphore.withPermit {
        val orderedHosts = (listOf(activeAudiusHost) + fallbackAudiusHosts).distinct().take(2)
        val sep = if (pathAndQuery.contains('?')) '&' else '?'
        for (host in orderedHosts) {
            val url = "$host$pathAndQuery${sep}app_name=CadenceMusicPlayer"
            val body = getJson(url)
            if (!body.isNullOrBlank()) {
                activeAudiusHost = host
                return@withPermit body
            }
        }
        null
    }

    private fun getJson(url: String): String? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "CadenceMusicPlayer/1.0")
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.string() else null
            }
        } catch (_: Throwable) {
            null
        }
    }
}

data class OnlineCatalogBundle(
    val tracks: List<Track> = emptyList(),
    val playlists: List<OnlinePlaylist> = emptyList(),
    val topCharts: List<Track> = emptyList(),
    val fullStreamTracks: List<Track> = emptyList()
)
