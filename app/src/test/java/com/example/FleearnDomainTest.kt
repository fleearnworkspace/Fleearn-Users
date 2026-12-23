package com.example

import com.example.core.crypto.TotpManager
import com.example.domain.logic.FleearnDomainEngine
import com.example.domain.logic.ModeratorPermission
import com.example.domain.model.CompanyConfig
import com.example.domain.model.PlanTier
import com.example.domain.model.UserRole
import org.junit.Assert.*
import org.junit.Test

class FleearnDomainTest {

    @Test
    fun uidGeneration_followsExact10DigitFormat() {
        val uid = FleearnDomainEngine.generateUid(serialNumber = 7, mobileNumber = "01712345689")
        // Mobile 01712345689 excluding first char '0' -> 1712345689
        assertEquals(10, uid.length)
        assertEquals("1712345689", uid)
    }

    @Test
    fun withdrawalCharge_followsExactTieredRules() {
        assertEquals(20.0, FleearnDomainEngine.calculateWithdrawalCharge(400.0), 0.01)
        assertEquals(20.0, FleearnDomainEngine.calculateWithdrawalCharge(1000.0), 0.01)
        assertEquals(30.0, FleearnDomainEngine.calculateWithdrawalCharge(1500.0), 0.01)
        assertEquals(60.0, FleearnDomainEngine.calculateWithdrawalCharge(2000.0), 0.01)
        assertEquals(90.0, FleearnDomainEngine.calculateWithdrawalCharge(3000.0), 0.01)
    }

    @Test
    fun withdrawalValidation_enforcesPlanBoundsAndMonthlyLimits() {
        val tooLow = FleearnDomainEngine.validateWithdrawal(200.0, PlanTier.BASIC, 0, 1000.0)
        assertNotNull(tooLow)

        val limitHit = FleearnDomainEngine.validateWithdrawal(500.0, PlanTier.BASIC, 4, 1000.0)
        assertNotNull(limitHit)

        val validPremium = FleearnDomainEngine.validateWithdrawal(3000.0, PlanTier.PREMIUM, 10, 3500.0)
        assertNull(validPremium)

        // Publisher withdrawal rules: min 1000, max 100000, max 2/month without needing user plan
        assertNotNull(FleearnDomainEngine.validateWithdrawal(500.0, PlanTier.NONE, 0, 5000.0, role = UserRole.PUBLISHER))
        assertNotNull(FleearnDomainEngine.validateWithdrawal(1000.0, PlanTier.NONE, 2, 5000.0, role = UserRole.PUBLISHER))
        assertNull(FleearnDomainEngine.validateWithdrawal(1000.0, PlanTier.NONE, 1, 5000.0, role = UserRole.PUBLISHER))
    }

    @Test
    fun rbacMatrix_allowsOnlyUserPublisherAndModerator() {
        assertEquals(
            listOf(UserRole.USER, UserRole.PUBLISHER, UserRole.MODERATOR),
            UserRole.entries
        )
        assertTrue(FleearnDomainEngine.isBlockedPrivilegedRole("ADMIN"))
        assertTrue(FleearnDomainEngine.isBlockedPrivilegedRole("SUPER_ADMIN"))
        assertTrue(FleearnDomainEngine.isBlockedPrivilegedRole("super_admin"))
        assertTrue(FleearnDomainEngine.isBlockedPrivilegedRole("SUPERADMIN"))
        assertFalse(FleearnDomainEngine.isBlockedPrivilegedRole("USER"))
        assertFalse(FleearnDomainEngine.isBlockedPrivilegedRole("PUBLISHER"))
        assertFalse(FleearnDomainEngine.isBlockedPrivilegedRole("MODERATOR"))

        ModeratorPermission.entries.forEach { fn ->
            assertFalse(FleearnDomainEngine.hasPermission(UserRole.USER, fn))
            assertFalse(FleearnDomainEngine.hasPermission(UserRole.PUBLISHER, fn))
        }
    }

    @Test
    fun moderatorRbac_enforcesOnlyGrantedCustomPermissions() {
        val granted = listOf(ModeratorPermission.VIEW_USERS, ModeratorPermission.EDIT_CONTENT_MARKETPLACE)
        assertTrue(FleearnDomainEngine.hasPermission(UserRole.MODERATOR, ModeratorPermission.VIEW_USERS, granted))
        assertTrue(FleearnDomainEngine.hasPermission(UserRole.MODERATOR, ModeratorPermission.EDIT_CONTENT_MARKETPLACE, granted))
        assertFalse(FleearnDomainEngine.hasPermission(UserRole.MODERATOR, ModeratorPermission.APPROVE_PRODUCTS, granted))
        assertFalse(FleearnDomainEngine.hasPermission(UserRole.MODERATOR, ModeratorPermission.MANAGE_NOTICES, granted))
    }

