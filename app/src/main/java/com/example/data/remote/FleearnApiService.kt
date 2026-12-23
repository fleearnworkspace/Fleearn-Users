package com.example.data.remote

import com.example.domain.model.*
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.*

interface FleearnApiService {

    // --- System Status ---
    @GET("api/v1/system/bootstrap-status")
    suspend fun getBootstrapStatus(): ApiResponse<BootstrapStatusResponse>

    // --- Authentication & Registration ---
    @POST("api/v1/auth/login")
    suspend fun loginRaw(@Body body: LoginRequest): Response<ResponseBody>

    @POST("api/v1/auth/register/user")
    suspend fun registerUser(@Body body: RegisterUserRequest): ApiResponse<RegisterUidResponse>

    @POST("api/v1/auth/register/publisher")
    suspend fun registerPublisher(@Body body: RegisterPublisherRequest): ApiResponse<RegisterUidResponse>

    @POST("api/v1/auth/reset-pin")
    suspend fun resetPin(@Body body: ResetPinRequest): ApiResponse<Unit>

    @POST("api/v1/auth/logout")
    suspend fun logout(): ApiResponse<Unit>

    @POST("api/v1/auth/delete-account")
    suspend fun deleteAccount(@Body body: DeleteAccountRequest): ApiResponse<Unit>

    @GET("api/v1/teams/public")
    suspend fun getAvailableTeams(): ApiResponse<List<TeamInfo>>

    // --- Cloudflare R2 Presigned Media Upload ---
    @POST("api/v1/media/presign")
    suspend fun presignR2Upload(@Body body: PresignR2Request): ApiResponse<PresignR2Response>

    @PUT
    suspend fun uploadBinaryToR2(
        @Url uploadUrl: String,
        @Header("Content-Type") contentType: String,
        @Body fileBody: RequestBody
    ): Response<Unit>

    // --- User Profile, Plans, Wallet & Transactions ---
    @GET("api/v1/user/home")
    suspend fun getHomeFeed(): ApiResponse<HomeFeedResponse>

    @POST("api/v1/user/activity-ping")
    suspend fun sendActivityPing(@Body body: ActivityPingRequest): ApiResponse<ActivityPingResponse>

    @PUT("api/v1/user/profile")
    suspend fun updateProfile(@Body body: UpdateProfileRequest): ApiResponse<UserProfile>

    @POST("api/v1/user/location")
    suspend fun updateUserLocation(@Body body: UpdateLocationRequest): ApiResponse<UserProfile>

    @PUT("api/v1/user/pin")
    suspend fun updatePin(@Body body: UpdatePinRequest): ApiResponse<Unit>

    @PUT("api/v1/user/security-questions")
    suspend fun updateSecurityQuestions(@Body body: List<SecurityQuestionPair>): ApiResponse<Unit>

    @POST("api/v1/user/totp")
    suspend fun toggleUserTotp(@Body body: ToggleUserTotpRequest): ApiResponse<UserProfile>

    @POST("api/v1/plans/purchase")
    suspend fun purchaseOrUpgradePlan(@Body body: PlanPurchaseRequest): ApiResponse<PlanPurchaseResponse>

    @GET("api/v1/plans/promos/validate")
    suspend fun validatePromoCode(@Query("code") code: String): ApiResponse<PromoValidationResponse>

    @POST("api/v1/plans/renew")
    suspend fun renewPlan(): ApiResponse<UserProfile>

    @POST("api/v1/wallet/deposit/nagorikpay")
    suspend fun createNagorikDeposit(@Body body: DepositCreateRequest): ApiResponse<DepositCreateResponse>

    @GET("api/v1/wallet/deposit/verify")
    suspend fun verifyDeposit(
        @Query("ref") transactionRef: String,
        @Query("txnId") nagorikTxnId: String? = null
    ): ApiResponse<UserProfile>

    @POST("api/v1/wallet/withdraw")
    suspend fun submitWithdraw(@Body body: WithdrawSubmitRequest): ApiResponse<UserProfile>

    @POST("api/v1/wallet/send-money")
    suspend fun sendMoney(@Body body: SendMoneyRequest): ApiResponse<UserProfile>

    @GET("api/v1/wallet/transactions")
    suspend fun getTransactions(@Query("days") days: Int = 30): ApiResponse<List<TransactionRecord>>

