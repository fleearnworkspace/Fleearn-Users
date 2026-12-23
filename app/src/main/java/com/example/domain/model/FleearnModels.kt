package com.example.domain.model

import com.example.domain.logic.ModeratorPermission
import com.squareup.moshi.JsonClass

enum class UserRole {
    USER,
    PUBLISHER,
    MODERATOR
}

enum class PlanTier(
    val displayName: String,
    val badgeTag: String?,
    val lifetimePriceBdt: Double,
    val monthlyRenewFeeBdt: Double,
    val minWithdrawBdt: Double,
    val maxWithdrawBdt: Double,
    val monthlyWithdrawLimit: Int?, // null = unlimited
    val hasBlueVerifyBadge: Boolean,
    val canCreateTeam: Boolean,
    val dailyInboxMessageLimit: Int?, // null = unlimited, 0 = locked
    val canVoiceNote: Boolean,
    val canAudioCall: Boolean,
    val canVideoCall: Boolean,
    val canCustomGraphics: Boolean,
    val canCustomAppIcon: Boolean,
    val quizCooldownHours: Int,
    val adViewRewardBdt: Double,
    val canBackgroundMusic: Boolean,
    val canCallerTune: Boolean,
    val facilities: List<String>
) {
    NONE(
        displayName = "Inactive",
        badgeTag = null,
        lifetimePriceBdt = 0.0,
        monthlyRenewFeeBdt = 0.0,
        minWithdrawBdt = 0.0,
        maxWithdrawBdt = 0.0,
        monthlyWithdrawLimit = 0,
        hasBlueVerifyBadge = false,
        canCreateTeam = false,
        dailyInboxMessageLimit = 0,
        canVoiceNote = false,
        canAudioCall = false,
        canVideoCall = false,
        canCustomGraphics = false,
        canCustomAppIcon = false,
        quizCooldownHours = 24,
        adViewRewardBdt = 0.0,
        canBackgroundMusic = false,
        canCallerTune = false,
        facilities = listOf("Activate a plan to unlock all earning work, tasks, and withdrawals")
    ),
    BASIC(
        displayName = "Basic",
        badgeTag = "Starter",
        lifetimePriceBdt = 300.0,
        monthlyRenewFeeBdt = 50.0,
        minWithdrawBdt = 400.0,
        maxWithdrawBdt = 3000.0,
        monthlyWithdrawLimit = 4,
        hasBlueVerifyBadge = false,
        canCreateTeam = false,
        dailyInboxMessageLimit = 0,
        canVoiceNote = false,
        canAudioCall = false,
        canVideoCall = false,
        canCustomGraphics = false,
        canCustomAppIcon = false,
        quizCooldownHours = 24,
        adViewRewardBdt = 0.15,
        canBackgroundMusic = false,
        canCallerTune = false,
        facilities = listOf(
            "1. Account Active (All Earning Work Unlocked)",
            "2. Minimum withdraw: 400 BDT · Maximum: 3,000 BDT",
            "3. Monthly withdraw limit: 4 times",
            "4. Daily Quiz: 12 questions · Win 2 BDT",
            "5. Typing Job: 1/day · ৳1.00 per approved job",
            "6. Ads View: 5 links · ৳0.15/link · 1m 30s stay · 1h reset",
            "7. Explore & buy Courses unlocked"
        )
    ),
    STANDARD(
        displayName = "Standard",
        badgeTag = "Most Value",
        lifetimePriceBdt = 500.0,
        monthlyRenewFeeBdt = 100.0,
        minWithdrawBdt = 300.0,
        maxWithdrawBdt = 5000.0,
        monthlyWithdrawLimit = 8,
        hasBlueVerifyBadge = true,
        canCreateTeam = true,
        dailyInboxMessageLimit = 0,
        canVoiceNote = false,
        canAudioCall = false,
        canVideoCall = false,
        canCustomGraphics = false,
        canCustomAppIcon = false,
        quizCooldownHours = 24,
        adViewRewardBdt = 0.15,
        canBackgroundMusic = false,
        canCallerTune = false,
        facilities = listOf(
            "1. Account Unlock & Activate",
            "2. Minimum withdraw: 300 BDT · Maximum: 5,000 BDT",
            "3. Monthly withdraw limit: 8 times",
            "4. Daily Quiz: 12 questions · Win 4 BDT",
            "5. Typing Job: 2/day · ৳1.50 per approved job",
            "6. Ads View: 5 links · ৳0.15/link · 1m 30s stay · 1h reset",
            "7. Post & Sell Courses (with KYC) + Blue Verify Badge",
            "8. Reselling Publisher Chat & Team Creation Unlocked"
        )
    ),
    PREMIUM(
        displayName = "Premium",
        badgeTag = "Recommended",
        lifetimePriceBdt = 1000.0,
        monthlyRenewFeeBdt = 200.0,
        minWithdrawBdt = 200.0,
        maxWithdrawBdt = 10000.0,
        monthlyWithdrawLimit = null,
        hasBlueVerifyBadge = true,
        canCreateTeam = true,
        dailyInboxMessageLimit = null,
        canVoiceNote = true,
        canAudioCall = true,
        canVideoCall = true,
        canCustomGraphics = true,
        canCustomAppIcon = true,
        quizCooldownHours = 24,
        adViewRewardBdt = 0.15,
        canBackgroundMusic = true,
        canCallerTune = true,
        facilities = listOf(
            "1. Account Unlock & Activated",
            "2. Minimum withdraw: 200 BDT · Maximum: 10,000 BDT",
            "3. Monthly withdrawal limit: Unlimited",
            "4. Daily Quiz: 12 questions · Win 6 BDT",
            "5. Typing Job: 3/day · ৳3.00 per approved job",
            "6. Ads View: 5 links · ৳0.15/link · 1m 30s stay · 1h reset",
            "7. Background Music, Caller Tune & Custom Fonts",
            "8. Search any User UID in Discover, DMs & Calls",
            "9. Custom Graphics Themes & App Icons",
            "10. Monthly Renew: 200 BDT · 24/7 Priority Support"
        )
    )
}

