package com.example.data.remote

import com.example.domain.model.*
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ApiResponse<T>(
    val success: Boolean,
    val message: String? = null,
    val data: T? = null
)

@JsonClass(generateAdapter = true)
data class AuthSessionResponse(
    val token: String,
    val profile: UserProfile
)

@JsonClass(generateAdapter = true)
data class LoginRequest(
    val uid: String,
    val pin: String,
    val mfaCode: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationAddress: String? = null
)

@JsonClass(generateAdapter = true)
data class BootstrapStatusResponse(
    val workerDeployed: Boolean = true,
    val d1Ready: Boolean = false,
    val d1SchemaMissing: Boolean = false,
    val r2Ready: Boolean = false,
    val maintenanceMode: Boolean = false,
    val maintenanceTitle: String = "",
    val appUpdatePopup: AppUpdatePopupConfig = AppUpdatePopupConfig()
)

@JsonClass(generateAdapter = true)
data class RegisterUserRequest(
    val name: String,
    val fatherName: String,
    val profilePhotoUrl: String?,
    val mobile: String,
    val address: String,
    val email: String,
    val gender: String,
    val age: Int,
    val country: String,
    val nidOrBirthReg: String?,
    val referralCode: String?,
    val teamName: String?,
    val securityQuestions: List<SecurityQuestionPair> = emptyList(),
    val pin: String,
    val mfaEnabled: Boolean = false,
    val mfaSecretBase32: String? = null
)

@JsonClass(generateAdapter = true)
data class RegisterPublisherRequest(
    val name: String,
    val profilePhotoUrl: String?,
    val mobile: String,
    val address: String,
    val email: String,
    val gender: String,
    val age: Int,
    val country: String,
    val nidOrBirthReg: String?,
    val organizationName: String,
    val organizationEmailOrWeb: String,
    val organizationPhotoUrl: String?,
    val securityQuestions: List<SecurityQuestionPair> = emptyList(),
    val pin: String,
    val mfaEnabled: Boolean = false,
    val mfaSecretBase32: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationAddress: String? = null
)

@JsonClass(generateAdapter = true)
data class RegisterUidResponse(
    val uid: String,
    val serialNumber: Int
)

@JsonClass(generateAdapter = true)
data class ResetPinRequest(
    val uid: String,
    val securityAnswers: List<SecurityQuestionPair> = emptyList(),
    val newPin: String,
    val contactVerification: String? = null,
    val mfaCode: String? = null
)

@JsonClass(generateAdapter = true)
data class UpdateProfileRequest(
    val address: String,
    val gender: String,
    val age: Int,
    val country: String,
    val nidOrBirthReg: String?,
    val fatherName: String?,
    val profilePhotoUrl: String?
)

@JsonClass(generateAdapter = true)
data class UpdateLocationRequest(
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val eventType: String = "LIVE"
)

@JsonClass(generateAdapter = true)
data class UpdatePinRequest(
    val oldPin: String,
    val newPin: String
)

@JsonClass(generateAdapter = true)
data class ToggleUserTotpRequest(
    val secretBase32: String? = null,
    val code: String? = null,
    val enable: Boolean
)

