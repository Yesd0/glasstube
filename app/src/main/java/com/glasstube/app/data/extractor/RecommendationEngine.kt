package com.glasstube.app.data.extractor

import android.content.Context
import com.glasstube.app.data.local.PlaylistItemEntity
import com.glasstube.app.data.local.SearchHistoryEntity
import com.glasstube.app.data.local.SubscriptionEntity
import com.glasstube.app.data.local.WatchHistoryEntity
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Fully on-device multi-stage recommendation engine modeled on modern YouTube RecSys:
 *  1) Persistent time-decayed user interest graph (topics, bigrams, creator affinity, duration fit)
 *  2) Multi-source candidate generation grounded strictly in the user's own taste + adjacent neighbors
 *  3) Multi-feature scoring (relevance, expected watch-time fit, engagement, freshness, novelty)
 *  4) Maximal Marginal Relevance (MMR) diversity re-ranking with strict per-creator spacing caps
 */
class RecommendationEngine(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    private val topicWeights = HashMap<String, WeightedSignal>()
    private val creatorWeights = HashMap<String, WeightedSignal>()
    private val shownImpressions = LinkedHashMap<String, Long>()
    private val skippedUrls = HashSet<String>()
    private var preferredDurationSec: Double = 600.0
    private var durationSamples: Int = 0
    private var lastBootstrapSignature: String = ""

    private data class WeightedSignal(
        val score: Double,
        val updatedAtMs: Long
    )

    private data class CandidateVideo(
        val video: VideoItem,
        val source: String, // "interest", "adjacent", "creator", "related", "trending"
        val tokens: Set<String>
    )

    init {
        loadState()
    }

    fun recordWatchSignal(
        videoUrl: String,
        title: String,
        channelUrl: String,
        channelName: String,
        positionMs: Long,
        durationSeconds: Long
    ) {
        if (videoUrl.isBlank() || title.isBlank()) return
        val now = System.currentTimeMillis()
        val ratio = if (durationSeconds > 5L) {
            (positionMs / 1000.0 / durationSeconds.toDouble()).coerceIn(0.0, 1.0)
        } else {
            0.35
        }
        val weight = when {
            durationSeconds > 30L && positionMs in 1L..15_000L && ratio < 0.12 -> -1.0 // Quick bounce / skip
            ratio >= 0.85 -> 3.6
            ratio >= 0.50 -> 2.8
            ratio >= 0.20 -> 1.4
            else -> 0.6
        }

        synchronized(lock) {
            if (weight < 0.0) {
                skippedUrls.add(videoUrl)
            } else {
                skippedUrls.remove(videoUrl)
                if (durationSeconds in 20L..7_200L && ratio >= 0.35) {
                    val alpha = if (durationSamples < 5) 0.35 else 0.12
                    preferredDurationSec = preferredDurationSec * (1.0 - alpha) + durationSeconds * alpha
                    durationSamples++
                }
            }
            applyTopicDelta(extractTopics(title), weight, now)
            val cKey = normalizeCreatorKey(channelUrl, channelName)
            if (cKey.isNotBlank()) {
                applySignalDelta(creatorWeights, cKey, weight * 0.7, now)
            }
            persistState()
        }
    }

    fun recordPositiveFeedback(
        title: String,
        channelUrl: String,
        channelName: String,
        strength: Double = 3.5
    ) {
        val now = System.currentTimeMillis()
        synchronized(lock) {
            applyTopicDelta(extractTopics(title), strength, now)
            val cKey = normalizeCreatorKey(channelUrl, channelName)
            if (cKey.isNotBlank()) {
                applySignalDelta(creatorWeights, cKey, strength * 0.6, now)
            }
            persistState()
        }
    }

    fun recordSearchQuery(query: String) {
        val now = System.currentTimeMillis()
        val tokens = extractTopics(query)
        if (tokens.isEmpty()) return
        synchronized(lock) {
            applyTopicDelta(tokens, 3.2, now)
            persistState()
        }
    }

    fun recordImpressions(videos: List<VideoItem>) {
        if (videos.isEmpty()) return
        val now = System.currentTimeMillis()
        synchronized(lock) {
            videos.forEach { v ->
                shownImpressions.remove(v.url)
                shownImpressions[v.url] = now
            }
            while (shownImpressions.size > MAX_IMPRESSIONS) {
                val oldest = shownImpressions.entries.firstOrNull()?.key ?: break
                shownImpressions.remove(oldest)
            }
            persistState()
        }
    }

    /**
     * Synchronizes existing Room history/search/playlist/subscription signals into the
     * persistent interest graph once per signature change so existing users get instant accuracy.
     */
    fun bootstrapFromRoom(
        watchHistory: List<WatchHistoryEntity>,
        searchHistory: List<SearchHistoryEntity>,
        subscriptions: List<SubscriptionEntity>,
        playlistItems: List<PlaylistItemEntity> = emptyList()
    ) {
        val sig = buildString {
            append(watchHistory.size).append(':').append(watchHistory.firstOrNull()?.videoUrl.orEmpty()).append('|')
            append(searchHistory.size).append(':').append(searchHistory.firstOrNull()?.query.orEmpty()).append('|')
            append(subscriptions.size).append('|').append(playlistItems.size)
        }
        synchronized(lock) {
            if (sig == lastBootstrapSignature && topicWeights.isNotEmpty()) return
            lastBootstrapSignature = sig
            val now = System.currentTimeMillis()

            watchHistory.take(40).forEach { w ->
                val ageDays = ((now - w.watchedAt).coerceAtLeast(0L) / 86_400_000.0)
                val decay = 0.5.pow(ageDays / HALF_LIFE_DAYS)
                val ratio = if (w.durationSeconds > 5L) {
                    (w.positionMs / 1000.0 / w.durationSeconds.toDouble()).coerceIn(0.0, 1.0)
                } else 0.45
                val base = when {
                    w.durationSeconds > 40L && w.positionMs in 1L..12_000L && ratio < 0.1 -> -0.6
                    ratio >= 0.65 -> 3.0
                    ratio >= 0.25 -> 1.8
                    else -> 1.0
                }
                applyTopicDelta(extractTopics(w.title), base * decay * 0.45, w.watchedAt)
                val cKey = normalizeCreatorKey(w.channelUrl, w.channelName)
                if (cKey.isNotBlank()) applySignalDelta(creatorWeights, cKey, base * decay * 0.35, w.watchedAt)
            }

            searchHistory.take(25).forEach { s ->
                val ageDays = ((now - s.searchedAt).coerceAtLeast(0L) / 86_400_000.0)
                val decay = 0.5.pow(ageDays / HALF_LIFE_DAYS)
                applyTopicDelta(extractTopics(s.query), 2.8 * decay * 0.55, s.searchedAt)
            }

            playlistItems.take(30).forEach { p ->
                applyTopicDelta(extractTopics(p.title), 2.2 * 0.45, p.addedAt)
                val cKey = normalizeCreatorKey(p.channelUrl, p.channelName)
                if (cKey.isNotBlank()) applySignalDelta(creatorWeights, cKey, 1.4 * 0.4, p.addedAt)
            }

            subscriptions.take(40).forEach { sub ->
                val cKey = normalizeCreatorKey(sub.channelUrl, sub.channelName)
                if (cKey.isNotBlank()) applySignalDelta(creatorWeights, cKey, 1.8 * 0.5, sub.subscribedAt)
            }

            trimMaps()
            persistState()
        }
    }

    fun topPersonalizedTopicQueries(maxCount: Int = 6): List<String> {
        val now = System.currentTimeMillis()
        synchronized(lock) {
            return topicWeights.entries
                .asSequence()
                .map { (tok, sig) -> tok to decayedScore(sig, now) }
                .filter { it.second > 0.25 }
                .sortedByDescending { it.second }
                .map { it.first }
                .filter { it.length >= 3 }
                .take(maxCount * 2)
                .toList()
                .let { ranked ->
                    val chosen = mutableListOf<String>()
                    for (cand in ranked) {
                        if (chosen.size >= maxCount) break
                        // Avoid near-duplicate queries like "minecraft" and "minecraft survival" together
                        val redundant = chosen.any { existing ->
                            existing == cand || existing.contains(cand) || cand.contains(existing)
                        }
                        if (!redundant) chosen += cand
                    }
                    chosen
                }
        }
    }

    /**
     * Generates a fresh, deeply personalized, strictly diversified Home feed.
     * Never injects unrelated random genres; every discovery slot is rooted in the user's interest graph.
     */
    suspend fun generateHomeRecommendations(
        repository: YoutubeRepository,
        watchHistory: List<WatchHistoryEntity>,
        searchHistory: List<SearchHistoryEntity>,
        subscriptions: List<SubscriptionEntity>,
        playlistItems: List<PlaylistItemEntity> = emptyList(),
        targetCount: Int = 36
    ): List<VideoItem> = coroutineScope {
        if (watchHistory.isEmpty() && searchHistory.isEmpty() && subscriptions.isEmpty() && playlistItems.isEmpty()) {
            return@coroutineScope emptyList()
        }
        bootstrapFromRoom(watchHistory, searchHistory, subscriptions, playlistItems)
        repository.ensureInitialized()

        val now = System.currentTimeMillis()
        val coreTopics = buildList<String> {
            // Blend learned top topics + latest search terms cleanly without duplicates
            val topFromGraph = topPersonalizedTopicQueries(5)
            val recentSearches = searchHistory.take(4).map { it.query.trim() }.filter { it.length >= 3 }
            (recentSearches.take(2) + topFromGraph).forEach { q ->
                val norm = q.lowercase()
                if (this.none { it.equals(norm, ignoreCase = true) }) add(q)
            }
        }.take(5)

        val gate = Semaphore(permits = 4)
        val jobs = mutableListOf<Deferred<List<CandidateVideo>>>()

        // Source 1 (45%): Core User Interest Topic Retrieval
        coreTopics.take(4).forEach { topic ->
            jobs += async(Dispatchers.IO) {
                gate.withPermit {
                    runCatching {
                        repository.search(topic, null).videos
                            .take(10)
                            .map { CandidateVideo(it, "interest", extractTopics("${it.title} ${it.channelName}")) }
                    }.getOrDefault(emptyList())
                }
            }
        }

        // Source 2 (25%): Adjacent Interest Discovery via autocomplete neighbors of user's own top topics
        val seedForExpansion = coreTopics.firstOrNull()
        if (!seedForExpansion.isNullOrBlank()) {
            jobs += async(Dispatchers.IO) {
                gate.withPermit {
                    runCatching {
                        val suggestions = repository.fetchSearchSuggestions(seedForExpansion)
                            .filter { s -> !s.equals(seedForExpansion, ignoreCase = true) }
                            .shuffled()
                            .take(2)
                        suggestions.flatMap { adjQuery ->
                            runCatching {
                                repository.search(adjQuery, null).videos
                                    .take(7)
                                    .map { CandidateVideo(it, "adjacent", extractTopics("${it.title} ${it.channelName}")) }
                            }.getOrDefault(emptyList())
                        }
                    }.getOrDefault(emptyList())
                }
            }
        }

        // Source 3 (20%): Fairly rotated Creator Uploads (max 3 per creator so none dominates)
        val rotatingSubs = subscriptions.shuffled().take(3)
        rotatingSubs.forEach { sub ->
            jobs += async(Dispatchers.IO) {
                gate.withPermit {
                    runCatching {
                        repository.fetchChannelDetails(sub.channelUrl).videos
                            .take(3)
                            .map { CandidateVideo(it, "creator", extractTopics("${it.title} ${it.channelName}")) }
                    }.getOrDefault(emptyList())
                }
            }
        }

        // Source 4 (10%): Single random completed watch related seed + gentle regional trending pulse
        val strongWatch = watchHistory
            .filter { it.durationSeconds <= 0L || it.positionMs > it.durationSeconds * 400L }
            .take(10)
            .shuffled()
            .firstOrNull()
        if (strongWatch != null) {
            jobs += async(Dispatchers.IO) {
                gate.withPermit {
                    runCatching {
                        repository.fetchVideoDetails(strongWatch.videoUrl).relatedVideos
                            .take(8)
                            .map { CandidateVideo(it, "related", extractTopics("${it.title} ${it.channelName}")) }
                    }.getOrDefault(emptyList())
                }
            }
        }

        jobs += async(Dispatchers.IO) {
            gate.withPermit {
                runCatching {
                    repository.fetchTrending(null).videos
                        .take(12)
                        .map { CandidateVideo(it, "trending", extractTopics("${it.title} ${it.channelName}")) }
                }.getOrDefault(emptyList())
            }
        }

        val allCandidates = jobs.awaitAll()
            .flatten()
            .distinctBy { it.video.url }

        if (allCandidates.isEmpty()) return@coroutineScope emptyList()

        val watchedUrls = watchHistory.map { it.videoUrl }.toSet()
        val subscribedKeys = subscriptions.map { normalizeCreatorKey(it.channelUrl, it.channelName) }.toSet()

        val snapshotTopics: Map<String, Double>
        val snapshotCreators: Map<String, Double>
        val snapshotImpressions: Map<String, Long>
        val snapshotSkipped: Set<String>
        val prefDur: Double
        synchronized(lock) {
            snapshotTopics = topicWeights.mapValues { decayedScore(it.value, now) }
            snapshotCreators = creatorWeights.mapValues { decayedScore(it.value, now) }
            snapshotImpressions = HashMap(shownImpressions)
            snapshotSkipped = HashSet(skippedUrls)
            prefDur = preferredDurationSec
        }

        val scored = allCandidates.map { cand ->
            val v = cand.video
            val cKey = normalizeCreatorKey(v.channelUrl, v.channelName)

            val rawTopicOverlap = cand.tokens.sumOf { tok -> snapshotTopics[tok] ?: 0.0 }
            val topicScore = rawTopicOverlap / sqrt(maxOf(2.0, cand.tokens.size.toDouble()))

            val creatorRaw = (snapshotCreators[cKey] ?: 0.0).coerceAtLeast(0.0)
            val creatorScore = minOf(1.6, ln(1.0 + creatorRaw) * 0.52)

            val engagementScore = if (v.viewCount > 0L) {
                minOf(1.4, log10(maxOf(10.0, v.viewCount.toDouble())) * 0.21)
            } else 0.5

            val freshnessScore = freshnessBonus(v.uploadedText, v.isLive)

            val durFit = if (v.durationSeconds in 30L..7_200L) {
                val ratio = v.durationSeconds.toDouble() / maxOf(60.0, prefDur)
                when {
                    ratio in 0.35..2.4 -> 0.55
                    ratio < 0.15 || ratio > 4.5 -> -0.35
                    else -> 0.1
                }
            } else 0.0

            // Source balance adjustments
            val sourceBonus = when (cand.source) {
                "interest" -> 1.15
                "adjacent" -> 0.90
                "creator" -> 0.70
                "related" -> 0.55
                else -> if (topicScore > 0.35) 0.45 else -0.85 // Suppress unrelated trending noise
            }

            // Penalties for watched, skipped, and recently shown impressions
            val watchPenalty = when {
                v.url in snapshotSkipped -> -12.0
                v.url in watchedUrls -> -9.5
                else -> 0.0
            }
            val shownAt = snapshotImpressions[v.url]
            val impressionPenalty = if (shownAt != null) {
                val ageHrs = (now - shownAt).coerceAtLeast(0L) / 3_600_000.0
                when {
                    ageHrs < 12.0 -> -4.2
                    ageHrs < 36.0 -> -2.4
                    ageHrs < 72.0 -> -1.0
                    else -> 0.0
                }
            } else 0.0

            val discoverNewCreatorBonus = if (cKey !in subscribedKeys && creatorRaw < 0.4 && topicScore > 0.5) 0.45 else 0.0

            val total = topicScore + creatorScore + engagementScore + freshnessScore +
                durFit + sourceBonus + discoverNewCreatorBonus + watchPenalty + impressionPenalty

            Triple(cand, total, cKey)
        }

        val maxScore = scored.maxOfOrNull { it.second } ?: 1.0
        val minScore = scored.minOfOrNull { it.second } ?: 0.0
        val range = maxOf(0.5, maxScore - minScore)

        val remaining = scored.sortedByDescending { it.second }.toMutableList()
        val selected = mutableListOf<VideoItem>()
        val selectedTokens = mutableListOf<Set<String>>()
        val creatorCounts = HashMap<String, Int>()
        val recentCreators = ArrayDeque<String>()
        val uniqueCreatorCount = scored.map { it.third }.toSet().size
        val maxPerCreator = if (uniqueCreatorCount >= 14) 2 else 3
        val creatorWindow = if (uniqueCreatorCount >= 12) 10 else 5

        // Stage 3: Maximal Marginal Relevance (MMR) Diversity Re-Ranking
        while (remaining.isNotEmpty() && selected.size < targetCount) {
            var bestIdx = -1
            var bestMmr = Double.NEGATIVE_INFINITY

            for (i in remaining.indices) {
                val (cand, rawScore, cKey) = remaining[i]
                val usedCount = creatorCounts[cKey] ?: 0
                if (usedCount >= maxPerCreator) continue
                if (cKey in recentCreators) continue

                val normRel = (rawScore - minScore) / range
                val maxSim = selectedTokens.takeLast(6).maxOfOrNull { prev ->
                    jaccardSimilarity(cand.tokens, prev)
                } ?: 0.0

                // Every 6th slot rewards an adjacent/new-creator video for healthy exploration
                val explorationLift = if (
                    selected.size % 6 == 5 &&
                    (cand.source == "adjacent" || (cKey !in subscribedKeys && usedCount == 0))
                ) 0.22 else 0.0

                val mmr = 0.68 * normRel - 0.32 * maxSim + explorationLift
                if (mmr > bestMmr) {
                    bestMmr = mmr
                    bestIdx = i
                }
            }

            if (bestIdx < 0) {
                // Soft fallback only if pool ran out of strictly spaced creators
                bestIdx = remaining.indexOfFirst { (_, _, cKey) ->
                    cKey != recentCreators.lastOrNull()
                }
                if (bestIdx < 0) break
            }

            val chosen = remaining.removeAt(bestIdx)
            selected += chosen.first.video
            selectedTokens += chosen.first.tokens
            creatorCounts[chosen.third] = (creatorCounts[chosen.third] ?: 0) + 1
            if (recentCreators.size >= creatorWindow) {
                recentCreators.removeFirst()
            }
            recentCreators.addLast(chosen.third)
        }

        recordImpressions(selected.take(16))
        selected
    }

    /**
     * Re-ranks Up Next / Related videos for diversity and relevance so one YouTuber
     * never monopolizes the Up Next rail while keeping topically matched videos on top.
     */
    fun rankUpNextVideos(
        currentVideo: VideoDetails,
        rawRelated: List<VideoItem>
    ): List<VideoItem> {
        if (rawRelated.size <= 2) return rawRelated
        val now = System.currentTimeMillis()
        val currentCreator = normalizeCreatorKey(currentVideo.channelUrl, currentVideo.channelName)
        val currentTokens = extractTopics(currentVideo.title)

        val snapshotTopics: Map<String, Double>
        val snapshotSkipped: Set<String>
        synchronized(lock) {
            snapshotTopics = topicWeights.mapValues { decayedScore(it.value, now) }
            snapshotSkipped = HashSet(skippedUrls)
        }

        val scored = rawRelated
            .distinctBy { it.url }
            .filter { it.url != currentVideo.url }
            .map { item ->
                val cKey = normalizeCreatorKey(item.channelUrl, item.channelName)
                val tokens = extractTopics("${item.title} ${item.channelName}")
                val topicHit = tokens.sumOf { snapshotTopics[it] ?: 0.0 } / sqrt(maxOf(2.0, tokens.size.toDouble()))
                val ctxSim = jaccardSimilarity(tokens, currentTokens) * 2.2
                val fresh = freshnessBonus(item.uploadedText, item.isLive) * 0.5
                val eng = if (item.viewCount > 0L) minOf(0.8, log10(maxOf(10.0, item.viewCount.toDouble())) * 0.12) else 0.2
                // Strongly dampen repeating the exact same creator in Up Next
                val sameCreatorPenalty = if (cKey == currentCreator) -1.8 else 0.0
                val skipPenalty = if (item.url in snapshotSkipped) -8.0 else 0.0
                Triple(item, topicHit + ctxSim + fresh + eng + sameCreatorPenalty + skipPenalty, cKey)
            }
            .sortedByDescending { it.second }
            .toMutableList()

        val result = mutableListOf<VideoItem>()
        val counts = HashMap<String, Int>()
        val recent = ArrayDeque<String>()
        while (scored.isNotEmpty()) {
            val pickIdx = scored.indexOfFirst { (_, _, cKey) ->
                (counts[cKey] ?: 0) < 2 && cKey !in recent
            }.takeIf { it >= 0 } ?: 0
            val chosen = scored.removeAt(pickIdx)
            result += chosen.first
            counts[chosen.third] = (counts[chosen.third] ?: 0) + 1
            if (recent.size >= 4) recent.removeFirst()
            recent.addLast(chosen.third)
        }
        return result
    }

    private fun extractTopics(text: String): Set<String> {
        val rawTokens = text.lowercase()
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .map { it.trim() }
            .filter { tok ->
                tok.length >= 3 &&
                    tok !in STOPWORDS &&
                    !tok.all { it.isDigit() }
            }
            .take(16)

        if (rawTokens.isEmpty()) return emptySet()
        val out = LinkedHashSet<String>()
        rawTokens.forEach { out.add(it) }
        for (i in 0 until rawTokens.size - 1) {
            val bigram = "${rawTokens[i]} ${rawTokens[i + 1]}"
            if (bigram.length in 7..28) {
                out.add(bigram)
            }
        }
        return out
    }

    private fun applyTopicDelta(tokens: Set<String>, delta: Double, timestampMs: Long) {
        if (tokens.isEmpty()) return
        tokens.forEach { tok ->
            // Unigrams weigh full, bigrams slightly higher when clearly topical
            val factor = if (' ' in tok) 1.15 else 1.0
            applySignalDelta(topicWeights, tok, delta * factor, timestampMs)
        }
        trimMaps()
    }

    private fun applySignalDelta(
        map: MutableMap<String, WeightedSignal>,
        key: String,
        delta: Double,
        timestampMs: Long
    ) {
        if (key.isBlank()) return
        val existing = map[key]
        val prevDecayed = if (existing != null) decayedScore(existing, timestampMs) else 0.0
        val nextScore = (prevDecayed + delta).coerceIn(-6.0, 28.0)
        map[key] = WeightedSignal(score = nextScore, updatedAtMs = timestampMs)
    }

    private fun decayedScore(signal: WeightedSignal, nowMs: Long): Double {
        val ageDays = ((nowMs - signal.updatedAtMs).coerceAtLeast(0L) / 86_400_000.0)
        return signal.score * 0.5.pow(ageDays / HALF_LIFE_DAYS)
    }

    private fun freshnessBonus(uploadedText: String, isLive: Boolean): Double {
        if (isLive) return 0.75
        val t = uploadedText.lowercase().trim()
        return when {
            t.contains("second") || t.contains("minute") || t.contains("hour") -> 1.45
            t.contains("day") -> 1.05
            t.contains("week") -> 0.65
            t.contains("month") -> 0.25
            else -> 0.0
        }
    }

    private fun jaccardSimilarity(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val inter = a.count { it in b }
        if (inter == 0) return 0.0
        return inter.toDouble() / (a.size + b.size - inter).toDouble()
    }

    private fun normalizeCreatorKey(url: String, name: String): String {
        return url.ifBlank { name }.trim().lowercase()
    }

    private fun trimMaps() {
        val now = System.currentTimeMillis()
        if (topicWeights.size > MAX_TOPICS) {
            val drop = topicWeights.entries
                .sortedBy { kotlin.math.abs(decayedScore(it.value, now)) }
                .take(topicWeights.size - MAX_TOPICS)
            drop.forEach { topicWeights.remove(it.key) }
        }
        if (creatorWeights.size > MAX_CREATORS) {
            val drop = creatorWeights.entries
                .sortedBy { kotlin.math.abs(decayedScore(it.value, now)) }
                .take(creatorWeights.size - MAX_CREATORS)
            drop.forEach { creatorWeights.remove(it.key) }
        }
    }

    private fun loadState() {
        runCatching {
            val tObj = JSONObject(prefs.getString(KEY_TOPICS, "{}").orEmpty())
            tObj.keys().forEach { k ->
                val o = tObj.optJSONObject(k) ?: return@forEach
                topicWeights[k] = WeightedSignal(o.optDouble("s", 0.0), o.optLong("t", 0L))
            }
            val cObj = JSONObject(prefs.getString(KEY_CREATORS, "{}").orEmpty())
            cObj.keys().forEach { k ->
                val o = cObj.optJSONObject(k) ?: return@forEach
                creatorWeights[k] = WeightedSignal(o.optDouble("s", 0.0), o.optLong("t", 0L))
            }
            val iObj = JSONObject(prefs.getString(KEY_IMPRESSIONS, "{}").orEmpty())
            val cutoff = System.currentTimeMillis() - 3 * 86_400_000L
            iObj.keys().forEach { k ->
                val ts = iObj.optLong(k, 0L)
                if (ts >= cutoff) shownImpressions[k] = ts
            }
            preferredDurationSec = prefs.getFloat(KEY_PREF_DUR, 600f).toDouble()
            durationSamples = prefs.getInt(KEY_DUR_SAMPLES, 0)
        }
    }

    private fun persistState() {
        runCatching {
            val tObj = JSONObject()
            topicWeights.forEach { (k, v) ->
                tObj.put(k, JSONObject().put("s", v.score).put("t", v.updatedAtMs))
            }
            val cObj = JSONObject()
            creatorWeights.forEach { (k, v) ->
                cObj.put(k, JSONObject().put("s", v.score).put("t", v.updatedAtMs))
            }
            val iObj = JSONObject()
            shownImpressions.forEach { (k, v) -> iObj.put(k, v) }

            prefs.edit()
                .putString(KEY_TOPICS, tObj.toString())
                .putString(KEY_CREATORS, cObj.toString())
                .putString(KEY_IMPRESSIONS, iObj.toString())
                .putFloat(KEY_PREF_DUR, preferredDurationSec.toFloat())
                .putInt(KEY_DUR_SAMPLES, durationSamples)
                .apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "pixcletube_recsys_v2"
        private const val KEY_TOPICS = "topic_weights"
        private const val KEY_CREATORS = "creator_weights"
        private const val KEY_IMPRESSIONS = "impressions"
        private const val KEY_PREF_DUR = "preferred_duration_sec"
        private const val KEY_DUR_SAMPLES = "duration_samples"
        private const val HALF_LIFE_DAYS = 14.0
        private const val MAX_TOPICS = 280
        private const val MAX_CREATORS = 160
        private const val MAX_IMPRESSIONS = 480

        private val STOPWORDS = setOf(
            "the", "and", "for", "with", "that", "this", "from", "your", "have", "are", "was",
            "were", "been", "not", "but", "what", "when", "where", "who", "why", "how", "all",
            "any", "can", "will", "just", "more", "most", "out", "into", "over", "after", "before",
            "about", "they", "them", "their", "our", "you", "his", "her", "its", "one", "two",
            "new", "official", "video", "full", "hd", "4k", "1080p", "shorts", "short", "viral",
            "episode", "part", "feat", "live", "best", "top", "most", "watch", "making", "made",
            "only", "real", "very", "ever", "days", "day", "time", "life", "world", "here", "there"
        )
    }
}