enum class AccountStatus {
    ACTIVE,
    DEACTIVATED,
    SUSPENDED,
    BANNED
}

enum class TelecomOperator(val displayName: String) {
    GRAMEENPHONE("Grameenphone"),
    ROBI("Robi"),
    AIRTEL_CIRCLE("Circle / Airtel"),
    BANGLALINK("Banglalink"),
    RIZE("Rize"),
    SKITTO("Skitto"),
    TELETALK("Teletalk")
}

enum class AdPackageOption(val label: String, val days: Int, val priceBdt: Double, val durationHours: Int = days * 24) {
    FREE("Free Placement", 30, 0.0, 720),
    HOURS_12("12 Hours", 1, 100.0, 12),
    DAY_1("1 Day", 1, 200.0, 24),
    WEEK_1("1 Week", 7, 500.0, 168),
    DAYS_15("15 Days", 15, 1000.0, 360),
    MONTH_1("1 Month", 30, 2000.0, 720),
    MONTHS_2("2 Months", 60, 3000.0, 1440),
    MONTHS_3("3 Months", 90, 4000.0, 2160)
}

data class AdPackagePlan(
    val code: String,
    val label: String,
    val durationHours: Int,
    val priceBdt: Double
)

fun resolveAdPackages(): List<AdPackagePlan> = buildList {
    add(AdPackagePlan("FREE", "Free (0 BDT)", 720, 0.0))
    add(AdPackagePlan("HOURS_12", "12 Hours", 12, 100.0))
    add(AdPackagePlan("DAY_1", "1 Day", 24, 200.0))
    add(AdPackagePlan("WEEK_1", "1 Week", 168, 500.0))
    add(AdPackagePlan("DAYS_15", "15 Days", 360, 1000.0))
    add(AdPackagePlan("MONTH_1", "1 Month", 720, 2000.0))
    for (m in 2..36) {
        add(AdPackagePlan("MONTHS_$m", "$m Months", m * 720, 2000.0 + (m - 1) * 1000.0))
    }
}

@JsonClass(generateAdapter = true)
data class SecurityQuestionPair(
    val questionId: Int,
    val answer: String
)

@JsonClass(generateAdapter = true)
data class UserProfile(
    val uid: String,
    val role: UserRole,
    val name: String,
    val fatherName: String = "",
    val profilePhotoUrl: String? = null,
    val mobile: String,
    val address: String,
    val email: String,
    val gender: String,
    val age: Int,
    val country: String,
    val nidOrBirthReg: String? = null,
    val organizationName: String? = null,
    val organizationEmailOrWeb: String? = null,
    val organizationPhotoUrl: String? = null,
    val referralCodeUsed: String? = null,
    val teamName: String? = null,
    val activePlan: PlanTier = PlanTier.NONE,
    val planDaysRemaining: Int = 0,
    val hasBlueVerifyBadge: Boolean = false,
    val accountStatus: AccountStatus = AccountStatus.ACTIVE,
    val balanceBdt: Double = 0.0,
    val pendingBalanceBdt: Double = 0.0,
    val totalWithdrawnBdt: Double = 0.0,
    val loginStreakDays: Int = 0,
    val accountAgeDays: Int = 0,
    val createdAtIso: String = "",
    val monthlyWithdrawalsUsed: Int = 0,
    val dailyActivityPercent: Int = 0,
    val mfaEnabled: Boolean = false,
    val grantedPermissions: List<ModeratorPermission> = emptyList(),
    val planPurchasedAtMs: Long = 0L,
    val planExpiresAtMs: Long = 0L,
    val planExpired: Boolean = false,
    val callerTuneUrl: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationAddress: String? = null,
    val locationUpdatedAtIso: String? = null,
    val lockedEscrowBdt: Double = 0.0,
    val kycStatus: String = "NONE",
    val firstLoginLocationDone: Boolean = false,
    val lastStreakClaimDay: String? = null,
    val streakCount: Int = 0,
    val biometricLoginCount: Int = 0,
    val dailyActivitySeconds: Int = 0,
    val privacyBlockMessages: Boolean = false,
    val privacyShowReadReceipts: Boolean = true,
    val privacyShowTyping: Boolean = true,
    val privacyShowLastSeen: Boolean = true,
    val privacyShowPhoto: Boolean = true
)