    // --- Home Quick Actions ---
    @GET("api/v1/referrals")
    suspend fun getReferrals(): ApiResponse<ReferralOverviewResponse>

    @POST("api/v1/targets/claim")
    suspend fun claimTargetOrStreak(@Query("type") targetType: String): ApiResponse<UserProfile>

    @POST("api/v1/streak/claim")
    suspend fun claimDailyStreak(): ApiResponse<UserProfile>

    @GET("api/v1/notices")
    suspend fun getNotices(): ApiResponse<List<NoticeItem>>

    @GET("api/v1/feed")
    suspend fun getFeedPosts(): ApiResponse<List<FeedPost>>

    @GET("api/v1/audio/catalog")
    suspend fun getAudioCatalog(): ApiResponse<List<AudioTrackItem>>

    @POST("api/v1/user/caller-tune")
    suspend fun setCallerTune(@Body body: SetCallerTuneRequest): ApiResponse<UserProfile>

    @GET("api/v1/user/notifications")
    suspend fun getNotifications(): ApiResponse<List<UserNotificationItem>>

    @POST("api/v1/user/notifications/read")
    suspend fun markNotificationsRead(): ApiResponse<Unit>

    @GET("api/v1/wallet/withdraw-banks")
    suspend fun getWithdrawBanks(): ApiResponse<WithdrawBankSettings>

    @GET("api/v1/leaderboard")
    suspend fun getLeaderboard(@Query("team") teamName: String? = null): ApiResponse<List<LeaderboardEntry>>

    @POST("api/v1/teams/create")
    suspend fun createTeam(@Body body: CreateTeamRequest): ApiResponse<TeamInfo>

    @POST("api/v1/teams/join")
    suspend fun joinOrSwitchTeam(@Body body: JoinTeamRequest): ApiResponse<UserProfile>

    @GET("api/v1/teams/mine")
    suspend fun getMyTeamMembers(): ApiResponse<List<TeamMemberSafeView>>

    @POST("api/v1/jobs/typing")
    suspend fun submitTypingJob(@Body body: TypingJobSubmitRequest): ApiResponse<Unit>

    @GET("api/v1/ads/status")
    suspend fun getAdStatus(): ApiResponse<AdWindowStatus>

    @POST("api/v1/ads/start")
    suspend fun startAdLink(): ApiResponse<AdLinkStartResponse>

    @POST("api/v1/ads/view-reward")
    suspend fun claimAdViewReward(): ApiResponse<UserProfile>

    @POST("api/v1/ads/impression")
    suspend fun recordAdImpression(@Query("adId") adId: String): ApiResponse<Unit>

    @GET("api/v1/smm/platforms")
    suspend fun getSmmPlatforms(): ApiResponse<List<SmmPlatform>>

    @POST("api/v1/smm/claim-email")
    suspend fun claimSmmEmail(@Query("platformId") platformId: String): ApiResponse<SmmClaimedEmail>

    @GET("api/v1/smm/my-emails")
    suspend fun getMyClaimedSmmEmails(): ApiResponse<List<SmmClaimedEmail>>

    @POST("api/v1/smm/submit")
    suspend fun submitSmmOrder(@Body body: SmmOrderSubmitRequest): ApiResponse<Unit>

    @GET("api/v1/quiz/today")
    suspend fun getTodayQuiz(): ApiResponse<DailyQuizResponse>

    @POST("api/v1/quiz/claim")
    suspend fun claimQuizReward(@Body body: QuizRewardClaimRequest): ApiResponse<UserProfile>

    // --- KYC, Unique UID & Local Automated Payments ---
    @GET("api/v1/kyc/me")
    suspend fun getMyKyc(): ApiResponse<KycStatusResponse>

    @POST("api/v1/kyc/submit")
    suspend fun submitKyc(@Body body: KycSubmitRequest): ApiResponse<KycRequestItem>

    @POST("api/v1/kyc/verify-otp")
    suspend fun verifyKycOtp(@Body body: KycVerifyOtpRequest): ApiResponse<UserProfile>

    @GET("api/v1/uid/check")
    suspend fun checkUniqueUid(@Query("uid") uid: String): ApiResponse<UniqueUidCheckResult>

