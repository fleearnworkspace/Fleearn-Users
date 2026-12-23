package com.example.domain.logic

import com.example.domain.model.PlanTier
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import kotlin.math.ceil

enum class ModeratorPermission {
    VIEW_USERS,
    VIEW_TRANSACTIONS,
    APPROVE_MICRO_JOBS,
    REJECT_MICRO_JOBS,
    APPROVE_JOB_SUBMISSIONS,
    MANAGE_ADVERTISEMENTS,
    APPROVE_PRODUCTS,
    MANAGE_PRODUCT_ORDERS,
    PROCESS_RECHARGE,
    PROCESS_GAME_TOPUPS,
    VIEW_REFERRALS,
    VIEW_SUPPORT_TICKETS,
    REPLY_SUPPORT_TICKETS,
    VIEW_REPORTS,
    RESOLVE_REPORTS,
    VIEW_FEEDBACK,
    VIEW_LIMITED_AUDIT_LOGS,
    EDIT_CONTENT_MARKETPLACE,
    EDIT_SERVICES_AND_RATES,
    MANAGE_NOTICES,
    CREATE_SMM,
    MANAGE_FEED,
    MANAGE_AUDIO
}

object FleearnDomainEngine {

    const val AUTO_APPROVE_SUBMISSION_MS = 30L * 3600L * 1000L
    const val AUTO_REFUND_RESELL_ORDER_MS = 5L * 86_400_000L
    const val SEND_MONEY_FEE_BDT = 10.0
    const val JOB_POST_FEE_RATE = 0.10
    const val PRODUCT_POST_FEE_RATE = 0.10
    const val TEAM_CREATE_FEE_BDT = 1500.0
    const val PRODUCT_POST_FEE_BDT = 25.0
    const val TYPING_JOB_MIN_WORDS = 300
    const val TYPING_JOB_REWARD_BDT = 1.50
    const val TYPING_DAILY_LIMIT = 2
    const val LOCAL_PAYMENT_FLAT_FEE_BDT = 5.0
    const val KYC_FEE_BDT = 10.0
    const val CUSTOM_UID_FEE_BDT = 150.0
    const val SMM_PLACEMENT_FEE_BDT = 20.0
    const val SMM_EMAIL_PRICE_BDT = 0.0
    const val AD_VIEW_REWARD_BDT = 0.15
    const val AD_VIEW_DURATION_SECONDS = 90
    const val AD_VIEW_DAILY_LIMIT = 5
    const val AD_VIEW_COOLDOWN_MINUTES = 60
    const val AD_VIEW_COOLDOWN_MS = 60L * 60L * 1000L
    const val PLAN_VALIDITY_DAYS = 30
    const val PLAN_GRACE_CANCEL_DAYS = 30

    const val REFERRAL_GEN_1_BDT = 80.0
    const val REFERRAL_GEN_2_BDT = 30.0
    const val REFERRAL_GEN_3_BDT = 20.0
    const val REFERRAL_GEN_4_BDT = 10.0
    const val REFERRAL_GEN_5_BDT = 5.0

    const val TARGET_DAILY_COUNT = 4
    const val TARGET_DAILY_BONUS_BDT = 50.0
    const val TARGET_WEEKLY_COUNT = 15
    const val TARGET_WEEKLY_BONUS_BDT = 100.0
    const val TARGET_MONTHLY_COUNT = 30
    const val TARGET_MONTHLY_BONUS_BDT = 150.0
    const val TARGET_YEARLY_COUNT = 150
    const val TARGET_YEARLY_BONUS_BDT = 300.0
    const val STREAK_BONUS_DAYS = 1000
    const val STREAK_BONUS_BDT = 100.0

    val SECURITY_QUESTIONS = listOf(
        1 to "What is your favorite food?",
        2 to "What is your favorite color?",
        3 to "What was your childhood nickname?",
        4 to "Enter a 4-digit personal security code?",
        5 to "What is your pet's name?",
        6 to "What is your home district name?"
    )