@JsonClass(generateAdapter = true)
data class DeleteAccountRequest(
    val pin: String,
    val securityAnswers: List<SecurityQuestionPair> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DepositCreateRequest(
    val amountBdt: Double
)

@JsonClass(generateAdapter = true)
data class DepositCreateResponse(
    val transactionRef: String,
    val paymentUrl: String,
    val amountBdt: Double
)

@JsonClass(generateAdapter = true)
data class WithdrawSubmitRequest(
    val method: String,
    val walletNumber: String,
    val amountBdt: Double,
    val pin: String,
    val bankDetails: BankDetailsPayload? = null
)

@JsonClass(generateAdapter = true)
data class SendMoneyRequest(
    val receiverUid: String,
    val amountBdt: Double,
    val pin: String
)

@JsonClass(generateAdapter = true)
data class PlanPurchaseRequest(
    val planTier: String,
    val promoCode: String? = null
)

@JsonClass(generateAdapter = true)
data class PlanPurchaseResponse(
    val profile: UserProfile,
    val originalPriceBdt: Double = 0.0,
    val discountBdt: Double = 0.0,
    val netPaidBdt: Double = 0.0,
    val promoApplied: String? = null,
    val purchasedAtMs: Long = 0L,
    val expiresAtMs: Long = 0L
)

@JsonClass(generateAdapter = true)
data class PromoValidationResponse(
    val valid: Boolean = false,
    val code: String = "",
    val discountBdt: Double = 0.0,
    val promoType: String = "PERMANENT",
    val maxUses: Int = 0,
    val usedCount: Int = 0,
    val message: String? = null
)

@JsonClass(generateAdapter = true)
data class CreateMicroJobRequest(
    val title: String,
    val description: String,
    val categoryId: String,
    val categoryName: String = "",
    val thumbnails: List<String>,
    val proofFields: List<MicroJobProofField> = emptyList(),
    val pricePerSlotBdt: Double,
    val totalSlots: Int,
    val regionType: String = "LOCAL"
)

@JsonClass(generateAdapter = true)
data class JobSubmissionRequest(
    val jobId: String,
    val proofText: String,
    val proofMediaUrl: String?,
    val proofEntries: List<MicroJobProofEntry> = emptyList()
)

@JsonClass(generateAdapter = true)
data class RechargeSubmitRequest(
    val operatorName: String,
    val mobileNumber: String,
    val amountBdt: Double,
    val driveOfferId: String? = null
)

@JsonClass(generateAdapter = true)
data class TopUpSubmitRequest(
    val gameName: String,
    val packageId: String,
    val playerGameUid: String
)

@JsonClass(generateAdapter = true)
data class ResellOrderRequest(
    val productId: String,
    val customerName: String,
    val customerMobile: String,
    val customerAddress: String,
    val customerEmail: String?,
    val customerVillage: String = "",
    val customerUpazila: String = "",
    val customerDistrict: String = "",
    val customerDivision: String = "",
    val customerCountry: String = "",
    val customerGender: String = "",
    val selectedVariants: List<SmmFieldEntry> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CreateAdCampaignRequest(
    val title: String,
    val mediaUrl: String,
    val isVideo: Boolean,
    val packageCode: String,
    val targetUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class CreateProductPostRequest(
    val title: String,
    val description: String,
    val category: String,
    val images: List<String>,
    val variants: List<ProductVariantBox> = emptyList(),
    val stockSlots: Int,
    val adminPriceBdt: Double,
    val resellPriceBdt: Double,
    val regionType: String = "LOCAL"
)

@JsonClass(generateAdapter = true)
data class CreateTeamRequest(
    val teamName: String,
    val description: String = "",
    val teamLink: String = "",
    val leaderTelegram: String = "",
    val admin1Telegram: String = "",
    val admin2Telegram: String = ""
)

@JsonClass(generateAdapter = true)
data class JoinTeamRequest(
    val teamName: String
)

@JsonClass(generateAdapter = true)
data class TypingJobSubmitRequest(
    val articleText: String
)

@JsonClass(generateAdapter = true)
data class SmmOrderSubmitRequest(
    val platformId: String,
    val credential: String = "",
    val password: String = "",
    val entries: List<SmmFieldEntry> = emptyList()
)

@JsonClass(generateAdapter = true)
data class QuizRewardClaimRequest(
    val dateKey: String,
    val correctCount: Int,
    val totalQuestions: Int = 12,
    val rewardBdt: Double,
    val timedOutOrWrong: Boolean = false
)

@JsonClass(generateAdapter = true)
data class SupportOrReportRequest(
    val type: String, // SUPPORT or REPORT
    val title: String,
    val description: String,
    val telegramUsername: String
)

@JsonClass(generateAdapter = true)
data class FeedbackRequest(
    val stars: Int,
    val comment: String
)

@JsonClass(generateAdapter = true)
data class PresignR2Request(
    val fileName: String,
    val contentType: String,
    val folder: String
)

@JsonClass(generateAdapter = true)
data class PresignR2Response(
    val uploadUrl: String,
    val publicUrl: String
)

@JsonClass(generateAdapter = true)
data class PeerKeyLookupResponse(
    val uid: String,
    val name: String,
    val photoUrl: String?,
    val publicKeyBase64: String,
    val activePlan: String,
    val role: String = "USER",
    val canMessage: Boolean = true,
    val privacyBlocked: Boolean = false,
    val privacyMessage: String = "",
    val isBlocked: Boolean = false,
    val isMuted: Boolean = false,
    val isOnline: Boolean = false
)

@JsonClass(generateAdapter = true)
data class EncryptedRelayEnvelope(
    val id: String,
    val senderUid: String,
    val senderName: String,
    val recipientUid: String,
    val messageType: String,
    val ciphertextBase64: String,
    val senderPublicKeyBase64: String,
    val timestampMillis: Long
)

@JsonClass(generateAdapter = true)
data class SfuSessionResponse(
    val sessionId: String
)

@JsonClass(generateAdapter = true)
data class SfuTracksRequest(
    val sessionId: String,
    val sdpOffer: String,
    val trackName: String,
    val remotePublisherSessionId: String? = null,
    val remoteTrackName: String? = null
)

@JsonClass(generateAdapter = true)
data class SfuTracksResponse(
    val sessionDescriptionSdp: String,
    val sessionDescriptionType: String,
    val requiresImmediateRenegotiation: Boolean = false
)

@JsonClass(generateAdapter = true)
data class SfuRenegotiateRequest(
    val sessionId: String,
    val sdpAnswer: String
)

@JsonClass(generateAdapter = true)
data class SfuCallInviteRequest(
    val peerUid: String,
    val isVideo: Boolean,
    val callerSessionId: String,
    val trackName: String
)

@JsonClass(generateAdapter = true)
data class SfuCallAnswerRequest(
    val callId: String,
    val calleeSessionId: String,
    val trackName: String
)

@JsonClass(generateAdapter = true)
data class SfuCallSessionInfo(
    val callId: String,
    val callerUid: String,
    val callerName: String,
    val calleeUid: String,
    val calleeName: String,
    val isVideo: Boolean,
    val callerSessionId: String,
    val callerTrackName: String = "fleearn_audio",
    val calleeSessionId: String? = null,
    val calleeTrackName: String? = null,
    val status: String = "RINGING" // RINGING, ANSWERED, ENDED
)

@JsonClass(generateAdapter = true)
data class HomeFeedResponse(
    val profile: UserProfile,
    val homeBanners: List<BannerItem>,
    val targetProgress: TargetProgress,
    val companyConfig: CompanyConfig = CompanyConfig(),
    val ratesConfig: PlatformRatesConfig = PlatformRatesConfig(),
    val lastQuizAttemptAtMs: Long = 0L,
    val unreadNotificationCount: Int = 0,
    val withdrawBanks: WithdrawBankSettings = WithdrawBankSettings(),
    val localPaymentBanks: List<LocalPaymentBank> = emptyList(),
    val appUpdatePopup: AppUpdatePopupConfig = AppUpdatePopupConfig()
)

@JsonClass(generateAdapter = true)
data class JobMarketplaceResponse(
    val categories: List<JobCategory>,
    val jobs: List<MicroJob>,
    val publisherAds: List<AdBannerItem>,
    val driveOffers: List<DriveOffer>,
    val topUpPackages: List<TopUpPackage>
)

@JsonClass(generateAdapter = true)
data class ResellingFeedResponse(
    val banners: List<BannerItem>,
    val ads: List<AdBannerItem>,
    val categories: List<String>,
    val products: List<ResellProduct>
)

@JsonClass(generateAdapter = true)
data class ReferralOverviewResponse(
    val myReferralCode: String,
    val uplineChain: List<ReferralMember>,
    val downlineMembers: List<ReferralMember>
)

@JsonClass(generateAdapter = true)
data class PublisherDashboardResponse(
    val profile: UserProfile,
    val myJobs: List<MicroJob> = emptyList(),
    val myAds: List<AdBannerItem> = emptyList(),
    val myProducts: List<ResellProduct> = emptyList(),
    val myOrders: List<ResellOrder> = emptyList(),
    val myJobSubmissions: List<MicroJobSubmission> = emptyList(),
    val jobCategories: List<MarketplaceCategory> = emptyList(),
    val productCategories: List<MarketplaceCategory> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ModeratorDashboardResponse(
    val actorRole: UserRole = UserRole.MODERATOR,
    val users: List<UserProfile> = emptyList(),
    val pendingJobs: List<MicroJob> = emptyList(),
    val pendingAds: List<AdBannerItem> = emptyList(),
    val pendingProducts: List<ResellProduct> = emptyList(),
    val pendingRechargesAndTopUps: List<RechargeOrTopUpRequest> = emptyList(),
    val ticketsAndReports: List<SupportTicketItem> = emptyList(),
    val auditLogs: List<AuditLogEntry> = emptyList(),
    val allJobs: List<MicroJob> = emptyList(),
    val allAds: List<AdBannerItem> = emptyList(),
    val homeBanners: List<BannerItem> = emptyList(),
    val allProducts: List<ResellProduct> = emptyList(),
    val notices: List<NoticeItem> = emptyList(),
    val driveOffers: List<DriveOffer> = emptyList(),
    val topUpPackages: List<TopUpPackage> = emptyList(),
    val smmPlatforms: List<SmmPlatform> = emptyList(),
    val smmSubmissions: List<SmmSubmission> = emptyList(),
    val typingSubmissions: List<TypingSubmission> = emptyList(),
    val feedbacks: List<FeedbackItem> = emptyList(),
    val feedPosts: List<FeedPost> = emptyList(),
    val audioTracks: List<AudioTrackItem> = emptyList(),
    val roastingSubmissions: List<RoastingSubmission> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ModeratorReviewActionRequest(
    val targetId: String,
    val status: String, // APPROVED, REJECTED, SUCCESS, FAILED, RESOLVED
    val note: String? = null
)

@JsonClass(generateAdapter = true)
data class ModeratorUpsertJobRequest(
    val id: String? = null,
    val title: String,
    val description: String,
    val categoryId: String,
    val categoryName: String,
    val proofFields: List<MicroJobProofField> = emptyList(),
    val pricePerSlotBdt: Double,
    val totalSlots: Int,
    val remainingSlots: Int,
    val status: String = "APPROVED",
    val regionType: String = "LOCAL"
)

@JsonClass(generateAdapter = true)
data class ModeratorUpsertAdRequest(
    val id: String? = null,
    val title: String,
    val mediaUrl: String,
    val isVideo: Boolean = false,
    val durationDays: Int = 30,
    val durationHours: Int = 720,
    val status: String = "ACTIVE",
    val targetUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class ModeratorUpsertBannerRequest(
    val id: String? = null,
    val title: String,
    val imageUrl: String,
    val targetUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class ModeratorUpsertProductRequest(
    val id: String? = null,
    val productCode: String,
    val title: String,
    val description: String,
    val category: String,
    val variants: List<ProductVariantBox> = emptyList(),
    val adminPriceBdt: Double,
    val resellPriceBdt: Double,
    val stockSlots: Int,
    val regionType: String = "LOCAL",
    val status: String = "APPROVED"
)

@JsonClass(generateAdapter = true)
data class ModeratorUpsertNoticeRequest(
    val id: String? = null,
    val title: String,
    val bodyText: String,
    val attachmentUrl: String? = null,
    val attachmentType: String = "TEXT"
)

@JsonClass(generateAdapter = true)
data class ModeratorUpsertDriveOfferRequest(
    val id: String? = null,
    val operatorName: String,
    val title: String,
    val dataGb: String,
    val voiceMinutes: String,
    val validityDays: Int,
    val priceBdt: Double,
    val commissionProfitBdt: Double
)

@JsonClass(generateAdapter = true)
data class ModeratorUpsertTopUpPackageRequest(
    val id: String? = null,
    val gameName: String,
    val diamondsLabel: String,
    val priceBdt: Double,
    val cashbackBdt: Double
)

@JsonClass(generateAdapter = true)
data class ModeratorUpsertSmmPlatformRequest(
    val id: String? = null,
    val name: String,
    val instructions: String,
    val rewardPriceBdt: Double,
    val tutorialVideoUrl: String? = null,
    val credentialFields: List<String> = listOf("Credential", "Password"),
    val totalSlots: Int = 0,
    val emails: List<String> = emptyList(),
    val logoUrl: String? = null,
    val dailyLimitPerUser: Int = 0
)

@JsonClass(generateAdapter = true)
data class VerifyTotpSetupRequest(
    val uid: String,
    val pin: String,
    val code: String
)


@JsonClass(generateAdapter = true)
data class SendPublisherChatRequest(
    val buyerUid: String,
    val publisherUid: String,
    val contextId: String = "",
    val messageType: String = "TEXT",
    val content: String,
    val voiceDurationSec: Int = 0
)


@JsonClass(generateAdapter = true)
data class SendGroupMessageRequest(
    val groupId: String,
    val messageType: String = "TEXT",
    val content: String,
    val voiceDurationSec: Int = 0
)

@JsonClass(generateAdapter = true)
data class GroupCallSignalRequest(
    val groupId: String,
    val isVideo: Boolean = false,
    val sfuSessionId: String? = null,
    val trackName: String? = null
)

@JsonClass(generateAdapter = true)
data class GroupRtcSignalRequest(
    val groupId: String,
    val toUid: String,
    val signalType: String,
    val payloadJson: String
)

@JsonClass(generateAdapter = true)
data class GroupRtcSignalItem(
    val id: String,
    val groupId: String,
    val fromUid: String,
    val toUid: String,
    val signalType: String,
    val payloadJson: String,
    val createdAt: Long = 0L
)

@JsonClass(generateAdapter = true)
data class GroupCallTrackInfo(
    val uid: String,
    val name: String,
    val sessionId: String = "webrtc",
    val trackName: String = "",
    val isVideo: Boolean = false
)

@JsonClass(generateAdapter = true)
data class GroupCallRoomState(
    val groupId: String,
    val active: Boolean = false,
    val isVideo: Boolean = false,
    val participants: List<GroupCallTrackInfo> = emptyList(),
    val signals: List<GroupRtcSignalItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class P2pCallInviteRequest(
    val peerUid: String,
    val isVideo: Boolean,
    val sdpOffer: String
)

@JsonClass(generateAdapter = true)
data class P2pCallAnswerRequest(
    val callId: String,
    val sdpAnswer: String
)

@JsonClass(generateAdapter = true)
data class P2pIceCandidateRequest(
    val callId: String,
    val sdpMid: String,
    val sdpMLineIndex: Int,
    val candidate: String
)

@JsonClass(generateAdapter = true)
data class P2pCallSignalInfo(
    val callId: String,
    val callerUid: String,
    val callerName: String = "",
    val calleeUid: String,
    val calleeName: String = "",
    val isVideo: Boolean = false,
    val sdpOffer: String? = null,
    val sdpAnswer: String? = null,
    val callerIceCandidates: List<P2pIceCandidateRequest> = emptyList(),
    val calleeIceCandidates: List<P2pIceCandidateRequest> = emptyList(),
    val status: String = "RINGING", // RINGING, ANSWERED, ENDED
    val calleeCallerTuneUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class UserPostedJobsResponse(
    val myJobs: List<MicroJob>,
    val submissions: List<MicroJobSubmission>
)

@JsonClass(generateAdapter = true)
data class ModeratorUpdateSmmSubmissionCodeRequest(
    val submissionId: String,
    val code: String
)

@JsonClass(generateAdapter = true)
data class SetCallerTuneRequest(
    val audioUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class ModeratorUpsertFeedPostRequest(
    val id: String? = null,
    val title: String,
    val body: String = "",
    val mediaType: String = "TEXT",
    val mediaUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class ModeratorUpsertAudioTrackRequest(
    val id: String? = null,
    val title: String,
    val category: String = "BOTH",
    val audioUrl: String
)

@JsonClass(generateAdapter = true)
data class KycSubmitRequest(
    val docType: String,
    val frontPhotoUrl: String,
    val backPhotoUrl: String,
    val selfiePhotoUrl: String,
    val otpPhone: String
)

@JsonClass(generateAdapter = true)
data class KycVerifyOtpRequest(
    val otpCode: String
)

@JsonClass(generateAdapter = true)
data class PurchaseUniqueUidRequest(
    val newUid: String
)

@JsonClass(generateAdapter = true)
data class VerifyLocalPaymentRequest(
    val trxId: String,
    val amountBdt: Double,
    val purpose: String = "DEPOSIT"
)

@JsonClass(generateAdapter = true)
data class CreateFreelanceGigRequest(
    val title: String,
    val description: String,
    val category: String = "General",
    val priceBdt: Double,
    val deliveryDays: Int = 3,
    val thumbnailUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class CreateFreelanceOrderRequest(
    val gigId: String,
    val requirementsNote: String = ""
)

@JsonClass(generateAdapter = true)
data class DeliverFreelanceOrderRequest(
    val orderId: String,
    val deliveryNote: String
)

@JsonClass(generateAdapter = true)
data class ReceiveFreelanceOrderRequest(
    val orderId: String
)

@JsonClass(generateAdapter = true)
data class CreateCourseRequest(
    val title: String,
    val description: String,
    val videoUrl: String,
    val thumbnailUrl: String? = null,
    val priceBdt: Double
)

@JsonClass(generateAdapter = true)
data class PurchaseCourseRequest(
    val courseId: String
)

@JsonClass(generateAdapter = true)
data class RoastingSubmitRequest(
    val commentText: String
)

@JsonClass(generateAdapter = true)
data class ActivityPingRequest(
    val deltaSeconds: Int
)

@JsonClass(generateAdapter = true)
data class ActivityPingResponse(
    val dateKey: String = "",
    val dailyActivitySeconds: Int = 0,
    val dailyActivityPercent: Int = 0
)

@JsonClass(generateAdapter = true)
data class DiscoverPrivacyPayload(
    val blockIncomingMessages: Boolean = false,
    val showReadReceipts: Boolean = true,
    val showTypingIndicator: Boolean = true,
    val showLastSeen: Boolean = true,
    val showProfilePhoto: Boolean = true
)

@JsonClass(generateAdapter = true)
data class BlockTargetRequest(
    val targetUid: String,
    val targetName: String? = null
)

@JsonClass(generateAdapter = true)
data class MutePeerRequest(
    val peerUid: String
)

@JsonClass(generateAdapter = true)
data class MutePeerResponse(
    val peerUid: String = "",
    val isMuted: Boolean = false
)

@JsonClass(generateAdapter = true)
data class P2pCreateAdRequest(
    val rateBdtPerFsd: Double,
    val releaseMinutes: Int,
    val instructions: String,
    val banks: List<String>,
    val activeDays: Int
)

@JsonClass(generateAdapter = true)
data class P2pPlaceOrderRequest(
    val adId: String,
    val amountFsd: Double,
    val selectedBank: String
)

@JsonClass(generateAdapter = true)
data class P2pSendMessageRequest(
    val messageType: String = "TEXT",
    val content: String,
    val voiceDurationSec: Int = 0
)

@JsonClass(generateAdapter = true)
data class AutoPaySubmitRequest(
    val method: String,
    val amountBdt: Double,
    val senderMobile: String,
    val trxId: String,
    val purpose: String = "DEPOSIT"
)

@JsonClass(generateAdapter = true)
data class AutoPaySubmitResponse(
    val request: AutoPayRequestItem,
    val verified: Boolean = false,
    val profile: UserProfile? = null
)