    @POST("api/v1/uid/purchase")
    suspend fun purchaseUniqueUid(@Body body: PurchaseUniqueUidRequest): ApiResponse<UserProfile>

    @GET("api/v1/payments/local-banks")
    suspend fun getLocalPaymentBanks(): ApiResponse<List<LocalPaymentBank>>

    @POST("api/v1/payments/local/verify")
    suspend fun verifyLocalPayment(@Body body: VerifyLocalPaymentRequest): ApiResponse<LocalPaymentVerifyResult>

    @POST("api/v1/autopay/requests")
    suspend fun submitAutoPayRequest(@Body body: AutoPaySubmitRequest): ApiResponse<AutoPaySubmitResponse>

    @GET("api/v1/autopay/requests/mine")
    suspend fun getMyAutoPayRequests(): ApiResponse<List<AutoPayRequestItem>>

    // --- Freelancing Gigs, Escrow Orders & Courses ---
    @GET("api/v1/freelance/gigs")
    suspend fun getFreelanceGigs(@Query("q") query: String? = null): ApiResponse<List<FreelanceGig>>

    @GET("api/v1/freelance/gigs/mine")
    suspend fun getMyFreelanceGigs(): ApiResponse<List<FreelanceGig>>

    @POST("api/v1/freelance/gigs")
    suspend fun createFreelanceGig(@Body body: CreateFreelanceGigRequest): ApiResponse<FreelanceGig>

    @DELETE("api/v1/freelance/gigs/{id}")
    suspend fun deleteFreelanceGig(@Path("id") id: String): ApiResponse<Unit>

    @POST("api/v1/freelance/orders")
    suspend fun createFreelanceOrder(@Body body: CreateFreelanceOrderRequest): ApiResponse<FreelanceOrder>

    @GET("api/v1/freelance/orders/mine")
    suspend fun getMyFreelanceOrders(): ApiResponse<List<FreelanceOrder>>

    @POST("api/v1/freelance/orders/deliver")
    suspend fun deliverFreelanceOrder(@Body body: DeliverFreelanceOrderRequest): ApiResponse<Unit>

    @POST("api/v1/freelance/orders/receive")
    suspend fun receiveFreelanceOrder(@Body body: ReceiveFreelanceOrderRequest): ApiResponse<UserProfile>

    @GET("api/v1/courses")
    suspend fun getCourses(@Query("q") query: String? = null): ApiResponse<List<CourseItem>>

    @GET("api/v1/courses/mine")
    suspend fun getMyCourses(): ApiResponse<List<CourseItem>>

    @POST("api/v1/courses")
    suspend fun createCourse(@Body body: CreateCourseRequest): ApiResponse<CourseItem>

    @DELETE("api/v1/courses/{id}")
    suspend fun deleteCourse(@Path("id") id: String): ApiResponse<Unit>

    @POST("api/v1/courses/purchase")
    suspend fun purchaseCourse(@Body body: PurchaseCourseRequest): ApiResponse<CourseItem>

    // --- Dynamic Drive Operators & Top-Up Games ---
    @GET("api/v1/telecom/operators")
    suspend fun getDriveOperators(): ApiResponse<List<DriveOperator>>

    @GET("api/v1/gaming/games")
    suspend fun getTopUpGames(): ApiResponse<List<TopUpGame>>

    // --- Job Marketplace, Recharge & TopUp ---
    @GET("api/v1/jobs/feed")
    suspend fun getJobMarketplace(@Query("categoryId") categoryId: String? = null): ApiResponse<JobMarketplaceResponse>

    @POST("api/v1/jobs/create")
    suspend fun createMicroJob(@Body body: CreateMicroJobRequest): ApiResponse<MicroJob>

    @POST("api/v1/jobs/submit")
    suspend fun submitMicroJob(@Body body: JobSubmissionRequest): ApiResponse<Unit>

    @GET("api/v1/jobs/posted-submissions")
    suspend fun getPostedJobSubmissions(): ApiResponse<UserPostedJobsResponse>

    @POST("api/v1/jobs/posted-submissions/review")
    suspend fun reviewPostedJobSubmission(@Body body: ModeratorReviewActionRequest): ApiResponse<Unit>