    @Test
    fun totpManager_verifiesRfc6238AndSaltedPinHashes() {
        // RFC 6238 test vector secret ("12345678901234567890" -> Base32 GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ)
        val rfcSecret = TotpManager.base32Encode("12345678901234567890".toByteArray())
        assertEquals("94287082".takeLast(6), TotpManager.generateTotp(rfcSecret, timeMillis = 59_000L))
        assertTrue(TotpManager.verifyTotp(rfcSecret, "287082", timeMillis = 59_000L))
        assertTrue(TotpManager.verifyTotp(rfcSecret, "287082", timeMillis = 65_000L)) // +/-1 step drift
        assertFalse(TotpManager.verifyTotp(rfcSecret, "000000", timeMillis = 59_000L))

        val salt = TotpManager.generateSalt()
        val hash = TotpManager.sha256WithSalt(salt, "654321")
        assertTrue(TotpManager.verifySaltedSha256(salt, "654321", hash))
        assertFalse(TotpManager.verifySaltedSha256(salt, "999999", hash))
    }

    @Test
    fun optionalTwoFactor_and_pinRecoveryDtos_doNotRequireSecurityQuestions() {
        val secret = TotpManager.generateBase32Secret()
        assertTrue(secret.length >= 16)
        val validCode = TotpManager.generateTotp(secret, timeMillis = 120_000L)
        assertEquals(6, validCode.length)
        assertTrue(TotpManager.verifyTotp(secret, validCode, timeMillis = 120_000L))

        val skippedReg = com.example.data.remote.RegisterUserRequest(
            name = "Test User",
            fatherName = "Father Name",
            profilePhotoUrl = null,
            mobile = "01711112222",
            address = "Chittagong",
            email = "test@fleearn.site",
            gender = "Male",
            age = 22,
            country = "Bangladesh",
            nidOrBirthReg = null,
            referralCode = null,
            teamName = null,
            pin = "482910",
            mfaEnabled = false,
            mfaSecretBase32 = null
        )
        assertTrue(skippedReg.securityQuestions.isEmpty())
        assertFalse(skippedReg.mfaEnabled)

        val resetReq = com.example.data.remote.ResetPinRequest(
            uid = "0001220101",
            contactVerification = "01711112222",
            newPin = "918273",
            mfaCode = null
        )
        assertTrue(resetReq.securityAnswers.isEmpty())
        assertEquals("01711112222", resetReq.contactVerification)

        val deleteReq = com.example.data.remote.DeleteAccountRequest(pin = "918273")
        assertEquals("918273", deleteReq.pin)
        assertTrue(deleteReq.securityAnswers.isEmpty())
    }

    @Test
    fun companyConfig_defaultsKeepOnlyEmailAndWebsiteWithoutCompanyNameOrAddress() {
        val company = CompanyConfig()
        assertEquals("", company.companyName)
        assertEquals("hello.fleearn@yahoo.com", company.email)
        assertEquals("", company.address)
    }

    @Test
    fun jobPostFee_matchesPlatformRule() {
        val (base, fee) = FleearnDomainEngine.calculateMicroJobTotalWithFee(10.0, 20)
        assertEquals(200.0, base, 0.01)
        assertEquals(20.0, fee, 0.01)
    }

    @Test
    fun quizBank_has50Questions_andRotates12DailyWithPlanRewards() {
        assertEquals(50, com.example.domain.logic.QuizBank.englishQuestions.size)
        assertEquals(50, com.example.domain.logic.QuizBank.banglaQuestions.size)
        assertEquals(12, com.example.domain.logic.QuizBank.DAILY_QUESTION_LIMIT)
        assertEquals(2.0, FleearnDomainEngine.quizRewardForPlan(PlanTier.BASIC), 0.001)
        assertEquals(4.0, FleearnDomainEngine.quizRewardForPlan(PlanTier.STANDARD), 0.001)
        assertEquals(6.0, FleearnDomainEngine.quizRewardForPlan(PlanTier.PREMIUM), 0.001)
        assertEquals(0.0, FleearnDomainEngine.quizRewardForPlan(PlanTier.NONE), 0.001)

        val day1 = com.example.domain.logic.QuizBank.dailyQuestionsForDate("2026-11-27")
        val day2 = com.example.domain.logic.QuizBank.dailyQuestionsForDate("2026-11-28")
        assertEquals(12, day1.size)
        assertEquals(12, day2.size)
        assertEquals((1..12).toList(), day1.map { it.id })
        assertEquals((13..24).toList(), day2.map { it.id })
    }