@JsonClass(generateAdapter = true)
data class UserLocationHistoryItem(
    val id: String = "",
    val uid: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationAddress: String = "",
    val eventType: String = "LIVE",
    val createdAtIso: String = "",
    val createdAtMs: Long = 0L
)

@JsonClass(generateAdapter = true)
data class CompanyConfig(
    val companyName: String = "",
    val email: String = "hello.fleearn@yahoo.com",
    val address: String = "",
    val website: String = "www.fleearn.site"
)

@JsonClass(generateAdapter = true)
data class PlatformRatesConfig(
    val sendMoneyFeeBdt: Double = 10.0,
    val jobPostFeeRate: Double = 0.10,
    val teamCreateFeeBdt: Double = 1500.0,
    val productPostFeeBdt: Double = 25.0,
    val typingJobRewardBdt: Double = 1.50,
    val typingDailyLimit: Int = 2,
    val typingJobTitle: String = "",
    val adViewRewardBdt: Double = 0.15,
    val referralGen1Bdt: Double = 80.0,
    val referralGen2Bdt: Double = 30.0,
    val referralGen3Bdt: Double = 20.0,
    val referralGen4Bdt: Double = 10.0,
    val referralGen5Bdt: Double = 5.0,
    val basicRefGen1: Double = 80.0,
    val basicRefGen2: Double = 30.0,
    val basicRefGen3: Double = 20.0,
    val basicRefGen4: Double = 10.0,
    val basicRefGen5: Double = 5.0,
    val standardRefGen1: Double = 120.0,
    val standardRefGen2: Double = 50.0,
    val standardRefGen3: Double = 30.0,
    val standardRefGen4: Double = 20.0,
    val standardRefGen5: Double = 10.0,
    val premiumRefGen1: Double = 200.0,
    val premiumRefGen2: Double = 100.0,
    val premiumRefGen3: Double = 50.0,
    val premiumRefGen4: Double = 30.0,
    val premiumRefGen5: Double = 15.0,
    val quizRewardBasicBdt: Double = 2.0,
    val quizRewardStandardBdt: Double = 4.0,
    val quizRewardPremiumBdt: Double = 6.0,
    val kycFeeBdt: Double = 10.0,
    val customUidFeeBdt: Double = 150.0,
    val localPaymentFlatFeeBdt: Double = 5.0,
    val premiumRenewPriceBdt: Double = 200.0,
    val instantAiSupportUrl: String = "",
    val courseEnabled: Boolean = true,
    val p2pEnabled: Boolean = false,
    val maintenanceMode: Boolean = false,
    val maintenanceTitle: String = "",
    val adViewLinks: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TypingSubmission(
    val id: String,
    val uid: String,
    val userName: String = "",
    val articleText: String,
    val status: String = "PENDING",
    val createdAtIso: String = "",
    val rewardBdt: Double = 0.0,
    val planTier: String = ""
)

@JsonClass(generateAdapter = true)
data class DailyAdViewState(
    val uid: String = "",
    val dateKey: String = "",
    val slotStatuses: List<String> = List(5) { "PENDING" },
    val cycleStartedAtMs: Long = 0L
)

@JsonClass(generateAdapter = true)
data class TotpSetupPayload(
    val uid: String,
    val roleLabel: String,
    val secretBase32: String,
    val otpAuthUri: String,
    val isAlreadyLinked: Boolean
)

@JsonClass(generateAdapter = true)
data class TransactionRecord(
    val id: String,
    val uid: String,
    val type: String, // DEPOSIT, WITHDRAW, SEND_MONEY, PLAN_UPGRADE, JOB_POST, REFERRAL_GEN1, CASHBACK, etc.
    val title: String,
    val amountBdt: Double,
    val isCredit: Boolean,
    val feeBdt: Double = 0.0,
    val status: String = "COMPLETED",
    val createdAtIso: String,
    val createdAtMs: Long = 0L,
    val refId: String? = null
)

@JsonClass(generateAdapter = true)
data class BannerItem(
    val id: String,
    val imageUrl: String,
    val title: String,
    val targetUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class AdBannerItem(
    val id: String,
    val publisherUid: String,
    val mediaUrl: String,
    val isVideo: Boolean = false,
    val title: String,
    val durationDays: Int = 1,
    val durationHours: Int = 24,
    val status: String = "ACTIVE",
    val targetUrl: String? = null,
    val viewCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class JobCategory(
    val id: String,
    val name: String
)

@JsonClass(generateAdapter = true)
data class MicroJobProofField(
    val label: String,
    val type: String = "TEXT" // TEXT or SCREENSHOT
)

@JsonClass(generateAdapter = true)
data class MicroJobProofEntry(
    val label: String,
    val value: String,
    val isMedia: Boolean = false
)

@JsonClass(generateAdapter = true)
data class MicroJob(
    val id: String,
    val publisherUid: String,
    val title: String,
    val description: String,
    val categoryId: String,
    val categoryName: String,
    val thumbnails: List<String>,
    val proofFields: List<MicroJobProofField> = emptyList(),
    val pricePerSlotBdt: Double,
    val totalSlots: Int,
    val remainingSlots: Int,
    val status: String = "APPROVED",
    val regionType: String = "LOCAL"
)

@JsonClass(generateAdapter = true)
data class DriveOffer(
    val id: String,
    val operatorName: String,
    val title: String,
    val dataGb: String,
    val voiceMinutes: String,
    val validityDays: Int,
    val priceBdt: Double,
    val commissionProfitBdt: Double
)

@JsonClass(generateAdapter = true)
data class TopUpPackage(
    val id: String,
    val gameName: String,
    val diamondsLabel: String,
    val priceBdt: Double,
    val cashbackBdt: Double
)

@JsonClass(generateAdapter = true)
data class ProductVariantBox(
    val name: String,
    val options: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ResellProduct(
    val id: String,
    val productCode: String,
    val publisherUid: String,
    val title: String,
    val description: String,
    val category: String,
    val images: List<String>,
    val variants: List<ProductVariantBox> = emptyList(),
    val adminPriceBdt: Double,
    val resellPriceBdt: Double,
    val stockSlots: Int,
    val regionType: String = "LOCAL",
    val status: String = "APPROVED",
    val publisherOrgName: String? = null,
    val publisherOrgPhotoUrl: String? = null
) {
    val cashbackProfitBdt: Double get() = (resellPriceBdt - adminPriceBdt).coerceAtLeast(0.0)
}

@JsonClass(generateAdapter = true)
data class ResellOrder(
    val id: String,
    val productCode: String,
    val productTitle: String,
    val buyerUid: String,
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
    val selectedVariants: List<SmmFieldEntry> = emptyList(),
    val paidBdt: Double,
    val cashbackCreditedBdt: Double,
    val status: String,
    val createdAtIso: String,
    val publisherUid: String = "",
    val adminPriceBdt: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class ReferralMember(
    val uid: String,
    val name: String,
    val photoUrl: String?,
    val isPlanActive: Boolean,
    val generation: Int
)

@JsonClass(generateAdapter = true)
data class TeamInfo(
    val id: String,
    val name: String,
    val leaderUid: String,
    val description: String = "",
    val teamLink: String = "",
    val leaderTelegram: String = "",
    val admin1Telegram: String = "",
    val admin2Telegram: String = "",
    val memberCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class TeamMemberSafeView(
    val uid: String,
    val name: String,
    val photoUrl: String?,
    val gender: String,
    val age: Int,
    val country: String,
    val activePlan: String,
    val balanceBdt: Double = 0.0
    // Strictly omits PIN, Mobile, Email, Father's Name, and Security Questions
)

@JsonClass(generateAdapter = true)
data class LeaderboardEntry(
    val rank: Int,
    val uid: String,
    val name: String,
    val photoUrl: String?,
    val teamName: String? = null,
    val balanceBdt: Double = 0.0,
    val activePlan: String = "NONE"
)

@JsonClass(generateAdapter = true)
data class NoticeItem(
    val id: String,
    val title: String,
    val bodyText: String,
    val attachmentUrl: String? = null,
    val attachmentType: String = "TEXT", // TEXT, IMAGE, PDF
    val createdAtIso: String
)

@JsonClass(generateAdapter = true)
data class SmmPlatform(
    val id: String,
    val name: String,
    val instructions: String,
    val rewardPriceBdt: Double,
    val tutorialVideoUrl: String? = null,
    val credentialFields: List<String> = listOf("Credential", "Password"),
    val creatorUid: String = "",
    val totalSlots: Int = 0,
    val remainingSlots: Int = 0,
    val availableEmailCount: Int = 0,
    val logoUrl: String? = null,
    val dailyLimitPerUser: Int = 0
)

@JsonClass(generateAdapter = true)
data class SmmClaimedEmail(
    val platformId: String,
    val email: String,
    val claimedAtIso: String = ""
)

@JsonClass(generateAdapter = true)
data class SmmFieldEntry(
    val label: String,
    val value: String
)

@JsonClass(generateAdapter = true)
data class SmmSubmission(
    val id: String,
    val platformId: String,
    val platformName: String,
    val creatorUid: String = "",
    val userUid: String,
    val userName: String,
    val entries: List<SmmFieldEntry> = emptyList(),
    val rewardPriceBdt: Double,
    val status: String = "PENDING",
    val createdAtIso: String,
    val moderatorCode: String = "",
    val createdAtMs: Long = 0L
)

data class VerifiedWelcomeInfo(
    val userName: String,
    val uid: String,
    val planName: String,
    val purchasedAtFormatted: String,
    val planPriceBdt: Double = 0.0,
    val discountBdt: Double = 0.0,
    val netPaidBdt: Double = 0.0,
    val expiresAtFormatted: String = ""
)

@JsonClass(generateAdapter = true)
data class TargetProgress(
    val dailyRefs: Int = 0,
    val dailyTarget: Int = 4,
    val dailyClaimed: Boolean = false,
    val weeklyRefs: Int = 0,
    val weeklyTarget: Int = 15,
    val weeklyClaimed: Boolean = false,
    val monthlyRefs: Int = 0,
    val monthlyTarget: Int = 30,
    val monthlyClaimed: Boolean = false,
    val yearlyRefs: Int = 0,
    val yearlyTarget: Int = 150,
    val yearlyClaimed: Boolean = false,
    val streakDays: Int = 0,
    val streakTarget: Int = 1000,
    val streakClaimed: Boolean = false
)

@JsonClass(generateAdapter = true)
data class BankDetailsPayload(
    val bankName: String = "",
    val accountHolderName: String = "",
    val accountNumber: String = "",
    val swiftCode: String = ""
)

@JsonClass(generateAdapter = true)
data class WithdrawalRequest(
    val id: String,
    val uid: String,
    val method: String, // bKash / Nagad / Redotpay / Swift
    val walletNumber: String,
    val bankDetails: BankDetailsPayload? = null,
    val grossAmountBdt: Double,
    val chargeBdt: Double,
    val netPayableBdt: Double,
    val status: String, // PENDING, APPROVED, REJECTED
    val createdAtIso: String
)

@JsonClass(generateAdapter = true)
data class SupportTicketItem(
    val id: String,
    val uid: String,
    val type: String, // SUPPORT or REPORT
    val title: String,
    val description: String,
    val telegramUsername: String,
    val status: String,
    val reply: String? = null
)

@JsonClass(generateAdapter = true)
data class RechargeOrTopUpRequest(
    val id: String,
    val uid: String,
    val requestType: String, // MOBILE_RECHARGE, DRIVE_OFFER, GAME_TOPUP
    val operatorOrGame: String,
    val targetNumberOrGameUid: String,
    val amountBdt: Double,
    val cashbackBdt: Double,
    val status: String // PENDING, SUCCESS, FAILED
)

@JsonClass(generateAdapter = true)
data class CompanyProfitSummary(
    val totalCompanyProfitBdt: Double = 1500.0,
    val withdrawChargesBdt: Double = 0.0,
    val sendMoneyFeesBdt: Double = 0.0,
    val jobPostFeesBdt: Double = 0.0,
    val teamCreationFeesBdt: Double = 0.0,
    val productPostFeesBdt: Double = 0.0,
    val adRevenueBdt: Double = 0.0,
    val expiredTargetProfitBdt: Double = 0.0,
    val courseFeesBdt: Double = 0.0,
    val kycFeesBdt: Double = 0.0,
    val customUidFeesBdt: Double = 0.0,
    val localPaymentFeesBdt: Double = 0.0,
    val forfeitedStreakProfitBdt: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class AuditLogEntry(
    val id: String,
    val actorUid: String,
    val actorRole: UserRole,
    val action: String,
    val targetUid: String?,
    val reason: String,
    val createdAtIso: String
)

@JsonClass(generateAdapter = true)
data class StoryItem(
    val id: String,
    val uid: String,
    val authorName: String,
    val authorPhotoUrl: String?,
    val mediaUrl: String,
    val caption: String,
    val createdAtIso: String
)

@JsonClass(generateAdapter = true)
data class PromoCodeItem(
    val id: String,
    val code: String,
    val discountBdt: Double,
    val promoType: String = "PERMANENT",
    val maxUses: Int = 0,
    val usedCount: Int = 0,
    val active: Boolean = true,
    val createdAtIso: String = ""
)

@JsonClass(generateAdapter = true)
data class MarketplaceCategory(
    val id: String,
    val targetType: String, // JOB or PRODUCT
    val name: String
)

@JsonClass(generateAdapter = true)
data class EcosystemBalanceSummary(
    val totalUserBdt: Double = 0.0,
    val totalPublisherBdt: Double = 0.0,
    val totalModeratorBdt: Double = 0.0,
    val totalEcosystemBdt: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class FeedbackItem(
    val id: String,
    val uid: String,
    val userName: String = "",
    val stars: Int = 5,
    val comment: String = "",
    val createdAtIso: String = ""
)

@JsonClass(generateAdapter = true)
data class MicroJobSubmission(
    val id: String,
    val jobId: String,
    val jobTitle: String = "",
    val publisherUid: String = "",
    val workerUid: String,
    val workerName: String = "",
    val proofText: String = "",
    val proofMediaUrl: String? = null,
    val proofEntries: List<MicroJobProofEntry> = emptyList(),
    val rewardBdt: Double = 0.0,
    val status: String = "PENDING",
    val createdAtIso: String = "",
    val createdAtMs: Long = 0L
)

@JsonClass(generateAdapter = true)
data class PublisherChatMessage(
    val id: String,
    val contextId: String = "",
    val buyerUid: String,
    val publisherUid: String,
    val senderUid: String,
    val senderName: String = "",
    val messageType: String = "TEXT", // TEXT or VOICE
    val content: String = "",
    val voiceDurationSec: Int = 0,
    val createdAtIso: String = ""
)

@JsonClass(generateAdapter = true)
data class DiscoverGroup(
    val id: String,
    val code5: String,
    val name: String,
    val description: String = "",
    val avatarUrl: String? = null,
    val allowedPlans: List<String> = listOf("PREMIUM"),
    val allowMemberMessages: Boolean = true,
    val creatorUid: String = "",
    val activeCallRoomId: String? = null,
    val activeCallIsVideo: Boolean = false,
    val memberCount: Int = 0,
    val createdAtIso: String = ""
)

@JsonClass(generateAdapter = true)
data class DiscoverGroupMemberInfo(
    val uidLast4: String,
    val name: String = "Member",
    val joinedAtIso: String = ""
)

@JsonClass(generateAdapter = true)
data class DiscoverGroupInfoResponse(
    val groupId: String,
    val name: String,
    val code5: String,
    val description: String = "",
    val avatarUrl: String? = null,
    val memberCount: Int = 0,
    val isJoined: Boolean = false,
    val members: List<DiscoverGroupMemberInfo> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DiscoverGroupMessage(
    val id: String,
    val groupId: String,
    val senderUid: String,
    val senderName: String = "",
    val senderPhotoUrl: String? = null,
    val senderPlan: String = "NONE",
    val messageType: String = "TEXT", // TEXT, IMAGE, VIDEO, FILE, VOICE
    val content: String = "",
    val voiceDurationSec: Int = 0,
    val createdAtIso: String = ""
)

@JsonClass(generateAdapter = true)
data class FeedPost(
    val id: String,
    val authorUid: String = "",
    val authorName: String = "",
    val title: String,
    val body: String = "",
    val mediaType: String = "TEXT", // TEXT, PHOTO, VIDEO
    val mediaUrl: String? = null,
    val createdAtIso: String = ""
)

@JsonClass(generateAdapter = true)
data class AudioTrackItem(
    val id: String,
    val title: String,
    val category: String = "BOTH", // BGM, CALLER_TUNE, BOTH
    val audioUrl: String,
    val uploadedBy: String = "",
    val createdAtIso: String = ""
)

@JsonClass(generateAdapter = true)
data class UserNotificationItem(
    val id: String,
    val uid: String = "",
    val title: String,
    val body: String,
    val kind: String = "GENERAL",
    val refId: String? = null,
    val isRead: Boolean = false,
    val createdAtIso: String = ""
)

@JsonClass(generateAdapter = true)
data class WithdrawBankSettings(
    val bkashEnabled: Boolean = true,
    val nagadEnabled: Boolean = true,
    val upayEnabled: Boolean = true,
    val redotpayEnabled: Boolean = true,
    val binanceEnabled: Boolean = true,
    val wiseEnabled: Boolean = true,
    val payoneerEnabled: Boolean = true,
    val visaCardEnabled: Boolean = true,
    val swiftEnabled: Boolean = true
)

@JsonClass(generateAdapter = true)
data class AppUpdatePopupConfig(
    val title: String = "",
    val linkUrl: String = "",
    val latestVersionCode: Int = 0
)

@JsonClass(generateAdapter = true)
data class SavedAccountEntry(
    val uid: String,
    val name: String,
    val role: UserRole = UserRole.USER,
    val photoUrl: String? = null,
    val token: String
)

@JsonClass(generateAdapter = true)
data class PublisherChatThreadSummary(
    val buyerUid: String,
    val buyerName: String = "",
    val buyerPhotoUrl: String? = null,
    val lastMessage: String = "",
    val lastAtIso: String = "",
    val isMuted: Boolean = false,
    val isOnline: Boolean = false,
    val peerRole: String = "USER"
)

@JsonClass(generateAdapter = true)
data class KycRequestItem(
    val id: String = "",
    val uid: String = "",
    val userName: String = "",
    val docType: String = "",
    val frontPhotoUrl: String = "",
    val backPhotoUrl: String = "",
    val selfiePhotoUrl: String = "",
    val otpPhone: String = "",
    val status: String = "PENDING",
    val rejectionReason: String? = null,
    val feeBdt: Double = 10.0,
    val createdAtIso: String = "",
    val updatedAtIso: String = ""
)

@JsonClass(generateAdapter = true)
data class KycStatusResponse(
    val kycStatus: String = "NONE",
    val request: KycRequestItem? = null
)

@JsonClass(generateAdapter = true)
data class LocalPaymentBank(
    val id: String = "",
    val name: String = "",
    val providerKey: String = "BKASH",
    val accountNumber: String = "",
    val instructions: String = "",
    val logoUrl: String? = null,
    val cardColorHex: String = "#E2136E",
    val buttonColorHex: String = "#E2136E",
    val active: Boolean = true,
    val sortOrder: Int = 0
)

@JsonClass(generateAdapter = true)
data class LocalPaymentVerifyResult(
    val profile: UserProfile,
    val creditedBdt: Double = 0.0,
    val feeBdt: Double = 5.0,
    val totalPaidBdt: Double = 0.0,
    val trxId: String = "",
    val provider: String = ""
)

@JsonClass(generateAdapter = true)
data class UniqueUidCheckResult(
    val uid: String = "",
    val available: Boolean = false,
    val priceBdt: Double = 150.0,
    val message: String = ""
)

@JsonClass(generateAdapter = true)
data class FreelanceGig(
    val id: String = "",
    val sellerUid: String = "",
    val sellerName: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "General",
    val priceBdt: Double = 0.0,
    val deliveryDays: Int = 3,
    val thumbnailUrl: String? = null,
    val status: String = "ACTIVE",
    val createdAtIso: String = ""
)

@JsonClass(generateAdapter = true)
data class FreelanceOrder(
    val id: String = "",
    val gigId: String = "",
    val gigTitle: String = "",
    val buyerUid: String = "",
    val buyerName: String = "",
    val sellerUid: String = "",
    val sellerName: String = "",
    val requirementsNote: String = "",
    val deliveryNote: String = "",
    val escrowAmountBdt: Double = 0.0,
    val status: String = "ACTIVE",
    val createdAtIso: String = "",
    val updatedAtIso: String = ""
)

@JsonClass(generateAdapter = true)
data class CourseItem(
    val id: String = "",
    val creatorUid: String = "",
    val creatorName: String = "",
    val title: String = "",
    val description: String = "",
    val videoUrl: String = "",
    val thumbnailUrl: String? = null,
    val creatorPriceBdt: Double = 0.0,
    val buyerPriceBdt: Double = 0.0,
    val isPurchased: Boolean = false,
    val createdAtIso: String = ""
)

@JsonClass(generateAdapter = true)
data class DailyQuizQuestion(
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Int = 0
)

@JsonClass(generateAdapter = true)
data class DailyQuizResponse(
    val dateKey: String = "",
    val rewardBdt: Double = 4.0,
    val basicRewardBdt: Double = 2.0,
    val standardRewardBdt: Double = 4.0,
    val premiumRewardBdt: Double = 6.0,
    val alreadyAttemptedToday: Boolean = false,
    val questions: List<DailyQuizQuestion> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AdWindowStatus(
    val activePlan: String = "NONE",
    val rewardPerLinkBdt: Double = 0.15,
    val linksPerCycle: Int = 5,
    val completedCount: Int = 0,
    val requiredStaySec: Int = 90,
    val cooldownHours: Int = 1,
    val cooldownUntilMs: Long = 0L,
    val lastLinkStartMs: Long = 0L
)

@JsonClass(generateAdapter = true)
data class AdLinkStartResponse(
    val startedAtMs: Long = 0L
)

@JsonClass(generateAdapter = true)
data class DriveOperator(
    val id: String = "",
    val name: String = "",
    val active: Boolean = true
)

@JsonClass(generateAdapter = true)
data class TopUpGame(
    val id: String = "",
    val name: String = "",
    val unitLabel: String = "Diamonds",
    val active: Boolean = true
)

@JsonClass(generateAdapter = true)
data class StreakClaimResult(
    val profile: UserProfile? = null,
    val streakCount: Int = 0,
    val rewardBdt: Double = 0.0,
    val forfeitedDays: Int = 0
)

@JsonClass(generateAdapter = true)
data class RoastingCampaignConfig(
    val campaignId: String = "rc_default",
    val title: String = "Daily Roasting Campaign",
    val promptText: String = "Share your honest review or creative roast on today's featured photo!",
    val imageUrl: String = "",
    val active: Boolean = true,
    val rewardBdt: Double = 1.0,
    val updatedAtIso: String = ""
)

@JsonClass(generateAdapter = true)
data class RoastingSubmission(
    val id: String = "",
    val campaignId: String = "rc_default",
    val uid: String = "",
    val userName: String = "",
    val commentText: String = "",
    val rewardBdt: Double = 1.0,
    val status: String = "PENDING",
    val dateKey: String = "",
    val createdAtIso: String = "",
    val createdAtMs: Long = 0L
)

@JsonClass(generateAdapter = true)
data class RoastingCurrentResponse(
    val config: RoastingCampaignConfig = RoastingCampaignConfig(),
    val submittedToday: Boolean = false,
    val mySubmissions: List<RoastingSubmission> = emptyList()
)

@JsonClass(generateAdapter = true)
data class BlockedUserItem(
    val uid: String = "",
    val name: String = "",
    val photoUrl: String? = null,
    val createdAtIso: String = ""
)

@JsonClass(generateAdapter = true)
data class P2pAdItem(
    val id: String = "",
    val sellerUid: String = "",
    val orgName: String = "",
    val orgLogoUrl: String? = null,
    val rateBdtPerFsd: Double = 130.0,
    val releaseMinutes: Int = 15,
    val instructions: String = "",
    val banks: List<String> = emptyList(),
    val activeDays: Int = 7,
    val placementFeeBdt: Double = 10.7,
    val active: Boolean = true,
    val completedCount: Int = 0,
    val cancelledCount: Int = 0,
    val reliabilityPercent: Double = 100.0,
    val isOnline: Boolean = false,
    val kycVerified: Boolean = false,
    val emailVerified: Boolean = false,
    val identityVerified: Boolean = false,
    val availableFsd: Double = 0.0,
    val expiresAtMs: Long = 0L,
    val createdAtIso: String = ""
)

@JsonClass(generateAdapter = true)
data class P2pOrderItem(
    val id: String = "",
    val orderRef: String = "",
    val adId: String = "",
    val buyerUid: String = "",
    val buyerName: String = "",
    val sellerUid: String = "",
    val sellerName: String = "",
    val amountFsd: Double = 0.0,
    val creditBdt: Double = 0.0,
    val rateBdtPerFsd: Double = 130.0,
    val payableBdt: Double = 0.0,
    val selectedBank: String = "",
    val status: String = "PENDING",
    val paymentMarkedAtMs: Long = 0L,
    val notReceivedCount: Int = 0,
    val releaseAtIso: String? = null,
    val createdAtIso: String = "",
    val createdAtMs: Long = 0L,
    val buyerPhotoUrl: String? = null,
    val sellerPhotoUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class P2pOrderMessage(
    val id: String = "",
    val orderId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderPhotoUrl: String? = null,
    val messageType: String = "TEXT",
    val content: String = "",
    val voiceDurationSec: Int = 0,
    val createdAtIso: String = ""
)

@JsonClass(generateAdapter = true)
data class P2pSellerSummary(
    val myAds: List<P2pAdItem> = emptyList(),
    val activeOrders: List<P2pOrderItem> = emptyList(),
    val historyOrders: List<P2pOrderItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AutoPayRequestItem(
    val id: String = "",
    val uid: String = "",
    val userName: String = "",
    val method: String = "",
    val amountBdt: Double = 0.0,
    val feeBdt: Double = 0.0,
    val expectedTotalBdt: Double = 0.0,
    val senderMobile: String = "",
    val trxId: String = "",
    val purpose: String = "DEPOSIT",
    val status: String = "PENDING",
    val matchedSmsId: String? = null,
    val creditedBdt: Double = 0.0,
    val verifiedAtIso: String? = null,
    val createdAtIso: String = "",
    val createdAtMs: Long = 0L
)