    @POST("api/v1/admin/services/smm/submissions/code")
    suspend fun updateSmmSubmissionCode(@Body body: ModeratorUpdateSmmSubmissionCodeRequest): ApiResponse<Unit>

    @POST("api/v1/telecom/recharge")
    suspend fun submitMobileRecharge(@Body body: RechargeSubmitRequest): ApiResponse<UserProfile>

    @POST("api/v1/gaming/topup")
    suspend fun submitGameTopUp(@Body body: TopUpSubmitRequest): ApiResponse<UserProfile>

    // --- Reselling ---
    @GET("api/v1/reselling/feed")
    suspend fun getResellingFeed(
        @Query("category") category: String? = null,
        @Query("code") productCode: String? = null
    ): ApiResponse<ResellingFeedResponse>

    @POST("api/v1/reselling/order")
    suspend fun placeResellOrder(@Body body: ResellOrderRequest): ApiResponse<ResellOrder>

    @GET("api/v1/reselling/orders")
    suspend fun getMyResellOrders(): ApiResponse<List<ResellOrder>>

    @GET("api/v1/reselling/chat")
    suspend fun getPublisherChat(
        @Query("buyerUid") buyerUid: String,
        @Query("publisherUid") publisherUid: String
    ): ApiResponse<List<PublisherChatMessage>>

    @POST("api/v1/reselling/chat")
    suspend fun sendPublisherChat(@Body body: SendPublisherChatRequest): ApiResponse<PublisherChatMessage>

    // --- Support, Report & Feedback ---
    @POST("api/v1/support/ticket")
    suspend fun submitSupportOrReport(@Body body: SupportOrReportRequest): ApiResponse<Unit>

    @POST("api/v1/support/feedback")
    suspend fun submitFeedback(@Body body: FeedbackRequest): ApiResponse<Unit>

    // --- Publisher Panel ---
    @GET("api/v1/publisher/dashboard")
    suspend fun getPublisherDashboard(): ApiResponse<PublisherDashboardResponse>

    @POST("api/v1/publisher/ads")
    suspend fun createAdCampaign(@Body body: CreateAdCampaignRequest): ApiResponse<AdBannerItem>

    @POST("api/v1/publisher/products")
    suspend fun createProductPost(@Body body: CreateProductPostRequest): ApiResponse<ResellProduct>

    @POST("api/v1/publisher/jobs/submissions/review")
    suspend fun reviewPublisherJobSubmission(@Body body: ModeratorReviewActionRequest): ApiResponse<Unit>

    @POST("api/v1/publisher/orders/confirm")
    suspend fun confirmPublisherResellOrder(@Body body: ModeratorReviewActionRequest): ApiResponse<Unit>

    @GET("api/v1/publisher/chats")
    suspend fun getPublisherChats(): ApiResponse<List<PublisherChatThreadSummary>>

    // --- Discover: E2E Key Lookup, Relay & Stories ---
    @POST("api/v1/discover/public-key")
    suspend fun publishE2EPublicKey(@Body body: Map<String, String>): ApiResponse<Unit>

    @GET("api/v1/discover/user")
    suspend fun lookupPeerByUid(@Query("uid") uid: String): ApiResponse<PeerKeyLookupResponse>

    @GET("api/v1/discover/privacy")
    suspend fun getDiscoverPrivacy(): ApiResponse<DiscoverPrivacyPayload>

    @PUT("api/v1/discover/privacy")
    suspend fun updateDiscoverPrivacy(@Body body: DiscoverPrivacyPayload): ApiResponse<UserProfile>

    @GET("api/v1/discover/blocks")
    suspend fun getBlockedUsers(): ApiResponse<List<BlockedUserItem>>

    @POST("api/v1/discover/block")
    suspend fun blockUser(@Body body: BlockTargetRequest): ApiResponse<Unit>

    @POST("api/v1/discover/unblock")
    suspend fun unblockUser(@Body body: BlockTargetRequest): ApiResponse<Unit>

    @POST("api/v1/discover/mute")
    suspend fun toggleMuteChat(@Body body: MutePeerRequest): ApiResponse<MutePeerResponse>

    @POST("api/v1/discover/relay")
    suspend fun sendEncryptedRelay(@Body body: EncryptedRelayEnvelope): ApiResponse<Unit>