    @Test
    fun updatedPlans_targets_adCooldown_resellFees_promo_andUidMasking_matchSpec() {
        // Basic plan price = 300 BDT, Premium renew = 200 BDT, Premium min withdraw = 200 BDT
        assertEquals(300.0, PlanTier.BASIC.lifetimePriceBdt, 0.01)
        assertEquals(200.0, PlanTier.PREMIUM.monthlyRenewFeeBdt, 0.01)
        assertEquals(200.0, com.example.domain.model.PlatformRatesConfig().premiumRenewPriceBdt, 0.01)
        assertEquals(200.0, PlanTier.PREMIUM.minWithdrawBdt, 0.01)

        // Targets: 4->50, 15->100, 30->150, 150->300
        assertEquals(4, FleearnDomainEngine.TARGET_DAILY_COUNT)
        assertEquals(50.0, FleearnDomainEngine.TARGET_DAILY_BONUS_BDT, 0.01)
        assertEquals(15, FleearnDomainEngine.TARGET_WEEKLY_COUNT)
        assertEquals(100.0, FleearnDomainEngine.TARGET_WEEKLY_BONUS_BDT, 0.01)
        assertEquals(30, FleearnDomainEngine.TARGET_MONTHLY_COUNT)
        assertEquals(150.0, FleearnDomainEngine.TARGET_MONTHLY_BONUS_BDT, 0.01)
        assertEquals(150, FleearnDomainEngine.TARGET_YEARLY_COUNT)
        assertEquals(300.0, FleearnDomainEngine.TARGET_YEARLY_BONUS_BDT, 0.01)
        assertEquals(1000, FleearnDomainEngine.STREAK_BONUS_DAYS)
        assertEquals(100.0, FleearnDomainEngine.STREAK_BONUS_BDT, 0.01)

        // Plan-based Typing rules (Basic 1/৳1.00, Standard 2/৳1.50, Premium 3/৳3.00) & Ad View (5 links, 90s, ৳0.15, 1h reset)
        assertEquals(1, FleearnDomainEngine.typingDailyLimitForPlan(PlanTier.BASIC))
        assertEquals(1.00, FleearnDomainEngine.typingRewardForPlan(PlanTier.BASIC), 0.001)
        assertEquals(2, FleearnDomainEngine.typingDailyLimitForPlan(PlanTier.STANDARD))
        assertEquals(1.50, FleearnDomainEngine.typingRewardForPlan(PlanTier.STANDARD), 0.001)
        assertEquals(3, FleearnDomainEngine.typingDailyLimitForPlan(PlanTier.PREMIUM))
        assertEquals(3.00, FleearnDomainEngine.typingRewardForPlan(PlanTier.PREMIUM), 0.001)
        assertEquals(20.0, FleearnDomainEngine.SMM_PLACEMENT_FEE_BDT, 0.001)
        assertEquals(0.0, FleearnDomainEngine.SMM_EMAIL_PRICE_BDT, 0.001)
        assertEquals(5, FleearnDomainEngine.AD_VIEW_DAILY_LIMIT)
        assertEquals(90, FleearnDomainEngine.AD_VIEW_DURATION_SECONDS)
        assertEquals(0.15, FleearnDomainEngine.AD_VIEW_REWARD_BDT, 0.001)
        assertEquals(3_600_000L, FleearnDomainEngine.AD_VIEW_COOLDOWN_MS)

        // 10% reselling placement fee of Admin Price
        assertEquals(49.9, FleearnDomainEngine.calculateResellPlacementFee(499.0), 0.01)
        assertEquals(50.0, FleearnDomainEngine.calculateResellPlacementFee(500.0), 0.01)
        assertEquals(100.0, FleearnDomainEngine.calculateResellPlacementFee(1000.0), 0.01)
        assertEquals(100.1, FleearnDomainEngine.calculateResellPlacementFee(1001.0), 0.01)

        // Promo code discount clamps at 0
        assertEquals(250.0, FleearnDomainEngine.applyPromoDiscount(300.0, 50.0), 0.01)
        assertEquals(0.0, FleearnDomainEngine.applyPromoDiscount(300.0, 500.0), 0.01)

        // UID last-4 masking
        assertEquals("171234••••", FleearnDomainEngine.maskUidLast4("1712345689"))

        // Expired plan blocks withdrawal
        assertNotNull(FleearnDomainEngine.validateWithdrawal(200.0, PlanTier.PREMIUM, 0, 1000.0, planExpired = true))
        assertNull(FleearnDomainEngine.validateWithdrawal(200.0, PlanTier.PREMIUM, 0, 1000.0, planExpired = false))
    }