    fun canPerformWork(user: UserProfile?): Boolean {
        if (user == null) return false
        if (user.role != UserRole.USER) return true
        return user.activePlan != PlanTier.NONE && !user.planExpired
    }

    fun quizCooldownMsForPlan(plan: PlanTier, planExpired: Boolean = false): Long = when {
        planExpired || plan == PlanTier.NONE -> 24L * 3600L * 1000L
        plan == PlanTier.BASIC -> 24L * 3600L * 1000L
        plan == PlanTier.STANDARD -> 12L * 3600L * 1000L
        plan == PlanTier.PREMIUM -> 8L * 3600L * 1000L
        else -> 24L * 3600L * 1000L
    }

    fun adRewardForPlan(plan: PlanTier, planExpired: Boolean = false): Double =
        if (planExpired || plan == PlanTier.NONE) 0.0 else AD_VIEW_REWARD_BDT

    fun quizRewardForPlan(
        plan: PlanTier,
        rates: com.example.domain.model.PlatformRatesConfig = com.example.domain.model.PlatformRatesConfig(),
        planExpired: Boolean = false
    ): Double = when {
        planExpired || plan == PlanTier.NONE -> 0.0
        plan == PlanTier.BASIC -> rates.quizRewardBasicBdt
        plan == PlanTier.STANDARD -> rates.quizRewardStandardBdt
        plan == PlanTier.PREMIUM -> rates.quizRewardPremiumBdt
        else -> 0.0
    }

    fun typingDailyLimitForPlan(plan: PlanTier, planExpired: Boolean = false): Int = when {
        planExpired || plan == PlanTier.NONE -> 0
        plan == PlanTier.BASIC -> 1
        plan == PlanTier.STANDARD -> 2
        plan == PlanTier.PREMIUM -> 3
        else -> 0
    }

    fun typingRewardForPlan(plan: PlanTier, planExpired: Boolean = false): Double = when {
        planExpired || plan == PlanTier.NONE -> 0.0
        plan == PlanTier.BASIC -> 1.00
        plan == PlanTier.STANDARD -> 1.50
        plan == PlanTier.PREMIUM -> 3.00
        else -> 0.0
    }

    /**
     * Exact 10-digit UID generator.
     */
    fun generateUid(serialNumber: Int, mobileNumber: String): String {
        val digitsOnly = mobileNumber.filter { it.isDigit() }
        val uid = if (digitsOnly.length > 10) {
            digitsOnly.drop(1).take(10)
        } else {
            digitsOnly.padStart(10, '0')
        }
        return uid.padStart(10, '0')
    }

    fun maskUidLast4(uid: String): String {
        val clean = uid.trim()
        if (clean.length <= 4) return "••••"
        return clean.dropLast(4) + "••••"
    }

    /**
     * Reselling product placement fee: 10% of admin price.
     */
    fun calculateProductPlacementFee(adminPriceBdt: Double): Double {
        return (adminPriceBdt.coerceAtLeast(0.0) * PRODUCT_POST_FEE_RATE)
    }

    /**
     * Legacy alias routed to 10% placement fee.
     */
    fun calculateResellPlacementFee(priceBdt: Double): Double {
        return calculateProductPlacementFee(priceBdt)
    }

    fun applyPromoDiscount(basePriceBdt: Double, discountBdt: Double): Double {
        return (basePriceBdt - discountBdt.coerceAtLeast(0.0)).coerceAtLeast(0.0)
    }

    /**
     * Exact Withdrawal Fee Calculator:
     * - 100 to 1000 BDT => 20 BDT extra charge
     * - 1001 to 1999 BDT => 30 BDT extra charge
     * - >= 2000 BDT => 30 BDT per 1,000 BDT (e.g. 2000 -> 60 BDT, 3000 -> 90 BDT)
     */
    fun calculateWithdrawalCharge(amountBdt: Double): Double {
        if (amountBdt <= 0.0) return 0.0
        return when {
            amountBdt <= 1000.0 -> 20.0
            amountBdt < 2000.0 -> 30.0
            else -> ceil(amountBdt / 1000.0) * 30.0
        }
    }