    @GET("api/v1/discover/relay/poll")
    suspend fun pollEncryptedRelay(): ApiResponse<List<EncryptedRelayEnvelope>>

    @GET("api/v1/discover/stories")
    suspend fun getStories(): ApiResponse<List<StoryItem>>

    @POST("api/v1/discover/stories")
    suspend fun postStory(@Body body: Map<String, String>): ApiResponse<StoryItem>

    // --- Discover Groups & Group Calls (SFU) ---
    @GET("api/v1/discover/groups")
    suspend fun getDiscoverGroups(@Query("code") code5: String? = null): ApiResponse<List<DiscoverGroup>>

    @GET("api/v1/discover/groups/{id}/info")
    suspend fun getDiscoverGroupInfo(@Path("id") groupId: String): ApiResponse<DiscoverGroupInfoResponse>

    @POST("api/v1/discover/groups/{id}/join")
    suspend fun joinDiscoverGroup(@Path("id") groupId: String): ApiResponse<DiscoverGroupInfoResponse>

    @POST("api/v1/discover/groups/{id}/leave")
    suspend fun leaveDiscoverGroup(@Path("id") groupId: String): ApiResponse<Unit>

    @GET("api/v1/discover/groups/{id}/messages")
    suspend fun getDiscoverGroupMessages(@Path("id") groupId: String): ApiResponse<List<DiscoverGroupMessage>>

    @POST("api/v1/discover/groups/messages")
    suspend fun sendDiscoverGroupMessage(@Body body: SendGroupMessageRequest): ApiResponse<DiscoverGroupMessage>

    @POST("api/v1/discover/groups/call/join")
    suspend fun joinGroupCall(@Body body: GroupCallSignalRequest): ApiResponse<GroupCallRoomState>

    @POST("api/v1/discover/groups/call/signal")
    suspend fun sendGroupCallSignal(@Body body: GroupRtcSignalRequest): ApiResponse<Unit>

    @GET("api/v1/discover/groups/{id}/call")
    suspend fun pollGroupCallRoom(@Path("id") groupId: String, @Query("since") since: Long = 0L): ApiResponse<GroupCallRoomState>

    @POST("api/v1/discover/groups/call/leave")
    suspend fun leaveGroupCall(@Query("groupId") groupId: String): ApiResponse<Unit>

    // --- Direct P2P WebRTC 1-to-1 Call Signaling ---
    @POST("api/v1/rtc/p2p/invite")
    suspend fun inviteP2pCall(@Body body: P2pCallInviteRequest): ApiResponse<P2pCallSignalInfo>

    @GET("api/v1/rtc/p2p/incoming")
    suspend fun pollIncomingP2pCall(): ApiResponse<P2pCallSignalInfo?>

    @POST("api/v1/rtc/p2p/answer")
    suspend fun answerP2pCall(@Body body: P2pCallAnswerRequest): ApiResponse<P2pCallSignalInfo>

    @POST("api/v1/rtc/p2p/ice")
    suspend fun sendP2pIceCandidate(@Body body: P2pIceCandidateRequest): ApiResponse<Unit>

    @GET("api/v1/rtc/p2p/status")
    suspend fun getP2pCallStatus(@Query("callId") callId: String): ApiResponse<P2pCallSignalInfo>

    @POST("api/v1/rtc/p2p/end")
    suspend fun endP2pCall(@Query("callId") callId: String): ApiResponse<Unit>

    // --- Discover: Cloudflare Calls Serverless SFU Proxy (Group Audio/Video Calls) ---
    @POST("api/v1/sfu/sessions/new")
    suspend fun createSfuSession(): ApiResponse<SfuSessionResponse>

    @POST("api/v1/sfu/tracks/new")
    suspend fun addSfuTracks(@Body body: SfuTracksRequest): ApiResponse<SfuTracksResponse>

    @PUT("api/v1/sfu/renegotiate")
    suspend fun renegotiateSfu(@Body body: SfuRenegotiateRequest): ApiResponse<Unit>

    @POST("api/v1/sfu/calls/invite")
    suspend fun inviteSfuCall(@Body body: SfuCallInviteRequest): ApiResponse<SfuCallSessionInfo>

    @GET("api/v1/sfu/calls/incoming")
    suspend fun pollIncomingSfuCall(): ApiResponse<SfuCallSessionInfo?>

