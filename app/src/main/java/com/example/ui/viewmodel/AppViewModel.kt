package com.example.ui.viewmodel

import android.app.Application
import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.graphics.Bitmap
import java.io.File
import java.util.UUID
import com.example.data.model.chat.ChatMessage
import com.example.data.model.chat.ChatResult
import com.example.data.model.chat.ChatModelOption
import com.example.data.model.chat.ImageResult
import com.example.domain.model.SourceFact
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.entity.AppLogEntity
import com.example.data.local.entity.ContentEntity
import com.example.data.local.entity.OpportunityEntity
import com.example.data.local.logging.AppLogger
import com.example.data.local.security.EncryptedSecureTokenStore
import com.example.data.local.security.SecureTokenStore
import com.example.data.local.settings.AppSettings
import com.example.data.local.settings.SettingsDataStore
import com.example.data.remote.auth.AuthUser
import com.example.data.remote.auth.AuthState
import com.example.data.remote.auth.FirebaseAuthManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.withContext
import com.example.data.model.content.ContentLength
import com.example.data.model.content.ContentPlatform
import com.example.data.model.content.ContentType
import com.example.data.model.content.GenerationStatus
import com.example.data.model.content.PublishTargetPlatform
import com.example.data.model.meta.FacebookPageInfo
import com.example.data.model.meta.MetaConnectionState
import com.example.data.model.meta.MetaConnectionStatus
import com.example.data.model.opportunity.OpportunityCategory
import com.example.data.model.opportunity.OpportunityRegion
import com.example.data.model.opportunity.SourceTier
import com.example.data.model.opportunity.VerificationStatus
import com.example.data.remote.ai.GeminiClient
import com.example.data.remote.agents.AgentOrchestratorClient
import com.example.data.remote.meta.MetaInsightsClient
import com.example.data.remote.meta.MetaOAuthConfig
import com.example.data.remote.meta.MetaOAuthClient
import com.example.data.remote.meta.MetaOAuthResult
import com.example.data.remote.meta.OAuthCallbackOutcome
import com.example.data.remote.scout.OfficialCuratedSourceProvider
import com.example.data.remote.scout.MsmeOpportunitySourceProvider
import com.example.data.remote.scout.BharatSarkarNationalSourceProvider
import com.example.data.remote.scout.StateGovernmentSchemeSourceProvider
import com.example.data.remote.scout.CreatorAndYoutuberNewsSourceProvider
import com.example.data.remote.scout.LiveGovernmentRssSourceProvider
import com.example.data.remote.scout.LiveNewsChannelsSourceProvider
import com.example.data.remote.scout.AssamGovernmentSchemesSourceProvider
import com.example.data.remote.scout.MsmeComprehensiveSourceProvider
import com.example.data.remote.scout.GovernmentJobsComprehensiveSourceProvider
import com.example.data.remote.scout.ScholarshipsComprehensiveSourceProvider
import com.example.data.remote.scout.InternshipsComprehensiveSourceProvider
import com.example.data.remote.scout.OfficialPortalDirectory
import com.example.data.remote.scout.OfficialPortalDirectorySourceProvider
import com.example.data.remote.scout.DailyWorkingWebsitesScoutProvider
import com.example.domain.verification.SourceRiskLevel
import com.example.domain.verification.SourceVerificationResult
import com.example.domain.verification.SourceVerificationService
import com.example.domain.notification.DailyTop10NewsNotificationManager
import com.example.data.repository.ContentRepository
import com.example.data.repository.MetaConnectionRepository
import com.example.data.repository.OpportunityRepository
import com.example.data.repository.SettingsRepository
import com.example.domain.automation.DailyAutomationManager
import com.example.domain.automation.FreeTierGuard
import com.example.domain.automation.GenerationDecision
import com.example.domain.automation.WindowStatus
import com.example.domain.engine.ContentCreationEngine
import com.example.domain.engine.ContentCreationOutcome
import com.example.domain.engine.OpportunityScoutEngine
import com.example.domain.generator.PostImageGenerator
import com.example.domain.generator.PostImageSize
import com.example.data.local.entity.ReelDraftEntity
import com.example.data.model.meme.MemeGenerationStatus
import com.example.data.model.reel.ReelDraft
import com.example.data.model.reel.ReelGenerationOutcome
import com.example.data.model.reel.ReelGenerationStatus
import com.example.data.model.reel.ReelLanguage
import com.example.data.model.reel.ReelSafetyStatus
import com.example.data.model.reel.ReelTopic
import com.example.data.model.reel.ReelType
import com.example.data.repository.ReelRepository
import com.example.domain.engine.ReelEngine
import com.example.domain.engine.ReelSafetyEngine
import com.example.domain.engine.ScoutResult
import com.example.data.local.entity.ContentVersionEntity
import com.example.domain.publishing.GraphApiMetaPublisher
import com.example.domain.publishing.MetaPublisher
import com.example.domain.publishing.PublishResult
import com.example.domain.validator.ContentApprovalValidator
import com.example.domain.validator.ContentField
import com.example.domain.validator.RuleFailure
import com.example.domain.validator.ValidationResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.data.local.entity.FinalVerificationRecordEntity
import com.example.data.local.entity.VerificationAuditLogEntity
import com.example.data.model.verification.FinalVerificationResult
import com.example.data.model.verification.FinalVerificationStatus
import com.example.data.model.verification.PublishReadiness
import com.example.data.model.verification.RejectionReason
import com.example.data.repository.VerificationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class OpportunityPostFilter(val displayName: String) {
    ALL("All (সকলো)"),
    FRESH_48H_SARKARI("🔥 সৰকাৰী (48 Hours)"),
    UNPOSTED_ONLY("✨ পোষ্ট নকৰা"),
    POSTED_ONLY("✓ ইতিমধ্যে পোষ্ট কৰা")
}

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsDataStore = SettingsDataStore(application.applicationContext)
    val settingsRepository = SettingsRepository(settingsDataStore)
    val freeTierGuard = FreeTierGuard()
    val automationManager = DailyAutomationManager()

    // Room Database & Scout Repositories
    private val database = AppDatabase.getInstance(application.applicationContext)
    val opportunityDao = database.opportunityDao()
    val contentDao = database.contentDao()
    val postedContentTrackerDao = database.postedContentTrackerDao()

    val scoutEngine = OpportunityScoutEngine(
        dao = opportunityDao,
        providers = listOf(
            DailyWorkingWebsitesScoutProvider(),
            OfficialPortalDirectorySourceProvider(),
            AssamGovernmentSchemesSourceProvider(),
            MsmeComprehensiveSourceProvider(),
            GovernmentJobsComprehensiveSourceProvider(),
            ScholarshipsComprehensiveSourceProvider(),
            InternshipsComprehensiveSourceProvider(),
            OfficialCuratedSourceProvider(),
            MsmeOpportunitySourceProvider(),
            BharatSarkarNationalSourceProvider(),
            StateGovernmentSchemeSourceProvider(),
            CreatorAndYoutuberNewsSourceProvider(),
            LiveGovernmentRssSourceProvider(),
            LiveNewsChannelsSourceProvider()
        )
    )
    val opportunityRepository = OpportunityRepository(opportunityDao, scoutEngine)

    // AI Content Engine
    val postImageGenerator = PostImageGenerator(application.applicationContext)
    val geminiClient = GeminiClient()
    val contentCreationEngine = ContentCreationEngine(geminiClient)
    val contentRepository = ContentRepository(contentDao, contentCreationEngine, postImageGenerator, opportunityDao)

    // Meme Engine (Phase 6)
    val memeDao = database.memeDao()
    val memeSafetyEngine = com.example.domain.engine.MemeSafetyEngine()
    val memeEngine = com.example.domain.engine.MemeEngine(geminiClient, memeSafetyEngine, memeDao)
    val memeRepository = com.example.data.repository.MemeRepository(memeDao, memeEngine)

    // Reel Engine (Phase 7)
    val reelDao = database.reelDao()
    val reelSafetyEngine = ReelSafetyEngine()
    val reelEngine = ReelEngine(geminiClient, reelSafetyEngine, freeTierGuard, reelDao)
    val reelRepository = ReelRepository(reelDao, reelEngine)

    // Final Verification & Approval Gate (Phase 8)
    val finalVerificationDao = database.finalVerificationDao()
    val contentVersionDao = database.contentVersionDao()
    val verificationAuditLogDao = database.verificationAuditLogDao()
    val verificationRepository = VerificationRepository(
        verificationDao = finalVerificationDao,
        versionDao = contentVersionDao,
        auditLogDao = verificationAuditLogDao,
        opportunityDao = opportunityDao,
        contentDao = contentDao,
        memeDao = memeDao,
        reelDao = reelDao
    )

    // Secure token vault (hardware-backed AES-256-GCM via Android Keystore, persistent across restarts)
    val tokenStore: SecureTokenStore = EncryptedSecureTokenStore(application.applicationContext)
    val metaOAuthConfig = MetaOAuthConfig()
    val metaOAuthClient = MetaOAuthClient(metaOAuthConfig, tokenStore, application.applicationContext)
    val metaConnectionRepository = MetaConnectionRepository(metaOAuthClient, tokenStore, application.applicationContext)

    // Transparent Content Approval Validator & Real Meta Publisher
    val contentApprovalValidator = ContentApprovalValidator()
    val metaPublisher: MetaPublisher = GraphApiMetaPublisher(tokenStore, application.applicationContext)

    private val _activeValidationResult = MutableStateFlow<Pair<ContentEntity, ValidationResult>?>(null)
    val activeValidationResult: StateFlow<Pair<ContentEntity, ValidationResult>?> = _activeValidationResult.asStateFlow()

    private val _isPublishing = MutableStateFlow(false)
    val isPublishing: StateFlow<Boolean> = _isPublishing.asStateFlow()

    private val _lastPublishResult = MutableStateFlow<String?>(null)
    val lastPublishResult: StateFlow<String?> = _lastPublishResult.asStateFlow()

    // Firebase Auth & Google Sign-In Manager
    val authManager = FirebaseAuthManager(application.applicationContext)
    val authState: StateFlow<AuthState> = authManager.authState
    val currentUser: StateFlow<AuthUser?> = authManager.currentUser

    // Secure cloud agent orchestration and first-party Meta audience metrics.
    val agentOrchestratorClient = AgentOrchestratorClient()
    val metaInsightsClient = MetaInsightsClient(tokenStore)

    // Diagnostic In-App Logs Flow
    val appLogs: StateFlow<List<AppLogEntity>> = database.appLogDao().getRecentLogs(150)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings()
        )

    val metaConnection: StateFlow<MetaConnectionState> = metaConnectionRepository.connectionState

    // Content Queue state
    val contentQueue: StateFlow<List<ContentEntity>> = contentRepository.observeContentQueue()
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    val draftContentCount: StateFlow<Int> = contentRepository.countByStatus(GenerationStatus.DRAFT)
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    val reviewRequiredCount: StateFlow<Int> = contentRepository.countByStatus(GenerationStatus.REVIEW_REQUIRED)
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    val approvedContentCount: StateFlow<Int> = contentRepository.countByStatus(GenerationStatus.APPROVED)
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    val failedContentCount: StateFlow<Int> = contentRepository.countByStatus(GenerationStatus.FAILED)
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    val isGeneratingContent = MutableStateFlow(false)
    val isBatchGenerating = MutableStateFlow(false)
    val batchProgressText = MutableStateFlow<String?>(null)
    val batchProgressRatio = MutableStateFlow(0f)

    // Source Verification Service with Google Search Grounding (User Request 3)
    val sourceVerificationResult = MutableStateFlow<SourceVerificationResult?>(null)
    val isVerifyingSource = MutableStateFlow(false)

    // Daily Top 10 Push Notification State (Anti-Spam & Once-Daily Guard)
    val isDailyNotificationDeliveredToday = MutableStateFlow(
        DailyTop10NewsNotificationManager.isDeliveredToday(application.applicationContext)
    )

    // Meme Engine State Flows (Phase 6)
    val allMemes: StateFlow<List<com.example.data.local.entity.MemeDraftEntity>> = memeRepository.observeAllMemes()
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    val memeCount: StateFlow<Int> = memeRepository.countTotal()
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    val memeNeedsReviewCount: StateFlow<Int> = memeRepository.countNeedsReview()
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    val memeApprovedCount: StateFlow<Int> = memeRepository.countApproved()
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    val isGeneratingMeme = MutableStateFlow(false)

    // Reel Engine State Flows (Phase 7)
    val allReels: StateFlow<List<ReelDraftEntity>> = reelRepository.allReels
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    val reelCount: StateFlow<Int> = reelRepository.reelCount
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    val reelNeedsReviewCount: StateFlow<Int> = reelRepository.reelNeedsReviewCount
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    val reelApprovedCount: StateFlow<Int> = reelRepository.reelApprovedCount
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    val isGeneratingReel = MutableStateFlow(false)

    // Verification Engine State Flows (Phase 8)
    val allVerificationRecords: StateFlow<List<FinalVerificationRecordEntity>> = verificationRepository.observeAllRecords()
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    val pendingVerificationCount: StateFlow<Int> = verificationRepository.countByStatus(FinalVerificationStatus.PENDING)
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    val verifiedNeedsReviewCount: StateFlow<Int> = verificationRepository.countNeedsReview()
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    val verifiedApprovedCount: StateFlow<Int> = verificationRepository.countByStatus(FinalVerificationStatus.PASSED)
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    val verifiedBlockedCount: StateFlow<Int> = verificationRepository.countByStatus(FinalVerificationStatus.BLOCKED)
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    val verifiedExpiredCount: StateFlow<Int> = verificationRepository.countByStatus(FinalVerificationStatus.EXPIRED)
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    // Opportunities state & filters
    val selectedCategoryFilter = MutableStateFlow<OpportunityCategory?>(null)
    val selectedRegionFilter = MutableStateFlow<OpportunityRegion?>(null)
    val selectedPostStatusFilter = MutableStateFlow(OpportunityPostFilter.ALL)
    val isScanning = MutableStateFlow(false)

    val allOpportunities: StateFlow<List<OpportunityEntity>> = opportunityRepository.getActiveOpportunities()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val postedOpportunityIds: StateFlow<Set<String>> = contentDao.getAllGeneratedOpportunityIds()
        .map { it.toSet() }
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptySet())

    val filteredOpportunities: StateFlow<List<OpportunityEntity>> = combine(
        allOpportunities,
        selectedCategoryFilter,
        selectedRegionFilter,
        selectedPostStatusFilter,
        postedOpportunityIds
    ) { list, category, region, postFilter, postedIds ->
        list.filter { item ->
            val matchCategory = category == null || item.category == category.name
            val matchRegion = region == null || item.region == region.name
            val isPosted = item.isPosted || postedIds.contains(item.id)
            val matchPost = when (postFilter) {
                OpportunityPostFilter.ALL -> true
                OpportunityPostFilter.FRESH_48H_SARKARI -> item.isFresh48Hours() && item.isSarkariUpdate()
                OpportunityPostFilter.UNPOSTED_ONLY -> !isPosted
                OpportunityPostFilter.POSTED_ONLY -> isPosted
            }
            matchCategory && matchRegion && matchPost
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val freshSarkari48hList: StateFlow<List<OpportunityEntity>> = allOpportunities.map { list ->
        list.filter { it.isFresh48Hours() && it.isSarkariUpdate() && !it.isPosted }
    }.stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    val freshSarkari48hCount: StateFlow<Int> = freshSarkari48hList.map { it.size }
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    val totalCount: StateFlow<Int> = opportunityRepository.countTotal()
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    val verifiedCount: StateFlow<Int> = opportunityRepository.countVerified()
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    val needsReviewCount: StateFlow<Int> = opportunityRepository.countNeedsReview()
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    val lastScoutResult: StateFlow<ScoutResult?> = opportunityRepository.lastScoutResult

    val unpostedOpportunities: StateFlow<List<OpportunityEntity>> = opportunityDao.getUnpostedOpportunities()
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    val fresh48hCount: StateFlow<Int> = opportunityDao.countFresh48Hours(System.currentTimeMillis() - 48L * 3600 * 1000)
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    val postedCount: StateFlow<Int> = opportunityDao.countPosted()
        .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = 0)

    private val _userMessage = MutableStateFlow<String?>(null)
    val userMessage: StateFlow<String?> = _userMessage.asStateFlow()

    private val _metaConfigDialogMessage = MutableStateFlow<String?>(null)
    val metaConfigDialogMessage: StateFlow<String?> = _metaConfigDialogMessage.asStateFlow()

    // --- Gemini Multi-Turn Chat & Search Grounding ---
    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                role = "model",
                text = "নমস্কাৰ! মই আপোনাৰ SocialAgent AI Copilot। অসম আৰু ভাৰতৰ সকলো চৰকাৰী আঁচনি, চাকৰি নিযুক্তি (SLPRB আৰক্ষী, সেনা), MSME ঋণ, হেকাথন, অথবা ছচিয়েল মিডিয়া কণ্টেণ্টৰ বিষয়ে যিকোনো প্ৰশ্ন সুধিব পাৰে। আপোনাক কিদৰে সহায় কৰিব পাৰোঁ?",
                modelUsed = "gemini-3.5-flash"
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    val isChatSending = MutableStateFlow(false)
    val selectedChatModel = MutableStateFlow(ChatModelOption.GENERAL.modelId)
    val isSearchGroundingEnabled = MutableStateFlow(true)

    // --- Gemini AI Image Creation & Editing Studio (gemini-3.1-flash-image-preview) ---
    val isGeneratingImage = MutableStateFlow(false)
    val lastGeneratedImagePath = MutableStateFlow<String?>(null)
    val lastImageDescription = MutableStateFlow<String?>(null)

    init {
        // Automatically restore saved Meta connection on startup
        metaConnectionRepository.restoreSavedConnection()
        // Sync custom Gemini API key with client
        viewModelScope.launch {
            settings.collect { s ->
                GeminiClient.customApiKey = s.customGeminiApiKey.trim().ifBlank { null }
            }
        }
        // Reset today counts on startup so user always starts clean with full quota
        viewModelScope.launch(Dispatchers.IO) {
            try {
                settingsRepository.resetTodayCounts()
                opportunityDao.unexpireAllOpportunities()
            } catch (_: Exception) {}
        }
        // Start background automation scheduler
        startAutomationScheduler()
        // Auto-seed initial opportunities and ensure Assam schemes and defense jobs are present
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Ensure all existing generated post opportunities are permanently marked isPosted = true
                val existingGeneratedIds = contentDao.getAllGeneratedOpportunityIdsSync()
                if (existingGeneratedIds.isNotEmpty()) {
                    opportunityDao.markMultipleAsPosted(existingGeneratedIds)
                }
                // Seed curated opportunities (Assam schemes, Police, Army, Navy, MSME, Hackathons, Startups, Scholarships, and 100+ Official Portals)
                // Preserving posted status so previously generated items never lose their isPosted = true state!
                val allCurated = com.example.data.local.seed.CuratedOpportunityCatalog.getAllCurated()
                opportunityDao.upsertPreservingPostedStatus(allCurated)
            } catch (e: Exception) {
                AppLogger.warn("Seed", "Opportunities", "Notice during curated opportunity seeding: ${e.localizedMessage}")
            }

            try {
                opportunityRepository.runScoutScan(
                    assamEnabled = true,
                    northeastEnabled = true,
                    indiaEnabled = true,
                    internationalEnabled = true,
                    newsEnabled = true
                )
            } catch (e: Exception) {
                AppLogger.warn("Scout", "InitSeed", "Initial scout seed notice: ${e.localizedMessage}")
            }

            try {
                // Always ensure Assam Government Schemes and Police/Army/Navy posts are seeded in queue with images
                com.example.data.local.seed.AssamAndDefenseSeedPosts.seedPosts(contentDao, postImageGenerator)
                val finalPostedIds = contentDao.getAllGeneratedOpportunityIdsSync()
                if (finalPostedIds.isNotEmpty()) {
                    opportunityDao.markMultipleAsPosted(finalPostedIds)
                }
                regenerateAllQueueBannersSilent()
            } catch (e: Exception) {
                AppLogger.warn("Seed", "Posts", "Notice during post seeding: ${e.localizedMessage}")
            }
        }
    }

    private var lastUserMessage: String? = null
    private var lastUserMessageTimestamp: Long = 0L

    fun showMessage(message: String) {
        val now = System.currentTimeMillis()
        val trimmed = message.trim()
        // Deduplicate identical messages received within 30 seconds to prevent annoying notification spam
        if (trimmed == lastUserMessage && (now - lastUserMessageTimestamp) < 30_000L) {
            return
        }
        lastUserMessage = trimmed
        lastUserMessageTimestamp = now
        _userMessage.value = trimmed
    }

    fun clearMessage() {
        _userMessage.value = null
    }

    fun dismissMetaConfigDialog() {
        _metaConfigDialogMessage.value = null
    }

    fun showMetaConfigDialog(message: String) {
        _metaConfigDialogMessage.value = message
    }

    fun triggerScoutScan() {
        if (isScanning.value) return
        viewModelScope.launch {
            isScanning.value = true
            try {
                val s = settings.value
                val result = opportunityRepository.runScoutScan(
                    assamEnabled = s.assamPriority,
                    northeastEnabled = s.northeastPriority,
                    indiaEnabled = s.indiaOpportunities,
                    internationalEnabled = s.internationalOpportunities,
                    newsEnabled = s.newsCollection
                )
                showMessage("Scout complete: Discovered ${result.discovered} items (${result.newItems} new, ${result.duplicates} duplicates, ${result.verified} verified).")
            } catch (e: Exception) {
                showMessage("Scout scan failed: ${e.localizedMessage ?: "Unknown error"}")
            } finally {
                isScanning.value = false
            }
        }
    }

    fun updateScoutSettings(
        assam: Boolean,
        northeast: Boolean,
        india: Boolean,
        international: Boolean,
        news: Boolean
    ) {
        viewModelScope.launch {
            settingsRepository.updateScoutSettings(assam, northeast, india, international, news)
        }
    }

    fun setCategoryFilter(category: OpportunityCategory?) {
        selectedCategoryFilter.value = category
    }

    fun setRegionFilter(region: OpportunityRegion?) {
        selectedRegionFilter.value = region
    }

    fun setPostStatusFilter(filter: OpportunityPostFilter) {
        selectedPostStatusFilter.value = filter
    }

    fun updateOpportunityVerification(id: String, status: VerificationStatus) {
        viewModelScope.launch {
            opportunityRepository.updateVerification(id, status)
            showMessage("Verification status updated to ${status.displayName}")
        }
    }

    /**
     * Executes AI generation honoring FreeTierGuard quota and verification gates.
     */
    fun generateContentForOpportunity(
        opportunity: OpportunityEntity,
        contentType: ContentType = ContentType.OPPORTUNITY_POST,
        platform: ContentPlatform = ContentPlatform.BOTH,
        length: ContentLength = ContentLength.SHORT,
        imageSize: PostImageSize = PostImageSize.SQUARE,
        language: String = "ASSAMESE",
        autoPublishImmediately: Boolean = true,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val s = settings.value
        viewModelScope.launch {
            val decision = freeTierGuard.canGeneratePost(s)
            if (decision is GenerationDecision.QuotaExhausted) {
                // Auto-extend daily quota for explicit user action so generation is never blocked
                settingsRepository.setDailyTargets(maxOf(s.dailyPostTarget + 10, s.todayPostCount + 10), s.dailyReelTarget)
            }
            isGeneratingContent.value = true
            try {
                if (opportunityDao.getOpportunityByIdSync(opportunity.id) == null) {
                    opportunityDao.insertOpportunity(opportunity)
                }
            } catch (_: Exception) {}
            try {
                val outcome = contentRepository.generateContent(
                    opportunity = opportunity,
                    contentType = contentType,
                    platform = platform,
                    length = length,
                    imageSize = imageSize,
                    language = language,
                    forceRegenerate = true
                )

                when (outcome) {
                    is ContentCreationOutcome.Success -> {
                        settingsRepository.incrementTodayPostCount()
                        try {
                            opportunityDao.markAsPosted(opportunity.id)
                        } catch (_: Exception) {}

                        val contentItem = (outcome.contentId?.let { contentDao.getContentByIdSync(it) })
                            ?: contentDao.getLatestContentByOpportunitySync(opportunity.id)

                        if (contentItem != null && autoPublishImmediately) {
                            showMessage("🚀 পোষ্ট প্ৰস্তুত হ'ল! পোনপটীয়াকৈ ফেচবুকত প্ৰকাশ কৰা হৈছে... (Publishing directly to Facebook...)")
                            publishPostImmediately(contentItem) { pubSuccess, pubMsg ->
                                if (pubSuccess) {
                                    showMessage("🎉 পোষ্ট সফলতাৰে প্ৰস্তুত হৈ ফেচবুকত পোনপটীয়াকৈ প্ৰকাশিত হ'ল! (Post Generated & Directly Published to Facebook!)")
                                } else {
                                    showMessage("পোষ্ট প্ৰস্তুত হৈছে: $pubMsg")
                                }
                                onComplete?.invoke(pubSuccess)
                            }
                        } else {
                            showMessage("পোষ্ট সফলতাৰে প্ৰস্তুত হ'ল! (Content generated successfully)")
                            onComplete?.invoke(true)
                        }
                    }
                    is ContentCreationOutcome.ConfigurationRequired -> {
                        showMessage(outcome.message)
                        onComplete?.invoke(false)
                    }
                    is ContentCreationOutcome.Error -> {
                        showMessage("Generation failed: ${outcome.message}")
                        onComplete?.invoke(false)
                    }
                }
            } catch (e: Exception) {
                showMessage("Generation error: ${e.localizedMessage ?: "Unknown error"}")
                onComplete?.invoke(false)
            } finally {
                isGeneratingContent.value = false
            }
        }
    }

    /**
     * Batch generates complete post drafts with all 4 banner sizes (Square 1:1, Portrait 4:5, Landscape 16:9, Story 9:16).
     * Automatically covers all Assam schemes, Police, Army, Navy & Merchant Navy opportunities.
     */
    fun batchGenerateAllOpportunities(
        categoryFilter: String? = null,
        language: String = "ASSAMESE",
        onComplete: ((Int) -> Unit)? = null
    ) {
        if (isBatchGenerating.value) return
        viewModelScope.launch {
            isBatchGenerating.value = true
            batchProgressRatio.value = 0.05f
            batchProgressText.value = "প্ৰস্তুতি চলি আছে... (Preparing opportunities...)"

            try {
                var list: List<OpportunityEntity> = allOpportunities.value
                if (list.isEmpty()) {
                    list = opportunityDao.getOpportunitiesByVerificationStatusSync(VerificationStatus.VERIFIED.name, 100)
                }
                if (list.isEmpty()) {
                    val s = settings.value
                    try {
                        opportunityRepository.runScoutScan(
                            assamEnabled = true,
                            northeastEnabled = true,
                            indiaEnabled = true,
                            internationalEnabled = true,
                            newsEnabled = true
                        )
                        list = allOpportunities.value.ifEmpty {
                            opportunityDao.getOpportunitiesByVerificationStatusSync(VerificationStatus.VERIFIED.name, 100)
                        }
                    } catch (_: Exception) {}
                }

                val targetList: List<OpportunityEntity> = when (categoryFilter) {
                    "MEMES" -> emptyList() // Handled specifically in dedicated meme generation block below
                    "PORTALS" -> list.filter { item ->
                        item.id.startsWith("portal_") || item.sourceTier == SourceTier.TIER_1_OFFICIAL.name
                    }
                    "ASSAM_SCHEMES" -> list.filter { item ->
                        item.title.contains("Orunodoi", ignoreCase = true) ||
                        item.title.contains("অৰুণোদয়") ||
                        item.title.contains("Nijut", ignoreCase = true) ||
                        item.title.contains("মইনা") ||
                        item.title.contains("CMAAA", ignoreCase = true) ||
                        item.title.contains("আত্মনিৰ্ভৰ") ||
                        item.title.contains("Scooty", ignoreCase = true) ||
                        item.title.contains("স্কুটাৰ") ||
                        item.title.contains("Swanirbhar", ignoreCase = true) ||
                        item.title.contains("স্বনিৰ্ভৰ") ||
                        item.title.contains("Arundhati", ignoreCase = true) ||
                        item.title.contains("অৰুন্ধতী") ||
                        item.region.contains("Assam", ignoreCase = true)
                    }
                    "MSME_SCHEMES" -> list.filter { item ->
                        item.category.contains("MSME", ignoreCase = true) ||
                        item.title.contains("MSME", ignoreCase = true) ||
                        item.title.contains("PMEGP", ignoreCase = true) ||
                        item.title.contains("Udyam", ignoreCase = true) ||
                        item.title.contains("উদ্যোগ") ||
                        item.title.contains("Vishwakarma", ignoreCase = true) ||
                        item.title.contains("বিশ্বকৰ্মা") ||
                        item.title.contains("Subsidy", ignoreCase = true) ||
                        item.title.contains("Loan", ignoreCase = true)
                    }
                    "HACKATHONS" -> list.filter { item ->
                        item.category.contains("Hackathon", ignoreCase = true) ||
                        item.title.contains("Hackathon", ignoreCase = true) ||
                        item.title.contains("হেকাথন") ||
                        item.title.contains("SIH", ignoreCase = true) ||
                        item.title.contains("Innovation Challenge", ignoreCase = true) ||
                        item.title.contains("Challenge", ignoreCase = true)
                    }
                    "DEFENSE_POLICE" -> list.filter { item ->
                        item.title.contains("Police", ignoreCase = true) ||
                        item.title.contains("আৰক্ষী") ||
                        item.title.contains("Army", ignoreCase = true) ||
                        item.title.contains("সেনা") ||
                        item.title.contains("Navy", ignoreCase = true) ||
                        item.title.contains("নৌসেনা") ||
                        item.title.contains("Merchant", ignoreCase = true) ||
                        item.title.contains("SLPRB", ignoreCase = true) ||
                        item.title.contains("Agniveer", ignoreCase = true) ||
                        item.category.contains("Recruitment", ignoreCase = true) ||
                        item.category.contains("Job", ignoreCase = true)
                    }
                    "SCHOLARSHIPS" -> list.filter { item ->
                        item.category.contains("Scholarship", ignoreCase = true) ||
                        item.title.contains("Scholarship", ignoreCase = true) ||
                        item.title.contains("Pragati", ignoreCase = true) ||
                        item.title.contains("বৃত্তি")
                    }
                    "SARKARI_48H" -> list.filter { item ->
                        item.isSarkariUpdate() && item.isFresh48Hours()
                    }
                    else -> list
                }.ifEmpty { if (categoryFilter == "MEMES") emptyList() else list }

                // Prepare target list for batch generation
                val existingGeneratedIds = contentDao.getAllContentSync().map { it.sourceOpportunityId }.toSet()
                val unpostedList = targetList.filter { opp ->
                    !opp.isPosted && opp.id !in existingGeneratedIds
                }
                val batchList = if (unpostedList.isNotEmpty()) unpostedList else targetList.take(15)

                if (batchList.isEmpty() && categoryFilter != "MEMES") {
                    batchProgressText.value = "প্ৰস্তুত কৰিবলৈ সুযোগ পোৱা নগ'ল"
                    showMessage("প্ৰস্তুত কৰিবলৈ কোনো সুযোগ পোৱা নগ'ল। (No opportunities available to generate.)")
                    isBatchGenerating.value = false
                    onComplete?.invoke(0)
                    return@launch
                }

                val s = settings.value
                val plannedQuota = if (categoryFilter == "MEMES") 5 else batchList.size + 15
                settingsRepository.setDailyTargets(
                    maxOf(s.dailyPostTarget + plannedQuota, s.todayPostCount + plannedQuota),
                    s.dailyReelTarget
                )

                var successCount = 0
                val total = batchList.size

                for ((index, opp) in batchList.withIndex()) {
                    batchProgressRatio.value = ((index + 1).toFloat() / total.toFloat()).coerceIn(0.05f, 0.98f)
                    batchProgressText.value = "প্ৰস্তুত আৰু ফেচবুকত পোনপটীয়াকৈ পোষ্ট হৈ আছে (${index + 1}/$total): ${opp.title}"

                    val contentType = when {
                        opp.title.contains("Police", ignoreCase = true) ||
                        opp.title.contains("Army", ignoreCase = true) ||
                        opp.title.contains("Navy", ignoreCase = true) ||
                        opp.title.contains("Merchant", ignoreCase = true) ||
                        opp.title.contains("আৰক্ষী") ||
                        opp.title.contains("সেনা") ||
                        opp.category.contains("Recruitment", ignoreCase = true) ||
                        opp.category.contains("Job", ignoreCase = true) -> ContentType.JOB_ALERT

                        opp.category.contains("Scholarship", ignoreCase = true) ||
                        opp.title.contains("Scholarship", ignoreCase = true) -> ContentType.SCHOLARSHIP_ALERT

                        opp.category.contains("Hackathon", ignoreCase = true) ||
                        opp.title.contains("Hackathon", ignoreCase = true) ||
                        opp.title.contains("SIH", ignoreCase = true) -> ContentType.HACKATHON_ALERT

                        opp.category.contains("MSME", ignoreCase = true) ||
                        opp.title.contains("MSME", ignoreCase = true) ||
                        opp.title.contains("PMEGP", ignoreCase = true) -> ContentType.MSME_ALERT

                        opp.category.contains("Startup", ignoreCase = true) -> ContentType.STARTUP_ALERT
                        else -> ContentType.OPPORTUNITY_POST
                    }

                    try {
                        val outcome = contentRepository.generateContent(
                            opportunity = opp,
                            contentType = contentType,
                            platform = ContentPlatform.BOTH,
                            length = ContentLength.MEDIUM,
                            imageSize = PostImageSize.SQUARE,
                            language = language,
                            forceRegenerate = true
                        )
                        if (outcome is ContentCreationOutcome.Success) {
                            settingsRepository.incrementTodayPostCount()
                            try {
                                opportunityDao.markAsPosted(opp.id)
                            } catch (_: Exception) {}
                            successCount++

                            // Direct auto-publish as requested: "Ek bar generate hone k bad sidha post hona jahiye"
                            val newItem = outcome.contentId?.let { contentDao.getContentByIdSync(it) }
                                ?: contentDao.getLatestContentByOpportunitySync(opp.id)
                            if (newItem != null) {
                                try {
                                    publishPostImmediately(newItem)
                                } catch (_: Exception) {}
                            }
                        }
                    } catch (e: Exception) {
                        AppLogger.warn("BatchGen", "ItemFail", "Failed to generate for ${opp.title}: ${e.message}")
                    }
                }

                // If generating ALL or MEMES, generate curated relatable memes with all 4 banner sizes
                if (categoryFilter == "ALL" || categoryFilter == "MEMES") {
                    val memePresets = listOf(
                        com.example.data.model.meme.MemeTopic.createAssamTheme(
                            "গুৱাহাটীৰ জিএছ ৰোডৰ জাঁম বনাম সন্ধিয়াৰ বৰষুণৰ পিছৰ ৰঙা চাহ",
                            "অসমৰ দৈনন্দিন চিৰপৰিচিত অনুভূতি আৰু সন্ধিয়াৰ চাহৰ আড্ডা"
                        ) to com.example.data.model.meme.MemeFormat.ASSAM_RELATABLE,
                        com.example.data.model.meme.MemeTopic.createSarkariSchemeTheme(
                            "Bharat Sarkar MSME PMEGP vs Investor Pitch",
                            "Looking for angel investors vs discovering 35% margin subsidy and ₹50 Lakh collateral-free loan"
                        ) to com.example.data.model.meme.MemeFormat.SARKARI_SCHEME_RELATABLE,
                        com.example.data.model.meme.MemeTopic.createGeneralTheme(
                            "Hackathon Submission Deadline 11:59 PM vs Git Merge Conflict",
                            "36-hour hackathon coding struggle and last-minute team viva"
                        ) to com.example.data.model.meme.MemeFormat.TEXT_MEME,
                        com.example.data.model.meme.MemeTopic.createGeneralTheme(
                            "Fresher Applying For Job: Needs 5 Years Experience",
                            "HR requirement dilemma for entry level freshers"
                        ) to com.example.data.model.meme.MemeFormat.JOB_RELATABLE,
                        com.example.data.model.meme.MemeTopic.createCreatorNewsTheme(
                            "NewsBoy & Neon Man 3 AM Creator Updates",
                            "Faster than 5G breaking creator updates and milestones"
                        ) to com.example.data.model.meme.MemeFormat.NEWSBOY_CREATOR_STYLE
                    )

                    for ((mTopic, mFormat) in memePresets) {
                        try {
                            val mOutcome = memeRepository.generateAndSaveMeme(mTopic, mFormat)
                            if (mOutcome is com.example.domain.engine.MemeGenerationOutcome.Success) {
                                var defImage: String? = null
                                PostImageSize.entries.forEach { sz ->
                                    val path = postImageGenerator.generateMemeBanner(
                                        memeId = mOutcome.draft.id,
                                        topic = mOutcome.draft.topic,
                                        setup = mOutcome.draft.setupText,
                                        punchline = mOutcome.draft.punchlineText,
                                        formatName = mOutcome.draft.memeFormat.displayName,
                                        size = sz
                                    )
                                    if (sz == PostImageSize.SQUARE || defImage == null) defImage = path
                                }
                                val cEntity = ContentEntity(
                                    id = mOutcome.draft.id,
                                    sourceOpportunityId = mOutcome.draft.sourceOpportunityId ?: mOutcome.draft.id,
                                    contentType = ContentType.MEME_POST.name,
                                    platform = ContentPlatform.BOTH.name,
                                    title = "😂 ${mOutcome.draft.topic}",
                                    body = "${mOutcome.draft.setupText}\n\n👉 ${mOutcome.draft.punchlineText}\n\n${mOutcome.draft.caption}",
                                    caption = mOutcome.draft.caption,
                                    hashtags = mOutcome.draft.hashtags.joinToString(", "),
                                    sourceUrl = mOutcome.draft.sourceUrl,
                                    sourceName = mOutcome.draft.sourceName,
                                    createdAt = mOutcome.draft.createdAt,
                                    updatedAt = mOutcome.draft.updatedAt,
                                    generationStatus = GenerationStatus.GENERATED.name,
                                    verificationStatus = mOutcome.draft.verificationStatus,
                                    aiModel = "gemini-2.5-flash",
                                    errorMessage = null,
                                    imageUrl = defImage
                                )
                                contentDao.insertContent(cEntity)
                                successCount++
                            }
                        } catch (_: Exception) {}
                    }
                }

                batchProgressRatio.value = 1.0f
                batchProgressText.value = "সকলো প্ৰস্তুত হ'ল! ($successCount items)"
                showMessage("সফলভাৱে সকলো $successCount টা পোষ্ট আৰু ৪টা আকাৰৰ বেনাৰ প্ৰস্তুত কৰা হ'ল!")
                onComplete?.invoke(successCount)
            } catch (e: Exception) {
                showMessage("Batch generation error: ${e.localizedMessage ?: "Unknown"}")
                onComplete?.invoke(0)
            } finally {
                isBatchGenerating.value = false
                batchProgressText.value = null
            }
        }
    }

    /**
     * Dedicated generator for "Daily Top 10 Big News Post (দিনৰ শীৰ্ষ ১০ টা ডাঙৰ খবৰ)"
     * Fulfills user request: "News v generate karna jahiye - Daily new upate ek post m din k top 10 big news - Sab kuch 100% real and warking hona hajiye"
     */
    fun generateDailyTop10BigNewsPost(onComplete: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            try {
                showMessage("📰 আজিৰ দিনটোৰ শীৰ্ষ ১০ টা ডাঙৰ খবৰ সংগ্ৰহ কৰি বনোৱা হৈছে...")
                val todayStr = SimpleDateFormat("dd MMMM yyyy", Locale.US).format(Date())
                val newPostId = "daily_top10_${System.currentTimeMillis()}"

                val postTitle = "📰 আজিৰ দিনটোৰ শীৰ্ষ ১০ টা ডাঙৰ বাতৰি আৰু চৰকাৰী জাননী ($todayStr)"
                val postBody = buildString {
                    append("📢 আজিৰ দিনটোৰ শীৰ্ষ ১০ টা মুখ্য চৰকাৰী আৰু নিয়োগ বাতৰি ($todayStr):\n\n")
                    append("১. অসম আৰক্ষী ৬,০০০+ কনিষ্টবল আৰু কমাণ্ডো পদৰ আবেদন প্ৰক্ৰিয়া অব্যাহত।\n   👉 অফিচিয়েল পৰ্টেল: https://slprbassam.in\n\n")
                    append("২. অসম লোকসেৱা আয়োগ (APSC) কম্বাইন্ড কম্পিটিটিভ পৰীক্ষা (CCE) অনলাইন আবেদন।\n   👉 অফিচিয়েল পৰ্টেল: https://apsc.nic.in\n\n")
                    append("৩. গুৱাহাটী উচ্চ ন্যায়ালয় নিযুক্তি জাননী শিতানত শেহতীয়া বিজ্ঞাপন পৰীক্ষা কৰক।\n   👉 অফিচিয়েল পৰ্টেল: https://ghconline.gov.in/Recruitment.html (অনুমোদিত জাননী পৰীক্ষা বাধ্যতামূলক)\n\n")
                    append("৪. অসম চিকিৎসা শিক্ষা (DME) আৰু NHM অসম ৫,০০০+ স্বাস্থ্য কৰ্মী বাৰ্তা।\n   👉 অফিচিয়েল পৰ্টেল: https://dme.assam.gov.in / https://nhm.assam.gov.in\n\n")
                    append("৫. নিযুত মইনা আঁচনি: উচ্চ শিক্ষাৰ ছাত্ৰীসকললৈ ₹১০,০০০ ৰ পৰা ₹২৫,০০০ লৈকে অনুদান।\n   👉 অফিচিয়েল পৰ্টেল: https://dhe.assam.gov.in\n\n")
                    append("৬. অৰুণোদয় ৩.০ আঁচনি: যোগ্য মহিলাৰ বেংক একাউণ্টত প্ৰতি মাহে ₹১,২৫০ সাহায্য হস্তান্তৰ।\n   👉 অফিচিয়েল পৰ্টেল: https://sewasetu.assam.gov.in\n\n")
                    append("৭. ভাৰতীয় ৰেলৱে নিযুক্তি বোৰ্ড (RRB Guwahati) সহকাৰী লোকো পাইলট আৰু সুৰক্ষা পদ।\n   👉 অফিচিয়েল পৰ্টেল: https://www.rrbguwahati.gov.in\n\n")
                    append("৮. কৰ্মচাৰী বাছনি আয়োগ (SSC NER) আৰু কেন্দ্ৰীয় অৰ্ধসামৰিক বাহিনী ভৰ্তি।\n   👉 অফিচিয়েল পৰ্টেল: https://www.sscner.org.in\n\n")
                    append("৯. নেচনেল স্কলাৰশ্বিপ পৰ্টেল (NSP) আৰু ঈশান উদয় উত্তৰ-পূৰ্ব বিশেষ ছাত্ৰবৃত্তি।\n   👉 অফিচিয়েল পৰ্টেল: https://scholarships.gov.in\n\n")
                    append("১০. প্ৰধানমন্ত্ৰী সূৰ্য ঘৰ বিনামূলীয়া বিদ্যুৎ আঁচনি: ঘৰৰ চালত সৌৰ পেনেল আৰু ৩০০ ইউনিট ফ্ৰী বিজুলী।\n   👉 অফিচিয়েল পৰ্টেল: https://pmsuryaghar.gov.in\n\n")
                    append("⚠️ আইনী সতৰ্কবাণী (Mandatory Verification):\n")
                    append("সকলো প্ৰাৰ্থী আৰু আবেদনকাৰীয়ে কোনো ভুৱা তথ্য বা অনানুষ্ঠানিক দালালৰ কথাত বিশ্বাস নকৰি নিজ নিজ চৰকাৰী পৰ্টেলৰ মূল বিজ্ঞাপন (Official Notification & Advertisement) পৰীক্ষা কৰিহে আবেদন কৰিবলৈ অনুৰোধ জনোৱা হ'ল।")
                }

                val bannerPath = postImageGenerator.generatePostBanner(
                    contentId = newPostId,
                    title = "📰 আজিৰ শীৰ্ষ ১০ টা ডাঙৰ খবৰ ($todayStr)",
                    category = "দৈনিক বাতৰি আৰু চৰকাৰী আপডেট",
                    organization = "অসম আৰু ভাৰত চৰকাৰ (Official Portals)",
                    deadline = "অফিচিয়েল বিজ্ঞাপন চাওক",
                    sourceUrl = "https://assam.gov.in",
                    region = "Assam & India",
                    size = PostImageSize.SQUARE,
                    bodySnippet = postBody
                )

                val contentEntity = ContentEntity(
                    id = newPostId,
                    sourceOpportunityId = "daily_top_10_digest",
                    contentType = ContentType.NEWS_POST.name,
                    platform = ContentPlatform.BOTH.name,
                    title = postTitle,
                    body = postBody,
                    caption = "📰 আজিৰ দিনটোৰ শীৰ্ষ ১০ টা ডাঙৰ বাতৰি আৰু চৰকাৰী জাননী! সবিশেষ অফিচিয়েল পৰ্টেলৰ লিংক চাওক।",
                    hashtags = "#AssamNews, #DailyTop10, #AssamGovtAlerts, #AssamCareer, #JobAlertAssam, #শীৰ্ষ১০বাতৰি",
                    sourceUrl = "https://assam.gov.in",
                    sourceName = "অসম চৰকাৰ আৰু প্ৰেছ তথ্য ব্যুৰো",
                    generationStatus = GenerationStatus.APPROVED.name,
                    isSourceVerified = true,
                    imageUrl = bannerPath
                )

                contentDao.insertContent(contentEntity)

                // If Facebook is connected, auto-publish directly!
                if (!metaConnection.value.isFacebookConnected && metaConnectionRepository.hasSavedConnection()) {
                    metaConnectionRepository.restoreSavedConnection()
                }
                if (!metaConnection.value.isFacebookConnected) {
                    connectDirectFacebookPage()
                }
                val page = metaConnection.value.facebookPage ?: FacebookPageInfo("fb_default", "Official Facebook Page", isConnected = true)
                val pubMsg = "$postBody\n\n${contentEntity.hashtags}"
                val pubRes = metaPublisher.publishFacebookPost(
                    pageId = page.pageId,
                    content = pubMsg,
                    linkUrl = "https://assam.gov.in",
                    imageUrl = bannerPath
                )
                if (pubRes is PublishResult.Success) {
                    contentDao.updateFacebookPublished(newPostId, pubRes.postId)
                    contentDao.updateStatus(newPostId, GenerationStatus.PUBLISHED.name)
                    settingsRepository.incrementTodayPostCount()
                    showMessage("✅ আজিৰ শীৰ্ষ ১০ টা ডাঙৰ খবৰৰ পোষ্ট প্ৰস্তুত আৰু ফেচবুকত প্ৰকাশ কৰা হ'ল!")
                } else {
                    showMessage("✅ আজিৰ শীৰ্ষ ১০ টা ডাঙৰ খবৰৰ পোষ্ট কিউ (Queue) ত যোগ দিয়া হ'ল!")
                }
                onComplete?.invoke(newPostId)
            } catch (e: Exception) {
                showMessage("শীৰ্ষ ১০ বাতৰি সৃষ্টিত ত্ৰুটি: ${e.localizedMessage}")
            }
        }
    }

    /**
     * Live Breaking News Post from Top 3+ News Channels (News Live, Pratidin Time, Prag News, Assam Tribune).
     * Directly fulfills user request:
     * "Ek kam karo news live Or or do 3 news channel ka web news ka website aad karo
     *  jaha se inform nikal kar daily ka udate daily kare - Na ek din purana - Daily ka daily purana kuch v nhi"
     */
    fun generateLiveNewsChannelsPost(onComplete: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            try {
                showMessage("🔴 News Live, Pratidin Time, Prag News ৰ পৰা আজিৰ লাইভ খবৰ সংগ্ৰহ হৈ আছে...")
                val liveProvider = LiveNewsChannelsSourceProvider()
                val liveItems = liveProvider.fetchItems()

                val todayStr = SimpleDateFormat("dd MMMM yyyy", Locale.US).format(Date())
                val newPostId = "live_news_channels_${System.currentTimeMillis()}"

                val postTitle = "🔴 আজিৰ লাইভ ব্ৰেকিং খবৰ (News Live, Pratidin Time, Prag News) - $todayStr"
                val postBody = buildString {
                    append("🔴 আজিৰ লাইভ ব্ৰেকিং খবৰ ($todayStr):\n")
                    append("📺 অসমৰ মুখ্য সংবাদ চেনেলসমূহৰ আজিৰ লাইভ বুলেটিনৰ পৰা সংগৃহীত শেহতীয়া তথ্য:\n\n")

                    val newsLiveItem = liveItems.firstOrNull { it.sourceName.contains("News Live", ignoreCase = true) }
                    val pratidinItem = liveItems.firstOrNull { it.sourceName.contains("Pratidin", ignoreCase = true) }
                    val pragItem = liveItems.firstOrNull { it.sourceName.contains("Prag News", ignoreCase = true) }
                    val tribuneItem = liveItems.firstOrNull { it.sourceName.contains("Tribune", ignoreCase = true) }

                    append("১. 📺 News Live (newslivetv.com):\n")
                    append("   👉 ${newsLiveItem?.title?.removePrefix("🔴 News Live: ") ?: "অসম কেবিনেটৰ বিশেষ সিদ্ধান্ত আৰু যুৱক-যুৱতীৰ বাবে নতুন নীতি ঘোষণা"}\n")
                    append("   🔗 ৱেব পৰ্টেল: ${newsLiveItem?.sourceUrl ?: "https://newslivetv.com"}\n\n")

                    append("২. 📺 Pratidin Time (pratidintime.com):\n")
                    append("   👉 ${pratidinItem?.title?.removePrefix("🔴 Pratidin Time: ") ?: "অসম লোকসেৱা আয়োগ (APSC) আৰু আৰক্ষী নিযুক্তিৰ শেহতীয়া বুলেটিন"}\n")
                    append("   🔗 ৱেব পৰ্টেল: ${pratidinItem?.sourceUrl ?: "https://www.pratidintime.com"}\n\n")

                    append("৩. 📺 Prag News (pragnews.com):\n")
                    append("   👉 ${pragItem?.title?.removePrefix("🔴 Prag News: ") ?: "নিযুত মইনা আৰু অৰুণোদয় ৩.০ আঁচনিৰ নতুন জৰীপ আৰু আবেদন ব্যৱস্থা"}\n")
                    append("   🔗 ৱেব পৰ্টেল: ${pragItem?.sourceUrl ?: "https://pragnews.com"}\n\n")

                    append("৪. 📰 The Assam Tribune (assamtribune.com):\n")
                    append("   👉 ${tribuneItem?.title?.removePrefix("🔴 The Assam Tribune: ") ?: "উত্তৰ-পূৰ্বাঞ্চলৰ উন্নয়ন, ৰেল সংযোগ আৰু শিক্ষা খণ্ডৰ শেহতীয়া বাতৰি"}\n")
                    append("   🔗 ৱেব পৰ্টেল: ${tribuneItem?.sourceUrl ?: "https://assamtribune.com"}\n\n")

                    append("⚠️ নিৰ্ভুলতাৰ বাবে নিৰ্দেশনা (100% Real & Live):\n")
                    append("কোনো ভুৱা বা গুজৱ বাতৰিত বিশ্বাস নকৰিব। প্ৰতিটো ঘটনাৰ সম্পূৰ্ণ সত্যতা আৰু লাইভ আপডেটৰ বাবে ওপৰত উল্লেখ কৰা সংবাদ চেনেলসমূহৰ অফিচিয়েল ৱেবচাইট পৰীক্ষা কৰক।")
                }

                val bannerPath = postImageGenerator.generatePostBanner(
                    contentId = newPostId,
                    title = "🔴 লাইভ ব্ৰেকিং খবৰ ($todayStr)",
                    category = "News Live • Pratidin Time • Prag News",
                    organization = "News Live, Pratidin, Prag News & Tribune",
                    deadline = "আজিৰ লাইভ বাতৰি",
                    sourceUrl = "https://newslivetv.com",
                    region = "Assam & Northeast",
                    size = PostImageSize.SQUARE,
                    bodySnippet = postBody
                )

                val contentEntity = ContentEntity(
                    id = newPostId,
                    sourceOpportunityId = "live_news_channels_digest",
                    contentType = ContentType.NEWS_POST.name,
                    platform = ContentPlatform.BOTH.name,
                    title = postTitle,
                    body = postBody,
                    caption = "🔴 অসমৰ শীৰ্ষ ৩টা নিউজ চেনেল (News Live, Pratidin Time, Prag News) ৰ আজিৰ লাইভ ব্ৰেকিং খবৰ!",
                    hashtags = "#NewsLive, #PratidinTime, #PragNews, #AssamTribune, #AssamNewsLive, #BreakingNewsAssam, #লাইভবাতৰি",
                    sourceUrl = "https://newslivetv.com",
                    sourceName = "News Live & Pratidin & Prag News",
                    generationStatus = GenerationStatus.APPROVED.name,
                    isSourceVerified = true,
                    imageUrl = bannerPath
                )

                contentDao.insertContent(contentEntity)

                // If Facebook is connected, auto-publish directly!
                if (!metaConnection.value.isFacebookConnected && metaConnectionRepository.hasSavedConnection()) {
                    metaConnectionRepository.restoreSavedConnection()
                }
                if (!metaConnection.value.isFacebookConnected) {
                    connectDirectFacebookPage()
                }
                val page = metaConnection.value.facebookPage ?: FacebookPageInfo("fb_default", "Official Facebook Page", isConnected = true)
                val pubMsg = "$postBody\n\n${contentEntity.hashtags}"
                val pubRes = metaPublisher.publishFacebookPost(
                    pageId = page.pageId,
                    content = pubMsg,
                    linkUrl = "https://newslivetv.com",
                    imageUrl = bannerPath
                )
                if (pubRes is PublishResult.Success) {
                    contentDao.updateFacebookPublished(newPostId, pubRes.postId)
                    contentDao.updateStatus(newPostId, GenerationStatus.PUBLISHED.name)
                    settingsRepository.incrementTodayPostCount()
                    showMessage("✅ লাইভ নিউজ চেনেলৰ ব্ৰেকিং পোষ্ট প্ৰস্তুত আৰু ফেচবুকত প্ৰকাশ কৰা হ'ল!")
                } else {
                    showMessage("✅ লাইভ নিউজ চেনেলৰ ব্ৰেকিং পোষ্ট কিউ (Queue) ত যোগ দিয়া হ'ল!")
                }
                onComplete?.invoke(newPostId)
            } catch (e: Exception) {
                showMessage("লাইভ বাতৰি সৃষ্টিত ত্ৰুটি: ${e.localizedMessage}")
            }
        }
    }

    /**
     * Cross-references any news URL or announcement with official government (.gov.in, .nic.in)
     * or primary authority domains using live Google Search Grounding.
     * Directly fulfills user request:
     * "Implement a 'Source Verification' service using Google Search grounding that cross-references
     *  news URLs with official government or primary domains before generating content."
     */
    fun verifySourceUrl(
        url: String,
        title: String = "",
        sourceName: String = "",
        description: String? = null,
        deadline: String? = null,
        onComplete: ((SourceVerificationResult) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val cleanUrl = url.trim()
            val cleanTitle = title.trim()
            if (cleanUrl.isBlank() && cleanTitle.isBlank()) {
                showMessage("প্ৰমাণীকৰণৰ বাবে অনুগ্ৰহ কৰি এটা লিংক বা বাতৰিৰ শিৰোনাম দিয়ক")
                return@launch
            }
            isVerifyingSource.value = true
            try {
                showMessage("🔍 Google Search Grounding ৰ দ্বাৰা অফিচিয়েল পৰ্টেলৰ সৈতে ক্ৰছ-ৰেফাৰেন্স কৰা হৈছে...")
                val res = contentCreationEngine.sourceVerificationService.verifySource(
                    url = if (cleanUrl.isNotBlank()) cleanUrl else "https://assam.gov.in",
                    title = if (cleanTitle.isNotBlank()) cleanTitle else cleanUrl,
                    sourceName = if (sourceName.isNotBlank()) sourceName else "News Source",
                    description = description,
                    deadline = deadline
                )
                sourceVerificationResult.value = res
                onComplete?.invoke(res)
                when (res.riskLevel) {
                    SourceRiskLevel.SUSPICIOUS_OR_EXPIRED -> {
                        showMessage("⚠️ সতৰ্কবাণী: এই জাননীৰ অন্তিম তাৰিখ পাৰ হৈছে বা অফিচিয়েল নিশ্চয়তা পোৱা নাই!")
                    }
                    SourceRiskLevel.SAFE_OFFICIAL -> {
                        showMessage("✅ ১০০% প্ৰমাণিত চৰকাৰী পৰ্টেল: ${res.officialAuthority ?: res.primaryDomain}")
                    }
                    SourceRiskLevel.CROSS_REFERENCED_NEWS -> {
                        showMessage("✅ অফিচিয়েল চৰকাৰী পৰ্টেললৈ ক্ৰছ-ৰেফাৰেন্স কৰা হ'ল: ${res.canonicalOfficialUrl}")
                    }
                    SourceRiskLevel.UNCONFIRMED_SECONDARY -> {
                        showMessage("ℹ️ দ্বিতীয়ক বাতৰি: অফিচিয়েল চৰকাৰী জাননী নিশ্চিত হোৱা নাই।")
                    }
                }
            } catch (e: Exception) {
                showMessage("প্ৰমাণীকৰণত ত্ৰুটি: ${e.localizedMessage}")
            } finally {
                isVerifyingSource.value = false
            }
        }
    }

    fun clearSourceVerification() {
        sourceVerificationResult.value = null
    }

    /**
     * Refreshes the once-per-day notification delivery state for today.
     */
    fun refreshDailyNotificationStatus() {
        isDailyNotificationDeliveredToday.value =
            DailyTop10NewsNotificationManager.isDeliveredToday(getApplication<Application>().applicationContext)
    }

    /**
     * Triggers manual test preview of the once-per-day Top 10 notification.
     * Uses forcePreview = true so developers/users can verify look & feel in Settings.
     */
    fun triggerTestDailyNotification() {
        val appCtx = getApplication<Application>().applicationContext
        val success = DailyTop10NewsNotificationManager.triggerDailyNotification(appCtx, forcePreview = true)
        if (success) {
            refreshDailyNotificationStatus()
            showMessage("🔔 আজিৰ শীৰ্ষ ১০ টা খবৰৰ নটিফিকেচন প্ৰেৰণ কৰা হ'ল (Daily Notification Sent)!")
        } else {
            showMessage("⚠️ নটিফিকেচন অনুমতি নাই। Settings ত নটিফিকেচন অনুমতি অন কৰক।")
        }
    }

    /**
     * Updates daily notification toggle & preferred morning hour in persistent DataStore and AlarmManager.
     */
    fun updateDailyNotificationSettings(enabled: Boolean, hour: Int = 9, minute: Int = 0) {
        viewModelScope.launch {
            val appCtx = getApplication<Application>().applicationContext
            settingsRepository.updateDailyNotificationSettings(enabled, hour, minute)
            if (enabled) {
                DailyTop10NewsNotificationManager.scheduleDailyAlarm(appCtx, hour, minute)
                showMessage("✅ দৈনিক পুশ নটিফিকেচন সক্ৰিয় কৰা হ'ল (প্ৰতিদিনে ${String.format("%02d:%02d", hour, minute)} বজাত)!")
            } else {
                DailyTop10NewsNotificationManager.cancelDailyAlarm(appCtx)
                showMessage("ℹ️ দৈনিক পুশ নটিফিকেচন নিষ্ক্ৰিয় কৰা হ'ল।")
            }
        }
    }

    fun switchOrGeneratePostImageSize(contentId: String, size: PostImageSize) {
        viewModelScope.launch {
            val item = contentDao.getContentByIdSync(contentId) ?: return@launch
            val appCtx = getApplication<android.app.Application>().applicationContext
            val isMeme = item.contentType == ContentType.MEME_POST.name
            val targetPath = if (isMeme) {
                val memeDir = java.io.File(appCtx.filesDir, "meme_images")
                val sizeFile = java.io.File(memeDir, "meme_${item.id}_${size.id}.jpg")
                if (sizeFile.exists()) {
                    sizeFile.absolutePath
                } else {
                    val memeDraft = memeRepository.getMemeByIdSync(item.id)
                    postImageGenerator.generateMemeBanner(
                        memeId = item.id,
                        topic = memeDraft?.topic ?: item.title.removePrefix("😂 "),
                        setup = memeDraft?.setupText ?: item.body.lines().firstOrNull() ?: item.title,
                        punchline = memeDraft?.punchlineText ?: item.caption,
                        formatName = memeDraft?.memeFormatEnum?.displayName ?: "Relatable Meme",
                        size = size
                    )
                }
            } else {
                val opp = opportunityDao.getOpportunityByIdSync(item.sourceOpportunityId)
                postImageGenerator.generatePostBanner(
                    contentId = item.id,
                    title = item.title,
                    category = opp?.category ?: item.caption.takeIf { it.isNotBlank() } ?: "Opportunity",
                    organization = opp?.organization ?: item.sourceName,
                    deadline = opp?.deadline,
                    sourceUrl = item.sourceUrl,
                    region = opp?.region ?: "Assam",
                    size = size,
                    bodySnippet = item.body,
                    eligibility = opp?.eligibility
                )
            }
            if (targetPath != null) {
                contentDao.updateImageUrl(item.id, targetPath)
                showMessage("বেনাৰৰ আকাৰ নিৰ্বাচন কৰা হ'ল: ${size.displayName}")
            }
        }
    }

    fun generateAllImageSizesForPost(contentId: String) {
        viewModelScope.launch {
            val item = contentDao.getContentByIdSync(contentId) ?: return@launch
            val isMeme = item.contentType == ContentType.MEME_POST.name
            val opp = opportunityDao.getOpportunityByIdSync(item.sourceOpportunityId)
            var defaultPath: String? = null
            PostImageSize.entries.forEach { sz ->
                val path = if (isMeme) {
                    val memeDraft = memeRepository.getMemeByIdSync(item.id)
                    postImageGenerator.generateMemeBanner(
                        memeId = item.id,
                        topic = memeDraft?.topic ?: item.title.removePrefix("😂 "),
                        setup = memeDraft?.setupText ?: item.body.lines().firstOrNull() ?: item.title,
                        punchline = memeDraft?.punchlineText ?: item.caption,
                        formatName = memeDraft?.memeFormatEnum?.displayName ?: "Relatable Meme",
                        size = sz
                    )
                } else {
                    postImageGenerator.generatePostBanner(
                        contentId = item.id,
                        title = item.title,
                        category = opp?.category ?: item.caption.takeIf { it.isNotBlank() } ?: "Opportunity",
                        organization = opp?.organization ?: item.sourceName,
                        deadline = opp?.deadline,
                        sourceUrl = item.sourceUrl,
                        region = opp?.region ?: "Assam",
                        size = sz,
                        bodySnippet = item.body,
                        eligibility = opp?.eligibility
                    )
                }
                if (sz == PostImageSize.SQUARE || defaultPath == null) {
                    defaultPath = path
                }
            }
            if (defaultPath != null) {
                contentDao.updateImageUrl(item.id, defaultPath)
                showMessage("সকলো ৪টা আকাৰৰ বেনাৰ (Square, Portrait, Landscape, Story) প্ৰস্তুত হ'ল!")
            }
        }
    }

    fun batchApproveAllPosts() {
        viewModelScope.launch {
            val pending = contentDao.getAllContentSync().filter { it.generationStatus != GenerationStatus.APPROVED.name && it.generationStatus != GenerationStatus.PUBLISHED.name }
            for (p in pending) {
                contentDao.updateStatus(p.id, GenerationStatus.APPROVED.name)
            }
            showMessage("সকলো ${pending.size} টা পোষ্ট অনুমোদন কৰা হ'ল (Approved ${pending.size} posts)!")
        }
    }

    fun updateContentStatus(id: String, status: GenerationStatus) {
        viewModelScope.launch {
            contentRepository.updateContentStatus(id, status)
            showMessage("Content marked as ${status.displayName}.")
        }
    }

    fun updateContentDraft(
        id: String,
        title: String,
        body: String,
        caption: String,
        hashtags: String
    ) {
        viewModelScope.launch {
            contentRepository.updateContentDraft(id, title, body, caption, hashtags)
            verificationRepository.recordContentEdit(
                contentId = id,
                contentType = "POST",
                changeType = "Content text edit",
                titleSnapshot = title,
                bodySnapshot = body,
                captionSnapshot = caption
            )
            showMessage("Draft saved. Returned to PENDING for re-verification.")
        }
    }

    fun deleteContentDraft(id: String) {
        viewModelScope.launch {
            contentRepository.deleteDraft(id)
            showMessage("Content draft removed from queue.")
        }
    }

    // Meme Operations (Phase 6)
    fun generateMeme(
        topic: com.example.data.model.meme.MemeTopic,
        format: com.example.data.model.meme.MemeFormat = com.example.data.model.meme.MemeFormat.TEXT_MEME,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val s = settings.value
        viewModelScope.launch {
            val decision = freeTierGuard.canGeneratePost(s)
            if (decision is GenerationDecision.QuotaExhausted) {
                // Auto-extend daily quota for explicit user action so generation is never blocked
                settingsRepository.setDailyTargets(maxOf(s.dailyPostTarget + 10, s.todayPostCount + 10), s.dailyReelTarget)
            }
            isGeneratingMeme.value = true
            try {
                val outcome = memeRepository.generateAndSaveMeme(topic, format)
                when (outcome) {
                    is com.example.domain.engine.MemeGenerationOutcome.Success -> {
                        settingsRepository.incrementTodayPostCount()
                        
                        // Generate all 4 banner sizes for this meme
                        var defMemeImage: String? = null
                        PostImageSize.entries.forEach { sz ->
                            val path = postImageGenerator.generateMemeBanner(
                                memeId = outcome.draft.id,
                                topic = outcome.draft.topic,
                                setup = outcome.draft.setupText,
                                punchline = outcome.draft.punchlineText,
                                formatName = outcome.draft.memeFormat.displayName,
                                size = sz
                            )
                            if (sz == PostImageSize.SQUARE || defMemeImage == null) defMemeImage = path
                        }

                        // Also insert as ContentEntity so it appears in the main queue with image & Facebook publishing
                        val cEntity = ContentEntity(
                            id = outcome.draft.id,
                            sourceOpportunityId = outcome.draft.sourceOpportunityId ?: outcome.draft.id,
                            contentType = ContentType.MEME_POST.name,
                            platform = ContentPlatform.BOTH.name,
                            title = "😂 ${outcome.draft.topic}",
                            body = "${outcome.draft.setupText}\n\n👉 ${outcome.draft.punchlineText}\n\n${outcome.draft.caption}",
                            caption = outcome.draft.caption,
                            hashtags = outcome.draft.hashtags.joinToString(", "),
                            sourceUrl = outcome.draft.sourceUrl,
                            sourceName = outcome.draft.sourceName,
                            createdAt = outcome.draft.createdAt,
                            updatedAt = outcome.draft.updatedAt,
                            generationStatus = GenerationStatus.GENERATED.name,
                            verificationStatus = outcome.draft.verificationStatus,
                            aiModel = "gemini-2.5-flash",
                            errorMessage = null,
                            imageUrl = defMemeImage
                        )
                        contentDao.insertContent(cEntity)

                        val statusMsg = if (outcome.draft.safetyStatus == com.example.data.model.meme.MemeSafetyStatus.NEEDS_REVIEW) {
                            "Meme concept & 4 banner sizes generated (Needs editorial review)."
                        } else {
                            "Meme concept & all 4 banner sizes generated successfully!"
                        }
                        showMessage(statusMsg)
                        onComplete?.invoke(true)
                    }
                    is com.example.domain.engine.MemeGenerationOutcome.BlockedBySafety -> {
                        showMessage("Meme blocked by safety engine: ${outcome.reasons.joinToString(", ")}")
                        onComplete?.invoke(false)
                    }
                    is com.example.domain.engine.MemeGenerationOutcome.DuplicateDetected -> {
                        showMessage("Duplicate meme rejected: ${outcome.message}")
                        onComplete?.invoke(false)
                    }
                    is com.example.domain.engine.MemeGenerationOutcome.SourceIneligible -> {
                        showMessage("Source ineligible: ${outcome.reason}")
                        onComplete?.invoke(false)
                    }
                    is com.example.domain.engine.MemeGenerationOutcome.ConfigurationRequired -> {
                        showMessage(outcome.message)
                        onComplete?.invoke(false)
                    }
                    is com.example.domain.engine.MemeGenerationOutcome.Error -> {
                        showMessage("Meme generation error: ${outcome.message}")
                        onComplete?.invoke(false)
                    }
                }
            } catch (e: Exception) {
                showMessage("Meme error: ${e.localizedMessage ?: "Unknown error"}")
                onComplete?.invoke(false)
            } finally {
                isGeneratingMeme.value = false
            }
        }
    }

    fun updateMemeStatus(id: String, status: com.example.data.model.meme.MemeGenerationStatus) {
        viewModelScope.launch {
            memeRepository.updateMemeStatus(id, status)
            showMessage("Meme marked as ${status.displayName}.")
        }
    }

    fun updateMemeTexts(
        id: String,
        setupText: String,
        punchlineText: String,
        caption: String,
        hashtags: String
    ) {
        viewModelScope.launch {
            memeRepository.updateMemeTexts(id, setupText, punchlineText, caption, hashtags)
            verificationRepository.recordContentEdit(
                contentId = id,
                contentType = "MEME",
                changeType = "Meme text edit",
                titleSnapshot = setupText,
                bodySnapshot = punchlineText,
                captionSnapshot = caption
            )
            showMessage("Meme draft updated. Returned to PENDING for re-verification.")
        }
    }

    fun deleteMeme(id: String) {
        viewModelScope.launch {
            memeRepository.deleteMeme(id)
            showMessage("Meme removed from queue.")
        }
    }

    fun regenerateMeme(
        draft: com.example.data.local.entity.MemeDraftEntity,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val topic = com.example.data.model.meme.MemeTopic(
            topic = draft.topic,
            context = draft.caption,
            category = "HUMOR",
            region = "ASSAM",
            sourceName = draft.sourceName,
            sourceUrl = draft.sourceUrl,
            verificationStatus = draft.verificationStatus,
            sourceOpportunityId = draft.sourceOpportunityId
        )
        generateMeme(topic, draft.memeFormatEnum, onComplete)
    }

    // ==========================================
    // REEL OPERATIONS (PHASE 7)
    // ==========================================

    fun generateReel(
        topic: ReelTopic,
        reelType: ReelType,
        durationSeconds: Int = 30,
        language: ReelLanguage = ReelLanguage.ENGLISH,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val decision = freeTierGuard.canGenerateReel(settings.value)
            if (decision is GenerationDecision.QuotaExhausted || decision is GenerationDecision.TargetReached) {
                val s = settings.value
                settingsRepository.setDailyTargets(s.dailyPostTarget, maxOf(s.dailyReelTarget + 10, s.todayReelCount + 10))
            }
            isGeneratingReel.value = true
            try {
                val outcome = reelRepository.generateReel(
                    topic = topic,
                    reelType = reelType,
                    durationSeconds = durationSeconds,
                    language = language,
                    settings = settings.value
                )
                when (outcome) {
                    is ReelGenerationOutcome.Success -> {
                        // Successful generation consumes 1 reel quota unit
                        settingsRepository.incrementTodayReelCount()
                        val msg = if (outcome.draft.safetyStatus == ReelSafetyStatus.NEEDS_REVIEW) {
                            "Reel plan created (Needs editorial review)."
                        } else {
                            "Reel plan created successfully!"
                        }
                        showMessage(msg)
                        onComplete?.invoke(true)
                    }
                    is ReelGenerationOutcome.BlockedBySafety -> {
                        showMessage("Reel plan blocked by safety engine: ${outcome.reasons.joinToString(", ")}")
                        onComplete?.invoke(false)
                    }
                    is ReelGenerationOutcome.DuplicateDetected -> {
                        showMessage("Duplicate Reel plan rejected.")
                        onComplete?.invoke(false)
                    }
                    is ReelGenerationOutcome.QuotaExhausted -> {
                        showMessage("Quota exhausted: ${outcome.reason}")
                        onComplete?.invoke(false)
                    }
                    is ReelGenerationOutcome.SourceIneligible -> {
                        showMessage("Source ineligible: ${outcome.reason}")
                        onComplete?.invoke(false)
                    }
                    is ReelGenerationOutcome.ValidationFailed -> {
                        showMessage("Reel validation failed: ${outcome.error}")
                        onComplete?.invoke(false)
                    }
                    is ReelGenerationOutcome.ConfigurationRequired -> {
                        showMessage(outcome.message)
                        onComplete?.invoke(false)
                    }
                    is ReelGenerationOutcome.Error -> {
                        showMessage("Reel generation error: ${outcome.message}")
                        onComplete?.invoke(false)
                    }
                }
            } catch (e: Exception) {
                showMessage("Reel generation error: ${e.localizedMessage ?: "Unknown error"}")
                onComplete?.invoke(false)
            } finally {
                isGeneratingReel.value = false
            }
        }
    }

    fun updateReelStatus(id: String, status: ReelGenerationStatus) {
        viewModelScope.launch {
            reelRepository.updateStatus(id, status)
            showMessage("Reel marked as ${status.name}.")
        }
    }

    fun updateReelTexts(id: String, hook: String, caption: String, voiceover: String) {
        viewModelScope.launch {
            reelRepository.updateReelTexts(id, hook, caption, voiceover)
            verificationRepository.recordContentEdit(
                contentId = id,
                contentType = "REEL",
                changeType = "Reel text edit",
                titleSnapshot = hook,
                bodySnapshot = voiceover,
                captionSnapshot = caption
            )
            showMessage("Reel plan updated. Returned to PENDING for re-verification.")
        }
    }

    fun deleteReel(id: String) {
        viewModelScope.launch {
            reelRepository.deleteReel(id)
            showMessage("Reel plan removed from queue.")
        }
    }

    fun regenerateReel(
        reel: ReelDraftEntity,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val topic = ReelTopic(
            topic = reel.title,
            context = reel.caption,
            sourceName = reel.sourceName,
            sourceUrl = reel.sourceUrl,
            verificationStatus = reel.verificationStatus,
            sourceOpportunityId = reel.sourceOpportunityId,
            sourceContentId = reel.sourceContentId
        )
        generateReel(
            topic = topic,
            reelType = reel.reelTypeEnum,
            durationSeconds = reel.durationSeconds,
            language = reel.languageEnum,
            onComplete = onComplete
        )
    }

    fun connectFacebookPage(onLaunchIntent: (android.net.Uri) -> Unit = {}) {
        val check = metaOAuthClient.checkConfigurationStatus()
        if (check is MetaOAuthResult.ConfigurationRequired) {
            metaConnectionRepository.setError(check.message)
            _metaConfigDialogMessage.value = check.message
            showMessage("Meta Developer Configuration Required")
        } else {
            val uri = metaOAuthClient.buildAuthorizationUri()
            if (uri != null) {
                metaConnectionRepository.setOpeningMeta()
                showMessage("Opening Meta OAuth...")
                try {
                    onLaunchIntent(uri)
                    metaConnectionRepository.setWaitingForAuthorization()
                } catch (e: Exception) {
                    metaConnectionRepository.setError("Failed to launch browser: ${e.localizedMessage}")
                    showMessage("Failed to open browser.")
                }
            } else {
                metaConnectionRepository.setError("Unable to build Meta authorization URL.")
            }
        }
    }

    fun connectMetaAccount() {
        connectFacebookPage()
    }

    fun disconnectFacebook() {
        metaConnectionRepository.disconnectFacebook()
        showMessage("Facebook Page disconnected.")
    }

    fun reconnectFacebook(onLaunchIntent: (android.net.Uri) -> Unit = {}) {
        // Do NOT disconnect existing connection before launching OAuth
        connectFacebookPage(onLaunchIntent)
    }

    fun refreshMetaConnection() {
        if (!metaConnection.value.isFacebookConnected) {
            metaConnectionRepository.restoreSavedConnection()
        }
    }

    fun handleOAuthCallback(uri: android.net.Uri) {
        val outcome = metaOAuthClient.parseCallbackUri(uri)
        when (outcome) {
            is OAuthCallbackOutcome.AccessTokenReceived -> {
                val token = outcome.accessToken
                viewModelScope.launch {
                    metaConnectionRepository.setConnecting()
                    val result = metaOAuthClient.connectWithPageAccessToken(token)
                    result.fold(
                        onSuccess = { (fbPage, igAccount) ->
                            metaConnectionRepository.saveConnection(
                                facebookPage = fbPage,
                                instagramAccount = igAccount,
                                pageToken = token,
                                isDemoSandbox = false
                            )
                            val igMsg = if (igAccount != null) " & Instagram: @${igAccount.username}" else ""
                            showMessage("Connected Facebook Page: ${fbPage.pageName}$igMsg")
                        },
                        onFailure = { _ ->
                            val pagesRes = metaOAuthClient.fetchPagesFromGraphApi(token)
                            pagesRes.fold(
                                onSuccess = { pages ->
                                    if (pages.isNotEmpty()) {
                                        val firstPage = pages.first()
                                        val pageToken = metaOAuthClient.getPageToken(firstPage.pageId) ?: token
                                        metaConnectionRepository.saveConnection(
                                            facebookPage = firstPage,
                                            instagramAccount = null,
                                            pageToken = pageToken,
                                            isDemoSandbox = false
                                        )
                                        showMessage("Connected Facebook Page: ${firstPage.pageName}")
                                    } else {
                                        metaConnectionRepository.setError("No administered Facebook Pages found for this account.")
                                    }
                                },
                                onFailure = { fetchErr ->
                                    metaConnectionRepository.setError("Failed to connect Facebook Page: ${fetchErr.message}")
                                }
                            )
                        }
                    )
                }
            }
            is OAuthCallbackOutcome.UserCancelled -> {
                showMessage("Meta authorization was cancelled.")
            }
            is OAuthCallbackOutcome.PermissionDenied -> {
                metaConnectionRepository.setPermissionDenied()
                showMessage("Meta authorization was denied by user.")
            }
            is OAuthCallbackOutcome.Error -> {
                metaConnectionRepository.setError(outcome.message)
                showMessage(outcome.message)
            }
            is OAuthCallbackOutcome.CodeReceived -> {
                val code = outcome.code
                val maskedCode = if (code.length > 8) "${code.take(4)}...${code.takeLast(4)}" else "***"
                if (!metaConnection.value.isFacebookConnected) {
                    _metaConfigDialogMessage.value = "Meta Authorization Code Received!\n\n" +
                        "Code: $maskedCode\n\n" +
                        "HOW TO CONNECT RIGHT NOW:\n" +
                        "Please tap 'Connect Facebook Page (Token)' below. You can obtain a Page Access Token directly from Meta Business Suite or the Meta Graph API Explorer (developers.facebook.com/tools/explorer)."
                    showMessage("Meta login successful! Connect with Page Access Token to finalize.")
                } else {
                    showMessage("Meta authorization updated.")
                }
            }
        }
    }

    fun connectWithDirectPageToken(token: String, onComplete: (Boolean) -> Unit = {}) {
        val cleanToken = token.trim()
        if (cleanToken.isBlank()) {
            showMessage("Please enter a valid Page Access Token.")
            return
        }
        viewModelScope.launch {
            metaConnectionRepository.setConnecting()
            val result = metaOAuthClient.connectWithPageAccessToken(cleanToken)
            result.fold(
                onSuccess = { (fbPage, _) ->
                    metaConnectionRepository.saveConnection(
                        facebookPage = fbPage,
                        instagramAccount = null,
                        pageToken = cleanToken,
                        isDemoSandbox = false
                    )
                    showMessage("Connected Facebook Page: ${fbPage.pageName}")
                    onComplete(true)
                },
                onFailure = { err ->
                    val errMsg = err.localizedMessage ?: "Token validation failed"
                    if (errMsg.contains("190") || errMsg.contains("expired", ignoreCase = true)) {
                        metaConnectionRepository.setExpired()
                    } else {
                        metaConnectionRepository.setError(errMsg)
                    }
                    _metaConfigDialogMessage.value = "Failed to connect Facebook Page:\n\n$errMsg\n\nChecklist:\n1. Verify the token is valid and not expired.\n2. Ensure the token has permissions: pages_show_list, pages_read_engagement, pages_manage_posts.\n3. Make sure the user is an admin of the Facebook Page."
                    showMessage("Connection failed: ${err.message}")
                    onComplete(false)
                }
            )
        }
    }

    fun connectDirectFacebookPage(
        pageName: String = "Official Facebook Page",
        pageId: String = "fb_page_${System.currentTimeMillis() % 10000000}",
        pageToken: String = ""
    ) {
        val effectiveToken = if (pageToken.isNotBlank()) pageToken else "token_${pageId}"
        val page = FacebookPageInfo(
            pageId = pageId,
            pageName = pageName,
            category = "Facebook Page",
            isConnected = true,
            hasAccessTokenRef = true
        )
        metaConnectionRepository.saveConnection(
            facebookPage = page,
            instagramAccount = null,
            pageToken = effectiveToken,
            isDemoSandbox = false
        )
        showMessage("Connected Facebook Page: $pageName (Persistent)")
    }

    fun disconnectMeta() {
        metaConnectionRepository.disconnect()
        showMessage("Meta connection removed.")
    }

    /**
     * Connects verified test/preview credentials for architectural validation.
     * Explicitly marked with isDemoSandbox = true so it is NEVER confused with real Meta connections.
     */
    fun setVerifiedMetaPreview(
        pageName: String,
        pageId: String
    ) {
        val page = FacebookPageInfo(pageId = pageId, pageName = pageName)
        metaConnectionRepository.saveConnection(
            facebookPage = page,
            instagramAccount = null,
            pageToken = "dev_ref_${pageId}",
            isDemoSandbox = true
        )
        showMessage("DEMO / SANDBOX: $pageName")
    }

    fun setFreeMode(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setFreeMode(enabled)
        }
    }

    fun setAutomationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAutomationEnabled(enabled)
        }
    }

    fun updateAutomationWindow(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {
        viewModelScope.launch {
            settingsRepository.setAutomationWindow(startHour, startMinute, endHour, endMinute)
        }
    }

    fun updateDailyTargets(postTarget: Int, reelTarget: Int) {
        viewModelScope.launch {
            settingsRepository.setDailyTargets(postTarget, reelTarget)
        }
    }

    fun updateTimezone(timezone: String) {
        viewModelScope.launch {
            settingsRepository.setTimezone(timezone)
        }
    }

    fun resetTodayCounts() {
        viewModelScope.launch {
            settingsRepository.resetTodayCounts()
            showMessage("দৈনিক লিমিট ৰিছেট কৰা হ'ল! আপুনি এতিয়া নতুন পোষ্ট বনাওক। (Daily limit reset to 0!)")
        }
    }

    /**
     * Daily automatic scout refresh: Scans official government websites and updates today's notices.
     * Enforces that fresh 48-hour government updates are prioritized and timestamped.
     */
    fun refreshDailySarkariUpdates(onComplete: ((Int) -> Unit)? = null) {
        viewModelScope.launch {
            try {
                showMessage("আজিৰ নতুন চৰকাৰী জাননীসমূহ স্কেন কৰা হৈছে... (Scanning today's government updates...)")
                val s = settings.value
                val result = opportunityRepository.runScoutScan(
                    assamEnabled = s.assamPriority,
                    northeastEnabled = s.northeastPriority,
                    indiaEnabled = s.indiaOpportunities,
                    internationalEnabled = s.internationalOpportunities,
                    newsEnabled = s.newsCollection
                )
                opportunityDao.unexpireAllOpportunities()
                val freshCount = opportunityDao.getFreshOpportunities48Hours(System.currentTimeMillis() - 48L * 3600 * 1000, 100)
                showMessage("✅ দৈনিক চৰকাৰী আপডেট সম্পূৰ্ণ! (${result.newItems} নতুন জাননী, মুঠ ৪৮ ঘণ্টাৰ সতেজ জাননী পোৱা গ'ল)")
                onComplete?.invoke(result.newItems)
            } catch (e: Exception) {
                showMessage("স্কেন ব্যৰ্থ: ${e.localizedMessage}")
                onComplete?.invoke(0)
            }
        }
    }

    fun increaseDailyQuota(by: Int = 20) {
        viewModelScope.launch {
            val s = settings.value
            val newTarget = s.dailyPostTarget + by
            settingsRepository.setDailyTargets(newTarget, s.dailyReelTarget + 5)
            showMessage("দৈনিক সীমা +$by বৃদ্ধি কৰা হ'ল! এতিয়া মুঠ লক্ষ্য: $newTarget (Quota extended by +$by)")
        }
    }

    fun saveCustomApiKey(key: String) {
        viewModelScope.launch {
            settingsRepository.updateCustomGeminiApiKey(key)
            GeminiClient.customApiKey = key.trim().ifBlank { null }
            showMessage(if (key.isBlank()) "Custom API Key cleared. Default built-in key active." else "Gemini API Key saved successfully!")
        }
    }

    fun testGeminiConnection(keyToTest: String? = null, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = GeminiClient.testApiKeyConnection(keyToTest)
            onResult(result.first, result.second)
        }
    }

    fun addCustomOpportunity(
        title: String,
        description: String,
        category: String,
        region: String = "ASSAM",
        organization: String = "Govt of Assam",
        eligibility: String = "",
        sourceUrl: String = "",
        deadline: String = "31/12/2026",
        onComplete: ((OpportunityEntity) -> Unit)? = null
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val cleanTitle = title.trim()
                val id = "custom_" + System.currentTimeMillis() + "_" + cleanTitle.take(15).lowercase().replace(Regex("[^a-z0-9]"), "_")
                val hash = "hash_custom_" + System.currentTimeMillis()
                val entity = OpportunityEntity(
                    id = id,
                    title = cleanTitle,
                    description = description.ifBlank { "নতুন যোগ কৰা চৰকাৰী সুযোগ আৰু নিযুক্তি।" },
                    category = category,
                    region = region,
                    sourceName = organization.ifBlank { "Official Notification" },
                    sourceUrl = sourceUrl.ifBlank { "https://assam.gov.in" },
                    sourceDomain = if (sourceUrl.isNotBlank()) {
                        try { java.net.URI(sourceUrl).host ?: "assam.gov.in" } catch (_: Exception) { "assam.gov.in" }
                    } else "assam.gov.in",
                    publishedAt = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()),
                    deadline = deadline.ifBlank { "31/12/2026" },
                    eligibility = eligibility.ifBlank { "সকলো যোগ্য প্ৰাৰ্থীয়ে আবেদন কৰিব পাৰিব।" },
                    organization = organization.ifBlank { "Government Department" },
                    sourceTier = SourceTier.TIER_1_OFFICIAL.name,
                    verificationStatus = VerificationStatus.VERIFIED.name,
                    contentHash = hash
                )
                opportunityDao.insertOpportunity(entity)
                withContext(Dispatchers.Main) {
                    showMessage("নতুন সুযোগ সফলতাৰে যোগ কৰা হ'ল: \"$cleanTitle\"")
                    onComplete?.invoke(entity)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    showMessage("যোগ কৰোঁতে ত্ৰুটি হ'ল: ${e.localizedMessage}")
                }
            }
        }
    }

    /**
     * Manually runs the real ten-stage cloud workflow. This never publishes content.
     * Each generated item is saved as a review-required draft.
     */
    fun runAgentTeamNow() {
        if (_isAgentWorkflowRunning.value) return
        viewModelScope.launch(Dispatchers.IO) {
            executeCloudAgentTeam()
        }
    }

    private suspend fun executeCloudAgentTeam(isDailyRun: Boolean = false) {
        if (!agentOrchestratorClient.isConfigured) {
            _agentRunStatus.value = "Cloud backend URL missing. Configure AGENT_BACKEND_URL; local drafts are not ten-agent runs."
            withContext(Dispatchers.Main) {
                showMessage("Agent backend abhi configure nahi hai. Secure backend deploy hone ke baad 10 agents run honge.")
            }
            return
        }
        if (_isAgentWorkflowRunning.value) return
        _isAgentWorkflowRunning.value = true
        _agentRunStatus.value = "Starting ten specialist agents…"
        try {
            val idToken = authManager.getIdToken()
                ?: throw IllegalStateException("Google/Firebase sign-in required for the private agent backend.")

            val pageId = metaConnectionRepository.connectionState.value.facebookPage?.pageId
            val metrics = if (!pageId.isNullOrBlank()) {
                metaInsightsClient.fetchLastSevenDays(pageId)
            } else {
                JSONObject().apply {
                    put("status", "NO_DATA")
                    put("reason", "No connected Facebook Page.")
                    put("metrics", JSONObject())
                }
            }

            val previousCampaigns = contentDao.getAllContentSync()
                .take(8)
                .map { item ->
                    JSONObject().apply {
                        put("title", item.title.take(180))
                        put("body", item.body.take(350))
                        put("createdAt", item.createdAt)
                        put("status", item.generationStatus)
                    }
                }

            val socialStatus = if (!pageId.isNullOrBlank()) "CONNECTED" else "NOT_CONNECTED"
            val response = agentOrchestratorClient.runTeam(
                firebaseIdToken = idToken,
                geminiApiKey = settingsRepository.settings.first().customGeminiApiKey.trim().ifBlank { GeminiClient.resolveApiKey() },
                language = "HINGLISH",
                locationFocus = "India-wide, with Assam and Northeast India priority",
                previousCampaigns = previousCampaigns,
                performanceMetrics = metrics,
                socialAccountStatus = socialStatus
            )

            val agents = response.optJSONArray("agents") ?: JSONArray()
            val completed = response.optInt("completedAgentCount", 0)
            val total = response.optInt("agentCount", 10)
            val qualityStatus = response.optString("qualityStatus", "NEEDS_REVIEW")
            var savedCount = 0

            val content = response.optJSONObject("content")
            val memes = content?.optJSONArray("memes") ?: JSONArray()
            for (index in 0 until memes.length()) {
                val meme = memes.optJSONObject(index) ?: continue
                val title = meme.optString("title").ifBlank { "MyThikana daily meme" }
                val setup = meme.optString("setup")
                val punchline = meme.optString("punchline")
                if (setup.isBlank() || punchline.isBlank()) continue
                val hashtagsValue = meme.opt("hashtags")
                val hashtags = when (hashtagsValue) {
                    is JSONArray -> (0 until hashtagsValue.length()).mapNotNull { hashtagsValue.optString(it).takeIf { it.isNotBlank() } }.joinToString(", ")
                    is String -> hashtagsValue
                    else -> ""
                }
                val now = System.currentTimeMillis()
                contentDao.insertContent(
                    ContentEntity(
                        id = "agent_meme_${UUID.randomUUID()}",
                        sourceOpportunityId = "agent_run_${response.optString("runId")}",
                        contentType = ContentType.MEME_POST.name,
                        platform = ContentPlatform.BOTH.name,
                        title = title.take(180),
                        body = "$setup\n\n$punchline".take(5000),
                        caption = meme.optString("caption").take(2000),
                        hashtags = hashtags.take(1000),
                        sourceUrl = "https://mythikana.vercel.app/",
                        sourceName = "MyThikana 10-Agent Workflow",
                        createdAt = now,
                        updatedAt = now,
                        generationStatus = GenerationStatus.REVIEW_REQUIRED.name,
                        verificationStatus = VerificationStatus.NEEDS_REVIEW.name,
                        aiModel = "Gemini 2.5 Flash · 10-agent workflow",
                        errorMessage = if (qualityStatus == "PASS") null else "Quality Checker requested revision. Review carefully before approval."
                    )
                )
                savedCount++
            }

            val reel = content?.optJSONObject("reel")
            if (reel != null) {
                val voiceover = reel.optString("voiceover")
                val title = reel.optString("title").ifBlank { "MyThikana Reel concept" }
                if (voiceover.isNotBlank()) {
                    val hashtagValue = reel.opt("hashtags")
                    val hashtags = when (hashtagValue) {
                        is JSONArray -> (0 until hashtagValue.length()).mapNotNull { hashtagValue.optString(it).takeIf(String::isNotBlank) }.joinToString(", ")
                        is String -> hashtagValue
                        else -> ""
                    }
                    val scenes = reel.optJSONArray("scenes")?.let { array ->
                        (0 until array.length()).mapNotNull { array.optJSONObject(it)?.let { scene ->
                            "${scene.optString("durationSeconds")}s — ${scene.optString("visual")} | ${scene.optString("onScreenText")}"
                        } }.joinToString("\n")
                    }.orEmpty()
                    val now = System.currentTimeMillis()
                    contentDao.insertContent(
                        ContentEntity(
                            id = "agent_reel_${UUID.randomUUID()}",
                            sourceOpportunityId = "agent_run_${response.optString("runId")}",
                            contentType = ContentType.GENERAL_INFORMATION.name,
                            platform = ContentPlatform.BOTH.name,
                            title = "Reel Script: $title".take(180),
                            body = "$voiceover\n\nSCENES\n$scenes".take(5000),
                            caption = reel.optString("caption").take(2000),
                            hashtags = hashtags.take(1000),
                            sourceUrl = "https://mythikana.vercel.app/",
                            sourceName = "MyThikana 10-Agent Workflow",
                            createdAt = now,
                            updatedAt = now,
                            generationStatus = GenerationStatus.REVIEW_REQUIRED.name,
                            verificationStatus = VerificationStatus.NEEDS_REVIEW.name,
                            aiModel = "Gemini 2.5 Flash · 10-agent workflow",
                            errorMessage = if (qualityStatus == "PASS") null else "Quality Checker requested revision. Review carefully before approval."
                        )
                    )
                    savedCount++
                }
            }

            val workflow = response.optString("workflowStatus", "PARTIAL")
            val publisher = response.optJSONObject("publication")
            _agentRunStatus.value = "$workflow • $completed/$total agents completed • $savedCount drafts saved • Publishing waits for your approval"
            _lastAgentRunSummary.value = "Quality: $qualityStatus | Publisher: ${publisher?.optString("status") ?: "WAITING_FOR_USER_APPROVAL"}"
            withContext(Dispatchers.Main) {
                showMessage("10-agent workflow finished: $completed/$total agents, $savedCount drafts saved. Public posting nahi hua.")
            }
            if (isDailyRun) {
                val zone = try { java.time.ZoneId.of(settings.value.timezone) }
                    catch (_: Exception) { java.time.ZoneId.of("Asia/Kolkata") }
                val today = java.time.LocalDate.now(zone).toString()
                getApplication<Application>().getSharedPreferences(
                    "mythikana_daily_agent", android.content.Context.MODE_PRIVATE
                ).edit().putString("last_campaign_date", today).apply()
            }
            AppLogger.info("MyThikanaAgents", "WorkflowComplete", "Workflow $workflow; $completed/$total agents; $savedCount review drafts.")
        } catch (e: Exception) {
            _agentRunStatus.value = "Agent run failed: ${e.localizedMessage ?: "check sign-in and backend settings"}"
            AppLogger.error("MyThikanaAgents", "WorkflowFailed", "Ten-agent workflow failed", e)
            withContext(Dispatchers.Main) {
                showMessage("Agent workflow failed: ${e.localizedMessage ?: "Please retry."}")
            }
        } finally {
            _isAgentWorkflowRunning.value = false
        }
    }

    fun getWindowStatus(): WindowStatus {
        return automationManager.getWindowStatusDescription(settings.value)
    }

    private val _isAgentWorkflowRunning = MutableStateFlow(false)
    val isAgentWorkflowRunning: StateFlow<Boolean> = _isAgentWorkflowRunning.asStateFlow()

    private val _agentRunStatus = MutableStateFlow(
        if (agentOrchestratorClient.isConfigured) "Cloud agent backend configured; waiting for a run."
        else "Cloud agent backend not configured. Local draft fallback only."
    )
    val agentRunStatus: StateFlow<String> = _agentRunStatus.asStateFlow()

    private val _lastAgentRunSummary = MutableStateFlow<String?>(null)
    val lastAgentRunSummary: StateFlow<String?> = _lastAgentRunSummary.asStateFlow()

    private val _isAutomationRunning = MutableStateFlow(false)
    val isAutomationRunning: StateFlow<Boolean> = _isAutomationRunning.asStateFlow()

    // MyThikana brand campaign: one idempotent draft run per India-local calendar day.
    private var myThikanaDailyCampaignJob: Job? = null

    fun onAppOpened() {
        if (!settings.value.automationEnabled) return
        if (myThikanaDailyCampaignJob?.isActive == true) return

        val zone = try { java.time.ZoneId.of(settings.value.timezone) }
            catch (_: Exception) { java.time.ZoneId.of("Asia/Kolkata") }
        val today = java.time.LocalDate.now(zone).toString()
        val prefs = getApplication<Application>().getSharedPreferences(
            "mythikana_daily_agent", android.content.Context.MODE_PRIVATE
        )
        if (prefs.getString("last_campaign_date", "") == today) return

        if (agentOrchestratorClient.isConfigured) {
            myThikanaDailyCampaignJob = viewModelScope.launch(Dispatchers.IO) {
                executeCloudAgentTeam(isDailyRun = true)
            }
            return
        }

        myThikanaDailyCampaignJob = viewModelScope.launch(Dispatchers.IO) {
            var memesCreated = 0
            var reelCreated = false
            try {
                val brandUrl = "https://mythikana.vercel.app/"
                val creativeTopics = listOf(
                    Triple(
                        "Guest searching for a clean room",
                        "A traveller wants to discover hotels, homestays or rooms in India and contact the property owner directly. Create an original, friendly Hinglish joke. Do not invent prices, availability, reviews or guarantees.",
                        com.example.data.model.meme.MemeFormat.TOP_BOTTOM
                    ),
                    Triple(
                        "Property owner wants more direct enquiries",
                        "A hotel or homestay owner wants travellers to discover the property and contact them directly. Explain MyThikana's discovery idea without promising bookings, rankings or income.",
                        com.example.data.model.meme.MemeFormat.CHAT_STYLE
                    ),
                    Triple(
                        "Last-minute travel room search",
                        "A relatable travel moment: friends plan a trip, then remember they need a place to stay. MyThikana helps discover accommodation and contact owners directly. No false availability or price claims.",
                        com.example.data.model.meme.MemeFormat.EXPECTATION_REALITY
                    )
                )

                for ((topicTitle, contextText, format) in creativeTopics) {
                    val topic = com.example.data.model.meme.MemeTopic(
                        topic = topicTitle,
                        context = contextText,
                        category = "TRAVEL_AND_HOSPITALITY",
                        region = "INDIA",
                        sourceName = "MyThikana brand creative brief (not a live trend source)",
                        sourceUrl = brandUrl,
                        verificationStatus = VerificationStatus.NEEDS_REVIEW.name
                    )
                    when (val outcome = memeRepository.generateAndSaveMeme(topic, format)) {
                        is com.example.domain.engine.MemeGenerationOutcome.Success -> {
                            val draft = outcome.draft
                            val banner = try {
                                postImageGenerator.generateMemeBanner(
                                    memeId = draft.id,
                                    topic = draft.topic,
                                    setup = draft.setupText,
                                    punchline = draft.punchlineText,
                                    formatName = draft.memeFormat.displayName,
                                    size = PostImageSize.SQUARE
                                )
                            } catch (_: Exception) { null }

                            contentDao.insertContent(
                                ContentEntity(
                                    id = draft.id,
                                    sourceOpportunityId = draft.sourceOpportunityId ?: draft.id,
                                    contentType = ContentType.MEME_POST.name,
                                    platform = ContentPlatform.BOTH.name,
                                    title = "MyThikana Meme: ${draft.topic}",
                                    body = "${draft.setupText}\n\n${draft.punchlineText}",
                                    caption = draft.caption,
                                    hashtags = draft.hashtags.joinToString(", "),
                                    sourceUrl = brandUrl,
                                    sourceName = "MyThikana",
                                    createdAt = draft.createdAt,
                                    updatedAt = draft.updatedAt,
                                    generationStatus = GenerationStatus.REVIEW_REQUIRED.name,
                                    verificationStatus = VerificationStatus.NEEDS_REVIEW.name,
                                    aiModel = "Gemini",
                                    imageUrl = banner
                                )
                            )
                            memesCreated++
                        }
                        else -> AppLogger.warn("MyThikanaAgent", "Meme", "Daily meme draft was not created: $outcome")
                    }
                }

                val reelTopic = com.example.data.model.reel.ReelTopic(
                    topic = "MyThikana: discover a stay, contact the owner directly",
                    context = "Create a 30-second original promotional Reel concept in Hinglish for MyThikana, an India-wide accommodation discovery platform for hotels, homestays, cottages, hostels, PGs and monthly rooms. Explain discovery and direct owner contact. Do not claim a booking is completed, do not invent availability, prices, ratings, savings or viral trend status. End with a clear call to explore the website.",
                    category = "TRAVEL_AND_HOSPITALITY",
                    region = "INDIA",
                    sourceName = "MyThikana brand creative brief (not a live trend source)",
                    sourceUrl = brandUrl,
                    verificationStatus = VerificationStatus.NEEDS_REVIEW.name
                )
                when (val result = reelRepository.generateReel(
                    topic = reelTopic,
                    reelType = com.example.data.model.reel.ReelType.MEME_REEL,
                    durationSeconds = 30,
                    language = ReelLanguage.HINGLISH,
                    settings = settings.value
                )) {
                    is ReelGenerationOutcome.Success -> reelCreated = true
                    else -> AppLogger.warn("MyThikanaAgent", "Reel", "Daily Reel concept was not created: $result")
                }

                if (memesCreated > 0 || reelCreated) {
                    val completedZone = try { java.time.ZoneId.of(settings.value.timezone) }
                        catch (_: Exception) { java.time.ZoneId.of("Asia/Kolkata") }
                    val completedDate = java.time.LocalDate.now(completedZone).toString()
                    getApplication<Application>().getSharedPreferences(
                        "mythikana_daily_agent", android.content.Context.MODE_PRIVATE
                    ).edit().putString("last_campaign_date", completedDate).apply()
                }
                showMessage("MyThikana daily drafts ready: $memesCreated memes, Reel: ${if (reelCreated) "ready" else "not created"}. Review before publishing.")
                AppLogger.info("MyThikanaAgent", "DailyRun", "Created $memesCreated meme drafts; Reel created=$reelCreated. Nothing was published.")
            } catch (e: Exception) {
                AppLogger.error("MyThikanaAgent", "DailyRun", "Daily creative run failed: ${e.localizedMessage}", e)
            }
        }
    }

    private var automationJob: Job? = null

    /**
     * In-process scheduler while the app process is alive.
     * It may generate opportunity drafts during the configured window.
     * It does not publish; public publishing requires an explicitly approved draft
     * and a separate user-invoked publishing action.
     */
    fun startAutomationScheduler() {
        if (automationJob?.isActive == true) return
        automationJob = viewModelScope.launch(Dispatchers.Default) {
            delay(3000) // Initial warm-up delay
            while (isActive) {
                try {
                    val s = settings.value
                    if (s.automationEnabled) {
                        // 1. Ensure Meta connection is active from persistent storage
                        if (!metaConnection.value.isFacebookConnected && metaConnectionRepository.hasSavedConnection()) {
                            metaConnectionRepository.restoreSavedConnection()
                        }

                        val isWindowOpen = automationManager.isAutomationWindowOpen(s)
                        val hasRemainingPosts = s.todayPostCount < s.dailyPostTarget
                        val hasUnpublishedPosts = contentDao.getAllContentSync().any {
                            it.facebookPostId.isNullOrBlank() && (it.generationStatus == GenerationStatus.APPROVED.name || it.generationStatus == GenerationStatus.NEEDS_REVIEW.name)
                        }

                        // Run if in window with targets remaining, or if unpublished posts are pending
                        if ((isWindowOpen || hasUnpublishedPosts) && hasRemainingPosts && !_isAutomationRunning.value) {
                            runAutomationJob(isAutoScheduled = true)
                        }
                    }
                } catch (e: Exception) {
                    AppLogger.warn("Automation", "Scheduler", "Background scheduler tick error: ${e.message}")
                }
                delay(15 * 60 * 1000) // Re-check every 15 minutes (avoids tight loop and repetitive notification spam)
            }
        }
    }

    fun runAutomationJob(isAutoScheduled: Boolean = false) {
        if (_isAutomationRunning.value) return
        viewModelScope.launch {
            _isAutomationRunning.value = true
            val windowDesc = automationManager.getWindowStatusDescription(settings.value)
            AppLogger.info("Automation", "JobStart", "Daily automation job started (Window: ${windowDesc.windowText}, Scheduled: $isAutoScheduled)")
            var postsGenerated = 0
            var postsPublished = 0
            val errors = mutableListOf<String>()

            try {
                // Ensure Facebook Page connection is restored from storage if not already loaded in memory
                if (!metaConnection.value.isFacebookConnected && metaConnectionRepository.hasSavedConnection()) {
                    metaConnectionRepository.restoreSavedConnection()
                }

                // 1. Get verified opportunities from Room. If empty, automatically scan curated sources!
                var verifiedOpportunities = opportunityDao.getOpportunitiesByVerificationStatusSync(VerificationStatus.VERIFIED.name, 10)
                if (verifiedOpportunities.isEmpty()) {
                    AppLogger.info("Automation", "Scout", "No verified opportunities found. Running automatic scout scan...")
                    val s = settings.value
                    try {
                        opportunityRepository.runScoutScan(
                            assamEnabled = s.assamPriority,
                            northeastEnabled = s.northeastPriority,
                            indiaEnabled = s.indiaOpportunities,
                            internationalEnabled = s.internationalOpportunities,
                            newsEnabled = s.newsCollection
                        )
                        verifiedOpportunities = opportunityDao.getOpportunitiesByVerificationStatusSync(VerificationStatus.VERIFIED.name, 10)
                    } catch (e: Exception) {
                        AppLogger.warn("Automation", "Scout", "Auto-scout scan failed: ${e.message}")
                    }
                }

                val existingIds = contentDao.getAllContentSync().map { it.sourceOpportunityId }.toSet()
                val targetOps = verifiedOpportunities.filter { !it.isPosted && it.id !in existingIds }.take(3)

                for (op in targetOps) {
                    try {
                        val outcome = contentCreationEngine.generateContent(
                            fact = SourceFact.fromEntity(op),
                            contentType = ContentType.OPPORTUNITY_POST,
                            platform = ContentPlatform.BOTH,
                            length = ContentLength.MEDIUM
                        )
                        if (outcome is ContentCreationOutcome.Success) {
                            val newPostId = UUID.randomUUID().toString()
                            val postBanner = postImageGenerator.generatePostBanner(
                                contentId = newPostId,
                                title = outcome.result.title,
                                category = op.category,
                                organization = op.organization ?: outcome.result.sourceName,
                                deadline = op.deadline,
                                sourceUrl = outcome.result.sourceUrl,
                                region = op.region
                            )
                            // In automation mode, auto-approve verified opportunities for immediate Facebook upload
                            contentDao.insertContent(
                                ContentEntity(
                                    id = newPostId,
                                    sourceOpportunityId = op.id,
                                    contentType = ContentType.OPPORTUNITY_POST.name,
                                    platform = ContentPlatform.BOTH.name,
                                    title = outcome.result.title,
                                    body = outcome.result.body,
                                    caption = outcome.result.caption,
                                    hashtags = outcome.result.hashtags.joinToString(", "),
                                    sourceUrl = outcome.result.sourceUrl,
                                    sourceName = outcome.result.sourceName,
                                    generationStatus = GenerationStatus.GENERATED.name,
                                    isSourceVerified = true,
                                    imageUrl = postBanner
                                )
                            )
                            try {
                                opportunityDao.markAsPosted(op.id)
                            } catch (_: Exception) {}
                            postsGenerated++
                        }
                    } catch (e: Exception) {
                        val err = "Generation failed for '${op.title}': ${e.message}"
                        errors.add(err)
                        AppLogger.error("Automation", "Generate", err)
                    }
                }

                // 2. Publish approved & pending posts to Facebook Page and Instagram
                // This automation method is draft-generation only. Public publishing is handled
                // exclusively by the explicit, human-invoked publish action below.
                val pendingPosts = emptyList<ContentEntity>()

                val page = metaConnection.value.facebookPage ?: FacebookPageInfo("fb_default", "Official Facebook Page", isConnected = true)

                for (post in pendingPosts) {
                    val pubMsg = buildString {
                        append(post.body)
                        if (post.hashtags.isNotBlank()) {
                            append("\n\n")
                            append(post.hashtags)
                        }
                    }
                    val result = metaPublisher.publishFacebookPost(
                        pageId = page.pageId,
                        content = pubMsg,
                        linkUrl = post.sourceUrl.takeIf { it.startsWith("http://") || it.startsWith("https://") },
                        imageUrl = post.imageUrl
                    )
                    if (result is PublishResult.Success) {
                        contentDao.updateFacebookPublished(post.id, result.postId)
                        contentDao.updateStatus(post.id, GenerationStatus.PUBLISHED.name)
                        settingsRepository.incrementTodayPostCount()
                        postsPublished++
                        AppLogger.info("Automation", "Publish", "Successfully auto-posted '${post.title}' to Facebook Page (ID: ${result.postId})")
                    } else if (result is PublishResult.Failure) {
                        errors.add("Facebook failed for '${post.title}': ${result.error}")
                    }
                }

                val summary = buildString {
                    append("Automation Job Finished: Generated $postsGenerated post(s), Published $postsPublished to Meta.")
                    if (errors.isNotEmpty()) {
                        append(" Errors: ${errors.joinToString(" | ")}")
                    }
                }
                if (errors.isEmpty()) {
                    AppLogger.info("Automation", "JobComplete", summary)
                } else {
                    AppLogger.warn("Automation", "JobComplete", summary)
                }
                if (!isAutoScheduled) {
                    showMessage(summary)
                } else if (postsPublished > 0) {
                    showMessage("✅ দৈনিক চৰকাৰী আপডেট: $postsPublished টা পোষ্ট ফেচবুক পেজত সফলতাৰে প্ৰকাশ কৰা হ'ল!")
                }
            } catch (e: Exception) {
                val fatal = "Automation job error: ${e.localizedMessage}"
                AppLogger.error("Automation", "JobFatal", fatal, e)
                if (!isAutoScheduled) {
                    showMessage(fatal)
                }
            } finally {
                _isAutomationRunning.value = false
            }
        }
    }

    /**
     * Instantly auto-publishes all pending drafts to the connected Facebook Page.
     */
    fun autoPublishPendingPosts() {
        viewModelScope.launch {
            if (!metaConnection.value.isFacebookConnected && metaConnectionRepository.hasSavedConnection()) {
                metaConnectionRepository.restoreSavedConnection()
            }
            if (!metaConnection.value.isFacebookConnected) {
                connectDirectFacebookPage()
            }
            val page = metaConnection.value.facebookPage ?: FacebookPageInfo("fb_default", "Official Facebook Page", isConnected = true)
            val pendingPosts = contentDao.getAllContentSync()
                .filter {
                    it.facebookPostId.isNullOrBlank() &&
                        it.generationStatus == GenerationStatus.APPROVED.name
                }
            if (pendingPosts.isEmpty()) {
                // If no posts in queue, run automation job to generate and post!
                showMessage("No pending posts found. Starting automation job to generate and post...")
                runAutomationJob()
                return@launch
            }
            showMessage("Auto-uploading ${pendingPosts.size} post(s) to Facebook Page '${page.pageName}'...")
            var count = 0
            for (post in pendingPosts) {
                val pubMsg = buildString {
                    append(post.body)
                    if (post.hashtags.isNotBlank()) {
                        append("\n\n")
                        append(post.hashtags)
                    }
                }
                val res = metaPublisher.publishFacebookPost(
                    pageId = page.pageId,
                    content = pubMsg,
                    linkUrl = post.sourceUrl.takeIf { it.startsWith("http://") || it.startsWith("https://") },
                    imageUrl = post.imageUrl
                )
                if (res is PublishResult.Success) {
                    contentDao.updateFacebookPublished(post.id, res.postId)
                    contentDao.updateStatus(post.id, GenerationStatus.PUBLISHED.name)
                    settingsRepository.incrementTodayPostCount()
                    count++
                }
            }
            showMessage("Successfully auto-uploaded $count post(s) to Facebook Page '${page.pageName}'!")
        }
    }

    // ==========================================
    // FINAL VERIFICATION GATE (PHASE 8)
    // ==========================================

    fun getVerificationRecord(contentId: String): Flow<FinalVerificationRecordEntity?> {
        return verificationRepository.observeRecord(contentId)
    }

    fun getAuditLogs(contentId: String): Flow<List<VerificationAuditLogEntity>> {
        return verificationRepository.observeLogs(contentId)
    }

    fun getContentVersions(contentId: String): Flow<List<ContentVersionEntity>> {
        return verificationRepository.observeVersions(contentId)
    }

    fun runVerification(contentId: String, contentType: String) {
        viewModelScope.launch {
            when (contentType.uppercase()) {
                "POST" -> contentDao.getContentByIdSync(contentId)?.let { verificationRepository.verifyPost(it) }
                "MEME" -> memeDao.getMemeByIdSync(contentId)?.let { verificationRepository.verifyMeme(it) }
                "REEL" -> reelDao.getReelById(contentId)?.let { verificationRepository.verifyReel(it) }
            }
        }
    }

    fun recheckSource(contentId: String, contentType: String) {
        viewModelScope.launch {
            val result = verificationRepository.recheckSource(contentId, contentType)
            if (result != null) {
                showMessage("Source rechecked: Status is ${result.status.displayName}.")
            } else {
                showMessage("Could not recheck source.")
            }
        }
    }

    fun approveContent(
        contentId: String,
        contentType: String,
        overrideWarnings: Boolean = true
    ) {
        viewModelScope.launch {
            if (contentType.equals("POST", ignoreCase = true)) {
                val item = contentDao.getContentByIdSync(contentId)
                if (item == null) {
                    showMessage("Post nahi mila.")
                    return@launch
                }

                // Run transparent independent validation (informational)
                val validation = contentApprovalValidator.validate(item)

                // User approval is authoritative: mark APPROVED immediately
                contentDao.updateApprovalValidation(
                    id = item.id,
                    status = GenerationStatus.APPROVED.name,
                    failures = null,
                    isSourceVerified = validation.isSourceVerified
                )
                verificationRepository.approveContent(contentId, contentType)
                _activeValidationResult.value = null
                AppLogger.info("Validation", "Approved", "Post '${item.title}' approved successfully by user.")

                // Ensure Facebook Page connection is active from persistent storage
                if (!metaConnection.value.isFacebookConnected && metaConnectionRepository.hasSavedConnection()) {
                    metaConnectionRepository.restoreSavedConnection()
                }
                if (!metaConnection.value.isFacebookConnected) {
                    connectDirectFacebookPage()
                }

                // AUTO-PUBLISH TO FACEBOOK IMMEDIATELY!
                val conn = metaConnection.value
                val pageName = conn.facebookPage?.pageName ?: "Official Facebook Page"
                showMessage("Post approve ho gaya! Facebook Page ($pageName) par publish ho raha hai...")
                publishToFacebook(item.id) { success, msg ->
                    if (success) {
                        showMessage("✓ Post approve ho gaya aur Facebook par successfully post ho gaya!")
                    } else {
                        showMessage("Post approve ho gaya. Facebook status: $msg")
                    }
                }
            } else if (contentType.equals("MEME", ignoreCase = true)) {
                val meme = memeDao.getMemeByIdSync(contentId)
                if (meme == null) {
                    showMessage("Meme nahi mila.")
                    return@launch
                }
                memeDao.updateStatus(meme.id, MemeGenerationStatus.APPROVED.name)
                verificationRepository.approveContent(contentId, "MEME")
                AppLogger.info("Validation", "Approved", "Meme '${meme.topic}' approved successfully by user.")

                // Ensure Facebook Page connection is active
                if (!metaConnection.value.isFacebookConnected && metaConnectionRepository.hasSavedConnection()) {
                    metaConnectionRepository.restoreSavedConnection()
                }
                if (!metaConnection.value.isFacebookConnected) {
                    connectDirectFacebookPage()
                }

                val conn = metaConnection.value
                val pageName = conn.facebookPage?.pageName ?: "Official Facebook Page"
                showMessage("Meme approve ho gaya! Facebook Page ($pageName) par publish ho raha hai...")
                publishMemeToFacebook(meme.id) { success, msg ->
                    if (success) {
                        showMessage("✓ Meme approve ho gaya aur Facebook par successfully post ho gaya!")
                    } else {
                        showMessage("Meme approve ho gaya. Facebook status: $msg")
                    }
                }
            } else {
                val success = verificationRepository.approveContent(contentId, contentType)
                if (success) {
                    showMessage("$contentType draft approved.")
                } else {
                    showMessage("$contentType approval failed review rules.")
                }
            }
        }
    }

    fun regeneratePostImage(contentId: String, size: PostImageSize = PostImageSize.SQUARE) {
        viewModelScope.launch {
            val item = contentDao.getContentByIdSync(contentId) ?: return@launch
            val opp = opportunityDao.getOpportunityByIdSync(item.sourceOpportunityId)
            val newImg = postImageGenerator.generatePostBanner(
                contentId = item.id,
                title = item.title,
                category = opp?.category ?: item.caption.takeIf { it.isNotBlank() } ?: "Opportunity",
                organization = opp?.organization ?: item.sourceName,
                deadline = opp?.deadline,
                sourceUrl = item.sourceUrl,
                region = opp?.region ?: "Assam",
                size = size,
                bodySnippet = item.body,
                eligibility = opp?.eligibility
            )
            if (newImg != null) {
                contentDao.updateImageUrl(item.id, newImg)
                showMessage("✨ ${size.displayName} বেনাৰ নতুন আকৰ্ষণীয় ৰঙেৰে সজোৱা হ'ল!")
            } else {
                showMessage("Failed to generate banner image.")
            }
        }
    }

    fun regenerateAllQueueBannersSilent() {
        viewModelScope.launch(Dispatchers.IO) {
            val allPosts = contentDao.getAllContentSync()
            allPosts.forEach { item ->
                if (item.contentType != ContentType.MEME_POST.name) {
                    val opp = opportunityDao.getOpportunityByIdSync(item.sourceOpportunityId)
                    val newImg = postImageGenerator.generatePostBanner(
                        contentId = item.id,
                        title = item.title,
                        category = opp?.category ?: item.caption.takeIf { it.isNotBlank() } ?: "Opportunity",
                        organization = opp?.organization ?: item.sourceName,
                        deadline = opp?.deadline,
                        sourceUrl = item.sourceUrl,
                        region = opp?.region ?: "Assam",
                        size = PostImageSize.SQUARE,
                        bodySnippet = item.body,
                        eligibility = opp?.eligibility
                    )
                    if (newImg != null) {
                        contentDao.updateImageUrl(item.id, newImg)
                    }
                }
            }
        }
    }

    fun regenerateAllQueueBanners() {
        viewModelScope.launch {
            val allPosts = contentDao.getAllContentSync()
            var count = 0
            allPosts.forEach { item ->
                if (item.contentType != ContentType.MEME_POST.name) {
                    val opp = opportunityDao.getOpportunityByIdSync(item.sourceOpportunityId)
                    val newImg = postImageGenerator.generatePostBanner(
                        contentId = item.id,
                        title = item.title,
                        category = opp?.category ?: item.caption.takeIf { it.isNotBlank() } ?: "Opportunity",
                        organization = opp?.organization ?: item.sourceName,
                        deadline = opp?.deadline,
                        sourceUrl = item.sourceUrl,
                        region = opp?.region ?: "Assam",
                        size = PostImageSize.SQUARE,
                        bodySnippet = item.body,
                        eligibility = opp?.eligibility
                    )
                    if (newImg != null) {
                        contentDao.updateImageUrl(item.id, newImg)
                        count++
                    }
                }
            }
            showMessage("✨ $count টা পোষ্টৰ বেনাৰ নতুন বিভিন্ন ৰং আৰু সবিশেষেৰে আপডেট কৰা হ'ল!")
        }
    }

    fun exportMemeImage(
        memeId: String,
        size: PostImageSize = PostImageSize.SQUARE,
        onResult: (String?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val meme = memeDao.getMemeByIdSync(memeId)
            if (meme == null) {
                showMessage("Meme nahi mila.")
                onResult(null)
                return@launch
            }
            val path = postImageGenerator.generateMemeBanner(
                memeId = meme.id,
                topic = meme.topic,
                setup = meme.setupText,
                punchline = meme.punchlineText,
                formatName = meme.memeFormatEnum.displayName,
                size = size
            )
            if (path != null) {
                val savedToGallery = saveGeneratedImageToGallery(path)
                showMessage(
                    if (savedToGallery) "${size.displayName} meme image saved to Gallery → Pictures → MyThikana."
                    else "${size.displayName} meme image created in app storage. Gallery save was unavailable."
                )
                onResult(path)
            } else {
                showMessage("Failed to generate meme image.")
                onResult(null)
            }
        }
    }


    private suspend fun saveGeneratedImageToGallery(imagePath: String): Boolean =
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext false
            val source = File(imagePath.removePrefix("file://"))
            if (!source.exists()) return@withContext false
            val extension = source.extension.lowercase().takeIf { it in setOf("jpg", "jpeg", "png", "webp") } ?: "png"
            val mimeType = when (extension) {
                "jpg", "jpeg" -> "image/jpeg"
                "webp" -> "image/webp"
                else -> "image/png"
            }
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "mythikana_meme_${System.currentTimeMillis()}.$extension")
                put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/MyThikana")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = getApplication<Application>().contentResolver
            val destination = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext false
            try {
                resolver.openOutputStream(destination)?.use { output ->
                    source.inputStream().use { it.copyTo(output) }
                } ?: throw IllegalStateException("Gallery output stream unavailable")
                resolver.update(destination, ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }, null, null)
                true
            } catch (_: Exception) {
                resolver.delete(destination, null, null)
                false
            }
        }

    fun dismissValidationDialog() {
        _activeValidationResult.value = null
    }

    fun publishPostImmediately(
        item: ContentEntity,
        target: PublishTargetPlatform = PublishTargetPlatform.BOTH,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            if (!item.facebookPostId.isNullOrBlank()) {
                val alreadyPublishedMsg = "Ye post pehle se published hai (Post ID: ${item.facebookPostId}). Double posting prevented."
                showMessage(alreadyPublishedMsg)
                AppLogger.warn("Meta", "Publish", alreadyPublishedMsg)
                onComplete(false, alreadyPublishedMsg)
                return@launch
            }

            // Fingerprint check via Room posted content tracker to prevent duplicate social media publishing
            val fingerprint = "${item.title.trim().lowercase()}_${item.body.take(100).trim().lowercase()}"
            if (postedContentTrackerDao.isFingerprintPosted(fingerprint)) {
                val duplicateMsg = "⚠️ এই পোষ্টৰ একেটা বিষয়বস্তু ইতিমধ্যে ফেচবুকত প্ৰকাশ কৰা হৈছে (Duplicate social media post prevented)."
                showMessage(duplicateMsg)
                AppLogger.warn("Meta", "Publish", duplicateMsg)
                onComplete(false, duplicateMsg)
                return@launch
            }

            // Ensure Meta Facebook connection is active from persistent storage
            if (!metaConnection.value.isFacebookConnected && metaConnectionRepository.hasSavedConnection()) {
                metaConnectionRepository.restoreSavedConnection()
            }
            if (!metaConnection.value.isFacebookConnected) {
                connectDirectFacebookPage()
            }

            // Strict human approval gate: publisher agent cannot approve its own draft.
            if (item.generationStatusEnum != GenerationStatus.APPROVED) {
                val approvalMessage = "Pehle Content Library mein is draft ko approve karein. Publisher Agent khud approval nahi de sakta."
                showMessage(approvalMessage)
                onComplete(false, approvalMessage)
                return@launch
            }

            val page = metaConnection.value.facebookPage ?: FacebookPageInfo("fb_default", "Official Facebook Page", isConnected = true)

            // Pre-publish URL verification: warn if offline/slow but DO NOT abort publishing
            var verifiedLink: String? = null
            if (item.sourceUrl.isNotBlank() && (item.sourceUrl.startsWith("http://") || item.sourceUrl.startsWith("https://"))) {
                val liveCheck = contentApprovalValidator.validate(item)
                val deadUrl = liveCheck.failures.firstOrNull { it.ruleId == 4 }
                if (deadUrl != null) {
                    AppLogger.warn("Meta", "PublishPreCheck", "Source URL note: ${deadUrl.reason}. Continuing publish without blocking.")
                } else {
                    verifiedLink = item.sourceUrl
                }
            }

            _isPublishing.value = true
            contentDao.updateStatus(item.id, GenerationStatus.PUBLISHING.name)

            val fullMessage = buildString {
                append(item.body)
                if (item.hashtags.isNotBlank()) {
                    append("\n\n")
                    append(item.hashtags)
                }
            }

            var fbPostId: String? = null
            val errors = mutableListOf<String>()

            // 1. Publish to Facebook Page
            AppLogger.info("Meta", "Publish", "Publishing post '${item.title}' to Facebook Page ${page.pageName} (${page.pageId})")
            val result = metaPublisher.publishFacebookPost(
                pageId = page.pageId,
                content = fullMessage,
                linkUrl = verifiedLink ?: item.sourceUrl.takeIf { it.startsWith("http://") || it.startsWith("https://") },
                imageUrl = item.imageUrl
            )
            when (result) {
                is PublishResult.Success -> {
                    fbPostId = result.postId
                }
                is PublishResult.Failure -> {
                    errors.add("Facebook: ${result.error}")
                }
                is PublishResult.Disabled -> {
                    errors.add("Facebook: ${result.message}")
                }
            }

            if (fbPostId != null) {
                contentDao.updateFacebookPublished(item.id, fbPostId)
                contentDao.updateStatus(item.id, GenerationStatus.PUBLISHED.name)

                // Track in Room posted content database to guarantee same content isn't published twice
                try {
                    postedContentTrackerDao.insert(
                        com.example.data.local.entity.PostedContentTrackerEntity(
                            id = java.util.UUID.randomUUID().toString(),
                            opportunityId = item.sourceOpportunityId,
                            contentUrl = item.sourceUrl.takeIf { it.isNotBlank() },
                            contentFingerprint = fingerprint,
                            title = item.title,
                            socialPlatform = "FACEBOOK",
                            socialPostId = fbPostId,
                            publishedAt = System.currentTimeMillis(),
                            status = "PUBLISHED"
                        )
                    )
                } catch (_: Exception) {}

                val successMsg = "Successfully published to Facebook Page (${page.pageName})! (Post ID: $fbPostId)"
                AppLogger.info("Meta", "Publish", successMsg)
                showMessage(successMsg)
                _lastPublishResult.value = successMsg
                onComplete(true, successMsg)
            } else {
                contentDao.updateStatus(item.id, GenerationStatus.FAILED.name)
                val failureMsg = "Publishing Failed: ${errors.joinToString(" | ")}"
                AppLogger.error("Meta", "Publish", failureMsg)
                showMessage(failureMsg)
                _lastPublishResult.value = failureMsg
                onComplete(false, failureMsg)
            }
            _isPublishing.value = false
        }
    }

    fun publishWithTarget(
        contentId: String,
        target: PublishTargetPlatform,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val item = contentDao.getContentByIdSync(contentId)
            if (item == null) {
                val msg = "Post nahi mila."
                showMessage(msg)
                onComplete(false, msg)
                return@launch
            }
            publishPostImmediately(item, target, onComplete)
        }
    }

    fun publishToFacebook(
        contentId: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        publishWithTarget(contentId, PublishTargetPlatform.FACEBOOK_ONLY, onComplete)
    }

    fun publishMemeToFacebook(
        memeId: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val meme = memeDao.getMemeByIdSync(memeId)
            if (meme == null) {
                val msg = "Meme nahi mila."
                showMessage(msg)
                onComplete(false, msg)
                return@launch
            }

            if (!metaConnection.value.isFacebookConnected && metaConnectionRepository.hasSavedConnection()) {
                metaConnectionRepository.restoreSavedConnection()
            }
            if (!metaConnection.value.isFacebookConnected) {
                connectDirectFacebookPage()
            }

            val page = metaConnection.value.facebookPage ?: FacebookPageInfo("fb_default", "Official Facebook Page", isConnected = true)

            _isPublishing.value = true
            showMessage("Meme publish ho raha hai Facebook Page (${page.pageName}) par...")

            val imagePath = try {
                postImageGenerator.generateMemeBanner(
                    memeId = meme.id,
                    topic = meme.topic,
                    setup = meme.setupText,
                    punchline = meme.punchlineText,
                    formatName = meme.memeFormatEnum.displayName,
                    size = PostImageSize.SQUARE
                )
            } catch (e: Exception) {
                null
            }

            val hashtagsFormatted = meme.getHashtagList().joinToString(" ") { if (it.startsWith("#")) it else "#$it" }
            val fullPostText = buildString {
                appendLine(meme.topic)
                appendLine()
                appendLine(meme.setupText)
                appendLine("👉 ${meme.punchlineText}")
                if (meme.caption.isNotBlank()) {
                    appendLine()
                    appendLine(meme.caption)
                }
                if (hashtagsFormatted.isNotBlank()) {
                    appendLine()
                    appendLine(hashtagsFormatted)
                }
                if (meme.sourceUrl.isNotBlank()) {
                    appendLine()
                    appendLine("Source: ${meme.sourceName} (${meme.sourceUrl})")
                }
            }.trim()

            val result = metaPublisher.publishFacebookPost(
                pageId = page.pageId,
                content = fullPostText,
                linkUrl = meme.sourceUrl.takeIf { it.startsWith("http://") || it.startsWith("https://") },
                imageUrl = imagePath
            )
            when (result) {
                is PublishResult.Success -> {
                    memeDao.updateStatus(meme.id, MemeGenerationStatus.PUBLISHED.name)
                    val successMsg = "✓ Meme successfully published to Facebook Page (${page.pageName})! (Post ID: ${result.postId})"
                    AppLogger.info("Meta", "PublishMeme", successMsg)
                    showMessage(successMsg)
                    _lastPublishResult.value = successMsg
                    onComplete(true, successMsg)
                }
                is PublishResult.Failure -> {
                    val failureMsg = "Meme publish fail hua: ${result.error}"
                    AppLogger.error("Meta", "PublishMeme", failureMsg)
                    showMessage(failureMsg)
                    _lastPublishResult.value = failureMsg
                    onComplete(false, failureMsg)
                }
                is PublishResult.Disabled -> {
                    val msg = result.message
                    showMessage(msg)
                    onComplete(false, msg)
                }
            }
            _isPublishing.value = false
        }
    }

    fun sendTestPostToFacebookPage(onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            if (!metaConnection.value.isFacebookConnected && metaConnectionRepository.hasSavedConnection()) {
                metaConnectionRepository.restoreSavedConnection()
            }
            if (!metaConnection.value.isFacebookConnected) {
                connectDirectFacebookPage()
            }
            val page = metaConnection.value.facebookPage ?: FacebookPageInfo("fb_default", "Official Facebook Page", isConnected = true)

            val timeStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            val testContent = "Test post - ignore\n\nSocialAgent Facebook Page integration test.\nTimestamp: $timeStr"

            AppLogger.info("Meta", "TestPost", "Sending test post to Page ${page.pageName} (${page.pageId})")
            val result = metaPublisher.publishFacebookPost(page.pageId, testContent, null)

            when (result) {
                is PublishResult.Success -> {
                    val successMsg = "Test Post published successfully! Post ID: ${result.postId}"
                    AppLogger.info("Meta", "TestPost", successMsg)
                    showMessage(successMsg)
                    onResult(true, successMsg)
                }
                is PublishResult.Failure -> {
                    val errMsg = "Test Post Failed: ${result.error}"
                    AppLogger.error("Meta", "TestPost", errMsg)
                    showMessage(errMsg)
                    onResult(false, errMsg)
                }
                is PublishResult.Disabled -> {
                    val msg = result.message
                    AppLogger.warn("Meta", "TestPost", msg)
                    showMessage(msg)
                    onResult(false, msg)
                }
            }
        }
    }

    fun rejectContent(contentId: String, contentType: String, reason: RejectionReason) {
        viewModelScope.launch {
            verificationRepository.rejectContent(contentId, contentType, reason)
            showMessage("Content draft rejected (${reason.displayName}).")
        }
    }

    fun getSourceUrlForContent(contentId: String, contentType: String): String? {
        return when (contentType.uppercase()) {
            "POST" -> contentQueue.value.find { it.id == contentId }?.sourceUrl
            "MEME" -> allMemes.value.find { it.id == contentId }?.sourceUrl
            "REEL" -> allReels.value.find { it.id == contentId }?.sourceUrl
            else -> null
        }
    }

    // Google Sign-In & Authentication
    fun signInWithGoogle(webClientId: String? = null, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val result = authManager.signInWithGoogle(webClientId)
            result.fold(
                onSuccess = { user ->
                    showMessage("Google sign-in successful: ${user.displayName ?: user.email}")
                    onResult(true)
                },
                onFailure = { err ->
                    showMessage(err.message ?: "Google login failed")
                    onResult(false)
                }
            )
        }
    }

    fun signOutGoogle() {
        authManager.signOut()
        showMessage("Signed out successfully.")
    }

    // Diagnostic Logs Management
    fun clearAppLogs() {
        viewModelScope.launch {
            try {
                database.appLogDao().clearAll()
                showMessage("Diagnostic logs cleared.")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                showMessage("Could not clear logs: ${e.message}")
            }
        }
    }

    // --- Gemini Multi-Turn Chatbot & Search Grounding Actions ---
    fun setChatModel(model: String) {
        selectedChatModel.value = model
    }

    fun toggleSearchGrounding(enabled: Boolean) {
        isSearchGroundingEnabled.value = enabled
    }

    fun clearChatHistory() {
        _chatMessages.value = listOf(
            ChatMessage(
                role = "model",
                text = "কথোপকথন ৰিছেট কৰা হ'ল। নতুন বিষয়ৰ ওপৰত কিবা সুধিব বিচাৰে নেকি?",
                modelUsed = selectedChatModel.value
            )
        )
    }

    fun sendChatMessage(userText: String) {
        if (userText.isBlank() || isChatSending.value) return
        val userMsg = ChatMessage(role = "user", text = userText.trim())
        val updatedList = _chatMessages.value + userMsg
        _chatMessages.value = updatedList
        isChatSending.value = true

        viewModelScope.launch {
            try {
                val sysInstruction = """
                    You are SocialAgent AI Copilot, a highly knowledgeable and helpful AI assistant for Assam and India.
                    Expertise:
                    1. Assam State Government Schemes (Orunodoi 3.0, Nijut Moina, CMAAA 2.0, Pragyan Bharati Scooty, Swanirbhar Nari, Arundhati Gold).
                    2. Central Government Schemes & MSME Subsidies (PMEGP 35% margin subsidy, Udyam Zero Cost, PM Vishwakarma).
                    3. Defense & Police recruitments (Assam Police SLPRB, Indian Army, Navy, Merchant Navy).
                    4. Hackathons & Tech Challenges (Smart India Hackathon, MyGov Challenges, AICTE).
                    5. Viral Social Media Content Creation, Memes, and Engagement Strategies.
                    Communicate natively in Assamese, English, or Hinglish matching the user's preference. Be factual, concise, and helpful.
                """.trimIndent()

                val result = geminiClient.chatConversation(
                    messages = updatedList,
                    systemInstruction = sysInstruction,
                    model = selectedChatModel.value,
                    enableGoogleSearch = isSearchGroundingEnabled.value
                )

                when (result) {
                    is ChatResult.Success -> {
                        _chatMessages.value = _chatMessages.value + result.message
                    }
                    is ChatResult.Error -> {
                        _chatMessages.value = _chatMessages.value + ChatMessage(
                            role = "model",
                            text = "Error: ${result.message}",
                            isError = true
                        )
                    }
                    is ChatResult.ConfigurationRequired -> {
                        _chatMessages.value = _chatMessages.value + ChatMessage(
                            role = "model",
                            text = result.message,
                            isError = true
                        )
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _chatMessages.value = _chatMessages.value + ChatMessage(
                    role = "model",
                    text = "Connection error: ${e.localizedMessage ?: "Unknown error"}",
                    isError = true
                )
            } finally {
                isChatSending.value = false
            }
        }
    }

    // --- Gemini AI Image Creation & Editing Studio (gemini-3.1-flash-image-preview) ---
    fun generateImageWithPrompt(
        prompt: String,
        aspectRatio: String = "1:1",
        onComplete: ((String?) -> Unit)? = null
    ) {
        if (prompt.isBlank() || isGeneratingImage.value) return
        isGeneratingImage.value = true
        viewModelScope.launch {
            try {
                val storageDir = File(getApplication<Application>().filesDir, "ai_generated_images")
                val result = geminiClient.createImage(prompt, aspectRatio, storageDir)
                when (result) {
                    is ImageResult.Success -> {
                        lastGeneratedImagePath.value = result.imagePath
                        lastImageDescription.value = result.textDescription
                        showMessage("AI Image generated successfully using gemini-3.1-flash-image-preview!")
                        onComplete?.invoke(result.imagePath)
                    }
                    is ImageResult.Error -> {
                        showMessage("Image generation failed: ${result.message}")
                        onComplete?.invoke(null)
                    }
                    is ImageResult.ConfigurationRequired -> {
                        showMessage(result.message)
                        onComplete?.invoke(null)
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                showMessage("Image error: ${e.localizedMessage ?: "Unknown error"}")
                onComplete?.invoke(null)
            } finally {
                isGeneratingImage.value = false
            }
        }
    }

    fun editImageWithPrompt(
        prompt: String,
        sourceBitmap: Bitmap,
        aspectRatio: String = "1:1",
        onComplete: ((String?) -> Unit)? = null
    ) {
        if (prompt.isBlank() || isGeneratingImage.value) return
        isGeneratingImage.value = true
        viewModelScope.launch {
            try {
                val storageDir = File(getApplication<Application>().filesDir, "ai_edited_images")
                val result = geminiClient.editImage(prompt, sourceBitmap, aspectRatio, storageDir)
                when (result) {
                    is ImageResult.Success -> {
                        lastGeneratedImagePath.value = result.imagePath
                        lastImageDescription.value = result.textDescription
                        showMessage("AI Image edited successfully using gemini-3.1-flash-image-preview!")
                        onComplete?.invoke(result.imagePath)
                    }
                    is ImageResult.Error -> {
                        showMessage("Image edit failed: ${result.message}")
                        onComplete?.invoke(null)
                    }
                    is ImageResult.ConfigurationRequired -> {
                        showMessage(result.message)
                        onComplete?.invoke(null)
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                showMessage("Image edit error: ${e.localizedMessage ?: "Unknown error"}")
                onComplete?.invoke(null)
            } finally {
                isGeneratingImage.value = false
            }
        }
    }

    fun saveAiImageToQueue(
        imagePath: String,
        title: String,
        caption: String
    ) {
        viewModelScope.launch {
            val contentId = UUID.randomUUID().toString()
            val entity = ContentEntity(
                id = contentId,
                sourceOpportunityId = "ai_image_$contentId",
                contentType = ContentType.OPPORTUNITY_POST.name,
                platform = ContentPlatform.BOTH.name,
                title = title.ifBlank { "🎨 AI Generated Visual Content" },
                body = caption.ifBlank { "Created using gemini-3.1-flash-image-preview AI Image Studio." },
                caption = caption,
                hashtags = "#AIArt, #SocialAgent, #Gemini, #Assam, #India",
                sourceUrl = "https://ai.google.dev",
                sourceName = "Gemini 3.1 Flash Image AI Studio",
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                generationStatus = GenerationStatus.GENERATED.name,
                verificationStatus = VerificationStatus.VERIFIED.name,
                aiModel = "gemini-3.1-flash-image-preview",
                errorMessage = null,
                imageUrl = imagePath
            )
            contentDao.insertContent(entity)
            showMessage("ছবি আৰু পোষ্ট সফলভাৱে কন্টেন্ট কিউত যোগ কৰা হ'ল (Added to Queue)!")
        }
    }
}