    fun validateWithdrawal(
        amountBdt: Double,
        plan: PlanTier,
        monthlyWithdrawsUsed: Int,
        balanceBdt: Double,
        planExpired: Boolean = false,
        role: UserRole = UserRole.USER
    ): String? {
        if (role == UserRole.PUBLISHER) {
            if (amountBdt < 1000.0) {
                return "Minimum withdrawal for Publishers is 1,000 BDT."
            }
            if (amountBdt > 100000.0) {
                return "Maximum single withdrawal for Publishers is 100,000 BDT."
            }
            if (monthlyWithdrawsUsed >= 2) {
                return "Monthly withdrawal limit (2 times per month) reached for Publishers."
            }
            val charge = calculateWithdrawalCharge(amountBdt)
            if (balanceBdt < amountBdt + charge) {
                return "Insufficient balance. Required: ${(amountBdt + charge)} BDT (includes $charge BDT charge)."
            }
            return null
        }
        if (plan == PlanTier.NONE) {
            return "Please activate a membership plan before withdrawing."
        }
        if (planExpired) {
            return "Your membership plan has expired. Please renew your plan before withdrawing."
        }
        if (amountBdt < plan.minWithdrawBdt) {
            return "Minimum withdrawal for ${plan.displayName} is ${plan.minWithdrawBdt.toInt()} BDT."
        }
        if (amountBdt > plan.maxWithdrawBdt) {
            return "Maximum withdrawal for ${plan.displayName} is ${plan.maxWithdrawBdt.toInt()} BDT."
        }
        val limit = plan.monthlyWithdrawLimit
        if (limit != null && monthlyWithdrawsUsed >= limit) {
            return "Monthly withdrawal limit ($limit) reached for ${plan.displayName}."
        }
        val charge = calculateWithdrawalCharge(amountBdt)
        if (balanceBdt < amountBdt + charge) {
            return "Insufficient balance. Required: ${(amountBdt + charge)} BDT (includes $charge BDT charge)."
        }
        return null
    }

    fun calculateMicroJobTotalWithFee(pricePerSlot: Double, slots: Int): Pair<Double, Double> {
        val baseBudget = (pricePerSlot * slots).coerceAtLeast(0.0)
        val fee = baseBudget * JOB_POST_FEE_RATE
        return baseBudget to fee
    }

    fun countWords(text: String): Int =
        text.trim().split(Regex("\\s+")).count { it.isNotBlank() }

    /**
     * Heuristic anti-AI / quality check for 300-word Typing Job before Moderator review.
     */
    fun validateTypingArticle(text: String): String? {
        val words = countWords(text)
        if (words < TYPING_JOB_MIN_WORDS) {
            return "Article must contain at least $TYPING_JOB_MIN_WORDS words (currently $words)."
        }
        val lower = text.lowercase()
        val aiMarkers = listOf("as an ai", "in conclusion, it is important to note", "delve into the tapestry")
        if (aiMarkers.any { lower.contains(it) }) {
            return "AI-generated phrasing detected. Please write original human content."
        }
        val uniqueRatio = text.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }.toSet().size.toDouble() / words
        if (uniqueRatio < 0.25) {
            return "Text appears repetitive. Please write natural original prose."
        }
        return null
    }

    fun verifyRobotCaptcha(sumAnswer: String, diffAnswer: String): Boolean {
        return sumAnswer.trim() == "99" && diffAnswer.trim() == "7"
    }

    /**
     * Strictly allows only MODERATOR accounts holding the explicitly granted permission.
     * Admin and Super Admin roles are disallowed in this client build.
     */
    fun hasPermission(
        role: UserRole,
        function: ModeratorPermission,
        customPermissions: List<ModeratorPermission> = emptyList()
    ): Boolean {
        return role == UserRole.MODERATOR && function in customPermissions
    }

    fun isBlockedPrivilegedRole(rawRole: String?): Boolean {
        val normalized = rawRole?.trim()?.uppercase().orEmpty()
        return normalized == "ADMIN" || normalized == "SUPER_ADMIN" || normalized == "SUPERADMIN"
    }
}