    @POST("api/v1/sfu/calls/answer")
    suspend fun answerSfuCall(@Body body: SfuCallAnswerRequest): ApiResponse<SfuCallSessionInfo>

    @GET("api/v1/sfu/calls/status")
    suspend fun getSfuCallStatus(@Query("callId") callId: String): ApiResponse<SfuCallSessionInfo>

    @POST("api/v1/sfu/calls/end")
    suspend fun endSfuCall(@Query("callId") callId: String): ApiResponse<Unit>

    // --- Moderator-Only Scoped Endpoints (Server enforces MODERATOR JWT + permissions) ---
    @GET("api/v1/admin/dashboard")
    suspend fun getModeratorDashboard(): ApiResponse<ModeratorDashboardResponse>

    @POST("api/v1/admin/jobs/review")
    suspend fun reviewMicroJob(@Body body: ModeratorReviewActionRequest): ApiResponse<Unit>

    @POST("api/v1/admin/ads/review")
    suspend fun reviewAd(@Body body: ModeratorReviewActionRequest): ApiResponse<Unit>

    @POST("api/v1/admin/products/review")
    suspend fun reviewProduct(@Body body: ModeratorReviewActionRequest): ApiResponse<Unit>

    @POST("api/v1/admin/recharge/process")
    suspend fun processRechargeOrTopUp(@Body body: ModeratorReviewActionRequest): ApiResponse<Unit>

    @POST("api/v1/admin/tickets/reply")
    suspend fun replyTicketOrReport(@Body body: ModeratorReviewActionRequest): ApiResponse<Unit>

    @POST("api/v1/admin/totp/setup")
    suspend fun getTotpSetup(@Query("uid") uid: String): ApiResponse<TotpSetupPayload>

    @POST("api/v1/admin/totp/verify")
    suspend fun verifyAndLinkTotpRaw(@Body body: VerifyTotpSetupRequest): Response<ResponseBody>

    @POST("api/v1/admin/content/jobs/upsert")
    suspend fun upsertMicroJob(@Body body: ModeratorUpsertJobRequest): ApiResponse<MicroJob>

    @DELETE("api/v1/admin/content/jobs/{id}")
    suspend fun deleteMicroJob(@Path("id") id: String): ApiResponse<Unit>

    @POST("api/v1/admin/content/ads/upsert")
    suspend fun upsertAd(@Body body: ModeratorUpsertAdRequest): ApiResponse<AdBannerItem>

    @DELETE("api/v1/admin/content/ads/{id}")
    suspend fun deleteAd(@Path("id") id: String): ApiResponse<Unit>

    @POST("api/v1/admin/content/banners/upsert")
    suspend fun upsertBanner(@Body body: ModeratorUpsertBannerRequest): ApiResponse<BannerItem>

    @DELETE("api/v1/admin/content/banners/{id}")
    suspend fun deleteBanner(@Path("id") id: String): ApiResponse<Unit>

    @POST("api/v1/admin/content/products/upsert")
    suspend fun upsertProduct(@Body body: ModeratorUpsertProductRequest): ApiResponse<ResellProduct>

    @DELETE("api/v1/admin/content/products/{id}")
    suspend fun deleteProduct(@Path("id") id: String): ApiResponse<Unit>

    @POST("api/v1/admin/content/notices/upsert")
    suspend fun upsertNotice(@Body body: ModeratorUpsertNoticeRequest): ApiResponse<NoticeItem>

    @DELETE("api/v1/admin/content/notices/{id}")
    suspend fun deleteNotice(@Path("id") id: String): ApiResponse<Unit>

    @POST("api/v1/admin/services/drive/upsert")
    suspend fun upsertDriveOffer(@Body body: ModeratorUpsertDriveOfferRequest): ApiResponse<DriveOffer>

    @DELETE("api/v1/admin/services/drive/{id}")
    suspend fun deleteDriveOffer(@Path("id") id: String): ApiResponse<Unit>

    @POST("api/v1/admin/services/topup/upsert")
    suspend fun upsertTopUpPackage(@Body body: ModeratorUpsertTopUpPackageRequest): ApiResponse<TopUpPackage>

    @DELETE("api/v1/admin/services/topup/{id}")
    suspend fun deleteTopUpPackage(@Path("id") id: String): ApiResponse<Unit>

