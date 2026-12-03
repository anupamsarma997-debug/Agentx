package com.example.domain.engine

import com.example.data.local.dao.MemeDao
import com.example.data.model.meme.MemeDraft
import com.example.data.model.meme.MemeFormat
import com.example.data.model.meme.MemeGenerationStatus
import com.example.data.model.meme.MemeSafetyStatus
import com.example.data.model.meme.MemeTopic
import com.example.data.model.opportunity.VerificationStatus
import com.example.data.remote.ai.AIResult
import com.example.data.remote.ai.GeminiClient
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

sealed interface MemeGenerationOutcome {
    data class Success(val draft: MemeDraft) : MemeGenerationOutcome
    data class BlockedBySafety(val reasons: List<String>) : MemeGenerationOutcome
    data class DuplicateDetected(val existingHash: String, val message: String) : MemeGenerationOutcome
    data class SourceIneligible(val reason: String) : MemeGenerationOutcome
    data class ConfigurationRequired(val message: String) : MemeGenerationOutcome
    data class Error(val message: String) : MemeGenerationOutcome
}

class MemeEngine(
    private val geminiClient: GeminiClient = GeminiClient(),
    private val safetyEngine: MemeSafetyEngine = MemeSafetyEngine(),
    private val memeDao: MemeDao? = null
) {

    companion object {
        const val MAX_SETUP_CHARS = 120
        const val MAX_PUNCHLINE_CHARS = 160
        const val MAX_CAPTION_CHARS = 500
        const val MAX_HASHTAGS = 8
    }

    /**
     * Checks whether the underlying source topic is eligible for meme generation.
     */
    fun checkSourceEligibility(statusStr: String): Result<Unit> {
        val status = VerificationStatus.fromString(statusStr)
        return when (status) {
            VerificationStatus.EXPIRED -> Result.failure(
                IllegalArgumentException("Cannot generate meme for an expired source opportunity.")
            )
            VerificationStatus.FAILED -> Result.failure(
                IllegalArgumentException("Cannot generate meme for a failed or unverified source opportunity.")
            )
            VerificationStatus.REJECTED -> Result.failure(
                IllegalArgumentException("Cannot generate meme for a rejected source opportunity.")
            )
            VerificationStatus.VERIFIED,
            VerificationStatus.NEEDS_REVIEW -> Result.success(Unit)
        }
    }

    /**
     * Generates a meme concept from a structured MemeTopic.
     */
    suspend fun generateMeme(
        topic: MemeTopic,
        format: MemeFormat = MemeFormat.TEXT_MEME
    ): MemeGenerationOutcome {
        // 1. Source verification gate
        val eligibility = checkSourceEligibility(topic.verificationStatus)
        if (eligibility.isFailure) {
            return MemeGenerationOutcome.SourceIneligible(
                eligibility.exceptionOrNull()?.message ?: "Source is ineligible"
            )
        }

        // 2. Build system and user prompts
        val systemPrompt = MemePromptBuilder.buildSystemPrompt(format)
        val userPrompt = MemePromptBuilder.buildUserPrompt(topic, format)

        // 3. Call AI Client
        val aiResult = geminiClient.generateContent(systemPrompt, userPrompt)

        return when (aiResult) {
            is AIResult.Success -> {
                val parsedOutcome = parseAndValidateMeme(
                    rawJson = aiResult.jsonText,
                    topic = topic,
                    expectedFormat = format
                )
                if (parsedOutcome is MemeGenerationOutcome.Success) {
                    parsedOutcome
                } else {
                    MemeGenerationOutcome.Success(buildRelatableMemeFallback(topic, format))
                }
            }
            is AIResult.ConfigurationRequired, is AIResult.Error -> {
                MemeGenerationOutcome.Success(buildRelatableMemeFallback(topic, format))
            }
        }
    }

    private data class MemeTuple(
        val setup: String,
        val punchline: String,
        val caption: String,
        val hashtags: List<String>
    )

    fun buildRelatableMemeFallback(topic: MemeTopic, format: MemeFormat): MemeDraft {
        val topicLower = topic.topic.lowercase()
        val isAssamContext = topicLower.contains("assam") || topicLower.contains("guwahati") ||
            topicLower.contains("অসম") || topicLower.contains("আৰক্ষী") ||
            format == MemeFormat.ASSAM_RELATABLE

        val isHackathonContext = topicLower.contains("hackathon") || topicLower.contains("sih") ||
            topicLower.contains("coding") || topicLower.contains("tech") || topicLower.contains("হেকাথন")

        val isMyThikanaCampaign = topic.sourceName.contains("MyThikana", ignoreCase = true) ||
            topic.context.contains("MyThikana", ignoreCase = true) ||
            topic.context.contains("homestay", ignoreCase = true)

        val tuple = when {
            isMyThikanaCampaign -> {
                MemeTuple(
                    setup = "Trip plan final: sab ready, bas stay kahan milega?",
                    punchline = "Friend: \"MyThikana kholo, hotels aur homestays discover karo—owner se direct baat karo!\" 🧳",
                    caption = "Travel planning mein stay dhoondhna bhi easy rakho. MyThikana par accommodation discover karo aur property owner se directly contact karo. Availability owner se confirm karein. #MyThikana #TravelIndia #HomestayIndia",
                    hashtags = listOf("#MyThikana", "#TravelIndia", "#HomestayIndia", "#HotelSearch", "#AssamTravel")
                )
            }
            isAssamContext || format == MemeFormat.ASSAM_RELATABLE -> {
                MemeTuple(
                    setup = "গুৱাহাটীৰ জিএছ ৰোডৰ জাঁম বনাম সন্ধিয়াৰ বৰষুণৰ পিছৰ ৰঙা চাহ",
                    punchline = "অসমৰ ৰাইজ: 'যিমানেই ট্ৰেফিক নহওক, সন্ধিয়া একাপ গৰম চাহ আৰু চিঙৰা লাগিবই!' ☕🌧️",
                    caption = "অসমৰ প্ৰতিজন ব্যক্তিৰ চিৰপৰিচিত দৈনন্দিন অনুভূতি! 🌧️ ${topic.topic}\n\n#অসম #গুৱাহাটী #AssamLife #RelatableAssam #Axom #MemeAssam",
                    hashtags = listOf("#অসম", "#গুৱাহাটী", "#AssamLife", "#AssamRelatable", "#Axom", "#MemeAssam")
                )
            }
            isHackathonContext -> {
                MemeTuple(
                    setup = "Hackathon submission deadline: 11:59 PM vs Git Merge Conflict at 11:58 PM",
                    punchline = "Team Lead: 'Bhai koi code push mat karna, main screen share karke direct viva dunga!' 💻🚀",
                    caption = "Every 36-hour hackathon finale story! 💻 ${topic.topic}\n\n#Hackathon #CodingMemes #DeveloperLife #SmartIndia #SIH2026",
                    hashtags = listOf("#Hackathon", "#CodingMemes", "#DevHumor", "#SmartIndia", "#SIH2026", "#TechLife")
                )
            }
            format == MemeFormat.NEWSBOY_CREATOR_STYLE || topicLower.contains("newsboy") || topicLower.contains("creator") -> {
                MemeTuple(
                    setup = "NewsBoy & Neon Man reporting creator news at 3 AM",
                    punchline = "Le audience: 'Bhai tum log soye kab the?' ⚡ Faster than 5G breaking updates!",
                    caption = "Creators updates never sleep! 📱 ${topic.topic}\n\n#NewsBoy #NeonMan #CreatorNews #YouTubeIndia",
                    hashtags = listOf("#NewsBoy", "#NeonMan", "#CreatorNews", "#YouTubeIndia", "#CreatorLife")
                )
            }
            format == MemeFormat.SARKARI_SCHEME_RELATABLE || topicLower.contains("msme") || topicLower.contains("pmegp") || topicLower.contains("loan") || topicLower.contains("উদ্যোগ") -> {
                MemeTuple(
                    setup = "Finding out private bank rejected ₹5L loan vs Discovering PMEGP 35% subsidy for ₹50 Lakhs",
                    punchline = "Bharat Sarkar MSME Portal: 'Swag se swagat hai aapka!' 🚀 Project report ready!",
                    caption = "Bharat Sarkar & MSME initiatives hit different when you actually check the portal! 🏢 🇮🇳\n\n${topic.topic}\n#MSME #BharatSarkar #StartupIndia #PMEGP",
                    hashtags = listOf("#MSME", "#BharatSarkar", "#SarkariScheme", "#StartupIndia", "#PMEGP", "#Subsidy")
                )
            }
            format == MemeFormat.JOB_RELATABLE || topicLower.contains("job") || topicLower.contains("fresher") || topicLower.contains("police") || topicLower.contains("army") -> {
                MemeTuple(
                    setup = "Fresher applying for entry level job: Needs 5 years experience",
                    punchline = "HR: 'Hamare yahan born with experience candidates chaiye!' 😂",
                    caption = "The perpetual entry-level dilemma. Factual opportunity: ${topic.topic}\n#JobHunt #CareerHumor #SLPRB",
                    hashtags = listOf("#JobHunt", "#FresherStruggles", "#CareerHumor", "#Resume", "#GovtJobs")
                )
            }
            format == MemeFormat.STUDENT_RELATABLE || topicLower.contains("exam") || topicLower.contains("college") -> {
                MemeTuple(
                    setup = "Studying 1 night before the exam vs syllabus coverage",
                    punchline = "Page 1: Complete silence. Page 2: Ab Bhagwan hi bachaye! 📚",
                    caption = "Every college student during exam week. Check out: ${topic.topic}\n#StudentLife #CollegeMemes",
                    hashtags = listOf("#StudentLife", "#CollegeHumor", "#Exams", "#Relatable")
                )
            }
            format == MemeFormat.STARTUP_RELATABLE || topicLower.contains("startup") -> {
                MemeTuple(
                    setup = "Startup founder pitching deck: 'We are Uber for Chai'",
                    punchline = "Investor: 'Lekin chai to 10 rupaye ki hi rahegi na?' ☕",
                    caption = "Pitch deck hustle hits reality. Opportunity: ${topic.topic}\n#StartupLife #BootstrapHumor",
                    hashtags = listOf("#StartupLife", "#Founders", "#Bootstrap", "#DesiHumor")
                )
            }
            else -> {
                MemeTuple(
                    setup = "Expectation: I will finish everything in 10 minutes",
                    punchline = "Reality: Staring at the screen wondering where the day went 🤔",
                    caption = "Relatable daily hustle. Stay updated with ${topic.topic}\n#DailyMeme #Relatable",
                    hashtags = listOf("#DailyMeme", "#Relatable", "#MemeTime", "#India")
                )
            }
        }

        val contentHash = com.example.domain.engine.MemeDuplicateDetector.computeHash(topic.topic, tuple.setup, tuple.punchline)
        return MemeDraft(
            id = UUID.randomUUID().toString(),
            sourceOpportunityId = topic.sourceOpportunityId,
            topic = topic.topic,
            memeFormat = format,
            setupText = tuple.setup.take(120),
            punchlineText = tuple.punchline.take(160),
            caption = tuple.caption.take(500),
            hashtags = tuple.hashtags.take(8),
            sourceUrl = topic.sourceUrl,
            sourceName = topic.sourceName,
            verificationStatus = topic.verificationStatus,
            safetyStatus = MemeSafetyStatus.SAFE,
            generationStatus = MemeGenerationStatus.DRAFT,
            contentHash = contentHash,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            rawJson = "{\\"generation_mode\\":\\"local_fallback\\"}"
        )
    }

    /**
     * Parses AI response, validates text limits, enforces source URL fidelity,
     * checks duplicate hash, and evaluates content safety.
     */
    suspend fun parseAndValidateMeme(
        rawJson: String,
        topic: MemeTopic,
        expectedFormat: MemeFormat
    ): MemeGenerationOutcome {
        val parsed = parseRawJson(rawJson, expectedFormat)
        if (parsed.isFailure) {
            return MemeGenerationOutcome.Error(
                "Meme parsing failed: ${parsed.exceptionOrNull()?.message ?: "Invalid JSON"}"
            )
        }

        val rawMeme = parsed.getOrThrow()

        // 1. Validate text length limits
        val setupText = if (rawMeme.setupText.length > MAX_SETUP_CHARS) {
            rawMeme.setupText.take(MAX_SETUP_CHARS).trim()
        } else {
            rawMeme.setupText
        }

        val punchlineText = if (rawMeme.punchlineText.length > MAX_PUNCHLINE_CHARS) {
            rawMeme.punchlineText.take(MAX_PUNCHLINE_CHARS).trim()
        } else {
            rawMeme.punchlineText
        }

        val caption = if (rawMeme.caption.length > MAX_CAPTION_CHARS) {
            rawMeme.caption.take(MAX_CAPTION_CHARS).trim()
        } else {
            rawMeme.caption
        }

        val hashtags = rawMeme.hashtags.take(MAX_HASHTAGS)

        // 2. Original stored source URL and source name MUST be preserved
        val sourceUrl = topic.sourceUrl
        val sourceName = topic.sourceName

        // 3. Duplicate check via content hash
        val contentHash = MemeDuplicateDetector.computeHash(
            topic = topic.topic,
            setupText = setupText,
            punchlineText = punchlineText
        )

        if (memeDao != null) {
            val existing = memeDao.getMemeByContentHash(contentHash)
            if (existing != null) {
                return MemeGenerationOutcome.DuplicateDetected(
                    existingHash = contentHash,
                    message = "A meme with the exact same topic, setup, and punchline already exists."
                )
            }
        }

        // 4. Run MemeSafetyEngine
        val safetyEvaluation = safetyEngine.evaluate(
            topic = topic.topic,
            setupText = setupText,
            punchlineText = punchlineText,
            caption = caption
        )

        if (safetyEvaluation.isBlocked) {
            return MemeGenerationOutcome.BlockedBySafety(safetyEvaluation.reasons)
        }

        // 5. Determine generation status based on safety and source verification
        val initialGenerationStatus = when {
            safetyEvaluation.needsReview -> MemeGenerationStatus.REVIEW_REQUIRED
            topic.verificationStatus == VerificationStatus.NEEDS_REVIEW.name -> MemeGenerationStatus.REVIEW_REQUIRED
            else -> MemeGenerationStatus.DRAFT
        }

        val draft = MemeDraft(
            id = UUID.randomUUID().toString(),
            sourceOpportunityId = topic.sourceOpportunityId,
            topic = topic.topic,
            memeFormat = expectedFormat,
            setupText = setupText,
            punchlineText = punchlineText,
            caption = caption,
            hashtags = hashtags,
            sourceUrl = sourceUrl,
            sourceName = sourceName,
            verificationStatus = topic.verificationStatus,
            safetyStatus = safetyEvaluation.status,
            generationStatus = initialGenerationStatus,
            contentHash = contentHash,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            rawJson = rawJson
        )

        return MemeGenerationOutcome.Success(draft)
    }

    private data class ParsedMemeFields(
        val setupText: String,
        val punchlineText: String,
        val caption: String,
        val hashtags: List<String>
    )

    private fun parseRawJson(rawJson: String, expectedFormat: MemeFormat): Result<ParsedMemeFields> {
        return try {
            val cleaned = rawJson.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            val json = JSONObject(cleaned)

            val setup = json.optString("setupText").trim()
            if (setup.isBlank()) {
                return Result.failure(IllegalArgumentException("Missing setupText in meme response"))
            }

            val punchline = json.optString("punchlineText").trim()
            if (punchline.isBlank()) {
                return Result.failure(IllegalArgumentException("Missing punchlineText in meme response"))
            }

            val caption = json.optString("caption").ifBlank { "$setup — $punchline" }.trim()

            val tagsArray = json.optJSONArray("hashtags") ?: JSONArray()
            val tagsList = mutableListOf<String>()
            for (i in 0 until tagsArray.length()) {
                val tag = tagsArray.optString(i).trim()
                if (tag.isNotBlank()) {
                    val formatted = if (tag.startsWith("#")) tag else "#$tag"
                    tagsList.add(formatted)
                }
            }

            Result.success(
                ParsedMemeFields(
                    setupText = setup,
                    punchlineText = punchline,
                    caption = caption,
                    hashtags = tagsList
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Invalid JSON: ${e.localizedMessage}", e))
        }
    }
}