    @Test
    fun moshiLoginResponse_handlesLegacyLowercaseStatusAndNullPermissions() {
        val rawJson = """
            {
              "success": true,
              "message": "Welcome back, ggu",
              "data": {
                "token": "jwt.token.value",
                "profile": {
                  "uid": "0000000001",
                  "role": "user",
                  "name": "ggu",
                  "fatherName": "ugg",
                  "profilePhotoUrl": null,
                  "mobile": "00000000001",
                  "address": "vc",
                  "email": "@",
                  "gender": "Male",
                  "age": 22,
                  "country": "Bangladesh",
                  "activePlan": "none",
                  "planDaysRemaining": 0,
                  "hasBlueVerifyBadge": false,
                  "accountStatus": "active",
                  "balanceBdt": 0,
                  "totalWithdrawnBdt": 0,
                  "loginStreakDays": 1,
                  "accountAgeDays": 1,
                  "createdAtIso": "2026-11-27 16:01",
                  "monthlyWithdrawalsUsed": 0,
                  "dailyActivityPercent": 0,
                  "mfaEnabled": false,
                  "grantedPermissions": null
                }
              }
            }
        """.trimIndent()

        val moshi = com.example.data.remote.NetworkModule.createMoshi()
        val type = com.squareup.moshi.Types.newParameterizedType(
            com.example.data.remote.ApiResponse::class.java,
            com.example.data.remote.AuthSessionResponse::class.java
        )
        val adapter = moshi.adapter<com.example.data.remote.ApiResponse<com.example.data.remote.AuthSessionResponse>>(type)
        val parsed = adapter.fromJson(rawJson)

        assertNotNull(parsed)
        assertTrue(parsed!!.success)
        assertEquals("0000000001", parsed.data!!.profile.uid)
        assertEquals(UserRole.USER, parsed.data!!.profile.role)
        assertEquals(PlanTier.NONE, parsed.data!!.profile.activePlan)
        assertEquals(com.example.domain.model.AccountStatus.ACTIVE, parsed.data!!.profile.accountStatus)
        assertTrue(parsed.data!!.profile.grantedPermissions.isEmpty())
    }

    @Test
    fun retrofitValidateEagerly_andApiResponseUnitDeserialization_succeedForAllEndpoints() {
        val moshi = com.example.data.remote.NetworkModule.createMoshi()
        val service = retrofit2.Retrofit.Builder()
            .baseUrl("https://example.com/")
            .addConverterFactory(retrofit2.converter.moshi.MoshiConverterFactory.create(moshi))
            .validateEagerly(true)
            .build()
            .create(com.example.data.remote.FleearnApiService::class.java)
        assertNotNull(service)

        val unitResponseType = com.squareup.moshi.Types.newParameterizedType(
            com.example.data.remote.ApiResponse::class.java,
            Unit::class.java
        )
        val adapter = moshi.adapter<com.example.data.remote.ApiResponse<Unit>>(unitResponseType)

        val noData = adapter.fromJson("""{"success":true,"message":"Saved"}""")
        assertNotNull(noData)
        assertTrue(noData!!.success)
        assertEquals("Saved", noData.message)

        val nullData = adapter.fromJson("""{"success":true,"data":null,"message":"Updated"}""")
        assertNotNull(nullData)
        assertTrue(nullData!!.success)
        assertEquals("Updated", nullData.message)

        val objData = adapter.fromJson("""{"success":true,"data":{"ok":true},"message":"Done"}""")
        assertNotNull(objData)
        assertTrue(objData!!.success)
        assertEquals("Done", objData.message)
    }

    @Test
    fun formatMoney_formatsBdtFsdAndUsdWithExactDecimals() {
        assertEquals("৳10.95 BDT", com.example.core.localization.formatMoney(10.95, com.example.core.localization.AppCurrency.BDT))
        assertEquals("৳500 BDT", com.example.core.localization.formatMoney(500.0, com.example.core.localization.AppCurrency.BDT))
        assertEquals("৳1,000.50 BDT", com.example.core.localization.formatMoney(1000.5, com.example.core.localization.AppCurrency.BDT))
        assertEquals("1 FSD", com.example.core.localization.formatMoney(130.0, com.example.core.localization.AppCurrency.FSD))
        assertEquals("$1 USD", com.example.core.localization.formatMoney(130.0, com.example.core.localization.AppCurrency.USD))
    }

    @Test
    fun networkModule_normalizedBaseUrlPointsToNewWorker() {
        val baseUrl = com.example.data.remote.NetworkModule.normalizedBaseUrl()
        assertEquals("https://250660.fleearnworkspace.workers.dev/", baseUrl)
    }
}