    @POST("api/v1/admin/services/smm/upsert")
    suspend fun upsertSmmPlatform(@Body body: ModeratorUpsertSmmPlatformRequest): ApiResponse<SmmPlatform>

    @DELETE("api/v1/admin/services/smm/{id}")
    suspend fun deleteSmmPlatform(@Path("id") id: String): ApiResponse<Unit>

    @POST("api/v1/admin/services/smm/submissions/review")
    suspend fun reviewSmmSubmission(@Body body: ModeratorReviewActionRequest): ApiResponse<Unit>

    @POST("api/v1/admin/typing-submissions/review")
    suspend fun reviewTypingSubmission(@Body body: ModeratorReviewActionRequest): ApiResponse<Unit>

    @POST("api/v1/admin/feed/upsert")
    suspend fun upsertFeedPost(@Body body: ModeratorUpsertFeedPostRequest): ApiResponse<FeedPost>

    @DELETE("api/v1/admin/feed/{id}")
    suspend fun deleteFeedPost(@Path("id") id: String): ApiResponse<Unit>

    @POST("api/v1/admin/audio/upsert")
    suspend fun upsertAudioTrack(@Body body: ModeratorUpsertAudioTrackRequest): ApiResponse<AudioTrackItem>

    @DELETE("api/v1/admin/audio/{id}")
    suspend fun deleteAudioTrack(@Path("id") id: String): ApiResponse<Unit>

    // --- Daily Roasting Campaign ---
    @GET("api/v1/roasting/current")
    suspend fun getCurrentRoasting(): ApiResponse<RoastingCurrentResponse>

    @POST("api/v1/roasting/submit")
    suspend fun submitRoasting(@Body body: RoastingSubmitRequest): ApiResponse<RoastingSubmission>

    @POST("api/v1/admin/roasting/review")
    suspend fun reviewRoasting(@Body body: ModeratorReviewActionRequest): ApiResponse<Unit>

    // --- P2P FSD Deposit Marketplace ---
    @GET("api/v1/p2p/ads")
    suspend fun getP2pAds(): ApiResponse<List<P2pAdItem>>

    @POST("api/v1/p2p/ads")
    suspend fun createP2pAd(@Body body: P2pCreateAdRequest): ApiResponse<P2pAdItem>

    @GET("api/v1/p2p/seller/summary")
    suspend fun getP2pSellerSummary(): ApiResponse<P2pSellerSummary>

    @POST("api/v1/p2p/ads/{id}/toggle")
    suspend fun toggleP2pAd(@Path("id") adId: String): ApiResponse<Unit>

    @POST("api/v1/p2p/orders")
    suspend fun placeP2pOrder(@Body body: P2pPlaceOrderRequest): ApiResponse<P2pOrderItem>

    @GET("api/v1/p2p/orders/mine")
    suspend fun getMyP2pOrders(): ApiResponse<List<P2pOrderItem>>

    @GET("api/v1/p2p/orders/{id}")
    suspend fun getP2pOrder(@Path("id") orderId: String): ApiResponse<P2pOrderItem>

    @GET("api/v1/p2p/orders/{id}/messages")
    suspend fun getP2pOrderMessages(@Path("id") orderId: String): ApiResponse<List<P2pOrderMessage>>

    @POST("api/v1/p2p/orders/{id}/messages")
    suspend fun sendP2pOrderMessage(
        @Path("id") orderId: String,
        @Body body: P2pSendMessageRequest
    ): ApiResponse<P2pOrderMessage>

    @POST("api/v1/p2p/orders/{id}/mark-paid")
    suspend fun markP2pOrderPaid(@Path("id") orderId: String): ApiResponse<P2pOrderItem>

    @POST("api/v1/p2p/orders/{id}/not-received")
    suspend fun markP2pOrderNotReceived(@Path("id") orderId: String): ApiResponse<P2pOrderItem>

    @POST("api/v1/p2p/orders/{id}/release")
    suspend fun releaseP2pOrder(@Path("id") orderId: String): ApiResponse<P2pOrderItem>

    @POST("api/v1/p2p/orders/{id}/cancel")
    suspend fun cancelP2pOrder(@Path("id") orderId: String): ApiResponse<P2pOrderItem>
}
