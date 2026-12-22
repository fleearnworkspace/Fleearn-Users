/**
 * Fleearn Production Cloudflare Worker Backend
 * Connects Cloudflare D1 (fleearn-db), R2 (fleearn-media),
 * Cloudflare Calls Serverless SFU, E2E Relay, and Nagorik Pay Automatic Deposit.
 */

const PLAN_CONFIG = {
  NONE: { price: 0, renew: 0, minWithdraw: 0, maxWithdraw: 0, monthlyLimit: 0, quizHours: 24, adReward: 0, adLinks: 0, adStaySec: 0, adCooldownHours: 0, typingLimit: 0, typingReward: 0, badge: false },
  BASIC: { price: 300, renew: 50, minWithdraw: 400, maxWithdraw: 3000, monthlyLimit: 4, quizHours: 24, adReward: 0.15, adLinks: 5, adStaySec: 90, adCooldownHours: 1, typingLimit: 1, typingReward: 1.00, badge: false },
  STANDARD: { price: 500, renew: 100, minWithdraw: 300, maxWithdraw: 5000, monthlyLimit: 8, quizHours: 24, adReward: 0.15, adLinks: 5, adStaySec: 90, adCooldownHours: 1, typingLimit: 2, typingReward: 1.50, badge: true },
  PREMIUM: { price: 1000, renew: 200, minWithdraw: 200, maxWithdraw: 10000, monthlyLimit: null, quizHours: 24, adReward: 0.15, adLinks: 5, adStaySec: 90, adCooldownHours: 1, typingLimit: 3, typingReward: 3.00, badge: true },
};

async function deleteUserAndPostedServices(env, uid) {
  const cleanUid = String(uid || "").trim();
  if (!cleanUid) return;
  const statements = [
    ["DELETE FROM freelance_gigs WHERE seller_uid = ?", [cleanUid]],
    ["DELETE FROM freelance_orders WHERE (buyer_uid = ? OR seller_uid = ?) AND status != 'COMPLETED'", [cleanUid, cleanUid]],
    ["DELETE FROM resell_products WHERE publisher_uid = ?", [cleanUid]],
    ["DELETE FROM micro_jobs WHERE publisher_uid = ?", [cleanUid]],
    ["DELETE FROM ad_banners WHERE publisher_uid = ?", [cleanUid]],
    ["DELETE FROM courses WHERE creator_uid = ?", [cleanUid]],
    ["DELETE FROM feed_posts WHERE author_uid = ?", [cleanUid]],
    ["DELETE FROM smm_platforms WHERE creator_uid = ?", [cleanUid]],
    ["DELETE FROM teams WHERE leader_uid = ?", [cleanUid]],
    ["DELETE FROM discover_groups WHERE creator_uid = ?", [cleanUid]],
    ["DELETE FROM discover_group_members WHERE uid = ?", [cleanUid]],
    ["DELETE FROM typing_submissions WHERE uid = ?", [cleanUid]],
    ["DELETE FROM user_ad_windows WHERE uid = ?", [cleanUid]],
    ["DELETE FROM kyc_requests WHERE uid = ?", [cleanUid]],
    ["DELETE FROM user_notifications WHERE uid = ?", [cleanUid]],
    ["DELETE FROM user_location_history WHERE uid = ?", [cleanUid]],
    ["UPDATE sessions SET revoked = 1 WHERE uid = ?", [cleanUid]],
    ["DELETE FROM users WHERE uid = ?", [cleanUid]]
  ];
  for (const [sql, params] of statements) {
    try {
      await env.DB.prepare(sql).bind(...params).run();
    } catch (_) {}
  }
}

const ALL_ADMIN_FUNCTIONS = [
  "VIEW_USERS", "EDIT_USER_PROFILE", "CHANGE_UID", "CHANGE_BALANCE", "CHANGE_MEMBERSHIP_PLAN",
  "BAN_ACCOUNT", "UNBAN_ACCOUNT", "DELETE_ACCOUNT", "VIEW_TRANSACTIONS", "APPROVE_DEPOSITS_MANUALLY",
  "MANAGE_WITHDRAWALS", "EDIT_PAYMENT_API", "APPROVE_MICRO_JOBS", "REJECT_MICRO_JOBS",
  "APPROVE_JOB_SUBMISSIONS", "MANAGE_ADVERTISEMENTS", "APPROVE_PRODUCTS", "MANAGE_PRODUCT_ORDERS",
  "PROCESS_RECHARGE", "PROCESS_GAME_TOPUPS", "VIEW_REFERRALS", "CHANGE_REFERRAL_RATES",
  "VIEW_SUPPORT_TICKETS", "REPLY_SUPPORT_TICKETS", "VIEW_REPORTS", "RESOLVE_REPORTS",
  "PERMANENTLY_BAN_REPORTED_USERS", "VIEW_FEEDBACK", "MANAGE_APP_SETTINGS", "MANAGE_MEMBERSHIP_PLANS",
  "MANAGE_COMPANY_PROFIT_SETTINGS", "MANAGE_STAFF_ACCOUNTS", "VIEW_FULL_AUDIT_LOGS",
  "VIEW_LIMITED_AUDIT_LOGS", "MANAGE_SECURITY_SETTINGS", "EDIT_CONTENT_MARKETPLACE",
  "EDIT_SERVICES_AND_RATES", "MANAGE_NOTICES", "CREATE_SMM",
  "MANAGE_FEED", "MANAGE_AUDIO", "MANAGE_WITHDRAW_BANKS", "MANAGE_APP_UPDATES"
];

const DEFAULT_ADMIN_FUNCTIONS = new Set([
  "VIEW_USERS", "EDIT_USER_PROFILE", "CHANGE_UID", "CHANGE_MEMBERSHIP_PLAN",
  "VIEW_TRANSACTIONS", "APPROVE_DEPOSITS_MANUALLY", "MANAGE_WITHDRAWALS", "MANAGE_WITHDRAW_BANKS",
  "APPROVE_MICRO_JOBS", "REJECT_MICRO_JOBS", "APPROVE_JOB_SUBMISSIONS", "MANAGE_ADVERTISEMENTS",
  "APPROVE_PRODUCTS", "MANAGE_PRODUCT_ORDERS", "PROCESS_RECHARGE", "PROCESS_GAME_TOPUPS",
  "VIEW_REFERRALS", "VIEW_SUPPORT_TICKETS", "REPLY_SUPPORT_TICKETS", "VIEW_REPORTS",
  "RESOLVE_REPORTS", "VIEW_FEEDBACK", "VIEW_LIMITED_AUDIT_LOGS", "MANAGE_APP_SETTINGS",
  "MANAGE_MEMBERSHIP_PLANS", "EDIT_CONTENT_MARKETPLACE", "EDIT_SERVICES_AND_RATES",
  "MANAGE_NOTICES", "CREATE_SMM", "MANAGE_FEED", "MANAGE_AUDIO", "MANAGE_APP_UPDATES"
]);

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, "") || "/";
    const method = request.method.toUpperCase();

    if (method === "OPTIONS") {
      return new Response(null, { status: 204, headers: corsHeaders() });
    }

    try {
      if (env.DB) {
        await ensureAllTables(env);
      }

      // Public health & R2 media fallback GET
      if (method === "GET" && path === "/") {
        return json({ success: true, message: "Fleearn Worker API Online", data: { d1: true, r2: true, sfu: true } });
      }

      if (method === "GET" && path.startsWith("/api/v1/media/file/")) {
        const key = decodeURIComponent(path.replace("/api/v1/media/file/", ""));
        if (!key || key.includes("..")) return json({ success: false, message: "Invalid media key" }, 400);
        const obj = await env.FLEEARN_MEDIA.get(key);
        if (!obj) return new Response("Not Found", { status: 404 });
        const headers = new Headers();
        obj.writeHttpMetadata(headers);
        headers.set("etag", obj.httpEtag);
        headers.set("Cache-Control", "public, max-age=31536000");
        headers.set("Access-Control-Allow-Origin", "*");
        return new Response(obj.body, { headers });
      }

      // Nagorik Pay automated server-to-server webhook
      if (method === "POST" && path === "/api/v1/wallet/deposit/webhook") {
        return await handleNagorikWebhook(request, env);
      }

      // --- System Health & One-Time Super Admin Bootstrap ---
      if (method === "GET" && path === "/api/v1/system/bootstrap-status") return await handleBootstrapStatus(env);
      if (method === "POST" && path === "/api/v1/auth/bootstrap-super-admin") return await handleBootstrapSuperAdmin(request, env);

      // --- Public Auth & Teams ---
      if (method === "POST" && path === "/api/v1/auth/login") return await handleLogin(request, env);
      if (method === "POST" && path === "/api/v1/auth/register/user") return await handleRegisterUser(request, env);
      if (method === "POST" && path === "/api/v1/auth/register/publisher") return await handleRegisterPublisher(request, env);
      if (method === "POST" && path === "/api/v1/auth/reset-pin") return await handleResetPin(request, env);
      if (method === "GET" && path === "/api/v1/teams/public") return await handlePublicTeams(env);
      if (method === "GET" && path === "/api/v1/public/website-cms") return await handleGetWebsiteCms(env);
      if (method === "POST" && path === "/api/v1/admin/totp/setup") return await handleGetTotpSetup(url, env);
      if (method === "POST" && path === "/api/v1/admin/totp/verify") return await handleVerifyTotpSetup(request, env);

      // --- R2 Media Presign & Direct Binary Upload (Signup folders allowed without JWT) ---
      if (method === "POST" && path === "/api/v1/media/presign") {
        const body = await readJson(request);
        const folder = sanitizeSegment(body.folder || "uploads");
        const isSignupFolder = folder === "avatars" || folder === "organizations";
        if (!isSignupFolder) {
          const authCheck = await requireAuth(request, env);
          if (authCheck.error) return authCheck.error;
        }
        const fileName = sanitizeFileName(body.fileName || `${crypto.randomUUID()}.bin`);
        const key = `${folder}/${fileName}`;
        const uploadUrl = `${url.origin}/api/v1/media/upload/${encodeURIComponent(folder)}/${encodeURIComponent(fileName)}`;
        const publicBase = (env.R2_PUBLIC_URL || `${url.origin}/api/v1/media/file`).replace(/\/+$/, "");
        const publicUrl = `${publicBase}/${key}`;
        return json({ success: true, data: { uploadUrl, publicUrl } });
      }

      if (method === "PUT" && path.startsWith("/api/v1/media/upload/")) {
        const rest = path.replace("/api/v1/media/upload/", "").split("/");
        if (rest.length !== 2) return json({ success: false, message: "Invalid upload path" }, 400);
        const folder = sanitizeSegment(decodeURIComponent(rest[0]));
        const isSignupFolder = folder === "avatars" || folder === "organizations";
        let uploadedBy = "signup";
        if (!isSignupFolder) {
          const authCheck = await requireAuth(request, env);
          if (authCheck.error) return authCheck.error;
          uploadedBy = authCheck.user.uid;
        } else {
          const authHeader = request.headers.get("Authorization") || "";
          if (authHeader.startsWith("Bearer ")) {
            const authCheck = await requireAuth(request, env);
            if (!authCheck.error) uploadedBy = authCheck.user.uid;
          }
        }
        if (!env.FLEEARN_MEDIA) {
          return json({ success: false, message: "R2 storage (FLEEARN_MEDIA) is not configured" }, 503);
        }
        const fileName = sanitizeFileName(decodeURIComponent(rest[1]));
        const key = `${folder}/${fileName}`;
        const contentType = request.headers.get("Content-Type") || "application/octet-stream";
        await env.FLEEARN_MEDIA.put(key, request.body, {
          httpMetadata: { contentType },
          customMetadata: { uploadedBy }
        });
        return new Response(null, { status: 200, headers: corsHeaders() });
      }

      // --- Authenticated Endpoints ---
      const auth = await requireAuth(request, env);
      if (auth.error) return auth.error;
      const actor = auth.user;

      if (method === "POST" && path === "/api/v1/auth/logout") {
        await env.DB.prepare("UPDATE sessions SET revoked = 1 WHERE token_id = ?").bind(auth.tokenId).run();
        return json({ success: true, message: "Logged out" });
      }
      if (method === "POST" && path === "/api/v1/auth/delete-account") {
        const body = await readJson(request);
        if (!(await verifyPin(body.pin, actor.pin_salt, actor.pin_hash))) {
          return json({ success: false, message: "Invalid PIN" }, 403);
        }
        await deleteUserAndPostedServices(env, actor.uid);
        return json({ success: true, message: "Account and all posted services deleted" });
      }

      // --- User Home, Profile, 2FA, Plans & Wallet ---
      if (method === "GET" && path === "/api/v1/user/home") return await handleHomeFeed(actor, env);
      if (method === "PUT" && path === "/api/v1/user/profile") return await handleUpdateProfile(actor, request, env);
      if (method === "POST" && path === "/api/v1/user/location") return await handleUpdateLocation(actor, request, env);
      if (method === "PUT" && path === "/api/v1/user/pin") return await handleUpdatePin(actor, request, env);
      if (method === "POST" && path === "/api/v1/user/totp") return await handleToggleUserTotp(actor, request, env);
      if (method === "PUT" && path === "/api/v1/user/security-questions") return json({ success: true, message: "Saved" });

      if (method === "POST" && path === "/api/v1/plans/purchase") return await handlePurchasePlan(actor, request, env);
      if (method === "GET" && path === "/api/v1/plans/promos/validate") return await handleValidatePromo(url, env);
      if (method === "POST" && path === "/api/v1/plans/renew") return await handleRenewPlan(actor, env);

      if (method === "POST" && path === "/api/v1/wallet/deposit/nagorikpay") return await handleCreateDeposit(actor, request, env);
      if (method === "GET" && path === "/api/v1/wallet/deposit/verify") return await handleVerifyDeposit(actor, url, env);
      if (method === "POST" && path === "/api/v1/wallet/withdraw") return await handleWithdraw(actor, request, env);
      if (method === "GET" && path === "/api/v1/wallet/withdraw-banks") return await handleGetWithdrawBanks(env);
      if (method === "POST" && path === "/api/v1/wallet/send-money") return await handleSendMoney(actor, request, env);
      if (method === "GET" && path === "/api/v1/wallet/transactions") return await handleGetTransactions(actor, url, env);

      // --- Quick Actions, Feed, Audio & Notifications ---
      if (method === "GET" && path === "/api/v1/feed") return await handleGetFeed(env);
      if (method === "GET" && path === "/api/v1/audio/catalog") return await handleGetAudioCatalog(env);
      if (method === "POST" && path === "/api/v1/user/caller-tune") return await handleSetCallerTune(actor, request, env);
      if (method === "GET" && path === "/api/v1/user/notifications") return await handleGetNotifications(actor, env);
      if (method === "POST" && path === "/api/v1/user/notifications/read") return await handleMarkNotificationsRead(actor, env);

      if (method === "GET" && path === "/api/v1/referrals") return await handleGetReferrals(actor, env);
      if (method === "POST" && path === "/api/v1/targets/claim") return await handleClaimTarget(actor, url, env);
      if (method === "POST" && path === "/api/v1/streak/claim") return await handleClaimStreak(actor, env);
      if (method === "GET" && path === "/api/v1/notices") return await handleGetNotices(env);
      if (method === "GET" && path === "/api/v1/leaderboard") return await handleLeaderboard(url, env);
      if (method === "POST" && path === "/api/v1/teams/create") return await handleCreateTeam(actor, request, env);
      if (method === "POST" && path === "/api/v1/teams/join") return await handleJoinTeam(actor, request, env);
      if (method === "GET" && path === "/api/v1/teams/mine") return await handleMyTeamMembers(actor, env);
      if (method === "POST" && path === "/api/v1/jobs/typing") return await handleSubmitTyping(actor, request, env);
      if (method === "GET" && path === "/api/v1/ads/status") return await handleGetAdStatus(actor, env);
      if (method === "POST" && path === "/api/v1/ads/start") return await handleStartAdLink(actor, env);
      if (method === "POST" && path === "/api/v1/ads/view-reward") return await handleAdViewReward(actor, env);
      if (method === "POST" && path === "/api/v1/ads/impression") return await handleRecordAdImpression(url, env);
      if (method === "GET" && path === "/api/v1/smm/platforms") return await handleGetSmmPlatforms(env);
      if (method === "POST" && path === "/api/v1/smm/claim-email") return await handleClaimSmmEmail(actor, url, env);
      if (method === "GET" && path === "/api/v1/smm/my-emails") return await handleMyClaimedSmmEmails(actor, env);
      if (method === "POST" && path === "/api/v1/smm/submit") return await handleSubmitSmm(actor, request, env);
      if (method === "GET" && path === "/api/v1/quiz/today") return await handleGetTodayQuiz(actor, env);
      if (method === "POST" && path === "/api/v1/quiz/claim") return await handleClaimQuiz(actor, request, env);
      if (method === "GET" && path === "/api/v1/roasting/current") return await handleGetCurrentRoasting(actor, env);
      if (method === "POST" && path === "/api/v1/roasting/submit") return await handleSubmitRoasting(actor, request, env);

      // --- KYC, Unique UID & Local Automated Payments ---
      if (method === "GET" && path === "/api/v1/kyc/me") return await handleGetMyKyc(actor, env);
      if (method === "POST" && path === "/api/v1/kyc/submit") return await handleSubmitKyc(actor, request, env);
      if (method === "POST" && path === "/api/v1/kyc/verify-otp") return await handleVerifyKycOtp(actor, request, env);

      if (method === "GET" && path === "/api/v1/uid/check") return await handleCheckUniqueUid(url, env);
      if (method === "POST" && path === "/api/v1/uid/purchase") return await handlePurchaseUniqueUid(actor, request, env);

      if (method === "GET" && path === "/api/v1/payments/local-banks") return await handleGetLocalPaymentBanks(env);
      if (method === "POST" && path === "/api/v1/payments/local/verify") return await handleVerifyLocalPayment(actor, request, env);

      // --- Freelancing Gigs, Escrow Orders & Courses ---
      if (method === "GET" && path === "/api/v1/freelance/gigs") return await handleGetFreelanceGigs(url, env);
      if (method === "GET" && path === "/api/v1/freelance/gigs/mine") return await handleGetMyFreelanceGigs(actor, env);
      if (method === "POST" && path === "/api/v1/freelance/gigs") return await handleCreateFreelanceGig(actor, request, env);
      if (method === "DELETE" && path.startsWith("/api/v1/freelance/gigs/")) return await handleDeleteFreelanceGig(actor, path.split("/").pop(), env);
      if (method === "POST" && path === "/api/v1/freelance/orders") return await handleCreateFreelanceOrder(actor, request, env);
      if (method === "GET" && path === "/api/v1/freelance/orders/mine") return await handleGetMyFreelanceOrders(actor, env);
      if (method === "POST" && path === "/api/v1/freelance/orders/deliver") return await handleDeliverFreelanceOrder(actor, request, env);
      if (method === "POST" && path === "/api/v1/freelance/orders/receive") return await handleReceiveFreelanceOrder(actor, request, env);

      if (method === "GET" && path === "/api/v1/courses") return await handleGetCourses(actor, url, env);
      if (method === "GET" && path === "/api/v1/courses/mine") return await handleGetMyCourses(actor, env);
      if (method === "POST" && path === "/api/v1/courses") return await handleCreateCourse(actor, request, env);
      if (method === "DELETE" && path.startsWith("/api/v1/courses/")) return await handleDeleteCourse(actor, path.split("/").pop(), env);
      if (method === "POST" && path === "/api/v1/courses/purchase") return await handlePurchaseCourse(actor, request, env);

      // --- Drive Operators & Top-Up Games ---
      if (method === "GET" && path === "/api/v1/telecom/operators") return await handleGetDriveOperators(env);
      if (method === "GET" && path === "/api/v1/gaming/games") return await handleGetTopUpGames(env);

      // --- Marketplace, Recharge, TopUp, Reselling, Support ---
      if (method === "GET" && path === "/api/v1/jobs/feed") return await handleJobFeed(url, env);
      if (method === "POST" && path === "/api/v1/jobs/create") return await handleCreateMicroJob(actor, request, env);
      if (method === "POST" && path === "/api/v1/jobs/submit") return await handleSubmitMicroJob(actor, request, env);
      if (method === "GET" && path === "/api/v1/jobs/posted-submissions") return await handleGetPostedJobSubmissions(actor, env);
      if (method === "POST" && (path === "/api/v1/jobs/submissions/review" || path === "/api/v1/jobs/posted-submissions/review")) return await handleUserReviewJobSubmission(actor, request, env);
      if (method === "POST" && path === "/api/v1/telecom/recharge") return await handleMobileRecharge(actor, request, env);
      if (method === "POST" && path === "/api/v1/gaming/topup") return await handleGameTopUp(actor, request, env);

      if (method === "GET" && path === "/api/v1/reselling/feed") return await handleResellingFeed(url, env);
      if (method === "POST" && path === "/api/v1/reselling/order") return await handlePlaceResellOrder(actor, request, env);
      if (method === "GET" && path === "/api/v1/reselling/orders") return await handleMyResellOrders(actor, env);
      if (method === "GET" && path === "/api/v1/reselling/chat") return await handleGetPublisherChat(actor, url, env);
      if (method === "POST" && path === "/api/v1/reselling/chat") return await handleSendPublisherChat(actor, request, env);

      if (method === "POST" && path === "/api/v1/support/ticket") return await handleSubmitTicket(actor, request, env);
      if (method === "POST" && path === "/api/v1/support/feedback") return await handleSubmitFeedback(actor, request, env);

      // --- Publisher ---
      if (method === "GET" && path === "/api/v1/publisher/dashboard") return await handlePublisherDashboard(actor, env);
      if (method === "GET" && path === "/api/v1/publisher/chats") return await handleGetPublisherChats(actor, env);
      if (method === "POST" && path === "/api/v1/publisher/ads") return await handleCreateAd(actor, request, env);
      if (method === "POST" && path === "/api/v1/publisher/products") return await handleCreateProduct(actor, request, env);
      if (method === "POST" && path === "/api/v1/publisher/jobs/submissions/review") return await handlePublisherReviewJobSubmission(actor, request, env);
      if (method === "POST" && path === "/api/v1/publisher/orders/confirm") return await handlePublisherConfirmOrder(actor, request, env);

      // --- Discover E2E, Stories, Admins & Groups ---
      if (method === "POST" && path === "/api/v1/discover/public-key") return await handlePublishE2EKey(actor, request, env);
      if (method === "GET" && path === "/api/v1/discover/user") return await handleLookupPeer(actor, url, env);
      if (method === "POST" && path === "/api/v1/discover/relay") return await handleSendRelay(actor, request, env);
      if (method === "GET" && path === "/api/v1/discover/relay/poll") return await handlePollRelay(actor, env);
      if (method === "GET" && path === "/api/v1/discover/stories") return await handleGetStories(env);
      if (method === "POST" && path === "/api/v1/discover/stories") return await handlePostStory(actor, request, env);
      if (method === "GET" && path === "/api/v1/discover/admins") return await handleGetDiscoverAdmins(env);

      if (method === "GET" && path === "/api/v1/discover/groups") return await handleGetDiscoverGroups(actor, url, env);
      if (method === "POST" && path === "/api/v1/discover/groups/messages") return await handleSendDiscoverGroupMessage(actor, request, env);
      if (method === "POST" && path === "/api/v1/discover/groups/call/join") return await handleJoinGroupCall(actor, request, env);
      if (method === "POST" && path === "/api/v1/discover/groups/call/signal") return await handleSendGroupCallSignal(actor, request, env);
      if (method === "POST" && path === "/api/v1/discover/groups/call/leave") return await handleLeaveGroupCall(actor, url, env);
      if (method === "GET" && path.startsWith("/api/v1/discover/groups/") && path.endsWith("/info")) {
        const gid = path.split("/")[5];
        return await handleGetDiscoverGroupInfo(actor, gid, env);
      }
      if (method === "POST" && path.startsWith("/api/v1/discover/groups/") && path.endsWith("/join")) {
        const gid = path.split("/")[5];
        return await handleJoinDiscoverGroup(actor, gid, env);
      }
      if (method === "POST" && path.startsWith("/api/v1/discover/groups/") && path.endsWith("/leave")) {
        const gid = path.split("/")[5];
        return await handleLeaveDiscoverGroup(actor, gid, env);
      }
      if (method === "GET" && path.startsWith("/api/v1/discover/groups/") && path.endsWith("/messages")) {
        const gid = path.split("/")[5];
        return await handleGetDiscoverGroupMessages(actor, gid, env);
      }
      if (method === "GET" && path.startsWith("/api/v1/discover/groups/") && path.endsWith("/call")) {
        const gid = path.split("/")[5];
        return await handlePollGroupCall(actor, gid, url, env);
      }

      // --- Direct P2P WebRTC 1-to-1 Call Signaling ---
      if (method === "POST" && path === "/api/v1/rtc/p2p/invite") return await handleP2pInvite(actor, request, env);
      if (method === "GET" && path === "/api/v1/rtc/p2p/incoming") return await handleP2pIncoming(actor, env);
      if (method === "POST" && path === "/api/v1/rtc/p2p/answer") return await handleP2pAnswer(actor, request, env);
      if (method === "POST" && path === "/api/v1/rtc/p2p/ice") return await handleP2pIce(actor, request, env);
      if (method === "GET" && path === "/api/v1/rtc/p2p/status") return await handleP2pStatus(url, env);
      if (method === "POST" && path === "/api/v1/rtc/p2p/end") return await handleP2pEnd(url, env);

      // --- Cloudflare Calls Serverless SFU Proxy & Call Signaling ---
      if (method === "POST" && path === "/api/v1/sfu/sessions/new") return await handleSfuNewSession(env);
      if (method === "POST" && path === "/api/v1/sfu/tracks/new") return await handleSfuAddTracks(request, env);
      if (method === "PUT" && path === "/api/v1/sfu/renegotiate") return await handleSfuRenegotiate(request, env);
      if (method === "POST" && path === "/api/v1/sfu/calls/invite") return await handleSfuCallInvite(actor, request, env);
      if (method === "GET" && path === "/api/v1/sfu/calls/incoming") return await handleSfuIncomingCall(actor, env);
      if (method === "POST" && path === "/api/v1/sfu/calls/answer") return await handleSfuCallAnswer(actor, request, env);
      if (method === "GET" && path === "/api/v1/sfu/calls/status") return await handleSfuCallStatus(url, env);
      if (method === "POST" && path === "/api/v1/sfu/calls/end") return await handleSfuCallEnd(url, env);

      // --- Admin / Moderator / Super Admin ---
      if (path.startsWith("/api/v1/admin/") || path.startsWith("/api/v1/superadmin/")) {
        return await handleAdminRoutes(actor, method, path, url, request, env);
      }

      return json({ success: false, message: `Route not found: ${method} ${path}` }, 404);
    } catch (err) {
      return json({ success: false, message: err?.message || "Internal server error" }, 500);
    }
  }
};

// ---------------- System Bootstrap & Auth Helpers ----------------

let schemaInitialized = false;

async function ensureAllTables(env) {
  if (schemaInitialized || !env.DB) return;
  try {
    const createStatements = [
      `CREATE TABLE IF NOT EXISTS users (
        uid TEXT PRIMARY KEY,
        serial_number INTEGER NOT NULL,
        role TEXT NOT NULL DEFAULT 'USER',
        name TEXT NOT NULL,
        father_name TEXT NOT NULL DEFAULT '',
        profile_photo_url TEXT,
        mobile TEXT NOT NULL,
        address TEXT NOT NULL DEFAULT '',
        email TEXT NOT NULL DEFAULT '',
        gender TEXT NOT NULL DEFAULT 'Other',
        age INTEGER NOT NULL DEFAULT 18,
        country TEXT NOT NULL DEFAULT 'Bangladesh',
        nid_or_birth_reg TEXT,
        organization_name TEXT,
        organization_email_or_web TEXT,
        organization_photo_url TEXT,
        referral_code_used TEXT,
        team_name TEXT,
        active_plan TEXT NOT NULL DEFAULT 'NONE',
        plan_days_remaining INTEGER NOT NULL DEFAULT 0,
        has_blue_verify_badge INTEGER NOT NULL DEFAULT 0,
        account_status TEXT NOT NULL DEFAULT 'ACTIVE',
        balance_bdt REAL NOT NULL DEFAULT 0.0,
        pending_balance_bdt REAL NOT NULL DEFAULT 0.0,
        total_withdrawn_bdt REAL NOT NULL DEFAULT 0.0,
        login_streak_days INTEGER NOT NULL DEFAULT 1,
        account_age_days INTEGER NOT NULL DEFAULT 1,
        monthly_withdrawals_used INTEGER NOT NULL DEFAULT 0,
        daily_activity_percent INTEGER NOT NULL DEFAULT 0,
        pin_salt TEXT NOT NULL,
        pin_hash TEXT NOT NULL,
        pin_enc TEXT,
        mfa_enabled INTEGER NOT NULL DEFAULT 0,
        totp_secret TEXT,
        totp_linked INTEGER NOT NULL DEFAULT 0,
        granted_permissions_json TEXT NOT NULL DEFAULT '[]',
        e2e_public_key TEXT,
        caller_tune_url TEXT,
        plan_activated_verified INTEGER NOT NULL DEFAULT 0,
        latitude REAL,
        longitude REAL,
        location_address TEXT,
        location_updated_at_iso TEXT,
        created_at_iso TEXT NOT NULL
      )`,
      `CREATE TABLE IF NOT EXISTS sessions (token_id TEXT PRIMARY KEY, uid TEXT NOT NULL, revoked INTEGER NOT NULL DEFAULT 0, expires_at INTEGER NOT NULL, created_at INTEGER NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS user_location_history (id TEXT PRIMARY KEY, uid TEXT NOT NULL, latitude REAL NOT NULL, longitude REAL NOT NULL, location_address TEXT NOT NULL DEFAULT '', event_type TEXT NOT NULL DEFAULT 'LIVE', created_at_iso TEXT NOT NULL, created_at_ms INTEGER NOT NULL DEFAULT 0)`,
      `CREATE INDEX IF NOT EXISTS idx_user_location_history_uid_time ON user_location_history (uid, created_at_ms DESC)`,
      `CREATE TABLE IF NOT EXISTS transactions (id TEXT PRIMARY KEY, uid TEXT NOT NULL, type TEXT NOT NULL, title TEXT NOT NULL, amount_bdt REAL NOT NULL, is_credit INTEGER NOT NULL, fee_bdt REAL NOT NULL DEFAULT 0.0, status TEXT NOT NULL DEFAULT 'COMPLETED', created_at_iso TEXT NOT NULL, created_at_ms INTEGER NOT NULL DEFAULT 0, ref_id TEXT)`,
      `CREATE INDEX IF NOT EXISTS idx_transactions_uid_time ON transactions (uid, created_at_ms DESC)`,
      `CREATE TABLE IF NOT EXISTS pending_deposits (transaction_ref TEXT PRIMARY KEY, uid TEXT NOT NULL, amount_bdt REAL NOT NULL, nagorik_txn_id TEXT, status TEXT NOT NULL DEFAULT 'PENDING', created_at_iso TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS withdrawals (id TEXT PRIMARY KEY, uid TEXT NOT NULL, method TEXT NOT NULL, wallet_number TEXT NOT NULL, bank_details_json TEXT, gross_amount_bdt REAL NOT NULL, charge_bdt REAL NOT NULL, net_payable_bdt REAL NOT NULL, status TEXT NOT NULL DEFAULT 'PENDING', created_at_iso TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS micro_jobs (id TEXT PRIMARY KEY, publisher_uid TEXT NOT NULL, title TEXT NOT NULL, description TEXT NOT NULL, category_id TEXT NOT NULL, category_name TEXT NOT NULL, thumbnails_json TEXT NOT NULL DEFAULT '[]', proof_fields_json TEXT NOT NULL DEFAULT '[]', price_per_slot_bdt REAL NOT NULL, total_slots INTEGER NOT NULL, remaining_slots INTEGER NOT NULL, status TEXT NOT NULL DEFAULT 'PENDING', region_type TEXT NOT NULL DEFAULT 'LOCAL', created_at_ms INTEGER NOT NULL DEFAULT 0)`,
      `CREATE TABLE IF NOT EXISTS job_submissions (id TEXT PRIMARY KEY, job_id TEXT NOT NULL, worker_uid TEXT NOT NULL, proof_text TEXT NOT NULL, proof_media_url TEXT, proof_entries_json TEXT NOT NULL DEFAULT '[]', status TEXT NOT NULL DEFAULT 'PENDING', created_at_iso TEXT NOT NULL, created_at_ms INTEGER NOT NULL DEFAULT 0)`,
      `CREATE TABLE IF NOT EXISTS ad_banners (id TEXT PRIMARY KEY, publisher_uid TEXT NOT NULL, media_url TEXT NOT NULL, is_video INTEGER NOT NULL DEFAULT 0, title TEXT NOT NULL, target_url TEXT, view_count INTEGER NOT NULL DEFAULT 0, duration_days INTEGER NOT NULL DEFAULT 30, duration_hours INTEGER NOT NULL DEFAULT 720, status TEXT NOT NULL DEFAULT 'PENDING', created_at_ms INTEGER NOT NULL DEFAULT 0)`,
      `CREATE TABLE IF NOT EXISTS home_banners (id TEXT PRIMARY KEY, image_url TEXT NOT NULL, title TEXT NOT NULL, target_url TEXT)`,
      `CREATE TABLE IF NOT EXISTS sponsors (id TEXT PRIMARY KEY, title TEXT NOT NULL, subtitle TEXT NOT NULL, banner_url TEXT NOT NULL, target_url TEXT NOT NULL, created_at_iso TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS resell_products (id TEXT PRIMARY KEY, product_code TEXT NOT NULL, publisher_uid TEXT NOT NULL, title TEXT NOT NULL, description TEXT NOT NULL, category TEXT NOT NULL, images_json TEXT NOT NULL DEFAULT '[]', variants_json TEXT NOT NULL DEFAULT '[]', admin_price_bdt REAL NOT NULL, resell_price_bdt REAL NOT NULL, stock_slots INTEGER NOT NULL, region_type TEXT NOT NULL DEFAULT 'LOCAL', status TEXT NOT NULL DEFAULT 'PENDING', created_at_ms INTEGER NOT NULL DEFAULT 0)`,
      `CREATE TABLE IF NOT EXISTS resell_orders (id TEXT PRIMARY KEY, product_code TEXT NOT NULL, product_title TEXT NOT NULL, buyer_uid TEXT NOT NULL, publisher_uid TEXT NOT NULL DEFAULT '', customer_name TEXT NOT NULL, customer_mobile TEXT NOT NULL, customer_address TEXT NOT NULL, customer_email TEXT, customer_village TEXT NOT NULL DEFAULT '', customer_upazila TEXT NOT NULL DEFAULT '', customer_district TEXT NOT NULL DEFAULT '', customer_division TEXT NOT NULL DEFAULT '', customer_country TEXT NOT NULL DEFAULT '', customer_gender TEXT NOT NULL DEFAULT '', selected_variants_json TEXT NOT NULL DEFAULT '[]', paid_bdt REAL NOT NULL, admin_price_bdt REAL NOT NULL DEFAULT 0, cashback_credited_bdt REAL NOT NULL, held_released INTEGER NOT NULL DEFAULT 0, status TEXT NOT NULL DEFAULT 'PENDING', created_at_iso TEXT NOT NULL, created_at_ms INTEGER NOT NULL DEFAULT 0)`,
      `CREATE TABLE IF NOT EXISTS notices (id TEXT PRIMARY KEY, title TEXT NOT NULL, body_text TEXT NOT NULL, attachment_url TEXT, attachment_type TEXT NOT NULL DEFAULT 'TEXT', created_at_iso TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS drive_offers (id TEXT PRIMARY KEY, operator_name TEXT NOT NULL, title TEXT NOT NULL, data_gb TEXT NOT NULL, voice_minutes TEXT NOT NULL, validity_days INTEGER NOT NULL, price_bdt REAL NOT NULL, commission_profit_bdt REAL NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS topup_packages (id TEXT PRIMARY KEY, game_name TEXT NOT NULL, diamonds_label TEXT NOT NULL, price_bdt REAL NOT NULL, cashback_bdt REAL NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS recharge_topups (id TEXT PRIMARY KEY, uid TEXT NOT NULL, request_type TEXT NOT NULL, operator_or_game TEXT NOT NULL, target_number_or_game_uid TEXT NOT NULL, amount_bdt REAL NOT NULL, cashback_bdt REAL NOT NULL, status TEXT NOT NULL DEFAULT 'PENDING')`,
      `CREATE TABLE IF NOT EXISTS smm_platforms (id TEXT PRIMARY KEY, name TEXT NOT NULL, instructions TEXT NOT NULL, reward_price_bdt REAL NOT NULL, tutorial_video_url TEXT, credential_fields_json TEXT NOT NULL DEFAULT '["Credential","Password"]', creator_uid TEXT NOT NULL DEFAULT '')`,
      `CREATE TABLE IF NOT EXISTS smm_submissions (id TEXT PRIMARY KEY, platform_id TEXT NOT NULL, platform_name TEXT NOT NULL, creator_uid TEXT NOT NULL DEFAULT '', user_uid TEXT NOT NULL, user_name TEXT NOT NULL, entries_json TEXT NOT NULL DEFAULT '[]', reward_price_bdt REAL NOT NULL, moderator_code TEXT NOT NULL DEFAULT '', status TEXT NOT NULL DEFAULT 'PENDING', created_at_iso TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS support_tickets (id TEXT PRIMARY KEY, uid TEXT NOT NULL, type TEXT NOT NULL, title TEXT NOT NULL, description TEXT NOT NULL, telegram_username TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'OPEN', reply TEXT)`,
      `CREATE TABLE IF NOT EXISTS feedbacks (id TEXT PRIMARY KEY, uid TEXT NOT NULL, stars INTEGER NOT NULL, comment TEXT NOT NULL, created_at_iso TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS teams (id TEXT PRIMARY KEY, name TEXT UNIQUE NOT NULL, leader_uid TEXT NOT NULL, description TEXT NOT NULL DEFAULT '', team_link TEXT NOT NULL DEFAULT '', leader_telegram TEXT NOT NULL DEFAULT '', admin1_telegram TEXT NOT NULL DEFAULT '', admin2_telegram TEXT NOT NULL DEFAULT '', created_at_iso TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS stories (id TEXT PRIMARY KEY, uid TEXT NOT NULL, author_name TEXT NOT NULL, author_photo_url TEXT, media_url TEXT NOT NULL, caption TEXT NOT NULL, created_at_iso TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS e2e_relay (id TEXT PRIMARY KEY, sender_uid TEXT NOT NULL, sender_name TEXT NOT NULL, recipient_uid TEXT NOT NULL, message_type TEXT NOT NULL DEFAULT 'TEXT', ciphertext_base64 TEXT NOT NULL, sender_public_key_base64 TEXT NOT NULL, timestamp_millis INTEGER NOT NULL, delivered INTEGER NOT NULL DEFAULT 0)`,
      `CREATE TABLE IF NOT EXISTS sfu_calls (call_id TEXT PRIMARY KEY, caller_uid TEXT NOT NULL, caller_name TEXT NOT NULL, callee_uid TEXT NOT NULL, callee_name TEXT NOT NULL, is_video INTEGER NOT NULL DEFAULT 0, caller_session_id TEXT NOT NULL, caller_track_name TEXT NOT NULL, callee_session_id TEXT, callee_track_name TEXT, status TEXT NOT NULL DEFAULT 'RINGING', updated_at INTEGER NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS quiz_claims (uid TEXT NOT NULL, date_key TEXT NOT NULL, reward_bdt REAL NOT NULL, last_attempt_ms INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (uid, date_key))`,
      `CREATE TABLE IF NOT EXISTS target_claims (uid TEXT NOT NULL, target_type TEXT NOT NULL, claimed_at_iso TEXT NOT NULL, PRIMARY KEY (uid, target_type))`,
      `CREATE TABLE IF NOT EXISTS typing_submissions (id TEXT PRIMARY KEY, uid TEXT NOT NULL, article_text TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'PENDING', created_at_iso TEXT NOT NULL, created_at_ms INTEGER NOT NULL DEFAULT 0)`,
      `CREATE TABLE IF NOT EXISTS referral_verifications (referred_uid TEXT PRIMARY KEY, referrer_uid TEXT NOT NULL, verified_at_ms INTEGER NOT NULL, day_key TEXT NOT NULL, week_key TEXT NOT NULL, month_key TEXT NOT NULL, year_key TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS feed_posts (id TEXT PRIMARY KEY, author_uid TEXT NOT NULL, author_name TEXT NOT NULL DEFAULT '', title TEXT NOT NULL, body TEXT NOT NULL DEFAULT '', media_type TEXT NOT NULL DEFAULT 'TEXT', media_url TEXT, created_at_iso TEXT NOT NULL, created_at_ms INTEGER NOT NULL DEFAULT 0)`,
      `CREATE TABLE IF NOT EXISTS user_notifications (id TEXT PRIMARY KEY, uid TEXT NOT NULL, title TEXT NOT NULL, body TEXT NOT NULL, kind TEXT NOT NULL DEFAULT 'GENERAL', ref_id TEXT, is_read INTEGER NOT NULL DEFAULT 0, created_at_iso TEXT NOT NULL, created_at_ms INTEGER NOT NULL DEFAULT 0)`,
      `CREATE TABLE IF NOT EXISTS audio_tracks (id TEXT PRIMARY KEY, title TEXT NOT NULL, category TEXT NOT NULL DEFAULT 'BOTH', audio_url TEXT NOT NULL, uploaded_by TEXT NOT NULL DEFAULT '', created_at_iso TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS audit_logs (id TEXT PRIMARY KEY, actor_uid TEXT NOT NULL, actor_role TEXT NOT NULL, action TEXT NOT NULL, target_uid TEXT, reason TEXT NOT NULL, created_at_iso TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS promo_codes (id TEXT PRIMARY KEY, code TEXT UNIQUE NOT NULL, discount_bdt REAL NOT NULL DEFAULT 0.0, promo_type TEXT NOT NULL DEFAULT 'PERMANENT', max_uses INTEGER NOT NULL DEFAULT 0, used_count INTEGER NOT NULL DEFAULT 0, active INTEGER NOT NULL DEFAULT 1, created_at_iso TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS marketplace_categories (id TEXT PRIMARY KEY, target_type TEXT NOT NULL, name TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS smm_email_inventory (id TEXT PRIMARY KEY, platform_id TEXT NOT NULL, email_text TEXT NOT NULL, claimed_by_uid TEXT, claimed_at_iso TEXT)`,
      `CREATE TABLE IF NOT EXISTS publisher_chats (id TEXT PRIMARY KEY, context_id TEXT NOT NULL DEFAULT '', buyer_uid TEXT NOT NULL, publisher_uid TEXT NOT NULL, sender_uid TEXT NOT NULL, sender_name TEXT NOT NULL DEFAULT '', message_type TEXT NOT NULL DEFAULT 'TEXT', content TEXT NOT NULL, voice_duration_sec INTEGER NOT NULL DEFAULT 0, created_at_iso TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS discover_groups (id TEXT PRIMARY KEY, code5 TEXT UNIQUE NOT NULL, name TEXT NOT NULL, description TEXT NOT NULL DEFAULT '', avatar_url TEXT, allowed_plans_json TEXT NOT NULL DEFAULT '["PREMIUM"]', allow_member_messages INTEGER NOT NULL DEFAULT 1, creator_uid TEXT NOT NULL DEFAULT '', active_call_room_id TEXT, active_call_is_video INTEGER NOT NULL DEFAULT 0, created_at_iso TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS discover_group_members (group_id TEXT NOT NULL, uid TEXT NOT NULL, name TEXT NOT NULL DEFAULT '', joined_at_iso TEXT NOT NULL, PRIMARY KEY (group_id, uid))`,
      `CREATE TABLE IF NOT EXISTS discover_group_messages (id TEXT PRIMARY KEY, group_id TEXT NOT NULL, sender_uid TEXT NOT NULL, sender_name TEXT NOT NULL DEFAULT '', sender_plan TEXT NOT NULL DEFAULT 'NONE', message_type TEXT NOT NULL DEFAULT 'TEXT', content TEXT NOT NULL, voice_duration_sec INTEGER NOT NULL DEFAULT 0, created_at_iso TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS discover_group_call_participants (group_id TEXT NOT NULL, uid TEXT NOT NULL, name TEXT NOT NULL DEFAULT '', session_id TEXT NOT NULL DEFAULT 'webrtc', track_name TEXT NOT NULL DEFAULT '', is_video INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL, PRIMARY KEY (group_id, uid))`,
      `CREATE TABLE IF NOT EXISTS discover_group_rtc_signals (id TEXT PRIMARY KEY, group_id TEXT NOT NULL, from_uid TEXT NOT NULL, to_uid TEXT NOT NULL, signal_type TEXT NOT NULL, payload_json TEXT NOT NULL, created_at INTEGER NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS rtc_p2p_calls (call_id TEXT PRIMARY KEY, caller_uid TEXT NOT NULL, caller_name TEXT NOT NULL DEFAULT '', callee_uid TEXT NOT NULL, callee_name TEXT NOT NULL DEFAULT '', is_video INTEGER NOT NULL DEFAULT 0, sdp_offer TEXT, sdp_answer TEXT, caller_ice_json TEXT NOT NULL DEFAULT '[]', callee_ice_json TEXT NOT NULL DEFAULT '[]', status TEXT NOT NULL DEFAULT 'RINGING', updated_at INTEGER NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS app_settings (key TEXT PRIMARY KEY, value_json TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS website_cms (id TEXT PRIMARY KEY, cms_json TEXT NOT NULL DEFAULT '{}', apk_releases_json TEXT NOT NULL DEFAULT '[]', honorable_persons_json TEXT NOT NULL DEFAULT '[]', gallery_posts_json TEXT NOT NULL DEFAULT '[]', updated_at_iso TEXT NOT NULL DEFAULT '')`,
      `INSERT OR IGNORE INTO website_cms (id, cms_json, apk_releases_json, honorable_persons_json, gallery_posts_json, updated_at_iso) VALUES ('main', '{}', '[]', '[]', '[]', '2026-11-30 00:00')`,
      `INSERT OR IGNORE INTO app_settings (key, value_json) VALUES ('company_config', '{"companyName":"","email":"hello.fleearn@yahoo.com","address":"","website":"www.fleearn.site"}')`,
      `INSERT OR IGNORE INTO app_settings (key, value_json) VALUES ('rates_config', '{"sendMoneyFeeBdt":10.0,"jobPostFeeRate":0.10,"teamCreateFeeBdt":1500.0,"productPostFeeBdt":25.0,"typingJobRewardBdt":0.50,"typingJobTitle":"","adViewRewardBdt":0.10,"referralGen1Bdt":100.0,"referralGen2Bdt":30.0,"referralGen3Bdt":20.0,"courseEnabled":true,"p2pEnabled":true,"maintenanceMode":false,"maintenanceTitle":"","adViewLinks":[]}')`,
      `INSERT OR IGNORE INTO app_settings (key, value_json) VALUES ('company_profit', '{"totalCompanyProfitBdt":0.0,"withdrawChargesBdt":0.0,"sendMoneyFeesBdt":0.0,"jobPostFeesBdt":0.0,"teamCreationFeesBdt":0.0,"productPostFeesBdt":0.0,"adRevenueBdt":0.0,"expiredTargetProfitBdt":0.0}')`,
      `INSERT OR IGNORE INTO app_settings (key, value_json) VALUES ('withdraw_banks', '{"bkashEnabled":true,"nagadEnabled":true,"redotpayEnabled":true,"swiftEnabled":true}')`,
      `INSERT OR IGNORE INTO app_settings (key, value_json) VALUES ('app_update_popup', '{"title":"","linkUrl":"","latestVersionCode":0}')`,
      `INSERT OR IGNORE INTO marketplace_categories (id, target_type, name) VALUES ('social', 'JOB', 'Social Tasks')`,
      `INSERT OR IGNORE INTO marketplace_categories (id, target_type, name) VALUES ('app', 'JOB', 'App Testing')`,
      `INSERT OR IGNORE INTO marketplace_categories (id, target_type, name) VALUES ('review', 'JOB', 'Reviews')`,
      `INSERT OR IGNORE INTO marketplace_categories (id, target_type, name) VALUES ('signup', 'JOB', 'Signups')`,
      `INSERT OR IGNORE INTO marketplace_categories (id, target_type, name) VALUES ('prod_elec', 'PRODUCT', 'Electronics')`,
      `INSERT OR IGNORE INTO marketplace_categories (id, target_type, name) VALUES ('prod_fash', 'PRODUCT', 'Fashion')`,
      `INSERT OR IGNORE INTO marketplace_categories (id, target_type, name) VALUES ('prod_gadg', 'PRODUCT', 'Gadgets')`,
      `INSERT OR IGNORE INTO marketplace_categories (id, target_type, name) VALUES ('prod_life', 'PRODUCT', 'Lifestyle')`,
      `CREATE TABLE IF NOT EXISTS kyc_requests (id TEXT PRIMARY KEY, uid TEXT NOT NULL, doc_type TEXT NOT NULL, front_photo_url TEXT NOT NULL, back_photo_url TEXT NOT NULL, selfie_photo_url TEXT NOT NULL, otp_phone TEXT NOT NULL, admin_otp_code TEXT, status TEXT NOT NULL DEFAULT 'PENDING', rejection_reason TEXT, fee_bdt REAL NOT NULL DEFAULT 10.0, fee_tx_ref TEXT, created_at_iso TEXT NOT NULL, updated_at_iso TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS local_payment_banks (id TEXT PRIMARY KEY, name TEXT NOT NULL, provider_key TEXT NOT NULL, account_number TEXT NOT NULL, instructions TEXT NOT NULL DEFAULT '', logo_url TEXT, card_color_hex TEXT NOT NULL DEFAULT '#E2136E', button_color_hex TEXT NOT NULL DEFAULT '#E2136E', active INTEGER NOT NULL DEFAULT 1, sort_order INTEGER NOT NULL DEFAULT 0)`,
      `CREATE TABLE IF NOT EXISTS sms_payment_logs (id TEXT PRIMARY KEY, provider TEXT NOT NULL, sender TEXT NOT NULL, trx_id TEXT UNIQUE NOT NULL, amount_bdt REAL NOT NULL, raw_timestamp_ms INTEGER NOT NULL DEFAULT 0, ingested_by_uid TEXT NOT NULL DEFAULT '', consumed INTEGER NOT NULL DEFAULT 0, matched_uid TEXT, matched_ref TEXT, created_at_iso TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS freelance_gigs (id TEXT PRIMARY KEY, seller_uid TEXT NOT NULL, seller_name TEXT NOT NULL DEFAULT '', title TEXT NOT NULL, description TEXT NOT NULL, category TEXT NOT NULL DEFAULT 'General', price_bdt REAL NOT NULL, delivery_days INTEGER NOT NULL DEFAULT 3, thumbnail_url TEXT, status TEXT NOT NULL DEFAULT 'ACTIVE', created_at_iso TEXT NOT NULL, created_at_ms INTEGER NOT NULL DEFAULT 0)`,
      `CREATE TABLE IF NOT EXISTS freelance_orders (id TEXT PRIMARY KEY, gig_id TEXT NOT NULL, gig_title TEXT NOT NULL, buyer_uid TEXT NOT NULL, buyer_name TEXT NOT NULL DEFAULT '', seller_uid TEXT NOT NULL, seller_name TEXT NOT NULL DEFAULT '', requirements_note TEXT NOT NULL DEFAULT '', delivery_note TEXT NOT NULL DEFAULT '', escrow_amount_bdt REAL NOT NULL, status TEXT NOT NULL DEFAULT 'ACTIVE', created_at_iso TEXT NOT NULL, updated_at_iso TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS courses (id TEXT PRIMARY KEY, creator_uid TEXT NOT NULL, creator_name TEXT NOT NULL DEFAULT '', title TEXT NOT NULL, description TEXT NOT NULL, video_url TEXT NOT NULL, thumbnail_url TEXT, creator_price_bdt REAL NOT NULL, buyer_price_bdt REAL NOT NULL, status TEXT NOT NULL DEFAULT 'ACTIVE', created_at_iso TEXT NOT NULL, created_at_ms INTEGER NOT NULL DEFAULT 0)`,
      `CREATE TABLE IF NOT EXISTS course_purchases (id TEXT PRIMARY KEY, course_id TEXT NOT NULL, buyer_uid TEXT NOT NULL, creator_uid TEXT NOT NULL, creator_payout_bdt REAL NOT NULL, platform_fee_bdt REAL NOT NULL, paid_total_bdt REAL NOT NULL, created_at_iso TEXT NOT NULL, UNIQUE (course_id, buyer_uid))`,
      `CREATE TABLE IF NOT EXISTS daily_quizzes (date_key TEXT PRIMARY KEY, questions_json TEXT NOT NULL DEFAULT '[]', reward_bdt REAL NOT NULL DEFAULT 4.0, updated_by_uid TEXT NOT NULL DEFAULT '', updated_at_iso TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS user_ad_windows (uid TEXT PRIMARY KEY, cycle_start_ms INTEGER NOT NULL DEFAULT 0, completed_count INTEGER NOT NULL DEFAULT 0, last_link_start_ms INTEGER NOT NULL DEFAULT 0, cooldown_until_ms INTEGER NOT NULL DEFAULT 0)`,
      `CREATE TABLE IF NOT EXISTS drive_operators (id TEXT PRIMARY KEY, name TEXT UNIQUE NOT NULL, active INTEGER NOT NULL DEFAULT 1)`,
      `CREATE TABLE IF NOT EXISTS topup_games (id TEXT PRIMARY KEY, name TEXT UNIQUE NOT NULL, unit_label TEXT NOT NULL DEFAULT 'Diamonds', active INTEGER NOT NULL DEFAULT 1)`,
      `CREATE TABLE IF NOT EXISTS uid_migrations (id TEXT PRIMARY KEY, old_uid TEXT NOT NULL, new_uid TEXT NOT NULL, fee_bdt REAL NOT NULL DEFAULT 0.0, payment_ref TEXT, created_at_iso TEXT NOT NULL)`,
      `INSERT OR IGNORE INTO drive_operators (id, name, active) VALUES ('op_gp', 'Grameenphone', 1)`,
      `INSERT OR IGNORE INTO drive_operators (id, name, active) VALUES ('op_robi', 'Robi', 1)`,
      `INSERT OR IGNORE INTO drive_operators (id, name, active) VALUES ('op_bl', 'Banglalink', 1)`,
      `INSERT OR IGNORE INTO drive_operators (id, name, active) VALUES ('op_airtel', 'Airtel', 1)`,
      `INSERT OR IGNORE INTO drive_operators (id, name, active) VALUES ('op_teletalk', 'Teletalk', 1)`,
      `INSERT OR IGNORE INTO topup_games (id, name, unit_label, active) VALUES ('game_ff', 'Free Fire', 'Diamonds', 1)`,
      `INSERT OR IGNORE INTO topup_games (id, name, unit_label, active) VALUES ('game_pubg', 'PUBG Mobile', 'UC', 1)`,
      `INSERT OR IGNORE INTO topup_games (id, name, unit_label, active) VALUES ('game_bs', 'Bloodstrike', 'Gold', 1)`,
      `INSERT OR IGNORE INTO local_payment_banks (id, name, provider_key, account_number, instructions, logo_url, card_color_hex, button_color_hex, active, sort_order) VALUES ('lp_bkash', 'bKash Personal', 'BKASH', '01700000000', 'Send Money to this bKash number, then enter your TrxID below.', NULL, '#E2136E', '#E2136E', 1, 1)`,
      `INSERT OR IGNORE INTO local_payment_banks (id, name, provider_key, account_number, instructions, logo_url, card_color_hex, button_color_hex, active, sort_order) VALUES ('lp_nagad', 'Nagad Personal', 'NAGAD', '01800000000', 'Send Money to this Nagad number, then enter your TrxID below.', NULL, '#F7941D', '#EC1C24', 1, 2)`,
      `INSERT OR IGNORE INTO local_payment_banks (id, name, provider_key, account_number, instructions, logo_url, card_color_hex, button_color_hex, active, sort_order) VALUES ('lp_rocket', 'Rocket Personal', 'ROCKET', '017000000009', 'Send Money to this Rocket number, then enter your TrxID below.', NULL, '#8C3494', '#8C3494', 1, 3)`,
      `INSERT OR IGNORE INTO local_payment_banks (id, name, provider_key, account_number, instructions, logo_url, card_color_hex, button_color_hex, active, sort_order) VALUES ('lp_upay', 'Upay Personal', 'UPAY', '01900000000', 'Send Money to this Upay number, then enter your TrxID below.', NULL, '#0072BC', '#FDB813', 1, 4)`,
      `INSERT OR IGNORE INTO local_payment_banks (id, name, provider_key, account_number, instructions, logo_url, card_color_hex, button_color_hex, active, sort_order) VALUES ('lp_cellfin', 'Cellfin / Islami Bank', 'CELLFIN', '2050000000000', 'Transfer via Cellfin or Islami Bank, then enter your TrxID below.', NULL, '#008C45', '#008C45', 1, 5)`,
      `CREATE TABLE IF NOT EXISTS roasting_submissions (id TEXT PRIMARY KEY, campaign_id TEXT NOT NULL DEFAULT 'rc_default', uid TEXT NOT NULL, comment_text TEXT NOT NULL, reward_bdt REAL NOT NULL DEFAULT 1.0, status TEXT NOT NULL DEFAULT 'PENDING', date_key TEXT NOT NULL DEFAULT '', created_at_iso TEXT NOT NULL, created_at_ms INTEGER NOT NULL DEFAULT 0)`,
      `CREATE INDEX IF NOT EXISTS idx_roasting_uid_time ON roasting_submissions (uid, created_at_ms DESC)`,
      `INSERT OR IGNORE INTO app_settings (key, value_json) VALUES ('roasting_campaign', '{"campaignId":"rc_default","title":"Daily Roasting Campaign","promptText":"Share your honest review or creative roast on today\\u0027s featured photo!","imageUrl":"","active":true,"rewardBdt":1.0,"updatedAtIso":"2026-12-21 00:00"}')`
    ];

    await env.DB.batch(createStatements.map(sql => env.DB.prepare(sql)));
    await ensureUsersTableColumns(env);
    await ensureWinterlands2026Migrations(env);
    schemaInitialized = true;
  } catch (_e) {}
}

async function handleBootstrapStatus(env) {
  const hasDbBinding = Boolean(env.DB);
  const hasR2Binding = Boolean(env.FLEEARN_MEDIA);
  let d1Ready = false;
  let d1SchemaMissing = false;
  let superAdminClaimed = Boolean(env.SUPER_ADMIN_INITIAL_PIN);
  let maintenanceMode = false;
  let maintenanceTitle = "";
  let appUpdatePopup = { title: "", linkUrl: "", latestVersionCode: 0 };

  if (hasDbBinding) {
    try {
      const row = await env.DB.prepare("SELECT uid FROM users WHERE uid = ?").bind("2506602591").first();
      d1Ready = true;
      if (row) superAdminClaimed = true;
      const rates = await getSettingJson(env, "rates_config", {});
      maintenanceMode = Boolean(rates && rates.maintenanceMode);
      maintenanceTitle = String((rates && rates.maintenanceTitle) || "");
      appUpdatePopup = await getSettingJson(env, "app_update_popup", appUpdatePopup);
    } catch (_err) {
      d1SchemaMissing = true;
    }
  }

  return json({
    success: true,
    data: {
      workerDeployed: true,
      d1Ready,
      d1SchemaMissing,
      r2Ready: hasR2Binding,
      superAdminClaimed,
      maintenanceMode,
      maintenanceTitle,
      appUpdatePopup
    }
  });
}

async function handleBootstrapSuperAdmin(request, env) {
  if (!env.DB) {
    return json({ success: false, message: "D1 database binding (DB) is missing in Cloudflare Worker settings" }, 503);
  }
  if (env.SUPER_ADMIN_INITIAL_PIN) {
    return json({ success: false, message: "Super Admin PIN is managed via Worker secret" }, 409);
  }

  const b = await readJson(request);
  const pin = String(b.pin || "").trim();
  if (!/^\d{6}$/.test(pin)) {
    return json({ success: false, message: "Please enter a valid 6-digit numeric PIN" }, 400);
  }

  const existing = await env.DB.prepare("SELECT uid FROM users WHERE uid = ?").bind("2506602591").first();
  if (existing) {
    return json({ success: false, message: "Primary Super Admin (2506602591) is already claimed" }, 409);
  }

  const salt = crypto.randomUUID();
  const hash = await hashPin(pin, salt);
  const pinEnc = await encryptPin(pin, env);
  const totpSecret = generateBase32Secret();
  const name = String(b.name || "").trim() || "Primary Super Admin";
  const email = String(b.email || "").trim() || "hello.fleearn@yahoo.com";
  const mobile = String(b.mobile || "").trim() || "01800000001";

  const insertRes = await env.DB.prepare(`
    INSERT OR IGNORE INTO users (uid, serial_number, role, name, mobile, address, email, gender, age, country,
      active_plan, has_blue_verify_badge, account_status, balance_bdt, pin_salt, pin_hash, pin_enc,
      mfa_enabled, totp_secret, totp_linked, granted_permissions_json, created_at_iso)
    VALUES (?, 1, 'SUPER_ADMIN', ?, ?, 'Chittagong, Bangladesh', ?, 'Male', 28, 'Bangladesh',
      'PREMIUM', 1, 'ACTIVE', 0.0, ?, ?, ?, 1, ?, 0, ?, ?)
  `).bind("2506602591", name, mobile, email, salt, hash, pinEnc, totpSecret, JSON.stringify(ALL_ADMIN_FUNCTIONS), nowIso()).run();

  if (!insertRes?.meta?.changes) {
    return json({ success: false, message: "Primary Super Admin (2506602591) is already claimed" }, 409);
  }

  return json({
    success: true,
    message: "Primary Super Admin created. Link Google Authenticator to continue.",
    data: {
      uid: "2506602591",
      roleLabel: "SUPER_ADMIN",
      secretBase32: totpSecret,
      otpAuthUri: `otpauth://totp/Fleearn:${encodeURIComponent("2506602591")}?secret=${totpSecret}&issuer=Fleearn`,
      isAlreadyLinked: false
    }
  });
}

async function handleLogin(request, env) {
  const b = await readJson(request);
  const identifier = String(b.uid || b.identifier || "").trim();
  const { pin, mfaCode } = b;
  if (!identifier || !pin) return json({ success: false, message: "UID, Email, or Mobile and PIN are required" }, 400);

  let user = await env.DB.prepare(
    "SELECT * FROM users WHERE uid = ? OR mobile = ? OR (TRIM(email) != '' AND LOWER(email) = LOWER(?)) LIMIT 1"
  ).bind(identifier, identifier, identifier).first();

  if (!user && identifier === "2506602591" && pin.length === 6) {
    const salt = crypto.randomUUID();
    const hash = await hashPin(pin, salt);
    const pinEnc = await encryptPin(pin, env);
    const totpSecret = generateBase32Secret();
    try {
      await ensureUsersTableColumns(env);
      await env.DB.prepare(`
        INSERT OR IGNORE INTO users (uid, serial_number, role, name, mobile, address, email, gender, age, country,
          active_plan, has_blue_verify_badge, account_status, balance_bdt, pin_salt, pin_hash, pin_enc,
          mfa_enabled, totp_secret, totp_linked, granted_permissions_json, created_at_iso)
        VALUES (?, 1, 'SUPER_ADMIN', 'Primary Super Admin', '01800000001', 'Chittagong, Bangladesh',
          'hello.fleearn@yahoo.com', 'Male', 28, 'Bangladesh', 'PREMIUM', 1, 'ACTIVE', 0.0, ?, ?, ?, 0, ?, 0, ?, ?)
      `).bind("2506602591", salt, hash, pinEnc, totpSecret, JSON.stringify(ALL_ADMIN_FUNCTIONS), nowIso()).run();
      user = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind("2506602591").first();
    } catch (_e) {}
  }

  if (!user) return json({ success: false, message: "Invalid credentials or PIN" }, 401);
  const statusUpper = normalizeEnum(user.account_status, ["ACTIVE", "DEACTIVATED", "SUSPENDED", "BANNED"], "ACTIVE");
  if (statusUpper === "BANNED") return json({ success: false, message: "Account is banned" }, 403);
  if (statusUpper === "SUSPENDED") return json({ success: false, message: "Account is suspended" }, 403);

  const ok = await verifyPin(pin, user.pin_salt, user.pin_hash);
  if (!ok) return json({ success: false, message: "Invalid credentials or PIN" }, 401);

  const roleUpper = normalizeEnum(user.role, ["USER", "PUBLISHER", "MODERATOR", "ADMIN", "SUPER_ADMIN"], "USER");
  if (["MODERATOR", "ADMIN", "SUPER_ADMIN"].includes(roleUpper)) {
    if (safeBool(user.mfa_enabled) && !safeBool(user.totp_linked)) {
      return json({ success: false, message: "TOTP_SETUP_REQUIRED" }, 403);
    }
    if (safeBool(user.totp_linked) || safeBool(user.mfa_enabled)) {
      if (!mfaCode || !(await verifyTotp(user.totp_secret, mfaCode))) {
        return json({ success: false, message: "Valid 6-digit Google Authenticator code required" }, 401);
      }
    }
  } else if (safeBool(user.mfa_enabled)) {
    if (!mfaCode || !(await verifyTotp(user.totp_secret, mfaCode))) {
      return json({ success: false, message: "Valid 6-digit 2FA code required" }, 401);
    }
  }

  if (!["MODERATOR", "ADMIN", "SUPER_ADMIN"].includes(roleUpper)) {
    const rates = await getSettingJson(env, "rates_config", {});
    if (rates && rates.maintenanceMode) {
      const mTitle = String(rates.maintenanceTitle || "").trim() || "App is currently in maintenance mode";
      return json({ success: false, message: `MAINTENANCE_MODE:${mTitle}` }, 503);
    }
  }

  const hasValidCoords = hasValidLocationCoords(b.latitude, b.longitude);
  if (roleUpper === "PUBLISHER" && !hasValidCoords) {
    return json({
      success: false,
      message: "PUBLISHER_LOCATION_REQUIRED:Location permission and GPS are mandatory to sign in as a Publisher."
    }, 400);
  }
  if (roleUpper === "USER" && !safeBool(user.first_login_location_done) && !hasValidCoords) {
    return json({
      success: false,
      message: "USER_FIRST_LOGIN_LOCATION_REQUIRED:Please allow location access once for your first login verification."
    }, 400);
  }

  if (hasValidCoords) {
    await saveUserLocationPoint(env, user.uid, Number(b.latitude), Number(b.longitude), b.locationAddress || b.address || "", "LOGIN");
    if (!safeBool(user.first_login_location_done)) {
      await env.DB.prepare("UPDATE users SET first_login_location_done = 1 WHERE uid = ?").bind(user.uid).run();
    }
    user = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(user.uid).first() || user;
  }

  user = await enforcePlanLifecycle(env, user);
  const token = await createSessionToken(user.uid, env);
  return json({ success: true, message: `Welcome back, ${user.name || "Member"}`, data: { token, profile: mapUser(user) } });
}

async function ensureUsersTableColumns(env) {
  const stmts = [
    "ALTER TABLE users ADD COLUMN profile_photo_url TEXT",
    "ALTER TABLE users ADD COLUMN father_name TEXT DEFAULT ''",
    "ALTER TABLE users ADD COLUMN nid_or_birth_reg TEXT",
    "ALTER TABLE users ADD COLUMN referral_code_used TEXT",
    "ALTER TABLE users ADD COLUMN team_name TEXT",
    "ALTER TABLE users ADD COLUMN organization_name TEXT",
    "ALTER TABLE users ADD COLUMN organization_email_or_web TEXT",
    "ALTER TABLE users ADD COLUMN organization_photo_url TEXT",
    "ALTER TABLE users ADD COLUMN granted_permissions_json TEXT NOT NULL DEFAULT '[]'",
    "ALTER TABLE users ADD COLUMN account_status TEXT NOT NULL DEFAULT 'ACTIVE'",
    "ALTER TABLE users ADD COLUMN active_plan TEXT NOT NULL DEFAULT 'NONE'",
    "ALTER TABLE users ADD COLUMN mfa_enabled INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE users ADD COLUMN totp_secret TEXT",
    "ALTER TABLE users ADD COLUMN totp_linked INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE users ADD COLUMN e2e_public_key TEXT",
    "ALTER TABLE users ADD COLUMN plan_purchased_at_ms INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE users ADD COLUMN plan_expires_at_ms INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE users ADD COLUMN plan_expired INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE users ADD COLUMN pending_balance_bdt REAL NOT NULL DEFAULT 0.0",
    "ALTER TABLE users ADD COLUMN pin_enc TEXT",
    "ALTER TABLE users ADD COLUMN caller_tune_url TEXT",
    "ALTER TABLE users ADD COLUMN plan_activated_verified INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE users ADD COLUMN latitude REAL",
    "ALTER TABLE users ADD COLUMN longitude REAL",
    "ALTER TABLE users ADD COLUMN location_address TEXT",
    "ALTER TABLE users ADD COLUMN location_updated_at_iso TEXT",
    "ALTER TABLE users ADD COLUMN locked_escrow_bdt REAL NOT NULL DEFAULT 0.0",
    "ALTER TABLE users ADD COLUMN kyc_status TEXT NOT NULL DEFAULT 'NONE'",
    "ALTER TABLE users ADD COLUMN first_login_location_done INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE users ADD COLUMN last_streak_claim_day TEXT",
    "ALTER TABLE users ADD COLUMN streak_count INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE users ADD COLUMN streak_forfeited_days INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE users ADD COLUMN biometric_login_count INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE smm_platforms ADD COLUMN logo_url TEXT",
    "ALTER TABLE smm_platforms ADD COLUMN daily_limit_per_user INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE withdrawals ADD COLUMN bank_details_json TEXT",
    "ALTER TABLE pending_deposits ADD COLUMN nagorik_txn_id TEXT",
    "ALTER TABLE ad_banners ADD COLUMN target_url TEXT",
    "ALTER TABLE ad_banners ADD COLUMN view_count INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE ad_banners ADD COLUMN duration_hours INTEGER NOT NULL DEFAULT 720",
    "ALTER TABLE ad_banners ADD COLUMN created_at_ms INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE micro_jobs ADD COLUMN region_type TEXT NOT NULL DEFAULT 'LOCAL'",
    "ALTER TABLE micro_jobs ADD COLUMN proof_fields_json TEXT NOT NULL DEFAULT '[]'",
    "ALTER TABLE micro_jobs ADD COLUMN created_at_ms INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE job_submissions ADD COLUMN proof_entries_json TEXT NOT NULL DEFAULT '[]'",
    "ALTER TABLE job_submissions ADD COLUMN created_at_ms INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE resell_products ADD COLUMN variants_json TEXT NOT NULL DEFAULT '[]'",
    "ALTER TABLE resell_products ADD COLUMN region_type TEXT NOT NULL DEFAULT 'LOCAL'",
    "ALTER TABLE resell_products ADD COLUMN created_at_ms INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE resell_orders ADD COLUMN publisher_uid TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE resell_orders ADD COLUMN admin_price_bdt REAL NOT NULL DEFAULT 0",
    "ALTER TABLE resell_orders ADD COLUMN customer_village TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE resell_orders ADD COLUMN customer_upazila TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE resell_orders ADD COLUMN customer_district TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE resell_orders ADD COLUMN customer_division TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE resell_orders ADD COLUMN customer_country TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE resell_orders ADD COLUMN customer_gender TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE resell_orders ADD COLUMN selected_variants_json TEXT NOT NULL DEFAULT '[]'",
    "ALTER TABLE resell_orders ADD COLUMN held_released INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE resell_orders ADD COLUMN created_at_ms INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE teams ADD COLUMN description TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE teams ADD COLUMN team_link TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE teams ADD COLUMN leader_telegram TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE teams ADD COLUMN admin1_telegram TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE teams ADD COLUMN admin2_telegram TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE quiz_claims ADD COLUMN last_attempt_ms INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE typing_submissions ADD COLUMN created_at_ms INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE smm_platforms ADD COLUMN total_slots INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE smm_platforms ADD COLUMN remaining_slots INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE smm_platforms ADD COLUMN escrow_held INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE smm_submissions ADD COLUMN moderator_code TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE sessions ADD COLUMN revoked INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE sessions ADD COLUMN expires_at INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE sessions ADD COLUMN created_at INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE website_cms ADD COLUMN cms_json TEXT NOT NULL DEFAULT '{}'",
    "ALTER TABLE website_cms ADD COLUMN apk_releases_json TEXT NOT NULL DEFAULT '[]'",
    "ALTER TABLE website_cms ADD COLUMN honorable_persons_json TEXT NOT NULL DEFAULT '[]'",
    "ALTER TABLE website_cms ADD COLUMN gallery_posts_json TEXT NOT NULL DEFAULT '[]'",
    "ALTER TABLE website_cms ADD COLUMN updated_at_iso TEXT NOT NULL DEFAULT ''",
    "ALTER TABLE transactions ADD COLUMN created_at_ms INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE transactions ADD COLUMN ref_id TEXT",
    "ALTER TABLE promo_codes ADD COLUMN promo_type TEXT NOT NULL DEFAULT 'PERMANENT'",
    "ALTER TABLE promo_codes ADD COLUMN max_uses INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE promo_codes ADD COLUMN used_count INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE roasting_submissions ADD COLUMN campaign_id TEXT NOT NULL DEFAULT 'rc_default'",
    "ALTER TABLE roasting_submissions ADD COLUMN date_key TEXT NOT NULL DEFAULT ''",
    "UPDATE users SET account_status = UPPER(account_status) WHERE account_status IS NOT NULL AND account_status != UPPER(account_status)",
    "UPDATE users SET role = UPPER(role) WHERE role IS NOT NULL AND role != UPPER(role)",
    "UPDATE users SET active_plan = UPPER(active_plan) WHERE active_plan IS NOT NULL AND active_plan != UPPER(active_plan)",
    "UPDATE users SET granted_permissions_json = '[]' WHERE granted_permissions_json IS NULL OR TRIM(granted_permissions_json) = '' OR granted_permissions_json = 'null'"
  ];
  for (const sql of stmts) {
    try { await env.DB.prepare(sql).run(); } catch (_) {}
  }
}

async function ensureWinterlands2026Migrations(env) {
  try {
    const flag = await safeFirst(env, "SELECT value_json FROM app_settings WHERE key = 'winterlands_2026_profit_reset_done'");
    if (!flag) {
      const resetProfit = {
        totalCompanyProfitBdt: 1500.0,
        withdrawChargesBdt: 0.0,
        sendMoneyFeesBdt: 0.0,
        jobPostFeesBdt: 0.0,
        teamCreationFeesBdt: 0.0,
        productPostFeesBdt: 0.0,
        adRevenueBdt: 0.0,
        expiredTargetProfitBdt: 0.0,
        courseFeesBdt: 0.0,
        kycFeesBdt: 0.0,
        customUidFeesBdt: 0.0,
        localPaymentFeesBdt: 0.0,
        forfeitedStreakProfitBdt: 0.0
      };
      await env.DB.batch([
        env.DB.prepare("INSERT OR REPLACE INTO app_settings (key, value_json) VALUES ('company_profit', ?)").bind(JSON.stringify(resetProfit)),
        env.DB.prepare("INSERT OR REPLACE INTO app_settings (key, value_json) VALUES ('winterlands_2026_profit_reset_done', 'true')")
      ]);
    }
    const v2Flag = await safeFirst(env, "SELECT value_json FROM app_settings WHERE key = 'winterlands_2026_v2_renew200_done'");
    const rates = await getSettingJson(env, "rates_config", {});
    let ratesChanged = false;
    const defaults = {
      typingJobRewardBdt: 1.50,
      typingDailyLimit: 2,
      basicRefGen1: 80.0, basicRefGen2: 30.0, basicRefGen3: 20.0, basicRefGen4: 10.0, basicRefGen5: 5.0,
      standardRefGen1: 120.0, standardRefGen2: 50.0, standardRefGen3: 30.0, standardRefGen4: 20.0, standardRefGen5: 10.0,
      premiumRefGen1: 200.0, premiumRefGen2: 100.0, premiumRefGen3: 50.0, premiumRefGen4: 30.0, premiumRefGen5: 15.0,
      quizRewardBasicBdt: 2.0,
      quizRewardStandardBdt: 4.0,
      quizRewardPremiumBdt: 6.0,
      localPaymentFlatFeeBdt: 5.0,
      kycFeeBdt: 10.0,
      customUidFeeBdt: 150.0,
      premiumRenewPriceBdt: 200.0,
      instantAiSupportUrl: "https://www.fleearn.site/support"
    };
    if (!v2Flag) {
      rates.typingJobRewardBdt = 1.50;
      rates.typingDailyLimit = 2;
      rates.premiumRenewPriceBdt = 200.0;
      rates.adViewRewardBdt = 0.15;
      ratesChanged = true;
      await env.DB.prepare("INSERT OR REPLACE INTO app_settings (key, value_json) VALUES ('winterlands_2026_v2_renew200_done', 'true')").run();
    }
    for (const [k, v] of Object.entries(defaults)) {
      if (rates[k] === undefined || rates[k] === null) {
        rates[k] = v;
        ratesChanged = true;
      }
    }
    if (ratesChanged) {
      await env.DB.prepare("INSERT OR REPLACE INTO app_settings (key, value_json) VALUES ('rates_config', ?)").bind(JSON.stringify(rates)).run();
    }
    const wb = await getSettingJson(env, "withdraw_banks", {});
    const wbDefaults = { bkashEnabled: true, nagadEnabled: true, upayEnabled: true, redotpayEnabled: true, binanceEnabled: true, wiseEnabled: true, payoneerEnabled: true, visaCardEnabled: true, swiftEnabled: true };
    let wbChanged = false;
    for (const [k, v] of Object.entries(wbDefaults)) {
      if (wb[k] === undefined) { wb[k] = v; wbChanged = true; }
    }
    if (wbChanged) {
      await env.DB.prepare("INSERT OR REPLACE INTO app_settings (key, value_json) VALUES ('withdraw_banks', ?)").bind(JSON.stringify(wb)).run();
    }
  } catch (_) {}
}

async function enforcePlanLifecycle(env, user) {
  if (!user || !user.uid) return user;
  const plan = normalizeEnum(user.active_plan, ["NONE", "BASIC", "STANDARD", "PREMIUM"], "NONE");
  const expiresMs = safeInt(user.plan_expires_at_ms, 0);
  if (plan === "NONE" || expiresMs <= 0) return user;

  const now = Date.now();
  const dayMs = 86400000;
  const graceCancelMs = expiresMs + 30 * dayMs;

  if (now >= graceCancelMs) {
    await env.DB.prepare(`
      UPDATE users SET active_plan = 'NONE', plan_days_remaining = 0, plan_purchased_at_ms = 0,
        plan_expires_at_ms = 0, plan_expired = 0 WHERE uid = ?
    `).bind(user.uid).run();
    return await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(user.uid).first() || user;
  }

  if (now >= expiresMs) {
    if (!safeBool(user.plan_expired) || safeInt(user.plan_days_remaining, 0) !== 0) {
      await env.DB.prepare("UPDATE users SET plan_days_remaining = 0, plan_expired = 1 WHERE uid = ?").bind(user.uid).run();
      return await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(user.uid).first() || user;
    }
    return user;
  }

  const daysLeft = Math.max(1, Math.ceil((expiresMs - now) / dayMs));
  if (safeInt(user.plan_days_remaining, 0) !== daysLeft || safeBool(user.plan_expired)) {
    await env.DB.prepare("UPDATE users SET plan_days_remaining = ?, plan_expired = 0 WHERE uid = ?").bind(daysLeft, user.uid).run();
    return await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(user.uid).first() || user;
  }
  return user;
}

async function handleRegisterUser(request, env) {
  const b = await readJson(request);
  const cleanEmail = String(b.email || "").trim().toLowerCase();
  const cleanMobile = String(b.mobile || "").trim();
  if (!b.name || !cleanMobile || !b.pin || b.pin.length !== 6) {
    return json({ success: false, message: "Name, mobile, and 6-digit PIN are required" }, 400);
  }
  await ensureUsersTableColumns(env);
  const uid = generateUid(1, cleanMobile);

  const existingMob = await env.DB.prepare("SELECT uid FROM users WHERE uid = ? OR mobile = ?").bind(uid, cleanMobile).first();
  if (existingMob) {
    return json({ success: false, message: "An account with this mobile number already exists. Please sign in." }, 400);
  }
  if (cleanEmail) {
    const existingEmail = await env.DB.prepare("SELECT uid FROM users WHERE LOWER(email) = ?").bind(cleanEmail).first();
    if (existingEmail) {
      return json({ success: false, message: "An account with this email address already exists. Please sign in." }, 400);
    }
  }

  const seq = await nextSerial(env);
  const salt = crypto.randomUUID();
  const hash = await hashPin(b.pin, salt);
  const pinEnc = await encryptPin(b.pin, env);
  const cleanRef = b.referralCode && String(b.referralCode).trim() !== uid ? String(b.referralCode).trim() : null;
  await env.DB.prepare(`
    INSERT INTO users (uid, serial_number, role, name, father_name, profile_photo_url, mobile, address,
      email, gender, age, country, nid_or_birth_reg, referral_code_used, team_name,
      active_plan, account_status, granted_permissions_json,
      pin_salt, pin_hash, pin_enc, mfa_enabled, totp_secret, totp_linked, first_login_location_done, created_at_iso)
    VALUES (?, ?, 'USER', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'NONE', 'ACTIVE', '[]', ?, ?, ?, ?, ?, ?, 0, ?)
  `).bind(
    uid, seq, b.name, "", b.profilePhotoUrl || null, cleanMobile, b.address || "",
    cleanEmail, b.gender || "Other", safeInt(b.age, 18), b.country || "Bangladesh",
    b.nidOrBirthReg || null, cleanRef, b.teamName || null,
    salt, hash, pinEnc, b.mfaEnabled ? 1 : 0, b.mfaSecretBase32 || null, b.mfaEnabled ? 1 : 0, nowIso()
  ).run();
  return json({ success: true, data: { uid, serialNumber: seq } });
}

async function handleRegisterPublisher(request, env) {
  const b = await readJson(request);
  const cleanEmail = String(b.email || "").trim().toLowerCase();
  const cleanMobile = String(b.mobile || "").trim();
  if (!b.name || !cleanMobile || !b.pin || b.pin.length !== 6) {
    return json({ success: false, message: "Name, mobile, and 6-digit PIN are required" }, 400);
  }
  if (!hasValidLocationCoords(b.latitude, b.longitude)) {
    return json({
      success: false,
      message: "PUBLISHER_LOCATION_REQUIRED:Location permission and GPS are mandatory to register a Publisher account."
    }, 400);
  }
  await ensureUsersTableColumns(env);
  const uid = generateUid(1, cleanMobile);

  const existing = await env.DB.prepare("SELECT uid FROM users WHERE uid = ? OR mobile = ?").bind(uid, cleanMobile).first();
  if (existing) {
    return json({ success: false, message: "An account with this mobile number already exists. Please sign in." }, 400);
  }
  if (cleanEmail) {
    const existingEmail = await env.DB.prepare("SELECT uid FROM users WHERE LOWER(email) = ?").bind(cleanEmail).first();
    if (existingEmail) {
      return json({ success: false, message: "An account with this email address already exists. Please sign in." }, 400);
    }
  }

  const seq = await nextSerial(env);
  const salt = crypto.randomUUID();
  const hash = await hashPin(b.pin, salt);
  const pinEnc = await encryptPin(b.pin, env);
  await env.DB.prepare(`
    INSERT INTO users (uid, serial_number, role, name, profile_photo_url, mobile, address, email,
      gender, age, country, nid_or_birth_reg, organization_name, organization_email_or_web, organization_photo_url,
      active_plan, account_status, granted_permissions_json,
      pin_salt, pin_hash, pin_enc, mfa_enabled, totp_secret, totp_linked, first_login_location_done, created_at_iso)
    VALUES (?, ?, 'PUBLISHER', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'NONE', 'ACTIVE', '[]', ?, ?, ?, ?, ?, ?, 1, ?)
  `).bind(
    uid, seq, b.name, b.profilePhotoUrl || null, cleanMobile, b.address || "", cleanEmail,
    b.gender || "Other", safeInt(b.age, 18), b.country || "Bangladesh", b.nidOrBirthReg || null,
    b.organizationName || "", b.organizationEmailOrWeb || "", b.organizationPhotoUrl || null,
    salt, hash, pinEnc, b.mfaEnabled ? 1 : 0, b.mfaSecretBase32 || null, b.mfaEnabled ? 1 : 0, nowIso()
  ).run();
  await saveUserLocationPoint(env, uid, Number(b.latitude), Number(b.longitude), b.locationAddress || "", "SIGNUP");
  return json({ success: true, data: { uid, serialNumber: seq } });
}

async function handleResetPin(request, env) {
  const b = await readJson(request);
  if (!b.uid || !b.newPin || b.newPin.length !== 6) {
    return json({ success: false, message: "UID and valid 6-digit PIN required" }, 400);
  }
  const user = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(b.uid).first();
  if (!user) return json({ success: false, message: "Account not found" }, 404);

  const contact = (b.contactVerification || "").trim().toLowerCase();
  const matchesContact = contact && (
    contact === (user.mobile || "").trim().toLowerCase() ||
    contact === (user.email || "").trim().toLowerCase()
  );
  if (!matchesContact) return json({ success: false, message: "Registered mobile or email does not match" }, 403);

  if (user.mfa_enabled && user.totp_secret && !(await verifyTotp(user.totp_secret, b.mfaCode || ""))) {
    return json({ success: false, message: "Invalid Google Authenticator code" }, 403);
  }
  const salt = crypto.randomUUID();
  const hash = await hashPin(b.newPin, salt);
  const pinEnc = await encryptPin(b.newPin, env);
  await env.DB.prepare("UPDATE users SET pin_salt = ?, pin_hash = ?, pin_enc = ? WHERE uid = ?").bind(salt, hash, pinEnc, user.uid).run();
  return json({ success: true, message: "PIN reset successful" });
}

async function handleGetTotpSetup(url, env) {
  const uid = url.searchParams.get("uid") || "";
  const user = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(uid).first();
  if (!user) return json({ success: false, message: "Account not found" }, 404);
  const secret = user.totp_secret || generateBase32Secret();
  if (!user.totp_secret) {
    await env.DB.prepare("UPDATE users SET totp_secret = ? WHERE uid = ?").bind(secret, uid).run();
  }
  return json({
    success: true,
    data: {
      uid: user.uid,
      roleLabel: user.role,
      secretBase32: secret,
      otpAuthUri: `otpauth://totp/Fleearn:${encodeURIComponent(user.uid)}?secret=${secret}&issuer=Fleearn`,
      isAlreadyLinked: Boolean(user.totp_linked)
    }
  });
}

async function handleVerifyTotpSetup(request, env) {
  const { uid, pin, code } = await readJson(request);
  const user = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(uid).first();
  if (!user || !(await verifyPin(pin, user.pin_salt, user.pin_hash))) {
    return json({ success: false, message: "Invalid credentials" }, 401);
  }
  if (!(await verifyTotp(user.totp_secret, code))) {
    return json({ success: false, message: "Invalid TOTP code" }, 401);
  }
  await env.DB.prepare("UPDATE users SET mfa_enabled = 1, totp_linked = 1 WHERE uid = ?").bind(uid).run();
  const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(uid).first();
  const token = await createSessionToken(uid, env);
  return json({ success: true, data: { token, profile: mapUser(updated) } });
}

async function handleToggleUserTotp(actor, request, env) {
  const { secretBase32, code, enable } = await readJson(request);
  if (enable) {
    if (!secretBase32 || !(await verifyTotp(secretBase32, code || ""))) {
      return json({ success: false, message: "Invalid 6-digit authenticator code" }, 400);
    }
    await env.DB.prepare("UPDATE users SET mfa_enabled = 1, totp_linked = 1, totp_secret = ? WHERE uid = ?")
      .bind(secretBase32, actor.uid).run();
  } else {
    await env.DB.prepare("UPDATE users SET mfa_enabled = 0, totp_linked = 0 WHERE uid = ?").bind(actor.uid).run();
  }
  const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(actor.uid).first();
  return json({ success: true, data: mapUser(updated) });
}

// ---------------- Home, Profile, Wallet, Plans ----------------

async function handleHomeFeed(actor, env) {
  await runLazyAutoSweeps(env);
  const freshActor = await enforcePlanLifecycle(env, actor);
  const bannersRes = await safeSelect(env, "SELECT * FROM home_banners");
  const keys = getPeriodKeys();

  const dailyRow = await safeFirst(env, "SELECT COUNT(*) AS cnt FROM referral_verifications WHERE referrer_uid = ? AND day_key = ?", [freshActor.uid, keys.dayKey]);
  const weeklyRow = await safeFirst(env, "SELECT COUNT(*) AS cnt FROM referral_verifications WHERE referrer_uid = ? AND week_key = ?", [freshActor.uid, keys.weekKey]);
  const monthlyRow = await safeFirst(env, "SELECT COUNT(*) AS cnt FROM referral_verifications WHERE referrer_uid = ? AND month_key = ?", [freshActor.uid, keys.monthKey]);
  const yearlyRow = await safeFirst(env, "SELECT COUNT(*) AS cnt FROM referral_verifications WHERE referrer_uid = ? AND year_key = ?", [freshActor.uid, keys.yearKey]);

  const dailyRefs = safeInt(dailyRow?.cnt, 0);
  const weeklyRefs = safeInt(weeklyRow?.cnt, 0);
  const monthlyRefs = safeInt(monthlyRow?.cnt, 0);
  const yearlyRefs = safeInt(yearlyRow?.cnt, 0);

  const dailyClaimed = !!(await safeFirst(env, "SELECT 1 FROM target_claims WHERE uid = ? AND target_type = ?", [freshActor.uid, `DAILY:${keys.dayKey}`]));
  const weeklyClaimed = !!(await safeFirst(env, "SELECT 1 FROM target_claims WHERE uid = ? AND target_type = ?", [freshActor.uid, `WEEKLY:${keys.weekKey}`]));
  const monthlyClaimed = !!(await safeFirst(env, "SELECT 1 FROM target_claims WHERE uid = ? AND target_type = ?", [freshActor.uid, `MONTHLY:${keys.monthKey}`]));
  const yearlyClaimed = !!(await safeFirst(env, "SELECT 1 FROM target_claims WHERE uid = ? AND target_type = ?", [freshActor.uid, `YEARLY:${keys.yearKey}`]));

  const lastQuizRow = await safeFirst(env, "SELECT COALESCE(MAX(last_attempt_ms), 0) AS last_ms FROM quiz_claims WHERE uid = ?", [freshActor.uid]);
  const unreadNotifRow = await safeFirst(env, "SELECT COUNT(*) AS cnt FROM user_notifications WHERE uid = ? AND is_read = 0", [freshActor.uid]);

  const companyConfig = await getSettingJson(env, "company_config", {});
  const ratesConfig = await getSettingJson(env, "rates_config", {});
  const withdrawBanks = await getSettingJson(env, "withdraw_banks", {
    bkashEnabled: true, nagadEnabled: true, upayEnabled: true, redotpayEnabled: true,
    binanceEnabled: true, wiseEnabled: true, payoneerEnabled: true, visaCardEnabled: true, swiftEnabled: true
  });
  const appUpdatePopup = await getSettingJson(env, "app_update_popup", { title: "", linkUrl: "", latestVersionCode: 0 });
  const localPaymentBanks = await safeSelect(env, "SELECT * FROM local_payment_banks WHERE active = 1 ORDER BY sort_order ASC, name ASC");

  return json({
    success: true,
    data: {
      profile: mapUser(freshActor),
      homeBanners: bannersRes.map(r => ({
        id: r.id, imageUrl: r.image_url, title: r.title, targetUrl: r.target_url || null
      })),
      targetProgress: {
        dailyRefs, dailyTarget: 4, dailyClaimed,
        weeklyRefs, weeklyTarget: 15, weeklyClaimed,
        monthlyRefs, monthlyTarget: 30, monthlyClaimed,
        yearlyRefs, yearlyTarget: 150, yearlyClaimed,
        streakDays: safeInt(freshActor.streak_count, 0), streakTarget: 1000, streakClaimed: false
      },
      lastQuizAttemptAtMs: safeInt(lastQuizRow?.last_ms, 0),
      unreadNotificationCount: safeInt(unreadNotifRow?.cnt, 0),
      withdrawBanks,
      localPaymentBanks: localPaymentBanks.map(mapLocalBank),
      appUpdatePopup,
      companyConfig,
      ratesConfig
    }
  });
}

async function handleUpdateProfile(actor, request, env) {
  const b = await readJson(request);
  await env.DB.prepare(`
    UPDATE users SET address = ?, gender = ?, age = ?, country = ?, nid_or_birth_reg = ?,
      father_name = ?, profile_photo_url = ? WHERE uid = ?
  `).bind(
    b.address ?? actor.address, b.gender ?? actor.gender, Number(b.age ?? actor.age),
    b.country ?? actor.country, bVal(b.nidOrBirthReg ?? actor.nid_or_birth_reg),
    bVal(b.fatherName ?? actor.father_name), bVal(b.profilePhotoUrl ?? actor.profile_photo_url), actor.uid
  ).run();
  const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(actor.uid).first();
  return json({ success: true, data: mapUser(updated) });
}

function hasValidLocationCoords(lat, lng) {
  if (lat === null || lat === undefined || lng === null || lng === undefined) return false;
  if (String(lat).trim() === "" || String(lng).trim() === "") return false;
  const nLat = Number(lat);
  const nLng = Number(lng);
  return Number.isFinite(nLat) && Number.isFinite(nLng) &&
    Math.abs(nLat) <= 90 && Math.abs(nLng) <= 180 &&
    !(nLat === 0 && nLng === 0);
}

async function saveUserLocationPoint(env, uid, lat, lng, rawAddress, eventType = "LIVE") {
  if (!uid || !hasValidLocationCoords(lat, lng)) return;
  const nLat = Number(lat);
  const nLng = Number(lng);
  const address = String(rawAddress || "").trim().slice(0, 300);
  const event = normalizeEnum(eventType, ["SIGNUP", "LOGIN", "LIVE"], "LIVE");
  const nowIsoStr = new Date().toISOString();
  const nowMs = Date.now();

  try {
    await env.DB.prepare(
      "UPDATE users SET latitude = ?, longitude = ?, location_address = ?, location_updated_at_iso = ? WHERE uid = ?"
    ).bind(nLat, nLng, address, nowIsoStr, uid).run();
  } catch (_e) {
    await ensureUsersTableColumns(env);
    await env.DB.prepare(
      "UPDATE users SET latitude = ?, longitude = ?, location_address = ?, location_updated_at_iso = ? WHERE uid = ?"
    ).bind(nLat, nLng, address, nowIsoStr, uid).run();
  }

  try {
    await env.DB.prepare(
      `CREATE TABLE IF NOT EXISTS user_location_history (id TEXT PRIMARY KEY, uid TEXT NOT NULL, latitude REAL NOT NULL, longitude REAL NOT NULL, location_address TEXT NOT NULL DEFAULT '', event_type TEXT NOT NULL DEFAULT 'LIVE', created_at_iso TEXT NOT NULL, created_at_ms INTEGER NOT NULL DEFAULT 0)`
    ).run();
  } catch (_e) {}

  let shouldInsertHistory = event === "SIGNUP" || event === "LOGIN";
  if (!shouldInsertHistory) {
    const lastRow = await safeFirst(
      env,
      "SELECT latitude, longitude, location_address, created_at_ms FROM user_location_history WHERE uid = ? ORDER BY created_at_ms DESC LIMIT 1",
      [uid]
    );
    if (!lastRow) {
      shouldInsertHistory = true;
    } else {
      const ageMs = nowMs - safeInt(lastRow.created_at_ms, 0);
      const moved = Math.abs(Number(lastRow.latitude) - nLat) > 0.0002 ||
        Math.abs(Number(lastRow.longitude) - nLng) > 0.0002;
      const addrChanged = address && address !== String(lastRow.location_address || "");
      shouldInsertHistory = ageMs >= 60000 || moved || addrChanged;
    }
  }

  if (shouldInsertHistory) {
    try {
      await env.DB.prepare(
        `INSERT INTO user_location_history (id, uid, latitude, longitude, location_address, event_type, created_at_iso, created_at_ms)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?)`
      ).bind(`loc_${crypto.randomUUID().slice(0, 12)}`, uid, nLat, nLng, address, event, nowIsoStr, nowMs).run();
    } catch (_e) {}
  }
}

async function handleUpdateLocation(actor, request, env) {
  const b = await readJson(request);
  if (!hasValidLocationCoords(b.latitude, b.longitude)) {
    return json({ success: false, message: "Invalid location coordinates" }, 400);
  }
  await saveUserLocationPoint(env, actor.uid, Number(b.latitude), Number(b.longitude), b.address || "", b.eventType || "LIVE");
  await env.DB.prepare("UPDATE users SET first_login_location_done = 1 WHERE uid = ?").bind(actor.uid).run();
  const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(actor.uid).first();
  return json({ success: true, data: mapUser(updated) });
}

async function handleUpdatePin(actor, request, env) {
  const { oldPin, newPin } = await readJson(request);
  if (!(await verifyPin(oldPin, actor.pin_salt, actor.pin_hash))) {
    return json({ success: false, message: "Current PIN is incorrect" }, 403);
  }
  if (!newPin || newPin.length !== 6) return json({ success: false, message: "New PIN must be 6 digits" }, 400);
  const salt = crypto.randomUUID();
  const hash = await hashPin(newPin, salt);
  const pinEnc = await encryptPin(newPin, env);
  await env.DB.prepare("UPDATE users SET pin_salt = ?, pin_hash = ?, pin_enc = ? WHERE uid = ?").bind(salt, hash, pinEnc, actor.uid).run();
  return json({ success: true, message: "PIN updated" });
}

async function handleValidatePromo(url, env) {
  const rawCode = String(url.searchParams.get("code") || "").trim().toUpperCase();
  if (!rawCode) {
    return json({ success: true, data: { valid: false, code: "", discountBdt: 0, promoType: "PERMANENT", maxUses: 0, usedCount: 0, message: "Promo code required" } });
  }
  const promo = await safeFirst(env, "SELECT * FROM promo_codes WHERE UPPER(code) = ? AND active = 1", [rawCode]);
  if (!promo) {
    return json({ success: true, data: { valid: false, code: rawCode, discountBdt: 0, promoType: "PERMANENT", maxUses: 0, usedCount: 0, message: "Invalid or expired promo code" } });
  }
  const pType = String(promo.promo_type || "PERMANENT").toUpperCase() === "LIMITED" ? "LIMITED" : "PERMANENT";
  const maxUses = Math.max(0, safeInt(promo.max_uses, 0));
  const usedCount = Math.max(0, safeInt(promo.used_count, 0));
  if (pType === "LIMITED" && (maxUses <= 0 || usedCount >= maxUses)) {
    return json({ success: true, data: { valid: false, code: promo.code, discountBdt: 0, promoType: pType, maxUses, usedCount, message: "Promo code usage limit has been reached" } });
  }
  const remainingText = pType === "LIMITED" ? ` (${Math.max(0, maxUses - usedCount)} left)` : " (Permanent)";
  return json({
    success: true,
    data: {
      valid: true,
      code: promo.code,
      discountBdt: safeNum(promo.discount_bdt, 0),
      promoType: pType,
      maxUses,
      usedCount,
      message: `Promo applied: ${safeNum(promo.discount_bdt, 0)} BDT discount${remainingText}`
    }
  });
}

async function handlePurchasePlan(actor, request, env) {
  const freshActor = await enforcePlanLifecycle(env, actor);
  const { planTier, promoCode } = await readJson(request);
  const cfg = PLAN_CONFIG[planTier];
  if (!cfg || planTier === "NONE") return json({ success: false, message: "Invalid plan" }, 400);
  const originalCost = cfg.price;

  let discountBdt = 0;
  let promoApplied = null;
  let promoRow = null;
  const cleanPromo = String(promoCode || "").trim().toUpperCase();
  if (cleanPromo) {
    promoRow = await safeFirst(env, "SELECT * FROM promo_codes WHERE UPPER(code) = ? AND active = 1", [cleanPromo]);
    if (!promoRow) return json({ success: false, message: "Invalid or inactive promo code" }, 400);
    const pType = String(promoRow.promo_type || "PERMANENT").toUpperCase();
    const maxUses = safeInt(promoRow.max_uses, 0);
    const usedCount = safeInt(promoRow.used_count, 0);
    if (pType === "LIMITED" && (maxUses <= 0 || usedCount >= maxUses)) {
      return json({ success: false, message: "This promo code has reached its usage limit." }, 400);
    }
    discountBdt = Math.min(originalCost, safeNum(promoRow.discount_bdt, 0));
    promoApplied = promoRow.code;
  }

  const netPaid = Math.max(0, originalCost - discountBdt);
  if (freshActor.balance_bdt < netPaid) return json({ success: false, message: `Insufficient balance (${netPaid} BDT needed)` }, 400);

  if (promoRow) {
    const promoUpd = await env.DB.prepare(`
      UPDATE promo_codes
      SET used_count = used_count + 1,
          active = CASE WHEN promo_type = 'LIMITED' AND (used_count + 1) >= max_uses THEN 0 ELSE active END
      WHERE id = ? AND active = 1 AND (promo_type != 'LIMITED' OR (max_uses > 0 AND used_count < max_uses))
    `).bind(promoRow.id).run();
    if (!promoUpd?.meta?.changes) {
      return json({ success: false, message: "This promo code is no longer available." }, 400);
    }
  }

  const purchasedAtMs = Date.now();
  const expiresAtMs = purchasedAtMs + 30 * 86400000;

  await env.DB.prepare(`
    UPDATE users SET balance_bdt = balance_bdt - ?, active_plan = ?, plan_days_remaining = 30,
      plan_purchased_at_ms = ?, plan_expires_at_ms = ?, plan_expired = 0,
      has_blue_verify_badge = ? WHERE uid = ?
  `).bind(netPaid, planTier, purchasedAtMs, expiresAtMs, cfg.badge ? 1 : freshActor.has_blue_verify_badge, freshActor.uid).run();

  const txTitle = promoApplied ? `${planTier} Plan Activated (Promo ${promoApplied})` : `${planTier} Plan Activated`;
  await insertTx(env, freshActor.uid, "PLAN_UPGRADE", txTitle, netPaid, false, 0);

  const refCode = String(freshActor.referral_code_used || "").trim();
  if (!safeBool(freshActor.plan_activated_verified) && refCode && refCode !== freshActor.uid) {
    const keys = getPeriodKeys(purchasedAtMs);
    const insRef = await env.DB.prepare(`
      INSERT OR IGNORE INTO referral_verifications (referred_uid, referrer_uid, verified_at_ms, day_key, week_key, month_key, year_key)
      VALUES (?, ?, ?, ?, ?, ?, ?)
    `).bind(freshActor.uid, refCode, purchasedAtMs, keys.dayKey, keys.weekKey, keys.monthKey, keys.yearKey).run();
    if (insRef?.meta?.changes > 0) {
      await env.DB.prepare("UPDATE users SET plan_activated_verified = 1 WHERE uid = ?").bind(freshActor.uid).run();
      const rates = await getSettingJson(env, "rates_config", {});
      const genBonuses = getPlanReferralMatrix(planTier, rates);
      let refUid = refCode;
      const visited = new Set([freshActor.uid]);
      for (let i = 0; i < 5 && refUid; i++) {
        if (visited.has(refUid)) break;
        visited.add(refUid);
        const upline = await env.DB.prepare("SELECT uid, referral_code_used FROM users WHERE uid = ?").bind(refUid).first();
        if (!upline) break;
        const amt = safeNum(genBonuses[i], 0);
        if (amt > 0) {
          await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(amt, upline.uid).run();
          await insertTx(env, upline.uid, `REFERRAL_GEN${i + 1}`, `Gen ${i + 1} ${planTier} Referral Bonus (${freshActor.uid})`, amt, true, 0);
        }
        refUid = String(upline.referral_code_used || "").trim();
      }
    }
  } else if (!safeBool(freshActor.plan_activated_verified)) {
    await env.DB.prepare("UPDATE users SET plan_activated_verified = 1 WHERE uid = ?").bind(freshActor.uid).run();
  }

  const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(freshActor.uid).first();
  return json({
    success: true,
    data: {
      profile: mapUser(updated),
      originalPriceBdt: originalCost,
      discountBdt,
      netPaidBdt: netPaid,
      promoApplied,
      purchasedAtMs,
      expiresAtMs
    }
  });
}

async function handleRenewPlan(actor, env) {
  const cfg = PLAN_CONFIG[actor.active_plan];
  if (!cfg || actor.active_plan === "NONE") return json({ success: false, message: "No active plan" }, 400);
  const rates = await getSettingJson(env, "rates_config", {});
  const renewFee = actor.active_plan === "PREMIUM"
    ? safeNum(rates.premiumRenewPriceBdt, 200.0)
    : safeNum(cfg.renew, 0);
  if (actor.balance_bdt < renewFee) return json({ success: false, message: `Insufficient balance (${renewFee} BDT needed)` }, 400);
  const now = Date.now();
  const baseExp = Math.max(now, safeInt(actor.plan_expires_at_ms, 0));
  const nextExp = baseExp + 30 * 86400000;
  const daysLeft = Math.max(1, Math.ceil((nextExp - now) / 86400000));
  await env.DB.prepare(`
    UPDATE users SET balance_bdt = balance_bdt - ?, plan_days_remaining = ?, plan_expires_at_ms = ?, plan_expired = 0 WHERE uid = ?
  `).bind(renewFee, daysLeft, nextExp, actor.uid).run();
  await insertTx(env, actor.uid, "PLAN_RENEW", `Renewed ${actor.active_plan} Plan`, renewFee, false, 0);
  const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(actor.uid).first();
  return json({ success: true, data: mapUser(updated) });
}

function extractNagorikGatewayId(obj, paymentUrl = "") {
  const direct = [
    obj?.transaction_id, obj?.transactionId, obj?.trx_id, obj?.payment_id, obj?.val_id,
    obj?.data?.transaction_id, obj?.data?.transactionId, obj?.data?.trx_id, obj?.data?.payment_id
  ].find(v => typeof v === "string" && v.trim().length > 0);
  if (direct) return direct.trim();
  if (paymentUrl) {
    try {
      const u = new URL(paymentUrl);
      for (const k of ["transaction_id", "transactionId", "trx_id", "payment_id", "val_id"]) {
        const val = (u.searchParams.get(k) || "").trim();
        if (val) return val;
      }
      const seg = u.pathname.split("/").filter(Boolean).pop() || "";
      if (seg && seg.length >= 6 && !["execute", "checkout", "payment", "pay"].includes(seg.toLowerCase())) {
        return seg;
      }
    } catch (_) {}
  }
  return "";
}

function isNagorikVerifiedPayload(respOk, vJson) {
  if (!respOk || !vJson || typeof vJson !== "object") return false;
  const statuses = [
    vJson.status, vJson.payment_status, vJson.trx_status,
    vJson?.data?.status, vJson?.data?.payment_status, vJson?.data?.trx_status
  ]
    .filter(v => v !== undefined && v !== null)
    .map(v => String(v).trim().toUpperCase());
  const okWords = new Set(["COMPLETED", "COMPLETE", "SUCCESS", "SUCCEEDED", "PAID", "APPROVED", "VERIFIED"]);
  return statuses.some(s => okWords.has(s)) || vJson.success === true || vJson.status === true || vJson?.data?.success === true;
}

async function handleCreateDeposit(actor, request, env) {
  const url = new URL(request.url);
  const { amountBdt } = await readJson(request);
  const amount = Number(amountBdt || 0);
  if (amount < 50) return json({ success: false, message: "Minimum deposit is 50 BDT" }, 400);
  if (!env.NAGORIK_PAY_API_KEY) return json({ success: false, message: "Nagorik Pay API key not configured on Worker" }, 500);

  const transactionRef = `np_${crypto.randomUUID().replace(/-/g, "").slice(0, 14)}`;
  await env.DB.prepare("INSERT INTO pending_deposits (transaction_ref, uid, amount_bdt, nagorik_txn_id, status, created_at_iso) VALUES (?, ?, ?, NULL, 'PENDING', ?)")
    .bind(transactionRef, actor.uid, amount, nowIso()).run();

  const resp = await fetch("https://secure-pay.nagorikpay.com/api/payment/create", {
    method: "POST",
    headers: {
      "API-KEY": env.NAGORIK_PAY_API_KEY,
      "Content-Type": "application/json",
      "Accept": "application/json"
    },
    body: JSON.stringify({
      cus_name: actor.name || "Fleearn Member",
      cus_email: actor.email || "user@fleearn.site",
      amount: String(amount),
      success_url: `https://fleearn.site/nagorikpay/success?ref=${transactionRef}`,
      cancel_url: `https://fleearn.site/nagorikpay/cancel?ref=${transactionRef}`,
      webhook_url: `${url.origin}/api/v1/wallet/deposit/webhook`,
      metadata: { uid: actor.uid, transaction_ref: transactionRef }
    })
  });
  const npData = await resp.json().catch(() => ({}));
  const paymentUrl = npData.payment_url || npData?.data?.payment_url;
  if (!resp.ok || !paymentUrl) {
    return json({ success: false, message: npData.message || "Nagorik Pay rejected request" }, 502);
  }
  const gatewayTxnId = extractNagorikGatewayId(npData, paymentUrl);
  if (gatewayTxnId) {
    try {
      await env.DB.prepare("UPDATE pending_deposits SET nagorik_txn_id = ? WHERE transaction_ref = ?")
        .bind(gatewayTxnId, transactionRef).run();
    } catch (_) {}
  }
  return json({ success: true, data: { transactionRef, paymentUrl, amountBdt: amount } });
}

async function handleVerifyDeposit(actor, url, env) {
  const ref = String(url.searchParams.get("ref") || "").trim();
  const txnId = String(url.searchParams.get("txnId") || "").trim();
  const pending = await safeFirst(
    env,
    "SELECT * FROM pending_deposits WHERE (transaction_ref = ? OR nagorik_txn_id = ?) AND uid = ?",
    [ref, txnId || ref, actor.uid]
  );
  if (!pending) return json({ success: false, message: "Deposit reference not found" }, 404);

  if (txnId && !pending.nagorik_txn_id) {
    try {
      await env.DB.prepare("UPDATE pending_deposits SET nagorik_txn_id = ? WHERE transaction_ref = ?")
        .bind(txnId, pending.transaction_ref).run();
    } catch (_) {}
  }

  if (pending.status === "COMPLETED") {
    const fresh = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(actor.uid).first();
    return json({ success: true, data: mapUser(fresh) });
  }

  const candidates = [...new Set([txnId, pending.nagorik_txn_id, pending.transaction_ref].map(v => String(v || "").trim()).filter(Boolean))];
  let verifiedOk = false;
  let lastMessage = "Payment not completed yet";
  let matchedId = "";

  for (const cand of candidates) {
    const verifyResp = await fetch("https://secure-pay.nagorikpay.com/api/payment/verify", {
      method: "POST",
      headers: {
        "API-KEY": env.NAGORIK_PAY_API_KEY,
        "Content-Type": "application/json",
        "Accept": "application/json"
      },
      body: JSON.stringify({ transaction_id: cand })
    });
    const vJson = await verifyResp.json().catch(() => ({}));
    if (isNagorikVerifiedPayload(verifyResp.ok, vJson)) {
      verifiedOk = true;
      matchedId = extractNagorikGatewayId(vJson) || cand;
      break;
    }
    if (vJson?.message) lastMessage = String(vJson.message);
  }

  if (!verifiedOk) return json({ success: false, message: lastMessage }, 400);

  if (matchedId && matchedId !== pending.transaction_ref && !pending.nagorik_txn_id) {
    try {
      await env.DB.prepare("UPDATE pending_deposits SET nagorik_txn_id = ? WHERE transaction_ref = ?")
        .bind(matchedId, pending.transaction_ref).run();
    } catch (_) {}
  }

  await creditPendingDeposit(env, pending);
  const fresh = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(actor.uid).first();
  return json({ success: true, data: mapUser(fresh) });
}

async function handleNagorikWebhook(request, env) {
  const headerSecret = request.headers.get("X-Nagorik-Signature") || request.headers.get("API-KEY") || "";
  if (env.NAGORIK_PAY_WEBHOOK_SECRET && headerSecret && headerSecret !== env.NAGORIK_PAY_WEBHOOK_SECRET && headerSecret !== env.NAGORIK_PAY_API_KEY) {
    return json({ success: false, message: "Invalid webhook signature" }, 401);
  }
  const payload = await readJson(request);
  const ref = payload?.metadata?.transaction_ref || payload?.data?.metadata?.transaction_ref || payload?.transaction_ref || "";
  const txnId = extractNagorikGatewayId(payload);
  if ((!ref && !txnId) || !isNagorikVerifiedPayload(true, payload)) {
    return json({ success: true, message: "Ignored" });
  }
  const pending = await safeFirst(
    env,
    "SELECT * FROM pending_deposits WHERE transaction_ref = ? OR nagorik_txn_id = ?",
    [ref || txnId, txnId || ref]
  );
  if (pending && pending.status === "PENDING") {
    if (txnId && !pending.nagorik_txn_id) {
      try {
        await env.DB.prepare("UPDATE pending_deposits SET nagorik_txn_id = ? WHERE transaction_ref = ?")
          .bind(txnId, pending.transaction_ref).run();
      } catch (_) {}
    }
    await creditPendingDeposit(env, pending);
  }
  return json({ success: true, message: "Credited" });
}

async function creditPendingDeposit(env, pending) {
  const res = await env.DB.prepare("UPDATE pending_deposits SET status = 'COMPLETED' WHERE transaction_ref = ? AND status = 'PENDING'")
    .bind(pending.transaction_ref).run();
  if (res.meta?.changes > 0) {
    await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?")
      .bind(pending.amount_bdt, pending.uid).run();
    await insertTx(env, pending.uid, "DEPOSIT", `Nagorik Pay Deposit (${pending.transaction_ref})`, pending.amount_bdt, true, 0);
  }
}

async function handleWithdraw(actor, request, env) {
  const freshActor = await enforcePlanLifecycle(env, actor);
  const { method, walletNumber, amountBdt, pin, bankDetails } = await readJson(request);
  if (!(await verifyPin(pin, freshActor.pin_salt, freshActor.pin_hash))) return json({ success: false, message: "Invalid PIN" }, 403);
  const cfg = PLAN_CONFIG[freshActor.active_plan] || PLAN_CONFIG.NONE;
  const amount = Number(amountBdt || 0);
  if (freshActor.active_plan === "NONE") return json({ success: false, message: "Activate a plan first" }, 400);
  if (safeBool(freshActor.plan_expired)) return json({ success: false, message: "Your 30-day plan has expired. Renew plan to unlock withdrawals." }, 400);

  const banks = await getSettingJson(env, "withdraw_banks", {
    bkashEnabled: true, nagadEnabled: true, upayEnabled: true, redotpayEnabled: true,
    binanceEnabled: true, wiseEnabled: true, payoneerEnabled: true, visaCardEnabled: true, swiftEnabled: true
  });
  const mNorm = String(method || "").trim().toUpperCase();
  const isBankEnabled =
    (mNorm.includes("BKASH") && banks.bkashEnabled !== false) ||
    ((mNorm.includes("NAGAD") || mNorm.includes("NAGOD")) && banks.nagadEnabled !== false) ||
    (mNorm.includes("UPAY") && banks.upayEnabled !== false) ||
    (mNorm.includes("REDOTPAY") && banks.redotpayEnabled !== false) ||
    (mNorm.includes("BINANCE") && banks.binanceEnabled !== false) ||
    (mNorm.includes("WISE") && banks.wiseEnabled !== false) ||
    (mNorm.includes("PAYONEER") && banks.payoneerEnabled !== false) ||
    ((mNorm.includes("VISA") || mNorm.includes("CARD")) && banks.visaCardEnabled !== false) ||
    (mNorm.includes("SWIFT") && banks.swiftEnabled !== false);
  if (!isBankEnabled) {
    return json({ success: false, message: "This withdrawal method is currently disabled." }, 400);
  }

  if (amount < cfg.minWithdraw || amount > cfg.maxWithdraw) {
    return json({ success: false, message: `Withdraw range for ${freshActor.active_plan}: ${cfg.minWithdraw}-${cfg.maxWithdraw} BDT` }, 400);
  }
  if (cfg.monthlyLimit !== null && freshActor.monthly_withdrawals_used >= cfg.monthlyLimit) {
    return json({ success: false, message: "Monthly withdrawal limit reached" }, 400);
  }
  const charge = amount <= 1000 ? 20 : amount < 2000 ? 30 : Math.ceil(amount / 1000) * 30;
  const totalDebit = amount + charge;
  if (freshActor.balance_bdt < totalDebit) return json({ success: false, message: "Insufficient balance" }, 400);

  await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt - ?, monthly_withdrawals_used = monthly_withdrawals_used + 1 WHERE uid = ?")
    .bind(totalDebit, freshActor.uid).run();
  const wid = `wd_${crypto.randomUUID().slice(0, 10)}`;
  const bankDetailsStr = bankDetails && typeof bankDetails === "object" ? JSON.stringify(bankDetails) : null;
  await env.DB.prepare(`
    INSERT INTO withdrawals (id, uid, method, wallet_number, bank_details_json, gross_amount_bdt, charge_bdt, net_payable_bdt, status, created_at_iso)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', ?)
  `).bind(wid, freshActor.uid, method, walletNumber, bankDetailsStr, amount, charge, amount, nowIso()).run();
  await insertTx(env, freshActor.uid, "WITHDRAW", `Withdraw via ${method} (${walletNumber})`, amount, false, charge, "PENDING", wid);
  await addCompanyProfit(env, "withdrawChargesBdt", charge);

  const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(freshActor.uid).first();
  return json({ success: true, data: mapUser(updated) });
}

async function handleSendMoney(actor, request, env) {
  const { receiverUid, amountBdt, pin } = await readJson(request);
  if (!(await verifyPin(pin, actor.pin_salt, actor.pin_hash))) return json({ success: false, message: "Invalid PIN" }, 403);
  const amount = Number(amountBdt || 0);
  if (amount <= 0) return json({ success: false, message: "Invalid amount" }, 400);
  if (receiverUid === actor.uid) return json({ success: false, message: "Cannot send to yourself" }, 400);
  const receiver = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(receiverUid).first();
  if (!receiver) return json({ success: false, message: "Recipient UID not found" }, 404);

  const rates = await getSettingJson(env, "rates_config", { sendMoneyFeeBdt: 10.0 });
  const fee = Number(rates.sendMoneyFeeBdt ?? 10.0);
  const totalDebit = amount + fee;
  if (actor.balance_bdt < totalDebit) return json({ success: false, message: "Insufficient balance" }, 400);

  await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt - ? WHERE uid = ?").bind(totalDebit, actor.uid).run();
  await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(amount, receiver.uid).run();
  await insertTx(env, actor.uid, "SEND_MONEY", `Sent to ${receiver.uid}`, amount, false, fee);
  await insertTx(env, receiver.uid, "RECEIVE_MONEY", `Received from ${actor.uid}`, amount, true, 0);
  await addCompanyProfit(env, "sendMoneyFeesBdt", fee);

  const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(actor.uid).first();
  return json({ success: true, data: mapUser(updated) });
}

async function handleGetTransactions(actor, url, env) {
  const rows = await safeSelect(
    env,
    "SELECT * FROM transactions WHERE uid = ? ORDER BY created_at_ms DESC, rowid DESC LIMIT 100",
    [actor.uid]
  );
  return json({
    success: true,
    data: rows.map(r => ({
      id: r.id,
      uid: r.uid,
      type: r.type,
      title: r.title,
      amountBdt: safeNum(r.amount_bdt, 0),
      isCredit: Boolean(r.is_credit),
      feeBdt: safeNum(r.fee_bdt, 0),
      status: r.status || "COMPLETED",
      createdAtIso: r.created_at_iso || "",
      createdAtMs: safeInt(r.created_at_ms, 0)
    }))
  });
}

// ---------------- Quick Actions & Marketplace ----------------

async function handleGetReferrals(actor, env) {
  const downlineMembers = [];
  let frontier = [actor.uid];
  const seenDown = new Set([actor.uid]);
  for (let g = 1; g <= 5 && frontier.length > 0; g++) {
    const nextFrontier = [];
    for (const parentUid of frontier.slice(0, 60)) {
      const rows = await safeSelect(
        env,
        "SELECT uid, name, profile_photo_url, active_plan FROM users WHERE referral_code_used = ? LIMIT 100",
        [parentUid]
      );
      for (const u of rows) {
        if (seenDown.has(u.uid)) continue;
        seenDown.add(u.uid);
        downlineMembers.push({
          uid: u.uid, name: u.name, photoUrl: u.profile_photo_url, isPlanActive: u.active_plan !== "NONE", generation: g
        });
        if (g < 5) nextFrontier.push(u.uid);
      }
    }
    frontier = nextFrontier;
  }
  const uplineChain = [];
  let ref = actor.referral_code_used;
  const seenUp = new Set([actor.uid]);
  for (let g = 1; g <= 5 && ref; g++) {
    if (seenUp.has(ref)) break;
    seenUp.add(ref);
    const up = await env.DB.prepare("SELECT uid, name, profile_photo_url, active_plan, referral_code_used FROM users WHERE uid = ?").bind(ref).first();
    if (!up) break;
    uplineChain.push({ uid: up.uid, name: up.name, photoUrl: up.profile_photo_url, isPlanActive: up.active_plan !== "NONE", generation: g });
    ref = up.referral_code_used;
  }
  return json({ success: true, data: { myReferralCode: actor.uid, uplineChain, downlineMembers } });
}

async function handleClaimTarget(actor, url, env) {
  const targetTypeRaw = (url.searchParams.get("type") || "").toUpperCase();
  const normalizedType = targetTypeRaw === "STREAK" ? "YEARLY" : targetTypeRaw;
  const keys = getPeriodKeys();
  const targetMeta = {
    DAILY: { key: `DAILY:${keys.dayKey}`, col: "day_key", val: keys.dayKey, req: 4, reward: 50 },
    WEEKLY: { key: `WEEKLY:${keys.weekKey}`, col: "week_key", val: keys.weekKey, req: 15, reward: 100 },
    MONTHLY: { key: `MONTHLY:${keys.monthKey}`, col: "month_key", val: keys.monthKey, req: 30, reward: 150 },
    YEARLY: { key: `YEARLY:${keys.yearKey}`, col: "year_key", val: keys.yearKey, req: 150, reward: 300 }
  }[normalizedType];
  if (!targetMeta) return json({ success: false, message: "Invalid target type" }, 400);

  const countRow = await safeFirst(
    env,
    `SELECT COUNT(*) AS cnt FROM referral_verifications WHERE referrer_uid = ? AND ${targetMeta.col} = ?`,
    [actor.uid, targetMeta.val]
  );
  const count = safeInt(countRow?.cnt, 0);
  if (count < targetMeta.req) {
    return json({ success: false, message: `Need ${targetMeta.req} verified referrals (${count}/${targetMeta.req})` }, 400);
  }

  const ins = await env.DB.prepare("INSERT OR IGNORE INTO target_claims (uid, target_type, claimed_at_iso) VALUES (?, ?, ?)")
    .bind(actor.uid, targetMeta.key, nowIso()).run();
  if (!ins?.meta?.changes) return json({ success: false, message: "Already claimed for this period" }, 400);

  await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(targetMeta.reward, actor.uid).run();
  await insertTx(env, actor.uid, "TARGET_BONUS", `${normalizedType} Referral Target Bonus`, targetMeta.reward, true, 0);
  const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(actor.uid).first();
  return json({ success: true, data: mapUser(updated) });
}

async function handleClaimStreak(actor, env) {
  const todayKey = nowIso().slice(0, 10);
  const yesterdayMs = Date.now() - 86400000;
  const yesterdayKey = new Date(yesterdayMs).toISOString().slice(0, 10);
  const lastDay = String(actor.last_streak_claim_day || "").trim();
  if (lastDay === todayKey) {
    return json({ success: false, message: "You have already claimed today's login streak." }, 400);
  }
  let prevStreak = safeInt(actor.streak_count, 0);
  let forfeited = 0;
  let forfeitedProfit = 0;
  if (lastDay && lastDay !== yesterdayKey && prevStreak > 0) {
    forfeited = prevStreak;
    // Forfeit missed streak milestone value into Company Profit
    forfeitedProfit = prevStreak >= 1000 ? 100 : prevStreak >= 100 ? 10 : prevStreak >= 30 ? 1 : prevStreak >= 10 ? 0.50 : 0;
    if (forfeitedProfit > 0) {
      await addCompanyProfit(env, "forfeitedStreakProfitBdt", forfeitedProfit);
    }
    prevStreak = 0;
  }
  const nextStreak = prevStreak + 1;
  let bonus = 0;
  if (nextStreak === 10) bonus = 0.50;
  else if (nextStreak === 30) bonus = 1.0;
  else if (nextStreak === 100) bonus = 10.0;
  else if (nextStreak === 1000) bonus = 100.0;

  await env.DB.prepare(
    "UPDATE users SET streak_count = ?, login_streak_days = ?, last_streak_claim_day = ?, streak_forfeited_days = streak_forfeited_days + ?, balance_bdt = balance_bdt + ? WHERE uid = ?"
  ).bind(nextStreak, nextStreak, todayKey, forfeited, bonus, actor.uid).run();
  if (bonus > 0) {
    await insertTx(env, actor.uid, "STREAK_BONUS", `Login Streak Milestone (Day ${nextStreak})`, bonus, true, 0);
  }
  const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(actor.uid).first();
  return json({
    success: true,
    message: bonus > 0 ? `Day ${nextStreak} streak claimed! Bonus ৳${bonus.toFixed(2)} credited.` : `Day ${nextStreak} streak checked in!`,
    data: mapUser(updated)
  });
}

async function handleGetNotices(env) {
  const rows = await safeSelect(env, "SELECT * FROM notices ORDER BY created_at_iso DESC");
  return json({
    success: true,
    data: rows.map(n => ({
      id: n.id, title: n.title, bodyText: n.body_text,
      attachmentUrl: n.attachment_url, attachmentType: n.attachment_type, createdAtIso: n.created_at_iso
    }))
  });
}

async function handleLeaderboard(url, env) {
  const team = url.searchParams.get("team");
  const rows = team
    ? await safeSelect(env, "SELECT uid, name, profile_photo_url, team_name, balance_bdt, active_plan FROM users WHERE role = 'USER' AND team_name = ? ORDER BY balance_bdt DESC LIMIT 50", [team])
    : await safeSelect(env, "SELECT uid, name, profile_photo_url, team_name, balance_bdt, active_plan FROM users WHERE role = 'USER' ORDER BY balance_bdt DESC LIMIT 50");
  return json({
    success: true,
    data: rows.map((r, i) => ({
      rank: i + 1, uid: r.uid, name: r.name, photoUrl: r.profile_photo_url,
      teamName: r.team_name, balanceBdt: safeNum(r.balance_bdt, 0),
      activePlan: normalizeEnum(r.active_plan, ["NONE", "BASIC", "STANDARD", "PREMIUM"], "NONE")
    }))
  });
}

async function handlePublicTeams(env) {
  const rows = await safeSelect(env, "SELECT t.*, (SELECT COUNT(*) FROM users u WHERE u.team_name = t.name) AS cnt FROM teams t");
  return json({
    success: true,
    data: rows.map(t => ({
      id: t.id, name: t.name, leaderUid: t.leader_uid, memberCount: Number(t.cnt || 0),
      description: String(t.description || ""),
      teamLink: String(t.team_link || ""),
      leaderTelegram: String(t.leader_telegram || ""),
      admin1Telegram: String(t.admin1_telegram || ""),
      admin2Telegram: String(t.admin2_telegram || "")
    }))
  });
}

async function handleCreateTeam(actor, request, env) {
  const b = await readJson(request);
  const teamName = String(b.teamName || "").trim();
  if (!teamName) return json({ success: false, message: "Team name required" }, 400);
  const rates = await getSettingJson(env, "rates_config", { teamCreateFeeBdt: 1500.0 });
  const fee = safeNum(rates.teamCreateFeeBdt, 1500.0);
  if (actor.balance_bdt < fee) return json({ success: false, message: `${fee} BDT required to create team` }, 400);
  const id = `team_${crypto.randomUUID().slice(0, 8)}`;
  await env.DB.prepare(`
    INSERT INTO teams (id, name, leader_uid, description, team_link, leader_telegram, admin1_telegram, admin2_telegram, created_at_iso)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
  `).bind(
    id, teamName, actor.uid,
    String(b.description || "").trim(),
    String(b.teamLink || "").trim(),
    String(b.leaderTelegram || "").trim(),
    String(b.admin1Telegram || "").trim(),
    String(b.admin2Telegram || "").trim(),
    nowIso()
  ).run();
  await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt - ?, team_name = ? WHERE uid = ?").bind(fee, teamName, actor.uid).run();
  await insertTx(env, actor.uid, "TEAM_CREATE", `Created Team ${teamName}`, fee, false, 0);
  await addCompanyProfit(env, "teamCreationFeesBdt", fee);
  return json({
    success: true,
    data: {
      id, name: teamName, leaderUid: actor.uid, memberCount: 1,
      description: String(b.description || "").trim(),
      teamLink: String(b.teamLink || "").trim(),
      leaderTelegram: String(b.leaderTelegram || "").trim(),
      admin1Telegram: String(b.admin1Telegram || "").trim(),
      admin2Telegram: String(b.admin2Telegram || "").trim()
    }
  });
}

async function handleJoinTeam(actor, request, env) {
  const { teamName } = await readJson(request);
  const cleanName = String(teamName || "").trim();
  if (!cleanName) return json({ success: false, message: "Team name required" }, 400);
  const team = await safeFirst(env, "SELECT * FROM teams WHERE name = ?", [cleanName]);
  if (!team) return json({ success: false, message: "Team not found" }, 404);
  if (actor.team_name === team.name) {
    return json({ success: true, message: `Already in team ${team.name}`, data: mapUser(actor) });
  }
  await env.DB.prepare("UPDATE users SET team_name = ? WHERE uid = ?").bind(team.name, actor.uid).run();
  const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(actor.uid).first();
  return json({ success: true, message: `Switched to team ${team.name}`, data: mapUser(updated) });
}

async function handleMyTeamMembers(actor, env) {
  if (!actor.team_name) return json({ success: true, data: [] });
  const rows = await safeSelect(
    env,
    "SELECT uid, name, profile_photo_url, gender, age, country, active_plan, balance_bdt FROM users WHERE team_name = ? ORDER BY balance_bdt DESC",
    [actor.team_name]
  );
  return json({
    success: true,
    data: rows.map(u => ({
      uid: u.uid, name: u.name, photoUrl: u.profile_photo_url,
      gender: u.gender, age: u.age, country: u.country,
      activePlan: normalizeEnum(u.active_plan, ["NONE", "BASIC", "STANDARD", "PREMIUM"], "NONE"),
      balanceBdt: safeNum(u.balance_bdt, 0)
    }))
  });
}

async function handleSubmitTyping(actor, request, env) {
  const gate = await requireActivePlan(env, actor);
  if (gate.error) return gate.error;
  const freshActor = gate.user;
  const { articleText } = await readJson(request);
  const cfg = PLAN_CONFIG[freshActor.active_plan] || PLAN_CONFIG.NONE;
  const dailyLimit = Math.max(1, safeInt(cfg.typingLimit, 1));
  const rewardBdt = safeNum(cfg.typingReward, 1.00);
  const todayKey = nowIso().slice(0, 10);
  const cntRow = await safeFirst(
    env,
    "SELECT COUNT(*) AS cnt FROM typing_submissions WHERE uid = ? AND substr(created_at_iso, 1, 10) = ?",
    [freshActor.uid, todayKey]
  );
  const todayCount = safeInt(cntRow?.cnt, 0);
  if (todayCount >= dailyLimit) {
    return json({ success: false, message: `Daily typing limit reached for ${freshActor.active_plan} (${todayCount}/${dailyLimit}). Please try again tomorrow.` }, 400);
  }
  await env.DB.prepare("INSERT INTO typing_submissions (id, uid, article_text, status, created_at_iso, created_at_ms) VALUES (?, ?, ?, 'PENDING', ?, ?)")
    .bind(`typ_${crypto.randomUUID().slice(0, 8)}`, freshActor.uid, articleText || "", nowIso(), Date.now()).run();
  return json({ success: true, message: `Submitted for review (${todayCount + 1}/${dailyLimit} today · ৳${rewardBdt.toFixed(2)} upon approval)` });
}

async function handleGetAdStatus(actor, env) {
  const freshActor = await enforcePlanLifecycle(env, actor);
  const cfg = PLAN_CONFIG[freshActor.active_plan] || PLAN_CONFIG.NONE;
  const now = Date.now();
  let win = await safeFirst(env, "SELECT * FROM user_ad_windows WHERE uid = ?", [freshActor.uid]);
  let completed = safeInt(win?.completed_count, 0);
  let cooldownUntilMs = safeInt(win?.cooldown_until_ms, 0);
  if (cooldownUntilMs > 0 && now >= cooldownUntilMs) {
    completed = 0;
    cooldownUntilMs = 0;
    await env.DB.prepare("UPDATE user_ad_windows SET completed_count = 0, cooldown_until_ms = 0, last_link_start_ms = 0 WHERE uid = ?").bind(freshActor.uid).run();
  }
  return json({
    success: true,
    data: {
      activePlan: freshActor.active_plan,
      rewardPerLinkBdt: cfg.adReward || 0.15,
      linksPerCycle: cfg.adLinks || 5,
      completedCount: completed,
      requiredStaySec: cfg.adStaySec || 90,
      cooldownHours: cfg.adCooldownHours || 1,
      cooldownUntilMs,
      lastLinkStartMs: safeInt(win?.last_link_start_ms, 0)
    }
  });
}

async function handleStartAdLink(actor, env) {
  const gate = await requireActivePlan(env, actor);
  if (gate.error) return gate.error;
  const freshActor = gate.user;
  const now = Date.now();
  let win = await safeFirst(env, "SELECT * FROM user_ad_windows WHERE uid = ?", [freshActor.uid]);
  if (win && safeInt(win.cooldown_until_ms, 0) > now) {
    const mins = Math.ceil((safeInt(win.cooldown_until_ms, 0) - now) / 60000);
    return json({ success: false, message: `Ad links are renewing. Please come back in ${mins} minute(s).` }, 400);
  }
  if (win && safeInt(win.cooldown_until_ms, 0) > 0 && now >= safeInt(win.cooldown_until_ms, 0)) {
    await env.DB.prepare("UPDATE user_ad_windows SET completed_count = 0, cooldown_until_ms = 0, last_link_start_ms = ?, cycle_start_ms = ? WHERE uid = ?")
      .bind(now, now, freshActor.uid).run();
  } else {
    await env.DB.prepare(`
      INSERT INTO user_ad_windows (uid, cycle_start_ms, completed_count, last_link_start_ms, cooldown_until_ms)
      VALUES (?, ?, 0, ?, 0)
      ON CONFLICT(uid) DO UPDATE SET last_link_start_ms = excluded.last_link_start_ms
    `).bind(freshActor.uid, now, now).run();
  }
  return json({ success: true, data: { startedAtMs: now } });
}

async function handleAdViewReward(actor, env) {
  const gate = await requireActivePlan(env, actor);
  if (gate.error) return gate.error;
  const freshActor = gate.user;
  const cfg = PLAN_CONFIG[freshActor.active_plan] || PLAN_CONFIG.BASIC;
  const now = Date.now();
  const maxLinks = cfg.adLinks || 5;
  const staySec = cfg.adStaySec || 90;
  const cooldownMs = (cfg.adCooldownHours || 1) * 3600000;

  let win = await safeFirst(env, "SELECT * FROM user_ad_windows WHERE uid = ?", [freshActor.uid]);
  let completed = safeInt(win?.completed_count, 0);
  const cooldownUntil = safeInt(win?.cooldown_until_ms, 0);
  if (cooldownUntil > now) {
    const mins = Math.ceil((cooldownUntil - now) / 60000);
    return json({ success: false, message: `Ad cycle completed. Next reset in ${mins} minute(s).` }, 400);
  }
  if (cooldownUntil > 0 && now >= cooldownUntil) {
    completed = 0;
  }
  if (completed >= maxLinks) {
    const nextRenew = now + cooldownMs;
    await env.DB.prepare("UPDATE user_ad_windows SET cooldown_until_ms = ? WHERE uid = ?").bind(nextRenew, freshActor.uid).run();
    return json({ success: false, message: `All ${maxLinks} links completed. Resets in ${cfg.adCooldownHours || 1} hour(s).` }, 400);
  }
  const lastStart = safeInt(win?.last_link_start_ms, 0);
  if (lastStart > 0 && (now - lastStart) < (staySec - 5) * 1000) {
    const waitSec = Math.ceil(((staySec - 5) * 1000 - (now - lastStart)) / 1000);
    return json({ success: false, message: `Please stay on the ad page for ${waitSec} more second(s).` }, 400);
  }

  const nextCompleted = completed + 1;
  const nextCooldown = nextCompleted >= maxLinks ? (now + cooldownMs) : 0;
  await env.DB.prepare(`
    INSERT INTO user_ad_windows (uid, cycle_start_ms, completed_count, last_link_start_ms, cooldown_until_ms)
    VALUES (?, ?, ?, 0, ?)
    ON CONFLICT(uid) DO UPDATE SET completed_count = excluded.completed_count, last_link_start_ms = 0, cooldown_until_ms = excluded.cooldown_until_ms
  `).bind(freshActor.uid, now, nextCompleted, nextCooldown).run();

  const reward = cfg.adReward || 0.15;
  await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(reward, freshActor.uid).run();
  await insertTx(env, freshActor.uid, "AD_VIEW", `Ad View Reward ${nextCompleted}/${maxLinks} (${freshActor.active_plan})`, reward, true, 0);
  const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(freshActor.uid).first();
  return json({ success: true, message: `Reward ৳${reward.toFixed(2)} credited (${nextCompleted}/${maxLinks})`, data: mapUser(updated) });
}

async function handleRecordAdImpression(url, env) {
  const adId = String(url.searchParams.get("adId") || "").trim();
  if (adId) {
    try {
      await env.DB.prepare("UPDATE ad_banners SET view_count = view_count + 1 WHERE id = ?").bind(adId).run();
    } catch (_) {}
  }
  return json({ success: true, message: "Recorded" });
}

async function handleGetSmmPlatforms(env) {
  const rows = await safeSelect(env, "SELECT * FROM smm_platforms");
  return json({
    success: true,
    data: rows.map(r => mapSmmPlatform({ ...r, avail_emails: 0 }))
  });
}

async function handleClaimSmmEmail(_actor, _url, _env) {
  return json({ success: false, message: "SMM Email option has been disabled." }, 410);
}

async function handleMyClaimedSmmEmails(_actor, _env) {
  return json({ success: true, data: [] });
}

async function handleSubmitSmm(actor, request, env) {
  const gate = await requireActivePlan(env, actor);
  if (gate.error) return gate.error;
  const freshActor = gate.user;
  const b = await readJson(request);
  const p = await env.DB.prepare("SELECT * FROM smm_platforms WHERE id = ?").bind(b.platformId).first();
  if (!p) return json({ success: false, message: "SMM task not found" }, 404);
  const dailyLimit = safeInt(p.daily_limit_per_user, 0);
  if (dailyLimit > 0) {
    const todayKey = nowIso().slice(0, 10);
    const cntRow = await safeFirst(
      env,
      "SELECT COUNT(*) AS cnt FROM smm_submissions WHERE platform_id = ? AND user_uid = ? AND substr(created_at_iso, 1, 10) = ?",
      [p.id, freshActor.uid, todayKey]
    );
    if (safeInt(cntRow?.cnt, 0) >= dailyLimit) {
      return json({ success: false, message: `Daily limit reached for this SMM task (${dailyLimit}/day).` }, 400);
    }
  }
  if (safeInt(p.total_slots, 0) > 0) {
    const slotRes = await env.DB.prepare(
      "UPDATE smm_platforms SET remaining_slots = remaining_slots - 1 WHERE id = ? AND remaining_slots > 0"
    ).bind(p.id).run();
    if (!slotRes.meta?.changes) {
      return json({ success: false, message: "All slots for this SMM task are filled" }, 400);
    }
  }
  const entries = (b.entries && b.entries.length)
    ? b.entries
    : [{ label: "Credential", value: b.credential || "" }, { label: "Password", value: b.password || "" }].filter(e => e.value);
  await env.DB.prepare(`
    INSERT INTO smm_submissions (id, platform_id, platform_name, creator_uid, user_uid, user_name, entries_json, reward_price_bdt, status, created_at_iso)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', ?)
  `).bind(`smsub_${crypto.randomUUID().slice(0, 10)}`, p.id, p.name, p.creator_uid || "", freshActor.uid, freshActor.name, JSON.stringify(entries), p.reward_price_bdt, nowIso()).run();
  return json({ success: true, message: "SMM submitted" });
}

function getQuizRewardForPlan(planTier, rates = {}) {
  const tier = String(planTier || "NONE").toUpperCase();
  if (tier === "BASIC") return safeNum(rates.quizRewardBasicBdt, 2.0);
  if (tier === "STANDARD") return safeNum(rates.quizRewardStandardBdt, 4.0);
  if (tier === "PREMIUM") return safeNum(rates.quizRewardPremiumBdt, 6.0);
  return 0.0;
}

async function handleGetTodayQuiz(actor, env) {
  const freshActor = await enforcePlanLifecycle(env, actor);
  const todayKey = nowIso().slice(0, 10);
  const quizRow = await safeFirst(env, "SELECT * FROM daily_quizzes WHERE date_key = ?", [todayKey])
    || await safeFirst(env, "SELECT * FROM daily_quizzes ORDER BY date_key DESC LIMIT 1");
  const attempt = await safeFirst(
    env,
    "SELECT * FROM quiz_claims WHERE uid = ? AND (date_key = ? OR date_key = ?)",
    [freshActor.uid, todayKey, `LOCK_${todayKey}`]
  );
  const rates = await getSettingJson(env, "rates_config", {});
  const questions = quizRow ? safeParseJson(quizRow.questions_json, []) : [];
  const planReward = getQuizRewardForPlan(freshActor.active_plan, rates);
  const basicRewardBdt = safeNum(rates.quizRewardBasicBdt, 2.0);
  const standardRewardBdt = safeNum(rates.quizRewardStandardBdt, 4.0);
  const premiumRewardBdt = safeNum(rates.quizRewardPremiumBdt, 6.0);
  return json({
    success: true,
    data: {
      dateKey: todayKey,
      rewardBdt: planReward > 0 ? planReward : safeNum(quizRow?.reward_bdt, 4.0),
      basicRewardBdt,
      standardRewardBdt,
      premiumRewardBdt,
      alreadyAttemptedToday: Boolean(attempt),
      questions: questions.slice(0, 12).map(q => ({
        question: String(q.question || ""),
        options: Array.isArray(q.options) ? q.options.map(String).slice(0, 4) : [],
        correctIndex: safeInt(q.correctIndex, 0)
      }))
    }
  });
}

async function handleClaimQuiz(actor, request, env) {
  const gate = await requireActivePlan(env, actor);
  if (gate.error) return gate.error;
  const freshActor = gate.user;
  const now = Date.now();
  const todayKey = nowIso().slice(0, 10);

  const already = await safeFirst(
    env,
    "SELECT 1 FROM quiz_claims WHERE uid = ? AND (date_key = ? OR date_key = ?)",
    [freshActor.uid, todayKey, `LOCK_${todayKey}`]
  );
  if (already) {
    return json({ success: false, message: "You have already played today's quiz. Please come back tomorrow." }, 400);
  }

  const { correctCount, totalQuestions, timedOutOrWrong } = await readJson(request);
  const quizRow = await safeFirst(env, "SELECT questions_json, reward_bdt FROM daily_quizzes WHERE date_key = ?", [todayKey])
    || await safeFirst(env, "SELECT questions_json, reward_bdt FROM daily_quizzes ORDER BY date_key DESC LIMIT 1");
  const dbQuestions = quizRow ? safeParseJson(quizRow.questions_json, []) : [];
  const requiredCount = dbQuestions.length >= 12 ? 12 : Math.max(4, safeInt(totalQuestions, 12));

  if (timedOutOrWrong || Number(correctCount) < requiredCount) {
    await env.DB.prepare("INSERT OR REPLACE INTO quiz_claims (uid, date_key, reward_bdt, last_attempt_ms) VALUES (?, ?, 0, ?)")
      .bind(freshActor.uid, `LOCK_${todayKey}`, now).run();
    return json({
      success: true,
      message: "Wrong answer or timeout. Today's quiz is now closed.",
      data: mapUser(freshActor)
    });
  }

  const rates = await getSettingJson(env, "rates_config", {});
  const planReward = getQuizRewardForPlan(freshActor.active_plan, rates);
  const reward = planReward > 0 ? planReward : safeNum(quizRow?.reward_bdt, 4.0);
  await env.DB.prepare("INSERT INTO quiz_claims (uid, date_key, reward_bdt, last_attempt_ms) VALUES (?, ?, ?, ?)")
    .bind(freshActor.uid, todayKey, reward, now).run();
  await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(reward, freshActor.uid).run();
  await insertTx(env, freshActor.uid, "QUIZ_REWARD", `Daily Quiz ${requiredCount}/${requiredCount} (${freshActor.active_plan} · ${todayKey})`, reward, true, 0);
  const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(freshActor.uid).first();
  return json({ success: true, message: `Congratulations! Earned ৳${reward.toFixed(2)}`, data: mapUser(updated) });
}

async function handleJobFeed(url, env) {
  await runLazyAutoSweeps(env);
  const cat = url.searchParams.get("categoryId");
  const jobsRes = cat
    ? await safeSelect(env, "SELECT * FROM micro_jobs WHERE status = 'APPROVED' AND category_id = ?", [cat])
    : await safeSelect(env, "SELECT * FROM micro_jobs WHERE status = 'APPROVED'");
  const adsRes = await safeSelect(env, "SELECT * FROM ad_banners WHERE status = 'ACTIVE'");
  const drvRes = await safeSelect(env, "SELECT * FROM drive_offers");
  const topRes = await safeSelect(env, "SELECT * FROM topup_packages");
  const catRows = await safeSelect(env, "SELECT * FROM marketplace_categories WHERE target_type = 'JOB'");
  const categories = catRows.length
    ? catRows.map(c => ({ id: c.id, name: c.name }))
    : [
        { id: "social", name: "Social Tasks" },
        { id: "app", name: "App Testing" },
        { id: "review", name: "Reviews" },
        { id: "signup", name: "Signups" }
      ];
  return json({
    success: true,
    data: {
      categories,
      jobs: jobsRes.map(mapJob),
      publisherAds: adsRes.map(mapAd),
      driveOffers: drvRes.map(mapDrive),
      topUpPackages: topRes.map(mapTopUp)
    }
  });
}

async function handleCreateMicroJob(actor, request, env) {
  const b = await readJson(request);
  const base = Number(b.pricePerSlotBdt) * Number(b.totalSlots);
  const rates = await getSettingJson(env, "rates_config", { jobPostFeeRate: 0.10 });
  const feeRate = safeNum(rates.jobPostFeeRate, 0.10);
  const fee = base * feeRate;
  const total = base + fee;
  if (actor.balance_bdt < total) return json({ success: false, message: "Insufficient balance" }, 400);
  await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt - ? WHERE uid = ?").bind(total, actor.uid).run();
  const catRow = await safeFirst(env, "SELECT name FROM marketplace_categories WHERE id = ?", [b.categoryId || "social"]);
  const catName = catRow?.name || b.categoryName || b.categoryId || "General";
  const regionType = String(b.regionType || "LOCAL").toUpperCase() === "INTERNATIONAL" ? "INTERNATIONAL" : "LOCAL";
  const proofFieldsJson = JSON.stringify(Array.isArray(b.proofFields) ? b.proofFields : []);
  const id = `job_${crypto.randomUUID().slice(0, 8)}`;
  await env.DB.prepare(`
    INSERT INTO micro_jobs (id, publisher_uid, title, description, category_id, category_name, thumbnails_json, proof_fields_json, price_per_slot_bdt, total_slots, remaining_slots, status, region_type, created_at_ms)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', ?, ?)
  `).bind(id, actor.uid, b.title, b.description, b.categoryId || "social", catName, JSON.stringify(b.thumbnails || []), proofFieldsJson, b.pricePerSlotBdt, b.totalSlots, b.totalSlots, regionType, Date.now()).run();
  await insertTx(env, actor.uid, "JOB_POST", `Posted Job: ${b.title}`, base, false, fee);
  await addCompanyProfit(env, "jobPostFeesBdt", fee);
  const created = await env.DB.prepare("SELECT * FROM micro_jobs WHERE id = ?").bind(id).first();
  return json({ success: true, data: mapJob(created) });
}

async function handleSubmitMicroJob(actor, request, env) {
  const gate = await requireActivePlan(env, actor);
  if (gate.error) return gate.error;
  const freshActor = gate.user;
  const b = await readJson(request);
  const job = await env.DB.prepare("SELECT * FROM micro_jobs WHERE id = ?").bind(b.jobId).first();
  if (!job || job.remaining_slots <= 0) return json({ success: false, message: "No slots remaining" }, 400);
  const upd = await env.DB.prepare("UPDATE micro_jobs SET remaining_slots = remaining_slots - 1 WHERE id = ? AND remaining_slots > 0")
    .bind(job.id).run();
  if (!upd.meta?.changes) return json({ success: false, message: "No slots remaining" }, 400);
  const subId = `jsub_${crypto.randomUUID().slice(0, 8)}`;
  const now = Date.now();
  const entriesJson = JSON.stringify(Array.isArray(b.proofEntries) ? b.proofEntries : []);
  await env.DB.prepare("INSERT INTO job_submissions (id, job_id, worker_uid, proof_text, proof_media_url, proof_entries_json, status, created_at_iso, created_at_ms) VALUES (?, ?, ?, ?, ?, ?, 'PENDING', ?, ?)")
    .bind(subId, job.id, freshActor.uid, b.proofText || "", bVal(b.proofMediaUrl), entriesJson, nowIso(), now).run();
  if (job.publisher_uid) {
    await createNotification(env, job.publisher_uid, "New Job Submission", `${freshActor.name || freshActor.uid} submitted proof for '${job.title}'.`, "JOB_SUBMISSION", subId);
  }
  return json({ success: true, message: "Submitted for publisher review" });
}

async function handleMobileRecharge(actor, request, env) {
  const b = await readJson(request);
  const amount = Number(b.amountBdt || 0);
  if (actor.balance_bdt < amount) return json({ success: false, message: "Insufficient balance" }, 400);
  let cashback = 0;
  if (b.driveOfferId) {
    const drv = await env.DB.prepare("SELECT * FROM drive_offers WHERE id = ?").bind(b.driveOfferId).first();
    if (drv) cashback = Number(drv.commission_profit_bdt || 0);
  }
  const rcId = `rc_${crypto.randomUUID().slice(0, 8)}`;
  await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt - ? WHERE uid = ?").bind(amount, actor.uid).run();
  await env.DB.prepare(`
    INSERT INTO recharge_topups (id, uid, request_type, operator_or_game, target_number_or_game_uid, amount_bdt, cashback_bdt, status)
    VALUES (?, ?, ?, ?, ?, ?, ?, 'PENDING')
  `).bind(rcId, actor.uid, b.driveOfferId ? "DRIVE_OFFER" : "MOBILE_RECHARGE", b.operatorName, b.mobileNumber, amount, cashback).run();
  await insertTx(env, actor.uid, "MOBILE_RECHARGE", `${b.operatorName} (${b.mobileNumber})`, amount, false, 0, "PENDING", rcId);
  const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(actor.uid).first();
  return json({ success: true, data: mapUser(updated) });
}

async function handleGameTopUp(actor, request, env) {
  const b = await readJson(request);
  const pkg = await env.DB.prepare("SELECT * FROM topup_packages WHERE id = ?").bind(b.packageId).first();
  if (!pkg) return json({ success: false, message: "TopUp package not found" }, 404);
  const priceBdt = safeNum(pkg.price_bdt, 0);
  if (actor.balance_bdt < priceBdt) return json({ success: false, message: "Insufficient balance" }, 400);
  const gtId = `gt_${crypto.randomUUID().slice(0, 8)}`;
  await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt - ? WHERE uid = ?").bind(priceBdt, actor.uid).run();
  await env.DB.prepare(`
    INSERT INTO recharge_topups (id, uid, request_type, operator_or_game, target_number_or_game_uid, amount_bdt, cashback_bdt, status)
    VALUES (?, ?, 'GAME_TOPUP', ?, ?, ?, ?, 'PENDING')
  `).bind(gtId, actor.uid, `${b.gameName} ${pkg.diamonds_label}`, b.playerGameUid, priceBdt, safeNum(pkg.cashback_bdt, 0)).run();
  await insertTx(env, actor.uid, "GAME_TOPUP", `${b.gameName} (${b.playerGameUid})`, priceBdt, false, 0, "PENDING", gtId);
  const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(actor.uid).first();
  return json({ success: true, data: mapUser(updated) });
}

async function handleResellingFeed(url, env) {
  await runLazyAutoSweeps(env);
  const cat = url.searchParams.get("category");
  const code = url.searchParams.get("code");
  let rows = await safeSelect(
    env,
    `SELECT p.*, COALESCE(NULLIF(u.organization_name, ''), u.name, '') AS pub_org_name,
      COALESCE(NULLIF(u.organization_photo_url, ''), u.profile_photo_url) AS pub_org_photo
     FROM resell_products p LEFT JOIN users u ON p.publisher_uid = u.uid WHERE p.status = 'APPROVED'`
  );
  let prods = rows.map(mapProduct);
  if (cat) prods = prods.filter(p => p.category.toLowerCase() === cat.toLowerCase());
  if (code) prods = prods.filter(p => p.productCode.toLowerCase().includes(code.toLowerCase()) || p.title.toLowerCase().includes(code.toLowerCase()));
  const banners = (await safeSelect(env, "SELECT * FROM home_banners")).map(r => ({ id: r.id, imageUrl: r.image_url, title: r.title, targetUrl: r.target_url || null }));
  const ads = (await safeSelect(env, "SELECT * FROM ad_banners WHERE status = 'ACTIVE'")).map(mapAd);
  const catRows = await safeSelect(env, "SELECT name FROM marketplace_categories WHERE target_type = 'PRODUCT'");
  const categories = [...new Set([...catRows.map(c => c.name), ...rows.map(r => r.category)].filter(Boolean))];
  return json({ success: true, data: { banners, ads, categories, products: prods } });
}

async function handlePlaceResellOrder(actor, request, env) {
  const gate = await requireActivePlan(env, actor);
  if (gate.error) return gate.error;
  const freshActor = gate.user;
  const b = await readJson(request);
  const p = await env.DB.prepare("SELECT * FROM resell_products WHERE id = ?").bind(b.productId).first();
  if (!p || p.stock_slots <= 0) return json({ success: false, message: "Product out of stock" }, 400);
  const adminPrice = safeNum(p.admin_price_bdt, 0);
  const resellPrice = Math.max(adminPrice, safeNum(p.resell_price_bdt, 0));
  const commission = Math.max(0, resellPrice - adminPrice);
  if (freshActor.balance_bdt < resellPrice) {
    return json({ success: false, message: `Insufficient balance (${resellPrice} BDT required)` }, 400);
  }
  const stockRes = await env.DB.prepare("UPDATE resell_products SET stock_slots = stock_slots - 1 WHERE id = ? AND stock_slots > 0").bind(p.id).run();
  if (!stockRes?.meta?.changes) return json({ success: false, message: "Product out of stock" }, 400);

  await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt - ? WHERE uid = ?").bind(resellPrice, freshActor.uid).run();
  if (p.publisher_uid) {
    await env.DB.prepare("UPDATE users SET pending_balance_bdt = pending_balance_bdt + ? WHERE uid = ?").bind(adminPrice, p.publisher_uid).run();
  }
  const oid = `ord_${crypto.randomUUID().slice(0, 8)}`;
  const iso = nowIso();
  const now = Date.now();
  const fullAddr = b.customerAddress || [b.customerVillage, b.customerUpazila, b.customerDistrict, b.customerDivision, b.customerCountry].filter(Boolean).join(", ");
  await env.DB.prepare(`
    INSERT INTO resell_orders (id, product_code, product_title, buyer_uid, customer_name, customer_mobile, customer_address, customer_email,
      customer_village, customer_upazila, customer_district, customer_division, customer_country, customer_gender, selected_variants_json,
      paid_bdt, cashback_credited_bdt, held_released, status, created_at_iso, created_at_ms, publisher_uid, admin_price_bdt)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, 'PENDING', ?, ?, ?, ?)
  `).bind(
    oid, p.product_code, p.title, freshActor.uid, b.customerName, b.customerMobile, fullAddr, bVal(b.customerEmail),
    String(b.customerVillage || ""), String(b.customerUpazila || ""), String(b.customerDistrict || ""),
    String(b.customerDivision || ""), String(b.customerCountry || ""), String(b.customerGender || ""),
    JSON.stringify(Array.isArray(b.selectedVariants) ? b.selectedVariants : []),
    resellPrice, commission, iso, now, p.publisher_uid || "", adminPrice
  ).run();
  await insertTx(env, freshActor.uid, "RESELL_ORDER", `Order ${p.title} (Escrow)`, resellPrice, false, 0, "PENDING", oid);
  if (p.publisher_uid) {
    await createNotification(env, p.publisher_uid, "New Reselling Order", `New order for '${p.title}' (${adminPrice} BDT added to pending balance). Confirm delivery within 5 days.`, "RESELL_ORDER", oid);
  }
  return json({
    success: true,
    data: {
      id: oid, productCode: p.product_code, productTitle: p.title, buyerUid: freshActor.uid,
      customerName: b.customerName, customerMobile: b.customerMobile, customerAddress: fullAddr,
      customerEmail: b.customerEmail || null,
      customerVillage: b.customerVillage || "", customerUpazila: b.customerUpazila || "",
      customerDistrict: b.customerDistrict || "", customerDivision: b.customerDivision || "",
      customerCountry: b.customerCountry || "", customerGender: b.customerGender || "",
      selectedVariants: Array.isArray(b.selectedVariants) ? b.selectedVariants : [],
      paidBdt: resellPrice, cashbackCreditedBdt: 0,
      status: "PENDING", createdAtIso: iso, publisherUid: p.publisher_uid || "", adminPriceBdt: adminPrice
    }
  });
}

async function handleMyResellOrders(actor, env) {
  await runLazyAutoSweeps(env);
  const rows = await safeSelect(
    env,
    `SELECT o.*, COALESCE(NULLIF(o.publisher_uid, ''), p.publisher_uid, '') AS eff_pub_uid,
      COALESCE(NULLIF(o.admin_price_bdt, 0), p.admin_price_bdt, o.paid_bdt) AS eff_admin_price
     FROM resell_orders o LEFT JOIN resell_products p ON o.product_code = p.product_code
     WHERE o.buyer_uid = ? ORDER BY o.created_at_iso DESC`,
    [actor.uid]
  );
  return json({
    success: true,
    data: rows.map(o => ({
      id: o.id, productCode: o.product_code, productTitle: o.product_title, buyerUid: o.buyer_uid,
      customerName: o.customer_name, customerMobile: o.customer_mobile, customerAddress: o.customer_address,
      customerEmail: o.customer_email,
      customerVillage: o.customer_village || "", customerUpazila: o.customer_upazila || "",
      customerDistrict: o.customer_district || "", customerDivision: o.customer_division || "",
      customerCountry: o.customer_country || "", customerGender: o.customer_gender || "",
      selectedVariants: safeParseJson(o.selected_variants_json, []),
      paidBdt: safeNum(o.paid_bdt, 0),
      cashbackCreditedBdt: o.status === "DELIVERED" || o.status === "CONFIRMED" ? safeNum(o.cashback_credited_bdt, 0) : 0,
      status: o.status, createdAtIso: o.created_at_iso,
      publisherUid: o.eff_pub_uid || "", adminPriceBdt: safeNum(o.eff_admin_price, 0)
    }))
  });
}

async function handleGetPublisherChat(actor, url, env) {
  const buyerUid = String(url.searchParams.get("buyerUid") || "").trim();
  const publisherUid = String(url.searchParams.get("publisherUid") || "").trim();
  if (!buyerUid || !publisherUid) return json({ success: false, message: "Buyer and Publisher UIDs required" }, 400);
  if (actor.uid !== buyerUid && actor.uid !== publisherUid && !["ADMIN", "SUPER_ADMIN"].includes(actor.role)) {
    return forbidden();
  }
  const rows = await safeSelect(
    env,
    "SELECT * FROM publisher_chats WHERE buyer_uid = ? AND publisher_uid = ? ORDER BY created_at_iso ASC LIMIT 120",
    [buyerUid, publisherUid]
  );
  return json({
    success: true,
    data: rows.map(m => ({
      id: m.id, contextId: m.context_id || "", buyerUid: m.buyer_uid, publisherUid: m.publisher_uid,
      senderUid: m.sender_uid, senderName: m.sender_name || "", messageType: m.message_type || "TEXT",
      content: m.content || "", voiceDurationSec: safeInt(m.voice_duration_sec, 0), createdAtIso: m.created_at_iso
    }))
  });
}

async function handleSendPublisherChat(actor, request, env) {
  let freshActor = actor;
  if (normalizeEnum(actor.role, ["USER", "PUBLISHER", "MODERATOR", "ADMIN", "SUPER_ADMIN"], "USER") === "USER") {
    const gate = await requireActivePlan(env, actor);
    if (gate.error) return gate.error;
    freshActor = gate.user;
  }
  const b = await readJson(request);
  const buyerUid = String(b.buyerUid || "").trim();
  const publisherUid = String(b.publisherUid || "").trim();
  if (!buyerUid || !publisherUid || !b.content) return json({ success: false, message: "Invalid chat message" }, 400);
  if (freshActor.uid !== buyerUid && freshActor.uid !== publisherUid && !["ADMIN", "SUPER_ADMIN"].includes(freshActor.role)) {
    return forbidden();
  }
  const id = `pchat_${crypto.randomUUID().slice(0, 10)}`;
  const iso = nowIso();
  const mType = b.messageType === "VOICE" ? "VOICE" : "TEXT";
  const dur = safeInt(b.voiceDurationSec, 0);
  await env.DB.prepare(`
    INSERT INTO publisher_chats (id, context_id, buyer_uid, publisher_uid, sender_uid, sender_name, message_type, content, voice_duration_sec, created_at_iso)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
  `).bind(id, b.contextId || "", buyerUid, publisherUid, freshActor.uid, freshActor.name || freshActor.uid, mType, b.content, dur, iso).run();
  return json({
    success: true,
    data: {
      id, contextId: b.contextId || "", buyerUid, publisherUid,
      senderUid: freshActor.uid, senderName: freshActor.name || freshActor.uid,
      messageType: mType, content: b.content, voiceDurationSec: dur, createdAtIso: iso
    }
  });
}

async function handleSubmitTicket(actor, request, env) {
  const b = await readJson(request);
  await env.DB.prepare("INSERT INTO support_tickets (id, uid, type, title, description, telegram_username, status) VALUES (?, ?, ?, ?, ?, ?, 'OPEN')")
    .bind(`tkt_${crypto.randomUUID().slice(0, 8)}`, actor.uid, b.type || "SUPPORT", b.title || "", b.description || "", b.telegramUsername || "").run();
  return json({ success: true, message: "Submitted" });
}

async function handleSubmitFeedback(actor, request, env) {
  const b = await readJson(request);
  await env.DB.prepare("INSERT INTO feedbacks (id, uid, stars, comment, created_at_iso) VALUES (?, ?, ?, ?, ?)")
    .bind(`fb_${crypto.randomUUID().slice(0, 8)}`, actor.uid, Number(b.stars || 5), b.comment || "", nowIso()).run();
  return json({ success: true, message: "Saved" });
}

// ---------------- Publisher ----------------

async function handlePublisherDashboard(actor, env) {
  await runLazyAutoSweeps(env);
  const freshActor = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(actor.uid).first() || actor;
  const jobs = (await safeSelect(env, "SELECT * FROM micro_jobs WHERE publisher_uid = ?", [freshActor.uid])).map(mapJob);
  const ads = (await safeSelect(env, "SELECT * FROM ad_banners WHERE publisher_uid = ?", [freshActor.uid])).map(mapAd);
  const prods = (await safeSelect(env, "SELECT * FROM resell_products WHERE publisher_uid = ?", [freshActor.uid])).map(mapProduct);
  const orderRows = await safeSelect(
    env,
    `SELECT o.*, COALESCE(NULLIF(o.publisher_uid, ''), p.publisher_uid, '') AS eff_pub_uid,
      COALESCE(NULLIF(o.admin_price_bdt, 0), p.admin_price_bdt, o.paid_bdt) AS eff_admin_price
     FROM resell_orders o LEFT JOIN resell_products p ON o.product_code = p.product_code
     WHERE o.publisher_uid = ? OR p.publisher_uid = ?
     ORDER BY o.created_at_iso DESC LIMIT 100`,
    [freshActor.uid, freshActor.uid]
  );
  const orders = orderRows.map(o => ({
    id: o.id, productCode: o.product_code, productTitle: o.product_title, buyerUid: o.buyer_uid,
    customerName: o.customer_name, customerMobile: o.customer_mobile, customerAddress: o.customer_address,
    customerEmail: o.customer_email,
    customerVillage: o.customer_village || "", customerUpazila: o.customer_upazila || "",
    customerDistrict: o.customer_district || "", customerDivision: o.customer_division || "",
    customerCountry: o.customer_country || "", customerGender: o.customer_gender || "",
    selectedVariants: safeParseJson(o.selected_variants_json, []),
    paidBdt: safeNum(o.paid_bdt, 0), cashbackCreditedBdt: safeNum(o.cashback_credited_bdt, 0),
    status: o.status, createdAtIso: o.created_at_iso,
    publisherUid: o.eff_pub_uid || freshActor.uid, adminPriceBdt: safeNum(o.eff_admin_price, 0)
  }));
  const subRows = await safeSelect(
    env,
    `SELECT s.*, j.title AS job_title, j.publisher_uid AS job_pub_uid, j.price_per_slot_bdt AS reward_bdt,
      COALESCE(u.name, '') AS worker_name
     FROM job_submissions s
     INNER JOIN micro_jobs j ON s.job_id = j.id
     LEFT JOIN users u ON s.worker_uid = u.uid
     WHERE j.publisher_uid = ?
     ORDER BY s.created_at_iso DESC LIMIT 120`,
    [freshActor.uid]
  );
  const myJobSubmissions = subRows.map(s => ({
    id: s.id, jobId: s.job_id, jobTitle: s.job_title || "", publisherUid: s.job_pub_uid || freshActor.uid,
    workerUid: s.worker_uid, workerName: s.worker_name || "", proofText: s.proof_text || "",
    proofMediaUrl: s.proof_media_url || null,
    proofEntries: safeParseJson(s.proof_entries_json, []),
    rewardBdt: safeNum(s.reward_bdt, 0),
    status: s.status || "PENDING", createdAtIso: s.created_at_iso || ""
  }));
  const allCats = (await safeSelect(env, "SELECT * FROM marketplace_categories")).map(c => ({
    id: c.id, targetType: c.target_type, name: c.name
  }));
  return json({
    success: true,
    data: {
      profile: mapUser(freshActor),
      myJobs: jobs,
      myAds: ads,
      myProducts: prods,
      myOrders: orders,
      myJobSubmissions,
      jobCategories: allCats.filter(c => c.targetType === "JOB"),
      productCategories: allCats.filter(c => c.targetType === "PRODUCT")
    }
  });
}

async function handlePublisherReviewJobSubmission(actor, request, env) {
  const b = await readJson(request);
  const sub = await safeFirst(
    env,
    `SELECT s.*, j.publisher_uid, j.title AS job_title, j.price_per_slot_bdt, j.total_slots
     FROM job_submissions s INNER JOIN micro_jobs j ON s.job_id = j.id WHERE s.id = ?`,
    [b.targetId]
  );
  if (!sub) return json({ success: false, message: "Submission not found" }, 404);
  if (sub.publisher_uid !== actor.uid && !["ADMIN", "SUPER_ADMIN"].includes(actor.role)) return forbidden();
  if (sub.status !== "PENDING") return json({ success: false, message: "Already reviewed" }, 400);

  const nextStatus = b.status === "APPROVED" ? "APPROVED" : "REJECTED";
  const upd = await env.DB.prepare("UPDATE job_submissions SET status = ? WHERE id = ? AND status = 'PENDING'")
    .bind(nextStatus, sub.id).run();
  if (!upd?.meta?.changes) return json({ success: false, message: "Already reviewed" }, 400);

    if (nextStatus === "APPROVED") {
    await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(sub.price_per_slot_bdt, sub.worker_uid).run();
    await insertTx(env, sub.worker_uid, "MICRO_JOB_REWARD", `Task Approved: ${sub.job_title}`, sub.price_per_slot_bdt, true, 0);
    await createNotification(env, sub.worker_uid, "Job Approved", `Your submission for '${sub.job_title}' was approved (+৳${sub.price_per_slot_bdt}).`, "JOB_APPROVED", sub.id);
  } else {
    await env.DB.prepare("UPDATE micro_jobs SET remaining_slots = MIN(total_slots, remaining_slots + 1) WHERE id = ?")
      .bind(sub.job_id).run();
    await createNotification(env, sub.worker_uid, "Job Rejected", `Your submission for '${sub.job_title}' was not accepted.`, "JOB_REJECTED", sub.id);
  }
  return json({ success: true, message: `Submission ${nextStatus}` });
}

async function handlePublisherConfirmOrder(actor, request, env) {
  const b = await readJson(request);
  const order = await safeFirst(
    env,
    `SELECT o.*, COALESCE(NULLIF(o.publisher_uid, ''), p.publisher_uid, '') AS eff_pub_uid,
      COALESCE(NULLIF(o.admin_price_bdt, 0), p.admin_price_bdt, o.paid_bdt) AS eff_admin_price
     FROM resell_orders o LEFT JOIN resell_products p ON o.product_code = p.product_code WHERE o.id = ?`,
    [b.targetId]
  );
  if (!order) return json({ success: false, message: "Order not found" }, 404);
  if (order.eff_pub_uid !== actor.uid && !["ADMIN", "SUPER_ADMIN"].includes(actor.role)) return forbidden();
  if (order.status !== "PENDING") return json({ success: false, message: "Order already finalized" }, 400);

  const reqStatus = String(b.status || "").toUpperCase();
  const isDelivery = reqStatus === "DELIVERED" || reqStatus === "CONFIRMED" || reqStatus === "APPROVED";
  const pubUid = order.eff_pub_uid || actor.uid;
  const adminPrice = safeNum(order.eff_admin_price, 0);
  const commission = safeNum(order.cashback_credited_bdt, 0);

  if (isDelivery) {
    const upd = await env.DB.prepare("UPDATE resell_orders SET status = 'DELIVERED', held_released = 1 WHERE id = ? AND status = 'PENDING'")
      .bind(order.id).run();
    if (!upd?.meta?.changes) return json({ success: false, message: "Order already finalized" }, 400);

    await env.DB.prepare("UPDATE transactions SET status = 'COMPLETED' WHERE uid = ? AND type = 'RESELL_ORDER' AND status = 'PENDING' AND (ref_id = ? OR ABS(amount_bdt - ?) < 0.01)")
      .bind(order.buyer_uid, order.id, safeNum(order.paid_bdt, 0)).run();

    if (pubUid && adminPrice > 0) {
      await env.DB.prepare("UPDATE users SET pending_balance_bdt = MAX(0, pending_balance_bdt - ?), balance_bdt = balance_bdt + ? WHERE uid = ?")
        .bind(adminPrice, adminPrice, pubUid).run();
      await insertTx(env, pubUid, "RESELL_ESCROW_RELEASE", `Product Delivered (${order.product_code})`, adminPrice, true, 0, "COMPLETED", order.id);
    }
    if (commission > 0) {
      await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(commission, order.buyer_uid).run();
      await insertTx(env, order.buyer_uid, "CASHBACK", `Reselling Profit (${order.product_code})`, commission, true, 0, "COMPLETED", order.id);
    }
    await createNotification(env, order.buyer_uid, "Order Delivered", `Your order '${order.product_title}' is delivered and profit (+৳${commission}) was credited.`, "RESELL_DELIVERED", order.id);
    return json({ success: true, message: "Product delivered; escrow and buyer profit released" });
  } else {
    const upd = await env.DB.prepare("UPDATE resell_orders SET status = 'REJECTED', held_released = 1 WHERE id = ? AND status = 'PENDING'")
      .bind(order.id).run();
    if (!upd?.meta?.changes) return json({ success: false, message: "Order already finalized" }, 400);

    await env.DB.prepare("UPDATE transactions SET status = 'REFUNDED' WHERE uid = ? AND type = 'RESELL_ORDER' AND status = 'PENDING' AND (ref_id = ? OR ABS(amount_bdt - ?) < 0.01)")
      .bind(order.buyer_uid, order.id, safeNum(order.paid_bdt, 0)).run();

    if (pubUid && adminPrice > 0) {
      await env.DB.prepare("UPDATE users SET pending_balance_bdt = MAX(0, pending_balance_bdt - ?) WHERE uid = ?")
        .bind(adminPrice, pubUid).run();
    }
    const refund = safeNum(order.paid_bdt, 0);
    if (refund > 0) {
      await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(refund, order.buyer_uid).run();
      await insertTx(env, order.buyer_uid, "RESELL_REFUND", `Order Refund (${order.product_code})`, refund, true, 0);
    }
    await env.DB.prepare("UPDATE resell_products SET stock_slots = stock_slots + 1 WHERE product_code = ?").bind(order.product_code).run();
    await createNotification(env, order.buyer_uid, "Order Cancelled & Refunded", `Your order '${order.product_title}' was cancelled and ৳${refund} was refunded.`, "RESELL_REFUND", order.id);
    return json({ success: true, message: "Order rejected and buyer refunded" });
  }
}

function resolveAdPackage(packageCode) {
  const code = String(packageCode || "").trim().toUpperCase();
  const presets = {
    FREE: { price: 0, hours: 168, days: 7 },
    HOURS_12: { price: 100, hours: 12, days: 1 },
    DAY_1: { price: 200, hours: 24, days: 1 },
    ONE_DAY: { price: 200, hours: 24, days: 1 },
    WEEK_1: { price: 500, hours: 168, days: 7 },
    TEN_DAYS: { price: 300, hours: 240, days: 10 },
    DAYS_15: { price: 1000, hours: 360, days: 15 },
    FIFTEEN_DAYS: { price: 1000, hours: 360, days: 15 },
    MONTH_1: { price: 2000, hours: 720, days: 30 },
    ONE_MONTH: { price: 2000, hours: 720, days: 30 },
    ONE_YEAR: { price: 5000, hours: 8760, days: 365 }
  };
  if (presets[code]) return presets[code];
  const m = /^MONTHS_(\d+)$/.exec(code);
  if (m) {
    const months = Math.max(1, Math.min(36, parseInt(m[1], 10)));
    return {
      price: 2000 + Math.max(0, months - 1) * 1000,
      hours: months * 720,
      days: months * 30
    };
  }
  return { price: 200, hours: 24, days: 1 };
}

async function handleCreateAd(actor, request, env) {
  const b = await readJson(request);
  const pkg = resolveAdPackage(b.packageCode);
  if (pkg.price > 0 && actor.balance_bdt < pkg.price) {
    return json({ success: false, message: `Insufficient balance (${pkg.price} BDT required)` }, 400);
  }
  if (pkg.price > 0) {
    await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt - ? WHERE uid = ?").bind(pkg.price, actor.uid).run();
    await insertTx(env, actor.uid, "AD_POST", `Sponsored Ad (${b.packageCode || "DAY_1"})`, pkg.price, false, 0);
    await addCompanyProfit(env, "adRevenueBdt", pkg.price);
  }
  const id = `ad_${crypto.randomUUID().slice(0, 8)}`;
  await env.DB.prepare(`
    INSERT INTO ad_banners (id, publisher_uid, media_url, is_video, title, duration_days, duration_hours, status, target_url, view_count, created_at_ms)
    VALUES (?, ?, ?, ?, ?, ?, ?, 'PENDING', ?, 0, ?)
  `).bind(id, actor.uid, b.mediaUrl, b.isVideo ? 1 : 0, b.title, pkg.days, pkg.hours, bVal(b.targetUrl), Date.now()).run();
  const created = await env.DB.prepare("SELECT * FROM ad_banners WHERE id = ?").bind(id).first();
  return json({ success: true, data: mapAd(created) });
}

async function handleCreateProduct(actor, request, env) {
  const b = await readJson(request);
  const adminPrice = safeNum(b.adminPriceBdt, 0);
  const resellPrice = safeNum(b.resellPriceBdt, 0);
  if (adminPrice <= 0 || resellPrice < adminPrice) {
    return json({ success: false, message: "Resell price must be >= Publisher (Admin) price" }, 400);
  }
  const fee = Math.round(adminPrice * 0.10 * 100) / 100;
  if (actor.balance_bdt < fee) return json({ success: false, message: `${fee.toFixed(2)} BDT (10%) placement fee required` }, 400);
  await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt - ? WHERE uid = ?").bind(fee, actor.uid).run();
  const id = `prod_${crypto.randomUUID().slice(0, 8)}`;
  const code = `FL-${Math.floor(100 + Math.random() * 900)}`;
  const regionType = String(b.regionType || "LOCAL").toUpperCase() === "INTERNATIONAL" ? "INTERNATIONAL" : "LOCAL";
  const variantsJson = JSON.stringify(Array.isArray(b.variants) ? b.variants : []);
  await env.DB.prepare(`
    INSERT INTO resell_products (id, product_code, publisher_uid, title, description, category, images_json, variants_json, admin_price_bdt, resell_price_bdt, stock_slots, region_type, status, created_at_ms)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', ?)
  `).bind(id, code, actor.uid, b.title, b.description, b.category, JSON.stringify(b.images || []), variantsJson, adminPrice, resellPrice, safeInt(b.stockSlots, 1), regionType, Date.now()).run();
  await insertTx(env, actor.uid, "PRODUCT_POST", `Product Placement Fee (${code}, 10%)`, fee, false, 0);
  await addCompanyProfit(env, "productPostFeesBdt", fee);
  const created = await env.DB.prepare("SELECT * FROM resell_products WHERE id = ?").bind(id).first();
  return json({ success: true, data: mapProduct(created) });
}

// ---------------- Discover E2E, Stories, Admins, Groups & P2P Calls ----------------

function isPremiumOrStaff(user) {
  const role = normalizeEnum(user.role, ["USER", "PUBLISHER", "MODERATOR", "ADMIN", "SUPER_ADMIN"], "USER");
  if (["ADMIN", "SUPER_ADMIN", "MODERATOR"].includes(role)) return true;
  const plan = normalizeEnum(user.active_plan, ["NONE", "BASIC", "STANDARD", "PREMIUM"], "NONE");
  return plan === "PREMIUM" && !safeBool(user.plan_expired);
}

async function handlePublishE2EKey(actor, request, env) {
  const { publicKeyBase64 } = await readJson(request);
  await env.DB.prepare("UPDATE users SET e2e_public_key = ? WHERE uid = ?").bind(publicKeyBase64 || "", actor.uid).run();
  return json({ success: true, message: "E2E key published" });
}

async function handleLookupPeer(actor, url, env) {
  const uid = String(url.searchParams.get("uid") || "").trim();
  const u = await env.DB.prepare("SELECT uid, name, role, profile_photo_url, e2e_public_key, active_plan FROM users WHERE uid = ?").bind(uid).first();
  if (!u) return json({ success: false, message: "UID not found" }, 404);
  const isActorStaff = ["MODERATOR", "ADMIN", "SUPER_ADMIN"].includes(actor.role);
  const isActorPremium = actor.active_plan === "PREMIUM" && !safeBool(actor.plan_expired);
  const targetRole = normalizeEnum(u.role, ["USER", "PUBLISHER", "MODERATOR", "ADMIN", "SUPER_ADMIN"], "USER");
  if (!isActorStaff && !isActorPremium && actor.role === "USER" && targetRole === "USER") {
    return json({ success: false, message: "Upgrade to Premium Plan to search and message other users directly by UID." }, 403);
  }
  return json({
    success: true,
    data: {
      uid: u.uid, name: u.name, photoUrl: u.profile_photo_url,
      publicKeyBase64: u.e2e_public_key || "", activePlan: u.active_plan, role: u.role || "USER"
    }
  });
}

async function handleGetDiscoverAdmins(env) {
  const rows = await safeSelect(
    env,
    "SELECT uid, name, profile_photo_url, e2e_public_key, active_plan, role FROM users WHERE role IN ('ADMIN', 'SUPER_ADMIN') AND account_status = 'ACTIVE' ORDER BY serial_number ASC"
  );
  return json({
    success: true,
    data: rows.map(u => ({
      uid: u.uid, name: `${u.name} (${u.role === "SUPER_ADMIN" ? "Super Admin" : "Admin"})`,
      photoUrl: u.profile_photo_url, publicKeyBase64: u.e2e_public_key || "", activePlan: u.active_plan || "PREMIUM"
    }))
  });
}

async function handleSendRelay(actor, request, env) {
  const freshActor = await enforcePlanLifecycle(env, actor);
  const b = await readJson(request);
  const recipient = await safeFirst(env, "SELECT uid, role FROM users WHERE uid = ?", [b.recipientUid]);
  if (!recipient) return json({ success: false, message: "Recipient UID not found" }, 404);
  const actorRole = normalizeEnum(freshActor.role, ["USER", "PUBLISHER", "MODERATOR", "ADMIN", "SUPER_ADMIN"], "USER");
  const recipRole = normalizeEnum(recipient.role, ["USER", "PUBLISHER", "MODERATOR", "ADMIN", "SUPER_ADMIN"], "USER");
  if (actorRole === "USER") {
    const isPrem = freshActor.active_plan === "PREMIUM" && !safeBool(freshActor.plan_expired);
    if (recipRole === "USER" && !isPrem) {
      return json({ success: false, message: "Upgrade to Premium Plan to message other users directly." }, 403);
    }
    const gate = await requireActivePlan(env, freshActor);
    if (gate.error) return gate.error;
  }
  await env.DB.prepare(`
    INSERT INTO e2e_relay (id, sender_uid, sender_name, recipient_uid, message_type, ciphertext_base64, sender_public_key_base64, timestamp_millis, delivered)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0)
  `).bind(b.id || `msg_${crypto.randomUUID().slice(0, 10)}`, freshActor.uid, freshActor.name, b.recipientUid, b.messageType || "TEXT", b.ciphertextBase64 || "", b.senderPublicKeyBase64 || "", b.timestampMillis || Date.now()).run();
  return json({ success: true, message: "Relayed" });
}

async function handlePollRelay(actor, env) {
  const rows = await safeSelect(env, "SELECT * FROM e2e_relay WHERE recipient_uid = ? AND delivered = 0 ORDER BY timestamp_millis ASC LIMIT 100", [actor.uid]);
  if (rows.length > 0) {
    await env.DB.prepare("UPDATE e2e_relay SET delivered = 1 WHERE recipient_uid = ? AND delivered = 0").bind(actor.uid).run();
  }
  return json({
    success: true,
    data: rows.map(r => ({
      id: r.id, senderUid: r.sender_uid, senderName: r.sender_name, recipientUid: r.recipient_uid,
      messageType: r.message_type, ciphertextBase64: r.ciphertext_base64,
      senderPublicKeyBase64: r.sender_public_key_base64, timestampMillis: r.timestamp_millis
    }))
  });
}

async function handleGetStories(env) {
  const rows = await safeSelect(env, "SELECT * FROM stories ORDER BY created_at_iso DESC LIMIT 50");
  return json({
    success: true,
    data: rows.map(s => ({
      id: s.id, uid: s.uid, authorName: s.author_name, authorPhotoUrl: s.author_photo_url,
      mediaUrl: s.media_url, caption: s.caption, createdAtIso: s.created_at_iso
    }))
  });
}

async function handlePostStory(actor, request, env) {
  const freshActor = await enforcePlanLifecycle(env, actor);
  if (!isPremiumOrStaff(freshActor)) {
    return json({ success: false, message: "Posting Stories requires an active Premium plan" }, 403);
  }
  const b = await readJson(request);
  const id = `sty_${crypto.randomUUID().slice(0, 8)}`;
  const iso = nowIso();
  await env.DB.prepare("INSERT INTO stories (id, uid, author_name, author_photo_url, media_url, caption, created_at_iso) VALUES (?, ?, ?, ?, ?, ?, ?)")
    .bind(id, freshActor.uid, freshActor.name, bVal(freshActor.profile_photo_url), b.mediaUrl || "", b.caption || "", iso).run();
  return json({
    success: true,
    data: { id, uid: freshActor.uid, authorName: freshActor.name, authorPhotoUrl: freshActor.profile_photo_url, mediaUrl: b.mediaUrl || "", caption: b.caption || "", createdAtIso: iso }
  });
}

// ---------------- Discover Groups & Group Calls (SFU) ----------------

async function handleGetDiscoverGroups(actor, url, env) {
  const freshActor = await enforcePlanLifecycle(env, actor);
  const code = String(url.searchParams.get("code") || "").trim();
  const rows = code
    ? await safeSelect(env, "SELECT * FROM discover_groups WHERE code5 = ? ORDER BY created_at_iso DESC", [code])
    : await safeSelect(env, "SELECT * FROM discover_groups ORDER BY created_at_iso DESC");
  const countRows = await safeSelect(env, "SELECT group_id, COUNT(*) AS cnt FROM discover_group_members GROUP BY group_id");
  const countMap = new Map(countRows.map(r => [r.group_id, safeInt(r.cnt, 0)]));
  const isStaff = ["MODERATOR", "ADMIN", "SUPER_ADMIN"].includes(freshActor.role);
  const userPlan = normalizeEnum(freshActor.active_plan, ["NONE", "BASIC", "STANDARD", "PREMIUM"], "NONE");
  const groups = rows
    .map(g => mapDiscoverGroup({ ...g, member_count: countMap.get(g.id) || 0 }))
    .filter(g => {
      if (isStaff) return true;
      return !safeBool(freshActor.plan_expired) && g.allowedPlans.includes(userPlan);
    });
  return json({ success: true, data: groups });
}

async function handleGetDiscoverGroupInfo(actor, groupId, env) {
  const freshActor = await enforcePlanLifecycle(env, actor);
  const group = await safeFirst(env, "SELECT * FROM discover_groups WHERE id = ?", [groupId]);
  if (!group) return json({ success: false, message: "Group not found" }, 404);
  const isStaff = ["MODERATOR", "ADMIN", "SUPER_ADMIN"].includes(freshActor.role);
  const allowed = safeParseJson(group.allowed_plans_json, ["PREMIUM"]);
  if (!isStaff && (!allowed.includes(freshActor.active_plan) || safeBool(freshActor.plan_expired))) {
    return json({ success: false, message: "Your current plan cannot access this group" }, 403);
  }
  const members = await safeSelect(
    env,
    "SELECT uid, name, joined_at_iso FROM discover_group_members WHERE group_id = ? ORDER BY joined_at_iso DESC",
    [groupId]
  );
  const isJoined = members.some(m => m.uid === freshActor.uid);
  return json({
    success: true,
    data: {
      groupId: group.id,
      name: group.name || "",
      code5: group.code5 || "10001",
      description: group.description || "",
      avatarUrl: group.avatar_url || null,
      memberCount: members.length,
      isJoined,
      members: members.map(m => ({
        uidLast4: String(m.uid || "").slice(-4),
        name: m.name || "Member",
        joinedAtIso: m.joined_at_iso || ""
      }))
    }
  });
}

async function handleJoinDiscoverGroup(actor, groupId, env) {
  const freshActor = await enforcePlanLifecycle(env, actor);
  const group = await safeFirst(env, "SELECT * FROM discover_groups WHERE id = ?", [groupId]);
  if (!group) return json({ success: false, message: "Group not found" }, 404);
  const isStaff = ["MODERATOR", "ADMIN", "SUPER_ADMIN"].includes(freshActor.role);
  const allowed = safeParseJson(group.allowed_plans_json, ["PREMIUM"]);
  if (!isStaff && (!allowed.includes(freshActor.active_plan) || safeBool(freshActor.plan_expired))) {
    return json({ success: false, message: "Your current plan cannot access this group" }, 403);
  }
  await env.DB.prepare(`
    INSERT INTO discover_group_members (group_id, uid, name, joined_at_iso)
    VALUES (?, ?, ?, ?)
    ON CONFLICT(group_id, uid) DO UPDATE SET name = excluded.name
  `).bind(groupId, freshActor.uid, freshActor.name || freshActor.uid, nowIso()).run();
  return await handleGetDiscoverGroupInfo(freshActor, groupId, env);
}

async function handleLeaveDiscoverGroup(actor, groupId, env) {
  await env.DB.prepare("DELETE FROM discover_group_members WHERE group_id = ? AND uid = ?")
    .bind(groupId, actor.uid).run();
  return json({ success: true, message: "Left group" });
}

async function handleGetDiscoverGroupMessages(actor, groupId, env) {
  const group = await safeFirst(env, "SELECT * FROM discover_groups WHERE id = ?", [groupId]);
  if (!group) return json({ success: false, message: "Group not found" }, 404);
  const isStaff = ["MODERATOR", "ADMIN", "SUPER_ADMIN"].includes(actor.role);
  const allowed = safeParseJson(group.allowed_plans_json, ["PREMIUM"]);
  if (!isStaff && (!allowed.includes(actor.active_plan) || safeBool(actor.plan_expired))) {
    return json({ success: false, message: "Your current plan cannot access this group" }, 403);
  }
  const rows = await safeSelect(
    env,
    `SELECT m.*, u.profile_photo_url AS sender_photo_url
     FROM discover_group_messages m
     LEFT JOIN users u ON u.uid = m.sender_uid
     WHERE m.group_id = ?
     ORDER BY m.created_at_iso ASC LIMIT 120`,
    [groupId]
  );
  return json({
    success: true,
    data: rows.map(m => ({
      id: m.id, groupId: m.group_id, senderUid: m.sender_uid, senderName: m.sender_name || "",
      senderPhotoUrl: m.sender_photo_url ? String(m.sender_photo_url) : null,
      senderPlan: m.sender_plan || "NONE", messageType: m.message_type || "TEXT",
      content: m.content || "", voiceDurationSec: safeInt(m.voice_duration_sec, 0), createdAtIso: m.created_at_iso
    }))
  });
}

async function handleSendDiscoverGroupMessage(actor, request, env) {
  const b = await readJson(request);
  const group = await safeFirst(env, "SELECT * FROM discover_groups WHERE id = ?", [b.groupId]);
  if (!group) return json({ success: false, message: "Group not found" }, 404);
  const isStaff = ["MODERATOR", "ADMIN", "SUPER_ADMIN"].includes(actor.role);
  const allowed = safeParseJson(group.allowed_plans_json, ["PREMIUM"]);
  if (!isStaff) {
    if (!allowed.includes(actor.active_plan) || safeBool(actor.plan_expired)) {
      return json({ success: false, message: "Your current plan cannot access this group" }, 403);
    }
    if (!safeBool(group.allow_member_messages)) {
      return json({ success: false, message: "Only Admins can post messages in this group" }, 403);
    }
  }
  const id = `gmsg_${crypto.randomUUID().slice(0, 10)}`;
  const iso = nowIso();
  const mType = b.messageType || "TEXT";
  const dur = safeInt(b.voiceDurationSec, 0);
  await env.DB.prepare(`
    INSERT OR IGNORE INTO discover_group_members (group_id, uid, name, joined_at_iso) VALUES (?, ?, ?, ?)
  `).bind(group.id, actor.uid, actor.name || actor.uid, iso).run();
  await env.DB.prepare(`
    INSERT INTO discover_group_messages (id, group_id, sender_uid, sender_name, sender_plan, message_type, content, voice_duration_sec, created_at_iso)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
  `).bind(id, group.id, actor.uid, actor.name || actor.uid, actor.active_plan || "NONE", mType, b.content || "", dur, iso).run();
  return json({
    success: true,
    data: {
      id, groupId: group.id, senderUid: actor.uid, senderName: actor.name || actor.uid,
      senderPhotoUrl: actor.profile_photo_url ? String(actor.profile_photo_url) : null,
      senderPlan: actor.active_plan || "NONE", messageType: mType, content: b.content || "",
      voiceDurationSec: dur, createdAtIso: iso
    }
  });
}

async function handleJoinGroupCall(actor, request, env) {
  const b = await readJson(request);
  const group = await safeFirst(env, "SELECT * FROM discover_groups WHERE id = ?", [b.groupId]);
  if (!group) return json({ success: false, message: "Group not found" }, 404);
  const now = Date.now();
  await env.DB.prepare("INSERT OR IGNORE INTO discover_group_members (group_id, uid, name, joined_at_iso) VALUES (?, ?, ?, ?)")
    .bind(group.id, actor.uid, actor.name || actor.uid, nowIso()).run();
  await env.DB.prepare("DELETE FROM discover_group_call_participants WHERE group_id = ? AND updated_at < ?").bind(group.id, now - 45000).run();
  await env.DB.prepare("DELETE FROM discover_group_rtc_signals WHERE group_id = ? AND created_at < ?").bind(group.id, now - 60000).run();
  await env.DB.prepare(`
    INSERT INTO discover_group_call_participants (group_id, uid, name, session_id, track_name, is_video, updated_at)
    VALUES (?, ?, ?, ?, ?, ?, ?)
    ON CONFLICT(group_id, uid) DO UPDATE SET name=excluded.name, session_id=excluded.session_id, track_name=excluded.track_name, is_video=excluded.is_video, updated_at=excluded.updated_at
  `).bind(group.id, actor.uid, actor.name || actor.uid, b.sfuSessionId || "webrtc", b.trackName || actor.uid, b.isVideo ? 1 : 0, now).run();
  await env.DB.prepare("UPDATE discover_groups SET active_call_room_id = ?, active_call_is_video = ? WHERE id = ?")
    .bind(group.id, b.isVideo ? 1 : 0, group.id).run();
  return await handlePollGroupCall(actor, group.id, new URL(request.url), env);
}

async function handleSendGroupCallSignal(actor, request, env) {
  const b = await readJson(request);
  const groupId = String(b.groupId || "").trim();
  const toUid = String(b.toUid || "").trim();
  const signalType = normalizeEnum(b.signalType, ["OFFER", "ANSWER", "ICE"], "ICE");
  if (!groupId || !toUid) return json({ success: false, message: "groupId and toUid required" }, 400);
  const now = Date.now();
  const id = `grtc_${crypto.randomUUID().slice(0, 12)}`;
  await env.DB.prepare(`
    INSERT INTO discover_group_rtc_signals (id, group_id, from_uid, to_uid, signal_type, payload_json, created_at)
    VALUES (?, ?, ?, ?, ?, ?, ?)
  `).bind(id, groupId, actor.uid, toUid, signalType, String(b.payloadJson || ""), now).run();
  return json({ success: true, message: "Signal sent" });
}

async function handlePollGroupCall(actor, groupId, url, env) {
  const now = Date.now();
  const since = Math.max(0, Number(url?.searchParams?.get("since") || 0));
  try {
    await env.DB.prepare("UPDATE discover_group_call_participants SET updated_at = ? WHERE group_id = ? AND uid = ?")
      .bind(now, groupId, actor.uid).run();
  } catch (_) {}
  await env.DB.prepare("DELETE FROM discover_group_call_participants WHERE group_id = ? AND updated_at < ?").bind(groupId, now - 45000).run();
  await env.DB.prepare("DELETE FROM discover_group_rtc_signals WHERE group_id = ? AND created_at < ?").bind(groupId, now - 60000).run();
  const rows = await safeSelect(env, "SELECT * FROM discover_group_call_participants WHERE group_id = ?", [groupId]);
  const sigRows = await safeSelect(
    env,
    "SELECT * FROM discover_group_rtc_signals WHERE group_id = ? AND to_uid = ? AND created_at >= ? ORDER BY created_at ASC LIMIT 120",
    [groupId, actor.uid, since]
  );
  if (rows.length === 0) {
    try { await env.DB.prepare("UPDATE discover_groups SET active_call_room_id = NULL WHERE id = ?").bind(groupId).run(); } catch (_) {}
  }
  return json({
    success: true,
    data: {
      groupId,
      active: rows.length > 0,
      isVideo: rows.some(r => safeBool(r.is_video)),
      participants: rows.map(r => ({
        uid: r.uid, name: r.name, sessionId: r.session_id || "webrtc", trackName: r.track_name || r.uid, isVideo: safeBool(r.is_video)
      })),
      signals: sigRows.map(s => ({
        id: s.id,
        groupId: s.group_id,
        fromUid: s.from_uid,
        toUid: s.to_uid,
        signalType: s.signal_type,
        payloadJson: s.payload_json,
        createdAt: safeInt(s.created_at, 0)
      }))
    }
  });
}

async function handleLeaveGroupCall(actor, url, env) {
  const groupId = String(url.searchParams.get("groupId") || "").trim();
  if (groupId) {
    await env.DB.prepare("DELETE FROM discover_group_call_participants WHERE group_id = ? AND uid = ?").bind(groupId, actor.uid).run();
    await env.DB.prepare("DELETE FROM discover_group_rtc_signals WHERE group_id = ? AND (from_uid = ? OR to_uid = ?)").bind(groupId, actor.uid, actor.uid).run();
    const left = await safeFirst(env, "SELECT COUNT(*) AS cnt FROM discover_group_call_participants WHERE group_id = ?", [groupId]);
    if (safeInt(left?.cnt, 0) === 0) {
      await env.DB.prepare("UPDATE discover_groups SET active_call_room_id = NULL WHERE id = ?").bind(groupId).run();
    }
  }
  return json({ success: true, message: "Left group call" });
}

// ---------------- Direct P2P WebRTC 1-to-1 Call Signaling ----------------

async function handleP2pInvite(actor, request, env) {
  const freshActor = await enforcePlanLifecycle(env, actor);
  const role = normalizeEnum(freshActor.role, ["USER", "PUBLISHER", "MODERATOR", "ADMIN", "SUPER_ADMIN"], "USER");
  if (role === "USER") {
    const gate = await requireActivePlan(env, freshActor);
    if (gate.error) return gate.error;
  }
  const b = await readJson(request);
  const callee = await env.DB.prepare("SELECT uid, name, role, active_plan, plan_expired, caller_tune_url FROM users WHERE uid = ?").bind(b.peerUid).first();
  if (!callee) return json({ success: false, message: "Recipient UID not found" }, 404);
  const isActorPrem = freshActor.active_plan === "PREMIUM" && !safeBool(freshActor.plan_expired);
  if (role === "USER" && normalizeEnum(callee.role, ["USER", "PUBLISHER", "MODERATOR", "ADMIN", "SUPER_ADMIN"], "USER") === "USER" && !isActorPrem) {
    return json({ success: false, message: "Upgrade to Premium Plan to call other users directly." }, 403);
  }
  const callId = `p2p_${crypto.randomUUID().slice(0, 12)}`;
  await env.DB.prepare(`
    INSERT INTO rtc_p2p_calls (call_id, caller_uid, caller_name, callee_uid, callee_name, is_video, sdp_offer, status, updated_at)
    VALUES (?, ?, ?, ?, ?, ?, ?, 'RINGING', ?)
  `).bind(callId, freshActor.uid, freshActor.name, callee.uid, callee.name, b.isVideo ? 1 : 0, b.sdpOffer || "", Date.now()).run();
  const row = await safeFirst(
    env,
    `SELECT c.*, u.caller_tune_url AS callee_caller_tune_url, u.active_plan AS callee_plan, u.plan_expired AS callee_plan_expired, u.role AS callee_role
     FROM rtc_p2p_calls c LEFT JOIN users u ON c.callee_uid = u.uid WHERE c.call_id = ?`,
    [callId]
  );
  return json({ success: true, data: mapP2pCall(row) });
}

async function handleP2pIncoming(actor, env) {
  const cutoff = Date.now() - 45000;
  const row = await safeFirst(
    env,
    `SELECT c.*, u.caller_tune_url AS callee_caller_tune_url, u.active_plan AS callee_plan, u.plan_expired AS callee_plan_expired, u.role AS callee_role
     FROM rtc_p2p_calls c LEFT JOIN users u ON c.callee_uid = u.uid
     WHERE c.callee_uid = ? AND c.status = 'RINGING' AND c.updated_at > ? ORDER BY c.updated_at DESC LIMIT 1`,
    [actor.uid, cutoff]
  );
  return json({ success: true, data: row ? mapP2pCall(row) : null });
}

async function handleP2pAnswer(actor, request, env) {
  const b = await readJson(request);
  await env.DB.prepare("UPDATE rtc_p2p_calls SET sdp_answer = ?, status = 'ANSWERED', updated_at = ? WHERE call_id = ? AND callee_uid = ?")
    .bind(b.sdpAnswer || "", Date.now(), b.callId, actor.uid).run();
  const row = await safeFirst(
    env,
    `SELECT c.*, u.caller_tune_url AS callee_caller_tune_url, u.active_plan AS callee_plan, u.plan_expired AS callee_plan_expired, u.role AS callee_role
     FROM rtc_p2p_calls c LEFT JOIN users u ON c.callee_uid = u.uid WHERE c.call_id = ?`,
    [b.callId]
  );
  return json({ success: true, data: row ? mapP2pCall(row) : null });
}

async function handleP2pIce(actor, request, env) {
  const b = await readJson(request);
  const row = await safeFirst(env, "SELECT * FROM rtc_p2p_calls WHERE call_id = ?", [b.callId]);
  if (!row) return json({ success: false, message: "Call not found" }, 404);
  const isCaller = row.caller_uid === actor.uid;
  const arr = safeParseJson(isCaller ? row.caller_ice_json : row.callee_ice_json, []);
  arr.push({ callId: b.callId, sdpMid: b.sdpMid || "0", sdpMLineIndex: safeInt(b.sdpMLineIndex, 0), candidate: b.candidate || "" });
  const col = isCaller ? "caller_ice_json" : "callee_ice_json";
  await env.DB.prepare(`UPDATE rtc_p2p_calls SET ${col} = ?, updated_at = ? WHERE call_id = ?`)
    .bind(JSON.stringify(arr), Date.now(), b.callId).run();
  return json({ success: true, message: "ICE added" });
}

async function handleP2pStatus(url, env) {
  const callId = url.searchParams.get("callId") || "";
  const row = await safeFirst(
    env,
    `SELECT c.*, u.caller_tune_url AS callee_caller_tune_url, u.active_plan AS callee_plan, u.plan_expired AS callee_plan_expired, u.role AS callee_role
     FROM rtc_p2p_calls c LEFT JOIN users u ON c.callee_uid = u.uid WHERE c.call_id = ?`,
    [callId]
  );
  if (!row) return json({ success: false, message: "Call not found" }, 404);
  return json({ success: true, data: mapP2pCall(row) });
}

async function handleP2pEnd(url, env) {
  const callId = url.searchParams.get("callId") || "";
  await env.DB.prepare("UPDATE rtc_p2p_calls SET status = 'ENDED', updated_at = ? WHERE call_id = ?").bind(Date.now(), callId).run();
  return json({ success: true, message: "Call ended" });
}

// ---------------- Cloudflare Calls Serverless SFU & Call Signaling ----------------

async function handleSfuNewSession(env) {
  const resp = await fetch(`https://rtc.live.cloudflare.com/v1/apps/${env.CF_CALLS_APP_ID}/sessions/new`, {
    method: "POST",
    headers: { "Authorization": `Bearer ${env.CF_CALLS_TOKEN}`, "Content-Type": "application/json" }
  });
  const data = await resp.json().catch(() => ({}));
  if (!resp.ok || !data.sessionId) return json({ success: false, message: data.errorDescription || "Cloudflare Calls session error" }, 502);
  return json({ success: true, data: { sessionId: data.sessionId } });
}

async function handleSfuAddTracks(request, env) {
  const b = await readJson(request);
  const trackObj = b.remotePublisherSessionId
    ? { location: "remote", sessionId: b.remotePublisherSessionId, trackName: b.remoteTrackName || b.trackName }
    : { location: "local", trackName: b.trackName };

  const resp = await fetch(`https://rtc.live.cloudflare.com/v1/apps/${env.CF_CALLS_APP_ID}/sessions/${encodeURIComponent(b.sessionId)}/tracks/new`, {
    method: "POST",
    headers: { "Authorization": `Bearer ${env.CF_CALLS_TOKEN}`, "Content-Type": "application/json" },
    body: JSON.stringify({
      sessionDescription: { type: "offer", sdp: b.sdpOffer },
      tracks: [trackObj]
    })
  });
  const data = await resp.json().catch(() => ({}));
  if (!resp.ok || !data.sessionDescription) {
    return json({ success: false, message: data.errorDescription || "SFU tracks negotiation error" }, 502);
  }
  return json({
    success: true,
    data: {
      sessionDescriptionSdp: data.sessionDescription.sdp,
      sessionDescriptionType: data.sessionDescription.type,
      requiresImmediateRenegotiation: Boolean(data.requiresImmediateRenegotiation)
    }
  });
}

async function handleSfuRenegotiate(request, env) {
  const b = await readJson(request);
  const resp = await fetch(`https://rtc.live.cloudflare.com/v1/apps/${env.CF_CALLS_APP_ID}/sessions/${encodeURIComponent(b.sessionId)}/renegotiate`, {
    method: "PUT",
    headers: { "Authorization": `Bearer ${env.CF_CALLS_TOKEN}`, "Content-Type": "application/json" },
    body: JSON.stringify({ sessionDescription: { type: "answer", sdp: b.sdpAnswer } })
  });
  if (!resp.ok) return json({ success: false, message: "SFU renegotiate failed" }, 502);
  return json({ success: true, message: "Renegotiated" });
}

async function handleSfuCallInvite(actor, request, env) {
  const b = await readJson(request);
  const callee = await env.DB.prepare("SELECT uid, name FROM users WHERE uid = ?").bind(b.peerUid).first();
  if (!callee) return json({ success: false, message: "Recipient UID not found" }, 404);
  const callId = `call_${crypto.randomUUID().slice(0, 12)}`;
  await env.DB.prepare(`
    INSERT INTO sfu_calls (call_id, caller_uid, caller_name, callee_uid, callee_name, is_video, caller_session_id, caller_track_name, status, updated_at)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'RINGING', ?)
  `).bind(callId, actor.uid, actor.name, callee.uid, callee.name, b.isVideo ? 1 : 0, b.callerSessionId, b.trackName, Date.now()).run();
  const row = await env.DB.prepare("SELECT * FROM sfu_calls WHERE call_id = ?").bind(callId).first();
  return json({ success: true, data: mapSfuCall(row) });
}

async function handleSfuIncomingCall(actor, env) {
  const cutoff = Date.now() - 45000;
  const row = await safeFirst(env, "SELECT * FROM sfu_calls WHERE callee_uid = ? AND status = 'RINGING' AND updated_at > ? ORDER BY updated_at DESC LIMIT 1", [actor.uid, cutoff]);
  return json({ success: true, data: row ? mapSfuCall(row) : null });
}

async function handleSfuCallAnswer(actor, request, env) {
  const b = await readJson(request);
  await env.DB.prepare("UPDATE sfu_calls SET callee_session_id = ?, callee_track_name = ?, status = 'ANSWERED', updated_at = ? WHERE call_id = ? AND callee_uid = ?")
    .bind(b.calleeSessionId, b.trackName, Date.now(), b.callId, actor.uid).run();
  const row = await env.DB.prepare("SELECT * FROM sfu_calls WHERE call_id = ?").bind(b.callId).first();
  return json({ success: true, data: row ? mapSfuCall(row) : null });
}

async function handleSfuCallStatus(url, env) {
  const callId = url.searchParams.get("callId") || "";
  const row = await env.DB.prepare("SELECT * FROM sfu_calls WHERE call_id = ?").bind(callId).first();
  if (!row) return json({ success: false, message: "Call not found" }, 404);
  return json({ success: true, data: mapSfuCall(row) });
}

async function handleSfuCallEnd(url, env) {
  const callId = url.searchParams.get("callId") || "";
  await env.DB.prepare("UPDATE sfu_calls SET status = 'ENDED', updated_at = ? WHERE call_id = ?").bind(Date.now(), callId).run();
  return json({ success: true, message: "Call ended" });
}

// ---------------- Admin, Moderator & Super Admin RBAC ----------------

async function handleAdminRoutes(actor, method, path, url, request, env) {
  const actorRoleUpper = String(actor.role || "").toUpperCase();
  if (!["MODERATOR", "ADMIN", "SUPER_ADMIN"].includes(actorRoleUpper)) {
    return json({ success: false, message: "Staff access required" }, 403);
  }
  const perms = getEffectivePermissions(actor);

  if (method === "GET" && path === "/api/v1/admin/user-locations") {
    if (!perms.has("VIEW_USERS") && !perms.has("EDIT_USER_PROFILE")) return forbidden();
    const targetUid = String(url.searchParams.get("uid") || "").trim();
    if (!targetUid) return json({ success: false, message: "UID required" }, 400);
    const rows = await safeSelect(
      env,
      "SELECT * FROM user_location_history WHERE uid = ? ORDER BY created_at_ms DESC, created_at_iso DESC LIMIT 150",
      [targetUid]
    );
    return json({
      success: true,
      data: rows.map(r => ({
        id: String(r.id ?? ""),
        uid: String(r.uid ?? ""),
        latitude: Number(r.latitude ?? 0),
        longitude: Number(r.longitude ?? 0),
        locationAddress: String(r.location_address ?? ""),
        eventType: String(r.event_type || "LIVE"),
        createdAtIso: String(r.created_at_iso ?? ""),
        createdAtMs: safeInt(r.created_at_ms, 0)
      }))
    });
  }

  // --- Winterlands 2026 Admin Routes (KYC, SMS Payments, Local Banks, Quiz, Operators, Games, Teams, Profit) ---
  if (method === "GET" && path === "/api/v1/admin/kyc") return await handleAdminListKyc(env);
  if (method === "POST" && path === "/api/v1/admin/kyc/review") return await handleAdminReviewKyc(actor, request, env);
  if (method === "POST" && path === "/api/v1/admin/sms-payment/ingest") return await handleAdminIngestSmsPayment(actor, request, env);
  if (method === "GET" && path === "/api/v1/admin/sms-payment/logs") return await handleAdminListSmsLogs(actor, env);
  if (method === "GET" && path === "/api/v1/admin/local-banks") return await handleAdminListLocalBanks(actor, env);
  if (method === "POST" && path === "/api/v1/admin/local-banks/upsert") return await handleAdminUpsertLocalBank(actor, request, env);
  if (method === "DELETE" && path.startsWith("/api/v1/admin/local-banks/")) return await handleAdminDeleteLocalBank(actor, path.split("/").pop(), env);
  if (method === "POST" && path === "/api/v1/admin/quiz/upsert") return await handleAdminUpsertDailyQuiz(actor, request, env);
  if (method === "POST" && path === "/api/v1/admin/roasting/config") return await handleAdminUpsertRoastingConfig(actor, request, env);
  if (method === "POST" && path === "/api/v1/admin/roasting/review") return await handleAdminReviewRoasting(actor, request, env);
  if (method === "POST" && path === "/api/v1/admin/drive-operators/upsert") return await handleAdminUpsertDriveOperator(actor, request, env);
  if (method === "DELETE" && path.startsWith("/api/v1/admin/drive-operators/")) return await handleAdminDeleteDriveOperator(actor, path.split("/").pop(), env);
  if (method === "POST" && path === "/api/v1/admin/topup-games/upsert") return await handleAdminUpsertTopUpGame(actor, request, env);
  if (method === "DELETE" && path.startsWith("/api/v1/admin/topup-games/")) return await handleAdminDeleteTopUpGame(actor, path.split("/").pop(), env);
  if (method === "DELETE" && path.startsWith("/api/v1/admin/teams/")) return await handleAdminDeleteTeam(actor, path.split("/").pop(), env);
  if (method === "POST" && path === "/api/v1/admin/company-profit/set") return await handleAdminSetCompanyProfit(actor, request, env);

  if (method === "GET" && path === "/api/v1/admin/dashboard") {
    await runLazyAutoSweeps(env);
    const actorRoleNorm = normalizeEnum(actor.role, ["USER", "PUBLISHER", "MODERATOR", "ADMIN", "SUPER_ADMIN"], "USER");
    const canViewPins = actorRoleNorm === "ADMIN" || actorRoleNorm === "SUPER_ADMIN";
    const isMod = actorRoleNorm === "MODERATOR";

    const [
      rawUsers,
      rawJobs,
      rawAds,
      rawBanners,
      rawProducts,
      rawWithdrawals,
      rawRecharges,
      rawTickets,
      rawNotices,
      rawFeedPosts,
      rawAudioTracks,
      rawDriveOffers,
      rawTopUpPackages,
      rawSmmPlatforms,
      smmSubsRows,
      typingRows,
      feedbackRows,
      rawPromoCodes,
      rawCategories,
      grpCounts,
      rawDiscoverGroups,
      roleSums,
      rawLogs,
      companyProfit,
      companyConfig,
      ratesConfig,
      withdrawBanks,
      appUpdatePopup
    ] = await Promise.all([
      safeSelect(env, "SELECT * FROM users ORDER BY serial_number ASC"),
      safeSelect(env, "SELECT * FROM micro_jobs"),
      safeSelect(env, "SELECT * FROM ad_banners"),
      safeSelect(env, "SELECT * FROM home_banners"),
      safeSelect(env, "SELECT * FROM resell_products"),
      isMod ? Promise.resolve([]) : safeSelect(env, "SELECT * FROM withdrawals WHERE status = 'PENDING'"),
      safeSelect(env, "SELECT * FROM recharge_topups WHERE status = 'PENDING'"),
      safeSelect(env, "SELECT * FROM support_tickets"),
      safeSelect(env, "SELECT * FROM notices"),
      safeSelect(env, "SELECT * FROM feed_posts ORDER BY created_at_ms DESC, created_at_iso DESC LIMIT 100"),
      safeSelect(env, "SELECT * FROM audio_tracks ORDER BY created_at_iso DESC"),
      safeSelect(env, "SELECT * FROM drive_offers"),
      safeSelect(env, "SELECT * FROM topup_packages"),
      safeSelect(env, "SELECT * FROM smm_platforms"),
      actorRoleNorm === "SUPER_ADMIN"
        ? safeSelect(env, "SELECT * FROM smm_submissions WHERE creator_uid = ? OR creator_uid = '' ORDER BY created_at_iso DESC", [actor.uid])
        : safeSelect(env, "SELECT * FROM smm_submissions WHERE creator_uid = ? ORDER BY created_at_iso DESC", [actor.uid]),
      safeSelect(
        env,
        "SELECT t.*, COALESCE(u.name, '') AS user_name, COALESCE(u.active_plan, 'STANDARD') AS plan_tier FROM typing_submissions t LEFT JOIN users u ON t.uid = u.uid WHERE t.status = 'PENDING' ORDER BY t.created_at_iso DESC"
      ),
      safeSelect(
        env,
        "SELECT f.*, COALESCE(u.name, '') AS user_name FROM feedbacks f LEFT JOIN users u ON f.uid = u.uid ORDER BY f.created_at_iso DESC LIMIT 100"
      ),
      safeSelect(env, "SELECT * FROM promo_codes ORDER BY created_at_iso DESC"),
      safeSelect(env, "SELECT * FROM marketplace_categories ORDER BY target_type ASC, name ASC"),
      safeSelect(env, "SELECT group_id, COUNT(*) AS cnt FROM discover_group_members GROUP BY group_id"),
      safeSelect(env, "SELECT * FROM discover_groups ORDER BY created_at_iso DESC"),
      isMod
        ? Promise.resolve([])
        : safeSelect(
            env,
            "SELECT UPPER(role) AS r, COALESCE(SUM(balance_bdt), 0) AS total FROM users WHERE UPPER(role) IN ('USER','PUBLISHER','MODERATOR') GROUP BY UPPER(role)"
          ),
      safeSelect(env, "SELECT * FROM audit_logs ORDER BY created_at_iso DESC LIMIT 100"),
      actorRoleNorm === "SUPER_ADMIN" ? getSettingJson(env, "company_profit", null) : Promise.resolve(null),
      getSettingJson(env, "company_config", {}),
      getSettingJson(env, "rates_config", {}),
      getSettingJson(env, "withdraw_banks", { bkashEnabled: true, nagadEnabled: true, redotpayEnabled: true, swiftEnabled: true }),
      getSettingJson(env, "app_update_popup", { title: "", linkUrl: "", latestVersionCode: 0 })
    ]);

    const users = await Promise.all(
      rawUsers.map(async (u) => {
        const decPin = canViewPins ? await decryptPin(u.pin_enc, env) : null;
        const mapped = mapUser(u, decPin);
        return isMod
          ? { ...mapped, balanceBdt: 0, pendingBalanceBdt: 0, totalWithdrawnBdt: 0, adminVisiblePin: null }
          : mapped;
      })
    );

    const jobs = rawJobs.map(mapJob);
    const ads = rawAds.map(mapAd);
    const banners = rawBanners.map(b => ({ id: b.id, imageUrl: b.image_url, title: b.title, targetUrl: b.target_url || null }));
    const products = rawProducts.map(mapProduct);
    const withdrawals = rawWithdrawals.map(w => ({
      id: w.id, uid: w.uid, method: w.method, walletNumber: w.wallet_number,
      bankDetails: safeParseJson(w.bank_details_json, null),
      grossAmountBdt: w.gross_amount_bdt, chargeBdt: w.charge_bdt, netPayableBdt: w.net_payable_bdt,
      status: w.status, createdAtIso: w.created_at_iso
    }));
    const recharges = rawRecharges.map(r => ({
      id: r.id, uid: r.uid, requestType: r.request_type, operatorOrGame: r.operator_or_game,
      targetNumberOrGameUid: r.target_number_or_game_uid, amountBdt: r.amount_bdt,
      cashbackBdt: r.cashback_bdt, status: r.status
    }));
    const tickets = rawTickets.map(t => ({
      id: t.id, uid: t.uid, type: t.type, title: t.title, description: t.description,
      telegramUsername: t.telegram_username, status: t.status, reply: t.reply
    }));
    const notices = rawNotices.map(n => ({
      id: n.id, title: n.title, bodyText: n.body_text, attachmentUrl: n.attachment_url, attachmentType: n.attachment_type, createdAtIso: n.created_at_iso
    }));
    const feedPosts = rawFeedPosts.map(mapFeedPost);
    const audioTracks = rawAudioTracks.map(mapAudioTrack);
    const driveOffers = rawDriveOffers.map(mapDrive);
    const topUpPackages = rawTopUpPackages.map(mapTopUp);
    const smmPlatforms = rawSmmPlatforms.map(r =>
      mapSmmPlatform({ ...r, avail_emails: 0 })
    );
    const smmSubmissions = smmSubsRows.map(s => ({
      id: s.id, platformId: s.platform_id, platformName: s.platform_name, creatorUid: s.creator_uid,
      userUid: s.user_uid, userName: s.user_name, entries: safeParseJson(s.entries_json, []),
      rewardPriceBdt: s.reward_price_bdt, moderatorCode: String(s.moderator_code || ""),
      status: s.status, createdAtIso: s.created_at_iso
    }));
    const typingSubmissions = typingRows.map(t => {
      const tier = String(t.plan_tier || "STANDARD").toUpperCase();
      const rewardBdt = safeNum((PLAN_CONFIG[tier] || PLAN_CONFIG.STANDARD).typingReward, 1.50);
      return {
        id: t.id, uid: t.uid, userName: String(t.user_name || ""),
        articleText: String(t.article_text || ""), status: t.status, createdAtIso: t.created_at_iso,
        planTier: tier, rewardBdt
      };
    });
    const feedbacks = feedbackRows.map(f => ({
      id: f.id, uid: f.uid, userName: String(f.user_name || ""), stars: safeInt(f.stars, 5),
      comment: String(f.comment || ""), createdAtIso: String(f.created_at_iso || "")
    }));
    const promoCodes = rawPromoCodes.map(p => ({
      id: p.id,
      code: p.code,
      discountBdt: safeNum(p.discount_bdt, 0),
      active: safeBool(p.active),
      promoType: normalizeEnum(p.promo_type, ["PERMANENT", "LIMITED"], "PERMANENT"),
      maxUses: safeInt(p.max_uses, 0),
      usedCount: safeInt(p.used_count, 0),
      createdAtIso: p.created_at_iso || ""
    }));
    const categories = rawCategories.map(c => ({
      id: c.id, targetType: c.target_type, name: c.name
    }));
    const grpCountMap = new Map(grpCounts.map(r => [r.group_id, safeInt(r.cnt, 0)]));
    const discoverGroups = rawDiscoverGroups
      .map(g => mapDiscoverGroup({ ...g, member_count: grpCountMap.get(g.id) || 0 }));

    let totalUserBdt = 0, totalPublisherBdt = 0, totalModeratorBdt = 0;
    for (const row of roleSums) {
      if (row.r === "USER") totalUserBdt = safeNum(row.total, 0);
      else if (row.r === "PUBLISHER") totalPublisherBdt = safeNum(row.total, 0);
      else if (row.r === "MODERATOR") totalModeratorBdt = safeNum(row.total, 0);
    }

    const finalEco = isMod ? { totalUserBdt: 0, totalPublisherBdt: 0, totalModeratorBdt: 0, totalEcosystemBdt: 0 } : {
      totalUserBdt,
      totalPublisherBdt,
      totalModeratorBdt,
      totalEcosystemBdt: totalUserBdt + totalPublisherBdt + totalModeratorBdt
    };

    const logs = rawLogs.map(l => ({
      id: String(l.id ?? ""),
      actorUid: String(l.actor_uid ?? ""),
      actorRole: normalizeEnum(l.actor_role, ["USER", "PUBLISHER", "MODERATOR", "ADMIN", "SUPER_ADMIN"], "ADMIN"),
      action: String(l.action ?? ""),
      targetUid: l.target_uid || null,
      reason: String(l.reason ?? ""),
      createdAtIso: String(l.created_at_iso ?? "")
    }));

    const roastingConfig = await getSettingJson(env, "roasting_campaign", {
      title: "Daily Roasting Campaign",
      promptText: "Drop your funniest roast or witty comment on today's featured photo!",
      imageUrl: "",
      active: true,
      rewardBdt: 1.0
    });
    const roastingSubsRows = await safeSelect(
      env,
      "SELECT r.*, COALESCE(u.name, '') AS user_name, COALESCE(u.active_plan, 'NONE') AS plan_tier FROM roasting_submissions r LEFT JOIN users u ON r.uid = u.uid ORDER BY r.created_at_ms DESC, r.created_at_iso DESC LIMIT 120"
    );

    return json({
      success: true,
      data: {
        actorRole: actorRoleNorm, users,
        pendingJobs: jobs.filter(j => j.status === "PENDING"),
        pendingAds: ads.filter(a => a.status === "PENDING"),
        pendingProducts: products.filter(p => p.status === "PENDING"),
        pendingWithdrawals: isMod ? [] : withdrawals,
        pendingRechargesAndTopUps: recharges,
        ticketsAndReports: tickets,
        companyProfit, auditLogs: logs,
        allJobs: jobs, allAds: ads, homeBanners: banners, allProducts: products,
        notices, feedPosts, audioTracks, driveOffers, topUpPackages, smmPlatforms, smmSubmissions, typingSubmissions,
        companyConfig, ratesConfig, withdrawBanks, appUpdatePopup, adminTotpLinked: safeBool(actor.totp_linked),
        ecosystemBalance: finalEco, feedbacks, promoCodes, categories, discoverGroups,
        kycRequests: (await safeSelect(env, "SELECT k.*, COALESCE(u.name, '') AS user_name FROM kyc_requests k LEFT JOIN users u ON k.uid = u.uid ORDER BY k.created_at_iso DESC LIMIT 100")).map(mapKycRequest),
        localPaymentBanks: (await safeSelect(env, "SELECT * FROM local_payment_banks ORDER BY sort_order ASC, name ASC")).map(mapLocalBank),
        smsPaymentLogs: isMod ? [] : (await safeSelect(env, "SELECT * FROM sms_payment_logs ORDER BY created_at_iso DESC LIMIT 100")).map(mapSmsLog),
        driveOperators: (await safeSelect(env, "SELECT * FROM drive_operators ORDER BY name ASC")).map(o => ({ id: o.id, name: o.name, active: safeBool(o.active) })),
        topUpGames: (await safeSelect(env, "SELECT * FROM topup_games ORDER BY name ASC")).map(g => ({ id: g.id, name: g.name, unitLabel: g.unit_label, active: safeBool(g.active) })),
        teams: (await safeSelect(env, "SELECT t.*, (SELECT COUNT(*) FROM users u WHERE u.team_name = t.name) AS cnt FROM teams t")).map(t => ({
          id: t.id, name: t.name, leaderUid: t.leader_uid, memberCount: safeInt(t.cnt, 0),
          description: String(t.description || ""), teamLink: String(t.team_link || ""),
          leaderTelegram: String(t.leader_telegram || ""), admin1Telegram: String(t.admin1_telegram || ""), admin2Telegram: String(t.admin2_telegram || "")
        })),
        roastingConfig,
        roastingSubmissions: roastingSubsRows.map(mapRoastingSubmission)
      }
    });
  }

  if (method === "POST" && path === "/api/v1/admin/jobs/review") {
    if (!perms.has("APPROVE_MICRO_JOBS") && !perms.has("REJECT_MICRO_JOBS")) return forbidden();
    const b = await readJson(request);
    await env.DB.prepare("UPDATE micro_jobs SET status = ? WHERE id = ?").bind(b.status, b.targetId).run();
    return json({ success: true, message: "Updated" });
  }
  if (method === "POST" && path === "/api/v1/admin/ads/review") {
    if (!perms.has("MANAGE_ADVERTISEMENTS")) return forbidden();
    const b = await readJson(request);
    await env.DB.prepare("UPDATE ad_banners SET status = ? WHERE id = ?").bind(b.status === "APPROVED" ? "ACTIVE" : b.status, b.targetId).run();
    return json({ success: true, message: "Updated" });
  }
  if (method === "POST" && path === "/api/v1/admin/products/review") {
    if (!perms.has("APPROVE_PRODUCTS")) return forbidden();
    const b = await readJson(request);
    await env.DB.prepare("UPDATE resell_products SET status = ? WHERE id = ?").bind(b.status, b.targetId).run();
    return json({ success: true, message: "Updated" });
  }
  if (method === "POST" && path === "/api/v1/admin/recharge/process") {
    if (!perms.has("PROCESS_RECHARGE") && !perms.has("PROCESS_GAME_TOPUPS")) return forbidden();
    const b = await readJson(request);
    const reqRow = await env.DB.prepare("SELECT * FROM recharge_topups WHERE id = ?").bind(b.targetId).first();
    if (!reqRow) return json({ success: false, message: "Request not found" }, 404);
    if (reqRow.status !== "PENDING") return json({ success: false, message: "Already processed" }, 400);
    const nextStatus = String(b.status || "").toUpperCase() === "SUCCESS" ? "SUCCESS" : "FAILED";
    const upd = await env.DB.prepare("UPDATE recharge_topups SET status = ? WHERE id = ? AND status = 'PENDING'")
      .bind(nextStatus, reqRow.id).run();
    if (!upd?.meta?.changes) return json({ success: false, message: "Already processed" }, 400);

    if (nextStatus === "SUCCESS") {
      await env.DB.prepare(`
        UPDATE transactions SET status = 'COMPLETED'
        WHERE uid = ? AND status = 'PENDING' AND (ref_id = ? OR (type IN ('MOBILE_RECHARGE', 'GAME_TOPUP') AND ABS(amount_bdt - ?) < 0.01))
      `).bind(reqRow.uid, reqRow.id, safeNum(reqRow.amount_bdt, 0)).run();
      if (safeNum(reqRow.cashback_bdt, 0) > 0) {
        await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(reqRow.cashback_bdt, reqRow.uid).run();
        const cbTitle = reqRow.request_type === "GAME_TOPUP"
          ? `Game Top-Up Cashback (${reqRow.operator_or_game})`
          : `Offer Cashback (${reqRow.operator_or_game})`;
        await insertTx(env, reqRow.uid, "CASHBACK", cbTitle, reqRow.cashback_bdt, true, 0, "COMPLETED", reqRow.id);
      }
      await createNotification(env, reqRow.uid, "Request Completed", `${reqRow.operator_or_game} (${reqRow.target_number_or_game_uid}) completed.`, "RECHARGE_SUCCESS", reqRow.id);
    } else {
      const refund = safeNum(reqRow.amount_bdt, 0);
      await env.DB.prepare(`
        UPDATE transactions SET status = 'REFUNDED'
        WHERE uid = ? AND status = 'PENDING' AND (ref_id = ? OR (type IN ('MOBILE_RECHARGE', 'GAME_TOPUP') AND ABS(amount_bdt - ?) < 0.01))
      `).bind(reqRow.uid, reqRow.id, refund).run();
      if (refund > 0) {
        await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(refund, reqRow.uid).run();
        await insertTx(env, reqRow.uid, "RECHARGE_REFUND", `Refund: ${reqRow.operator_or_game}`, refund, true, 0, "COMPLETED", reqRow.id);
      }
      await createNotification(env, reqRow.uid, "Request Refunded", `${reqRow.operator_or_game} failed and ৳${refund.toFixed(2)} was refunded to your wallet.`, "RECHARGE_FAILED", reqRow.id);
    }
    return json({ success: true, message: "Processed" });
  }
  if (method === "POST" && path === "/api/v1/admin/tickets/reply") {
    if (!perms.has("REPLY_SUPPORT_TICKETS") && !perms.has("RESOLVE_REPORTS")) return forbidden();
    const b = await readJson(request);
    await env.DB.prepare("UPDATE support_tickets SET status = ?, reply = ? WHERE id = ?").bind(b.status, b.note || "", b.targetId).run();
    return json({ success: true, message: "Replied" });
  }

  if (method === "POST" && path === "/api/v1/admin/services/smm/upsert") {
    if (!perms.has("EDIT_SERVICES_AND_RATES") && !perms.has("CREATE_SMM")) return forbidden();
    const b = await readJson(request);
    const id = b.id || `smm_${crypto.randomUUID().slice(0, 8)}`;
    const existing = await env.DB.prepare("SELECT * FROM smm_platforms WHERE id = ?").bind(id).first();
    if (existing && existing.creator_uid && existing.creator_uid !== actor.uid && actor.role !== "SUPER_ADMIN") {
      return json({ success: false, message: "Only the SMM creator can edit this task" }, 403);
    }
    const creatorUid = existing ? existing.creator_uid : actor.uid;
    const placementFee = 20.0;
    const rewardPrice = safeNum(b.rewardPriceBdt, 0);
    const nextTotalSlots = Math.max(0, safeInt(b.totalSlots, existing ? safeInt(existing.total_slots, 0) : 0));
    if (rewardPrice <= 0 || nextTotalSlots <= 0) {
      return json({ success: false, message: "Reward price and slots must be greater than 0" }, 400);
    }
    let nextRemainingSlots = existing ? safeInt(existing.remaining_slots, 0) : nextTotalSlots;
    let escrowHeld = existing ? safeBool(existing.escrow_held) : false;

    if (!existing) {
      const escrowAmount = nextTotalSlots * rewardPrice;
      const totalRequired = escrowAmount + placementFee;
      if (safeNum(actor.balance_bdt, 0) < totalRequired) {
        return json({
          success: false,
          message: `Insufficient balance (${totalRequired.toFixed(2)} BDT/FSD needed: ${escrowAmount.toFixed(2)} slots + 20.00 placement fee). Deposit first.`
        }, 400);
      }
      await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt - ? WHERE uid = ?").bind(totalRequired, actor.uid).run();
      await insertTx(env, actor.uid, "SMM_ESCROW", `SMM Slot Escrow (${b.name}: ${nextTotalSlots} slots + 20 fee)`, escrowAmount, false, placementFee);
      await addCompanyProfit(env, "jobPostFeesBdt", placementFee);
      escrowHeld = true;
    } else if (nextTotalSlots > safeInt(existing.total_slots, 0)) {
      const deltaSlots = nextTotalSlots - safeInt(existing.total_slots, 0);
      const deltaEscrow = deltaSlots * rewardPrice;
      if (deltaEscrow > 0) {
        if (safeNum(actor.balance_bdt, 0) < deltaEscrow) {
          return json({ success: false, message: `Insufficient balance (${deltaEscrow.toFixed(2)} BDT/FSD needed for +${deltaSlots} slots). Deposit first.` }, 400);
        }
        await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt - ? WHERE uid = ?").bind(deltaEscrow, actor.uid).run();
        await insertTx(env, actor.uid, "SMM_ESCROW", `Added ${deltaSlots} SMM Slots (${b.name})`, deltaEscrow, false, 0);
      }
      nextRemainingSlots += deltaSlots;
      escrowHeld = true;
    } else if (nextTotalSlots < safeInt(existing.total_slots, 0)) {
      const oldTotal = safeInt(existing.total_slots, 0);
      const oldRemaining = safeInt(existing.remaining_slots, 0);
      const filledSlots = Math.max(0, oldTotal - oldRemaining);
      if (nextTotalSlots < filledSlots) {
        return json({ success: false, message: `Cannot reduce slots below ${filledSlots} already submitted slots` }, 400);
      }
      const reducedSlots = oldTotal - nextTotalSlots;
      nextRemainingSlots = Math.max(0, oldRemaining - reducedSlots);
      if (escrowHeld && reducedSlots > 0 && existing.creator_uid) {
        const refund = reducedSlots * safeNum(existing.reward_price_bdt, rewardPrice);
        if (refund > 0) {
          await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(refund, existing.creator_uid).run();
          await insertTx(env, existing.creator_uid, "SMM_REFUND", `Reduced ${reducedSlots} SMM Slots Refund (${b.name})`, refund, true, 0);
        }
      }
    }

    await env.DB.prepare(`
      INSERT INTO smm_platforms (id, name, instructions, reward_price_bdt, tutorial_video_url, credential_fields_json, creator_uid, total_slots, remaining_slots, escrow_held, logo_url, daily_limit_per_user)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
      ON CONFLICT(id) DO UPDATE SET name=excluded.name, instructions=excluded.instructions, reward_price_bdt=excluded.reward_price_bdt,
      tutorial_video_url=excluded.tutorial_video_url, credential_fields_json=excluded.credential_fields_json,
      total_slots=excluded.total_slots, remaining_slots=excluded.remaining_slots, escrow_held=excluded.escrow_held,
      logo_url=excluded.logo_url, daily_limit_per_user=excluded.daily_limit_per_user
    `).bind(
      id, b.name || "", b.instructions || "", rewardPrice, bVal(b.tutorialVideoUrl),
      JSON.stringify(b.credentialFields || ["Credential", "Password"]), creatorUid || "",
      nextTotalSlots, nextRemainingSlots, escrowHeld ? 1 : 0, bVal(b.logoUrl), Math.max(0, safeInt(b.dailyLimitPerUser, 0))
    ).run();

    const saved = await safeFirst(env, "SELECT * FROM smm_platforms WHERE id = ?", [id]);
    return json({ success: true, data: mapSmmPlatform({ ...saved, avail_emails: 0 }) });
  }

  if (method === "DELETE" && path.startsWith("/api/v1/admin/services/smm/")) {
    if (!perms.has("EDIT_SERVICES_AND_RATES") && !perms.has("CREATE_SMM")) return forbidden();
    const id = path.split("/").pop();
    const existing = await safeFirst(env, "SELECT * FROM smm_platforms WHERE id = ?", [id]);
    if (existing && existing.creator_uid && existing.creator_uid !== actor.uid && actor.role !== "SUPER_ADMIN") {
      return json({ success: false, message: "You can only delete your own SMM tasks" }, 403);
    }
    if (existing && safeBool(existing.escrow_held) && safeInt(existing.remaining_slots, 0) > 0 && existing.creator_uid) {
      const refund = safeInt(existing.remaining_slots, 0) * safeNum(existing.reward_price_bdt, 0);
      if (refund > 0) {
        await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(refund, existing.creator_uid).run();
        await insertTx(env, existing.creator_uid, "SMM_REFUND", `SMM Deleted Escrow Refund (${existing.name}: ${existing.remaining_slots} slots)`, refund, true, 0);
      }
    }
    await env.DB.prepare("DELETE FROM smm_platforms WHERE id = ?").bind(id).run();
    return json({ success: true, message: "Deleted" });
  }

  if (method === "POST" && path === "/api/v1/admin/services/smm/submissions/review") {
    if (!perms.has("EDIT_SERVICES_AND_RATES") && !perms.has("CREATE_SMM")) return forbidden();
    const b = await readJson(request);
    const sub = await env.DB.prepare("SELECT * FROM smm_submissions WHERE id = ?").bind(b.targetId).first();
    if (!sub) return json({ success: false, message: "Submission not found" }, 404);
    if (sub.status !== "PENDING") return json({ success: false, message: "Already reviewed" }, 400);
    if (sub.creator_uid && sub.creator_uid !== actor.uid) {
      return json({ success: false, message: "Only the SMM task creator can approve or reject this submission" }, 403);
    }
    if (!sub.creator_uid && actor.role !== "SUPER_ADMIN") {
      return json({ success: false, message: "You can only review submissions for your own SMM tasks" }, 403);
    }
    const platform = await safeFirst(env, "SELECT * FROM smm_platforms WHERE id = ?", [sub.platform_id]);
    const isEscrowed = platform ? safeBool(platform.escrow_held) : false;

    if (b.status === "APPROVED") {
      if (!isEscrowed) {
        if (safeNum(actor.balance_bdt, 0) < sub.reward_price_bdt) {
          return json({ success: false, message: `Insufficient balance (${sub.reward_price_bdt} BDT/FSD required). Please Deposit first.` }, 400);
        }
        await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt - ? WHERE uid = ?").bind(sub.reward_price_bdt, actor.uid).run();
        await insertTx(env, actor.uid, "SMM_PAYOUT", `Paid SMM Worker (${sub.user_uid})`, sub.reward_price_bdt, false, 0);
      }
      await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(sub.reward_price_bdt, sub.user_uid).run();
      await insertTx(env, sub.user_uid, "SMM_REWARD", `SMM Approved: ${sub.platform_name}`, sub.reward_price_bdt, true, 0);
    } else if (platform && safeInt(platform.total_slots, 0) > 0) {
      await env.DB.prepare("UPDATE smm_platforms SET remaining_slots = MIN(total_slots, remaining_slots + 1) WHERE id = ?")
        .bind(platform.id).run();
    }
    await env.DB.prepare("UPDATE smm_submissions SET status = ? WHERE id = ?").bind(b.status, sub.id).run();
    return json({ success: true, message: `SMM ${b.status}` });
  }

  if (method === "POST" && path === "/api/v1/admin/services/smm/submissions/code") {
    if (!perms.has("EDIT_SERVICES_AND_RATES") && !perms.has("CREATE_SMM")) return forbidden();
    const b = await readJson(request);
    const sub = await env.DB.prepare("SELECT * FROM smm_submissions WHERE id = ?").bind(b.submissionId).first();
    if (!sub) return json({ success: false, message: "Submission not found" }, 404);
    if (sub.creator_uid && sub.creator_uid !== actor.uid && actor.role !== "SUPER_ADMIN") {
      return json({ success: false, message: "Only the SMM task creator can update submission code" }, 403);
    }
    await env.DB.prepare("UPDATE smm_submissions SET moderator_code = ? WHERE id = ?").bind(String(b.code || "").trim(), sub.id).run();
    return json({ success: true, message: "Submission code saved" });
  }

  if (method === "POST" && path === "/api/v1/admin/typing-submissions/review") {
    if (!perms.has("APPROVE_MICRO_JOBS") && !perms.has("EDIT_SERVICES_AND_RATES") && !perms.has("MANAGE_APP_SETTINGS")) {
      return forbidden();
    }
    const b = await readJson(request);
    const sub = await env.DB.prepare("SELECT * FROM typing_submissions WHERE id = ?").bind(b.targetId).first();
    if (!sub) return json({ success: false, message: "Typing submission not found" }, 404);
    if (sub.status !== "PENDING") return json({ success: false, message: "Already reviewed" }, 400);
    const nextStatus = b.status === "APPROVED" ? "APPROVED" : "REJECTED";
    if (nextStatus === "APPROVED") {
      const submitter = await safeFirst(env, "SELECT active_plan FROM users WHERE uid = ?", [sub.uid]);
      const tier = String(submitter?.active_plan || "STANDARD").toUpperCase();
      const reward = safeNum((PLAN_CONFIG[tier] || PLAN_CONFIG.STANDARD).typingReward, 1.50);
      await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(reward, sub.uid).run();
      await insertTx(env, sub.uid, "TYPING_JOB", `Typing Job Approved (${tier} · ৳${reward.toFixed(2)})`, reward, true, 0);
    }
    await env.DB.prepare("UPDATE typing_submissions SET status = ? WHERE id = ?").bind(nextStatus, sub.id).run();
    return json({ success: true, message: `Typing submission ${nextStatus}` });
  }

  if (method === "POST" && path === "/api/v1/superadmin/uid/edit") {
    if (!perms.has("CHANGE_UID")) return forbidden();
    const b = await readJson(request);
    if (!/^\d{10}$/.test(b.newUid || "")) return json({ success: false, message: "UID must be exactly 10 digits" }, 400);
    const conflict = await env.DB.prepare("SELECT 1 FROM users WHERE uid = ?").bind(b.newUid).first();
    if (conflict) return json({ success: false, message: "UID already in use" }, 409);

    await migrateUidAtomically(env, b.currentUid, b.newUid);
    await logAudit(env, actor, "EDIT_UID", b.newUid, `Changed ${b.currentUid} -> ${b.newUid}: ${b.reason || ""}`);
    return json({ success: true, message: "UID updated" });
  }

  if (method === "POST" && path === "/api/v1/superadmin/withdrawals/review") {
    if (normalizeEnum(actor.role, ["USER", "PUBLISHER", "MODERATOR", "ADMIN", "SUPER_ADMIN"], "USER") === "MODERATOR") return forbidden();
    if (actor.role !== "SUPER_ADMIN" && !perms.has("MANAGE_WITHDRAWALS")) return forbidden();
    const b = await readJson(request);
    const wd = await env.DB.prepare("SELECT * FROM withdrawals WHERE id = ?").bind(b.targetId).first();
    if (!wd) return json({ success: false, message: "Withdrawal not found" }, 404);
    if (wd.status !== "PENDING") return json({ success: false, message: "Withdrawal already reviewed" }, 400);
    const nextStatus = String(b.status || "").toUpperCase() === "APPROVED" ? "APPROVED" : "REJECTED";
    const upd = await env.DB.prepare("UPDATE withdrawals SET status = ? WHERE id = ? AND status = 'PENDING'")
      .bind(nextStatus, wd.id).run();
    if (!upd?.meta?.changes) return json({ success: false, message: "Withdrawal already reviewed" }, 400);

    if (nextStatus === "REJECTED") {
      const refundTotal = safeNum(wd.gross_amount_bdt, 0) + safeNum(wd.charge_bdt, 0);
      await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ?, monthly_withdrawals_used = MAX(0, monthly_withdrawals_used - 1) WHERE uid = ?")
        .bind(refundTotal, wd.uid).run();
      const charge = safeNum(wd.charge_bdt, 0);
      if (charge > 0) {
        const curProfit = await getSettingJson(env, "company_profit", { totalCompanyProfitBdt: 0 });
        curProfit.withdrawChargesBdt = Math.max(0, safeNum(curProfit.withdrawChargesBdt, 0) - charge);
        curProfit.totalCompanyProfitBdt = Math.max(0, safeNum(curProfit.totalCompanyProfitBdt, 0) - charge);
        await env.DB.prepare("INSERT OR REPLACE INTO app_settings (key, value_json) VALUES ('company_profit', ?)")
          .bind(JSON.stringify(curProfit)).run();
      }
      await env.DB.prepare(`
        UPDATE transactions SET status = 'REJECTED'
        WHERE uid = ? AND type = 'WITHDRAW' AND status = 'PENDING' AND (ref_id = ? OR ABS(amount_bdt - ?) < 0.01)
      `).bind(wd.uid, wd.id, safeNum(wd.gross_amount_bdt, 0)).run();
      await insertTx(env, wd.uid, "WITHDRAW_REFUND", `Withdrawal Rejected Refund (${wd.method})`, refundTotal, true, 0, "COMPLETED", wd.id);
      await createNotification(env, wd.uid, "Withdrawal Rejected", `Your ৳${wd.gross_amount_bdt} ${wd.method} withdrawal was rejected and ৳${refundTotal.toFixed(2)} refunded.`, "WITHDRAW_REJECTED", wd.id);
    } else {
      await env.DB.prepare("UPDATE users SET total_withdrawn_bdt = total_withdrawn_bdt + ? WHERE uid = ?")
        .bind(wd.gross_amount_bdt, wd.uid).run();
      await env.DB.prepare(`
        UPDATE transactions SET status = 'COMPLETED'
        WHERE uid = ? AND type = 'WITHDRAW' AND status = 'PENDING' AND (ref_id = ? OR ABS(amount_bdt - ?) < 0.01)
      `).bind(wd.uid, wd.id, safeNum(wd.gross_amount_bdt, 0)).run();
      await createNotification(env, wd.uid, "Withdrawal Approved", `Your ৳${wd.gross_amount_bdt} ${wd.method} withdrawal has been approved.`, "WITHDRAW_APPROVED", wd.id);
    }
    return json({ success: true, message: "Updated" });
  }

  if (method === "POST" && path === "/api/v1/superadmin/balance/adjust") {
    if (normalizeEnum(actor.role, ["USER", "PUBLISHER", "MODERATOR", "ADMIN", "SUPER_ADMIN"], "USER") === "MODERATOR") return forbidden();
    if (!perms.has("CHANGE_BALANCE")) return forbidden();
    const b = await readJson(request);
    await env.DB.prepare("UPDATE users SET balance_bdt = MAX(0, balance_bdt + ?) WHERE uid = ?").bind(Number(b.deltaBdt), b.targetUid).run();
    await insertTx(env, b.targetUid, "ADMIN_ADJUST", b.reason || "Admin adjustment", Math.abs(b.deltaBdt), Number(b.deltaBdt) >= 0, 0);
    await logAudit(env, actor, "BALANCE_ADJUST", b.targetUid, `${b.deltaBdt} BDT: ${b.reason}`);
    return json({ success: true, message: "Balance adjusted" });
  }

  if (method === "POST" && path === "/api/v1/superadmin/account/action") {
    const b = await readJson(request);
    if (b.action === "BAN" || b.action === "SUSPEND") {
      if (!perms.has("BAN_ACCOUNT")) return forbidden();
      const status = b.action === "BAN" ? "BANNED" : "SUSPENDED";
      await env.DB.prepare("UPDATE users SET account_status = ? WHERE uid = ?").bind(status, b.targetUid).run();
    } else if (b.action === "UNBAN" || b.action === "ACTIVATE") {
      if (!perms.has("UNBAN_ACCOUNT")) return forbidden();
      await env.DB.prepare("UPDATE users SET account_status = 'ACTIVE' WHERE uid = ?").bind(b.targetUid).run();
    } else if (b.action === "ASSIGN_BADGE" || b.action === "REMOVE_BADGE") {
      if (!perms.has("EDIT_USER_PROFILE")) return forbidden();
      await env.DB.prepare("UPDATE users SET has_blue_verify_badge = ? WHERE uid = ?").bind(b.action === "ASSIGN_BADGE" ? 1 : 0, b.targetUid).run();
    } else if (b.action === "SET_PLAN" && b.planTier) {
      if (!perms.has("CHANGE_MEMBERSHIP_PLAN") && !perms.has("EDIT_USER_PROFILE") && !perms.has("MANAGE_MEMBERSHIP_PLANS")) return forbidden();
      const tier = normalizeEnum(b.planTier, ["NONE", "BASIC", "STANDARD", "PREMIUM"], "NONE");
      if (tier === "NONE") {
        await env.DB.prepare(`
          UPDATE users SET active_plan = 'NONE', plan_days_remaining = 0, plan_purchased_at_ms = 0,
            plan_expires_at_ms = 0, plan_expired = 0 WHERE uid = ?
        `).bind(b.targetUid).run();
      } else {
        const now = Date.now();
        const exp = now + 30 * 86400000;
        await env.DB.prepare(`
          UPDATE users SET active_plan = ?, plan_days_remaining = 30, plan_purchased_at_ms = ?,
            plan_expires_at_ms = ?, plan_expired = 0,
            has_blue_verify_badge = CASE WHEN ? IN ('STANDARD','PREMIUM') THEN 1 ELSE has_blue_verify_badge END
          WHERE uid = ?
        `).bind(tier, now, exp, tier, b.targetUid).run();
      }
    } else if (b.action === "RENEW_PLAN") {
      if (!perms.has("CHANGE_MEMBERSHIP_PLAN") && !perms.has("EDIT_USER_PROFILE") && !perms.has("MANAGE_MEMBERSHIP_PLANS")) return forbidden();
      const target = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(b.targetUid).first();
      if (!target) return json({ success: false, message: "User not found" }, 404);
      const tier = normalizeEnum(b.planTier || target.active_plan, ["NONE", "BASIC", "STANDARD", "PREMIUM"], "NONE");
      if (tier === "NONE") {
        return json({ success: false, message: "User has no membership plan to renew. Assign a plan first." }, 400);
      }
      const now = Date.now();
      const exp = now + 30 * 86400000;
      await env.DB.prepare(`
        UPDATE users SET active_plan = ?, plan_days_remaining = 30, plan_purchased_at_ms = ?,
          plan_expires_at_ms = ?, plan_expired = 0,
          has_blue_verify_badge = CASE WHEN ? IN ('STANDARD','PREMIUM') THEN 1 ELSE has_blue_verify_badge END
        WHERE uid = ?
      `).bind(tier, now, exp, tier, b.targetUid).run();
      await insertTx(env, b.targetUid, "PLAN_RENEW", `Admin Renewed ${tier} Plan (30 Days)`, 0, true, 0);
    } else if (b.action === "DELETE") {
      if (!perms.has("DELETE_ACCOUNT")) return forbidden();
      await deleteUserAndPostedServices(env, b.targetUid);
    }
    await logAudit(env, actor, `ACCOUNT_${b.action}`, b.targetUid, b.reason || "");
    return json({ success: true, message: "Applied" });
  }

  if (method === "POST" && path === "/api/v1/superadmin/staff/create-admin") {
    if (!perms.has("MANAGE_STAFF_ACCOUNTS")) return forbidden();
    const b = await readJson(request);
    const seq = await nextSerial(env);
    const uid = generateUid(seq, b.mobile);
    const salt = crypto.randomUUID();
    const hash = await hashPin(b.pin, salt);
    const pinEnc = await encryptPin(b.pin, env);
    const totpSecret = generateBase32Secret();
    await env.DB.prepare(`
      INSERT INTO users (uid, serial_number, role, name, mobile, address, email, gender, age, country,
        active_plan, has_blue_verify_badge, account_status, pin_salt, pin_hash, pin_enc, mfa_enabled, totp_secret, totp_linked, granted_permissions_json, created_at_iso)
      VALUES (?, ?, ?, ?, ?, 'Chittagong, Bangladesh', ?, 'Other', 25, 'Bangladesh', 'PREMIUM', 1, 'ACTIVE', ?, ?, ?, ?, ?, 0, ?, ?)
    `).bind(uid, seq, b.role || "MODERATOR", b.name, b.mobile, b.email, salt, hash, pinEnc, b.requireTotp ? 1 : 0, totpSecret, JSON.stringify(b.permissions || []), nowIso()).run();
    const created = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(uid).first();
    const canSeePin = ["ADMIN", "SUPER_ADMIN"].includes(actor.role);
    return json({ success: true, data: mapUser(created, canSeePin ? b.pin : null) });
  }

  if (method === "POST" && path === "/api/v1/superadmin/staff/permissions") {
    if (!perms.has("MANAGE_STAFF_ACCOUNTS")) return forbidden();
    const b = await readJson(request);
    await env.DB.prepare("UPDATE users SET granted_permissions_json = ?, mfa_enabled = ? WHERE uid = ?")
      .bind(JSON.stringify(b.permissions || []), b.requireTotp ? 1 : 0, b.targetUid).run();
    if (b.resetPin && b.resetPin.length === 6) {
      const salt = crypto.randomUUID();
      const hash = await hashPin(b.resetPin, salt);
      const pinEnc = await encryptPin(b.resetPin, env);
      await env.DB.prepare("UPDATE users SET pin_salt = ?, pin_hash = ?, pin_enc = ? WHERE uid = ?").bind(salt, hash, pinEnc, b.targetUid).run();
    }
    const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(b.targetUid).first();
    const canSeePin = ["ADMIN", "SUPER_ADMIN"].includes(actor.role);
    const decPin = canSeePin ? await decryptPin(updated?.pin_enc, env) : null;
    return json({ success: true, data: mapUser(updated, decPin) });
  }

  if (method === "POST" && path === "/api/v1/superadmin/staff/revoke") {
    if (!perms.has("MANAGE_STAFF_ACCOUNTS")) return forbidden();
    const adminUid = url.searchParams.get("adminUid") || "";
    await env.DB.prepare("UPDATE users SET account_status = 'SUSPENDED' WHERE uid = ?").bind(adminUid).run();
    await env.DB.prepare("UPDATE sessions SET revoked = 1 WHERE uid = ?").bind(adminUid).run();
    return json({ success: true, message: "Revoked" });
  }

  if (method === "POST" && path === "/api/v1/superadmin/users/edit") {
    if (!perms.has("EDIT_USER_PROFILE")) return forbidden();
    const b = await readJson(request);
    const existing = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(b.targetUid).first();
    if (!existing) return json({ success: false, message: "User not found" }, 404);
    const tier = normalizeEnum(b.planTier || existing.active_plan, ["NONE", "BASIC", "STANDARD", "PREMIUM"], "NONE");
    const status = normalizeEnum(b.accountStatus || existing.account_status, ["ACTIVE", "DEACTIVATED", "SUSPENDED", "BANNED"], "ACTIVE");
    const now = Date.now();
    let daysRemaining = safeInt(existing.plan_days_remaining, 0);
    let purchasedAtMs = safeInt(existing.plan_purchased_at_ms, 0);
    let expiresAtMs = safeInt(existing.plan_expires_at_ms, 0);
    let planExpired = safeBool(existing.plan_expired) ? 1 : 0;
    if (tier === "NONE") {
      daysRemaining = 0; purchasedAtMs = 0; expiresAtMs = 0; planExpired = 0;
    } else if (existing.active_plan !== tier || safeBool(existing.plan_expired) || expiresAtMs <= 0) {
      daysRemaining = 30; purchasedAtMs = now; expiresAtMs = now + 30 * 86400000; planExpired = 0;
    }

    const canEditPin = ["ADMIN", "SUPER_ADMIN"].includes(actor.role);
    const newPin = String(b.newPin || "").trim();
    if (newPin) {
      if (!canEditPin) return json({ success: false, message: "Only Admin or Super Admin can change user PIN" }, 403);
      if (!/^\d{6}$/.test(newPin)) return json({ success: false, message: "PIN must be exactly 6 digits" }, 400);
      const salt = crypto.randomUUID();
      const hash = await hashPin(newPin, salt);
      const pinEnc = await encryptPin(newPin, env);
      await env.DB.prepare("UPDATE users SET pin_salt = ?, pin_hash = ?, pin_enc = ? WHERE uid = ?")
        .bind(salt, hash, pinEnc, b.targetUid).run();
    }

    await env.DB.prepare(`
      UPDATE users SET name=?, mobile=?, email=?, address=?, country=?, active_plan=?,
        plan_days_remaining=?, plan_purchased_at_ms=?, plan_expires_at_ms=?, plan_expired=?,
        has_blue_verify_badge=?, account_status=? WHERE uid=?
    `).bind(
      b.name, b.mobile, b.email, b.address, b.country, tier,
      daysRemaining, purchasedAtMs, expiresAtMs, planExpired,
      b.hasBlueVerifyBadge ? 1 : 0, status, b.targetUid
    ).run();
    const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(b.targetUid).first();
    const decPin = canEditPin ? (newPin || await decryptPin(updated?.pin_enc, env)) : null;
    return json({ success: true, data: mapUser(updated, decPin) });
  }

  if (method === "POST" && path === "/api/v1/admin/settings/company-rates") {
    if (!perms.has("MANAGE_APP_SETTINGS") && !perms.has("EDIT_SERVICES_AND_RATES")) return forbidden();
    const b = await readJson(request);
    await env.DB.prepare("INSERT OR REPLACE INTO app_settings (key, value_json) VALUES ('company_config', ?)")
      .bind(JSON.stringify(b.companyConfig || {})).run();
    await env.DB.prepare("INSERT OR REPLACE INTO app_settings (key, value_json) VALUES ('rates_config', ?)")
      .bind(JSON.stringify(b.ratesConfig || {})).run();
    return json({ success: true, message: "Saved" });
  }

  if (method === "POST" && path === "/api/v1/admin/settings/withdraw-banks") {
    if (!perms.has("MANAGE_WITHDRAW_BANKS") && !perms.has("MANAGE_APP_SETTINGS")) return forbidden();
    const b = await readJson(request);
    const payload = {
      bkashEnabled: b.bkashEnabled !== false,
      nagadEnabled: b.nagadEnabled !== false,
      upayEnabled: b.upayEnabled !== false,
      redotpayEnabled: b.redotpayEnabled !== false,
      binanceEnabled: b.binanceEnabled !== false,
      wiseEnabled: b.wiseEnabled !== false,
      payoneerEnabled: b.payoneerEnabled !== false,
      visaCardEnabled: b.visaCardEnabled !== false,
      swiftEnabled: b.swiftEnabled !== false
    };
    await env.DB.prepare("INSERT OR REPLACE INTO app_settings (key, value_json) VALUES ('withdraw_banks', ?)")
      .bind(JSON.stringify(payload)).run();
    return json({ success: true, data: payload });
  }

  if (method === "POST" && path === "/api/v1/admin/app-update") {
    if (!perms.has("MANAGE_APP_UPDATES") && !perms.has("MANAGE_APP_SETTINGS")) return forbidden();
    const b = await readJson(request);
    const payload = {
      title: String(b.title || "").trim(),
      linkUrl: String(b.linkUrl || "").trim(),
      latestVersionCode: Math.max(0, safeInt(b.latestVersionCode, 0))
    };
    await env.DB.prepare("INSERT OR REPLACE INTO app_settings (key, value_json) VALUES ('app_update_popup', ?)")
      .bind(JSON.stringify(payload)).run();
    return json({ success: true, data: payload });
  }

  if (method === "DELETE" && path === "/api/v1/admin/app-update") {
    if (!perms.has("MANAGE_APP_UPDATES") && !perms.has("MANAGE_APP_SETTINGS")) return forbidden();
    const empty = { title: "", linkUrl: "", latestVersionCode: 0 };
    await env.DB.prepare("INSERT OR REPLACE INTO app_settings (key, value_json) VALUES ('app_update_popup', ?)")
      .bind(JSON.stringify(empty)).run();
    return json({ success: true, data: empty });
  }

  if (method === "POST" && path === "/api/v1/admin/promos/upsert") {
    if (!perms.has("MANAGE_APP_SETTINGS") && !perms.has("MANAGE_MEMBERSHIP_PLANS")) return forbidden();
    const b = await readJson(request);
    const id = b.id || `prm_${crypto.randomUUID().slice(0, 8)}`;
    const code = String(b.code || "").trim().toUpperCase();
    if (!code) return json({ success: false, message: "Promo code required" }, 400);
    const promoType = normalizeEnum(b.promoType || "PERMANENT", ["PERMANENT", "LIMITED"], "PERMANENT");
    const maxUses = promoType === "LIMITED" ? Math.max(1, safeInt(b.maxUses, 1)) : 0;
    const iso = nowIso();
    await env.DB.prepare(`
      INSERT INTO promo_codes (id, code, discount_bdt, active, promo_type, max_uses, used_count, created_at_iso)
      VALUES (?, ?, ?, ?, ?, ?, 0, ?)
      ON CONFLICT(id) DO UPDATE SET code=excluded.code, discount_bdt=excluded.discount_bdt, active=excluded.active,
      promo_type=excluded.promo_type, max_uses=excluded.max_uses
    `).bind(id, code, safeNum(b.discountBdt, 0), b.active === false ? 0 : 1, promoType, maxUses, iso).run();
    const saved = await safeFirst(env, "SELECT * FROM promo_codes WHERE id = ?", [id]);
    return json({
      success: true,
      data: {
        id: saved.id,
        code: saved.code,
        discountBdt: safeNum(saved.discount_bdt, 0),
        active: safeBool(saved.active),
        promoType: normalizeEnum(saved.promo_type, ["PERMANENT", "LIMITED"], "PERMANENT"),
        maxUses: safeInt(saved.max_uses, 0),
        usedCount: safeInt(saved.used_count, 0),
        createdAtIso: saved.created_at_iso
      }
    });
  }
  if (method === "DELETE" && path.startsWith("/api/v1/admin/promos/")) {
    if (!perms.has("MANAGE_APP_SETTINGS") && !perms.has("MANAGE_MEMBERSHIP_PLANS")) return forbidden();
    await env.DB.prepare("DELETE FROM promo_codes WHERE id = ?").bind(path.split("/").pop()).run();
    return json({ success: true, message: "Deleted" });
  }

  if (method === "POST" && path === "/api/v1/admin/categories/upsert") {
    if (!perms.has("EDIT_CONTENT_MARKETPLACE") && !perms.has("MANAGE_APP_SETTINGS")) return forbidden();
    const b = await readJson(request);
    const targetType = String(b.targetType || "JOB").toUpperCase() === "PRODUCT" ? "PRODUCT" : "JOB";
    const name = String(b.name || "").trim();
    if (!name) return json({ success: false, message: "Category name required" }, 400);
    const id = `cat_${crypto.randomUUID().slice(0, 8)}`;
    await env.DB.prepare("INSERT INTO marketplace_categories (id, target_type, name) VALUES (?, ?, ?)").bind(id, targetType, name).run();
    return json({ success: true, data: { id, targetType, name } });
  }
  if (method === "DELETE" && path.startsWith("/api/v1/admin/categories/")) {
    if (!perms.has("EDIT_CONTENT_MARKETPLACE") && !perms.has("MANAGE_APP_SETTINGS")) return forbidden();
    await env.DB.prepare("DELETE FROM marketplace_categories WHERE id = ?").bind(path.split("/").pop()).run();
    return json({ success: true, message: "Deleted" });
  }

  if (method === "POST" && path === "/api/v1/admin/discover/groups/upsert") {
    if (!perms.has("MANAGE_APP_SETTINGS") && !perms.has("EDIT_CONTENT_MARKETPLACE")) return forbidden();
    const b = await readJson(request);
    const id = b.id || `grp_${crypto.randomUUID().slice(0, 8)}`;
    const existing = await safeFirst(env, "SELECT * FROM discover_groups WHERE id = ?", [id]);
    let code5 = existing?.code5;
    if (!code5) {
      const maxRow = await safeFirst(env, "SELECT COALESCE(MAX(CAST(code5 AS INTEGER)), 10000) + 1 AS nxt FROM discover_groups");
      code5 = String(Math.max(10001, safeInt(maxRow?.nxt, 10001)));
    }
    const allowedPlans = Array.isArray(b.allowedPlans) && b.allowedPlans.length ? b.allowedPlans : ["PREMIUM"];
    const iso = existing?.created_at_iso || nowIso();
    await env.DB.prepare(`
      INSERT INTO discover_groups (id, code5, name, description, avatar_url, allowed_plans_json, allow_member_messages, creator_uid, created_at_iso)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
      ON CONFLICT(id) DO UPDATE SET name=excluded.name, description=excluded.description, avatar_url=excluded.avatar_url,
      allowed_plans_json=excluded.allowed_plans_json, allow_member_messages=excluded.allow_member_messages
    `).bind(id, code5, b.name || "Group", b.description || "", bVal(b.avatarUrl), JSON.stringify(allowedPlans), b.allowMemberMessages === false ? 0 : 1, actor.uid, iso).run();
    const saved = await safeFirst(env, "SELECT * FROM discover_groups WHERE id = ?", [id]);
    return json({ success: true, data: mapDiscoverGroup(saved) });
  }
  if (method === "DELETE" && path.startsWith("/api/v1/admin/discover/groups/")) {
    if (!perms.has("MANAGE_APP_SETTINGS") && !perms.has("EDIT_CONTENT_MARKETPLACE")) return forbidden();
    const gid = path.split("/").pop();
    await env.DB.prepare("DELETE FROM discover_group_members WHERE group_id = ?").bind(gid).run();
    await env.DB.prepare("DELETE FROM discover_group_messages WHERE group_id = ?").bind(gid).run();
    await env.DB.prepare("DELETE FROM discover_group_call_participants WHERE group_id = ?").bind(gid).run();
    await env.DB.prepare("DELETE FROM discover_groups WHERE id = ?").bind(gid).run();
    return json({ success: true, message: "Deleted" });
  }

  if (method === "POST" && path === "/api/v1/admin/content/jobs/upsert") {
    const b = await readJson(request);
    const id = b.id || `job_${crypto.randomUUID().slice(0, 8)}`;
    const proofFieldsJson = JSON.stringify(Array.isArray(b.proofFields) ? b.proofFields : []);
    const regionType = String(b.regionType || "LOCAL").toUpperCase() === "INTERNATIONAL" ? "INTERNATIONAL" : "LOCAL";
    await env.DB.prepare(`
      INSERT INTO micro_jobs (id, publisher_uid, title, description, category_id, category_name, thumbnails_json, proof_fields_json, price_per_slot_bdt, total_slots, remaining_slots, status, region_type, created_at_ms)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
      ON CONFLICT(id) DO UPDATE SET title=excluded.title, description=excluded.description, category_id=excluded.category_id, category_name=excluded.category_name,
      proof_fields_json=excluded.proof_fields_json, price_per_slot_bdt=excluded.price_per_slot_bdt, total_slots=excluded.total_slots, remaining_slots=excluded.remaining_slots, status=excluded.status, region_type=excluded.region_type
    `).bind(id, actor.uid, b.title || "", b.description || "", b.categoryId || "social", b.categoryName || b.categoryId || "Social Tasks", JSON.stringify(Array.isArray(b.thumbnails) ? b.thumbnails : []), proofFieldsJson, safeNum(b.pricePerSlotBdt, 0), safeInt(b.totalSlots, 0), safeInt(b.remainingSlots, 0), b.status || "APPROVED", regionType, Date.now()).run();
    return json({ success: true, data: mapJob(await env.DB.prepare("SELECT * FROM micro_jobs WHERE id = ?").bind(id).first()) });
  }
  if (method === "DELETE" && path.startsWith("/api/v1/admin/content/jobs/")) {
    await env.DB.prepare("DELETE FROM micro_jobs WHERE id = ?").bind(path.split("/").pop()).run();
    return json({ success: true, message: "Deleted" });
  }

  if (method === "POST" && path === "/api/v1/admin/content/ads/upsert") {
    const b = await readJson(request);
    const id = b.id || `ad_${crypto.randomUUID().slice(0, 8)}`;
    const dDays = safeInt(b.durationDays, 30);
    const dHours = safeInt(b.durationHours, dDays * 24);
    await env.DB.prepare(`
      INSERT INTO ad_banners (id, publisher_uid, media_url, is_video, title, duration_days, duration_hours, status, target_url, view_count, created_at_ms) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?)
      ON CONFLICT(id) DO UPDATE SET media_url=excluded.media_url, is_video=excluded.is_video, title=excluded.title, duration_days=excluded.duration_days, duration_hours=excluded.duration_hours, status=excluded.status, target_url=excluded.target_url
    `).bind(id, actor.uid, b.mediaUrl || "", b.isVideo ? 1 : 0, b.title || "", dDays, dHours, b.status || "ACTIVE", bVal(b.targetUrl), Date.now()).run();
    return json({ success: true, data: mapAd(await env.DB.prepare("SELECT * FROM ad_banners WHERE id = ?").bind(id).first()) });
  }
  if (method === "DELETE" && path.startsWith("/api/v1/admin/content/ads/")) {
    const id = path.split("/").pop();
    const row = await safeFirst(env, "SELECT media_url FROM ad_banners WHERE id = ?", [id]);
    await env.DB.prepare("DELETE FROM ad_banners WHERE id = ?").bind(id).run();
    if (row?.media_url) await deleteR2ByPublicUrl(env, row.media_url);
    return json({ success: true, message: "Deleted" });
  }

  if (method === "POST" && path === "/api/v1/admin/content/banners/upsert") {
    const b = await readJson(request);
    const id = b.id || `bnr_${crypto.randomUUID().slice(0, 8)}`;
    await env.DB.prepare("INSERT OR REPLACE INTO home_banners (id, image_url, title, target_url) VALUES (?, ?, ?, ?)")
      .bind(id, b.imageUrl || "", b.title || "", bVal(b.targetUrl)).run();
    return json({ success: true, data: { id, imageUrl: b.imageUrl || "", title: b.title || "", targetUrl: bVal(b.targetUrl) } });
  }
  if (method === "DELETE" && path.startsWith("/api/v1/admin/content/banners/")) {
    const id = path.split("/").pop();
    const row = await safeFirst(env, "SELECT image_url FROM home_banners WHERE id = ?", [id]);
    await env.DB.prepare("DELETE FROM home_banners WHERE id = ?").bind(id).run();
    if (row?.image_url) await deleteR2ByPublicUrl(env, row.image_url);
    return json({ success: true, message: "Deleted" });
  }

  if (method === "POST" && path === "/api/v1/admin/content/products/upsert") {
    const b = await readJson(request);
    const id = b.id || `prod_${crypto.randomUUID().slice(0, 8)}`;
    const regionType = String(b.regionType || "LOCAL").toUpperCase() === "INTERNATIONAL" ? "INTERNATIONAL" : "LOCAL";
    const variantsJson = JSON.stringify(Array.isArray(b.variants) ? b.variants : []);
    await env.DB.prepare(`
      INSERT INTO resell_products (id, product_code, publisher_uid, title, description, category, images_json, variants_json, admin_price_bdt, resell_price_bdt, stock_slots, region_type, status, created_at_ms)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
      ON CONFLICT(id) DO UPDATE SET product_code=excluded.product_code, title=excluded.title, description=excluded.description, category=excluded.category,
      variants_json=excluded.variants_json, admin_price_bdt=excluded.admin_price_bdt, resell_price_bdt=excluded.resell_price_bdt, stock_slots=excluded.stock_slots, region_type=excluded.region_type, status=excluded.status
    `).bind(id, b.productCode || "", actor.uid, b.title || "", b.description || "", b.category || "General", JSON.stringify(Array.isArray(b.images) ? b.images : []), variantsJson, safeNum(b.adminPriceBdt, 0), safeNum(b.resellPriceBdt, 0), safeInt(b.stockSlots, 0), regionType, b.status || "APPROVED", Date.now()).run();
    return json({ success: true, data: mapProduct(await env.DB.prepare("SELECT * FROM resell_products WHERE id = ?").bind(id).first()) });
  }
  if (method === "DELETE" && path.startsWith("/api/v1/admin/content/products/")) {
    await env.DB.prepare("DELETE FROM resell_products WHERE id = ?").bind(path.split("/").pop()).run();
    return json({ success: true, message: "Deleted" });
  }

  if (method === "POST" && path === "/api/v1/admin/content/notices/upsert") {
    const b = await readJson(request);
    const id = b.id || `ntc_${crypto.randomUUID().slice(0, 8)}`;
    const iso = nowIso();
    await env.DB.prepare("INSERT OR REPLACE INTO notices (id, title, body_text, attachment_url, attachment_type, created_at_iso) VALUES (?, ?, ?, ?, ?, ?)")
      .bind(id, b.title || "", b.bodyText || "", bVal(b.attachmentUrl), b.attachmentType || "TEXT", iso).run();
    return json({ success: true, data: { id, title: b.title || "", bodyText: b.bodyText || "", attachmentUrl: bVal(b.attachmentUrl), attachmentType: b.attachmentType || "TEXT", createdAtIso: iso } });
  }
  if (method === "DELETE" && path.startsWith("/api/v1/admin/content/notices/")) {
    await env.DB.prepare("DELETE FROM notices WHERE id = ?").bind(path.split("/").pop()).run();
    return json({ success: true, message: "Deleted" });
  }

  if (method === "POST" && path === "/api/v1/admin/feed/upsert") {
    if (!perms.has("MANAGE_FEED") && !perms.has("EDIT_CONTENT_MARKETPLACE") && !perms.has("MANAGE_NOTICES")) return forbidden();
    const b = await readJson(request);
    const id = b.id || `feed_${crypto.randomUUID().slice(0, 8)}`;
    const iso = nowIso();
    const now = Date.now();
    const mType = normalizeEnum(b.mediaType || "TEXT", ["TEXT", "PHOTO", "VIDEO"], "TEXT");
    await env.DB.prepare(`
      INSERT INTO feed_posts (id, author_uid, author_name, title, body, media_type, media_url, created_at_iso, created_at_ms)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
      ON CONFLICT(id) DO UPDATE SET title=excluded.title, body=excluded.body, media_type=excluded.media_type, media_url=excluded.media_url
    `).bind(id, actor.uid, actor.name || actor.uid, String(b.title || ""), String(b.body || ""), mType, bVal(b.mediaUrl), iso, now).run();
    const saved = await safeFirst(env, "SELECT * FROM feed_posts WHERE id = ?", [id]);
    return json({ success: true, data: mapFeedPost(saved) });
  }
  if (method === "DELETE" && path.startsWith("/api/v1/admin/feed/")) {
    if (!perms.has("MANAGE_FEED") && !perms.has("EDIT_CONTENT_MARKETPLACE") && !perms.has("MANAGE_NOTICES")) return forbidden();
    const id = path.split("/").pop();
    const row = await safeFirst(env, "SELECT media_url FROM feed_posts WHERE id = ?", [id]);
    await env.DB.prepare("DELETE FROM feed_posts WHERE id = ?").bind(id).run();
    if (row?.media_url) await deleteR2ByPublicUrl(env, row.media_url);
    return json({ success: true, message: "Deleted" });
  }

  if (method === "POST" && path === "/api/v1/admin/audio/upsert") {
    if (!perms.has("MANAGE_AUDIO") && !perms.has("MANAGE_APP_SETTINGS")) return forbidden();
    const b = await readJson(request);
    const id = b.id || `aud_${crypto.randomUUID().slice(0, 8)}`;
    const category = normalizeEnum(b.category || "BOTH", ["BGM", "CALLER_TUNE", "BOTH"], "BOTH");
    const audioUrl = String(b.audioUrl || "").trim();
    if (!audioUrl) return json({ success: false, message: "Audio URL required" }, 400);
    const iso = nowIso();
    await env.DB.prepare(`
      INSERT INTO audio_tracks (id, title, category, audio_url, uploaded_by, created_at_iso)
      VALUES (?, ?, ?, ?, ?, ?)
      ON CONFLICT(id) DO UPDATE SET title=excluded.title, category=excluded.category, audio_url=excluded.audio_url
    `).bind(id, String(b.title || "Track"), category, audioUrl, actor.uid, iso).run();
    const saved = await safeFirst(env, "SELECT * FROM audio_tracks WHERE id = ?", [id]);
    return json({ success: true, data: mapAudioTrack(saved) });
  }
  if (method === "DELETE" && path.startsWith("/api/v1/admin/audio/")) {
    if (!perms.has("MANAGE_AUDIO") && !perms.has("MANAGE_APP_SETTINGS")) return forbidden();
    const id = path.split("/").pop();
    const row = await safeFirst(env, "SELECT audio_url FROM audio_tracks WHERE id = ?", [id]);
    await env.DB.prepare("DELETE FROM audio_tracks WHERE id = ?").bind(id).run();
    if (row?.audio_url) await deleteR2ByPublicUrl(env, row.audio_url);
    return json({ success: true, message: "Deleted" });
  }

  if (method === "POST" && path === "/api/v1/admin/services/drive/upsert") {
    const b = await readJson(request);
    const id = b.id || `drv_${crypto.randomUUID().slice(0, 8)}`;
    await env.DB.prepare("INSERT OR REPLACE INTO drive_offers (id, operator_name, title, data_gb, voice_minutes, validity_days, price_bdt, commission_profit_bdt) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")
      .bind(id, b.operatorName || "", b.title || "", b.dataGb || "", b.voiceMinutes || "", safeInt(b.validityDays, 30), safeNum(b.priceBdt, 0), safeNum(b.commissionProfitBdt, 0)).run();
    return json({ success: true, data: mapDrive(await env.DB.prepare("SELECT * FROM drive_offers WHERE id = ?").bind(id).first()) });
  }
  if (method === "DELETE" && path.startsWith("/api/v1/admin/services/drive/")) {
    await env.DB.prepare("DELETE FROM drive_offers WHERE id = ?").bind(path.split("/").pop()).run();
    return json({ success: true, message: "Deleted" });
  }

  if (method === "POST" && path === "/api/v1/admin/services/topup/upsert") {
    const b = await readJson(request);
    const id = b.id || `top_${crypto.randomUUID().slice(0, 8)}`;
    await env.DB.prepare("INSERT OR REPLACE INTO topup_packages (id, game_name, diamonds_label, price_bdt, cashback_bdt) VALUES (?, ?, ?, ?, ?)")
      .bind(id, b.gameName || "", b.diamondsLabel || "", safeNum(b.priceBdt, 0), safeNum(b.cashbackBdt, 0)).run();
    return json({ success: true, data: mapTopUp(await env.DB.prepare("SELECT * FROM topup_packages WHERE id = ?").bind(id).first()) });
  }
  if (method === "DELETE" && path.startsWith("/api/v1/admin/services/topup/")) {
    await env.DB.prepare("DELETE FROM topup_packages WHERE id = ?").bind(path.split("/").pop()).run();
    return json({ success: true, message: "Deleted" });
  }

  if (method === "POST" && path === "/api/v1/admin/totp/rotate") {
    if (actor.role !== "SUPER_ADMIN") return forbidden();
    const targetUid = url.searchParams.get("uid") || actor.uid;
    const target = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(targetUid).first();
    if (!target) return json({ success: false, message: "Account not found" }, 404);
    const newSecret = generateBase32Secret();
    await env.DB.prepare("UPDATE users SET totp_secret = ?, totp_linked = 0, mfa_enabled = 1 WHERE uid = ?").bind(newSecret, targetUid).run();
    await logAudit(env, actor, "ROTATE_TOTP", targetUid, "Rotated Google Authenticator secret");
    return json({
      success: true,
      data: {
        uid: targetUid,
        roleLabel: target.role,
        secretBase32: newSecret,
        otpAuthUri: `otpauth://totp/Fleearn:${encodeURIComponent(targetUid)}?secret=${newSecret}&issuer=Fleearn`,
        isAlreadyLinked: false
      }
    });
  }

  // --- Website CMS & Public Portal Management ---
  const canManageWebsiteCms = actor.role === "SUPER_ADMIN" ||
    actor.role === "ADMIN" ||
    perms.has("MANAGE_APP_SETTINGS") ||
    perms.has("EDIT_CONTENT_MARKETPLACE");

  if (path === "/api/v1/admin/website-cms") {
    if (!canManageWebsiteCms) return forbidden();
    if (method === "GET") return await handleGetWebsiteCms(env);
    if (method === "POST" || method === "PUT" || method === "PATCH") {
      return await handleSaveWebsiteCms(actor, request, env);
    }
  }

  const websiteListConfigs = [
    { base: "/api/v1/admin/apk-releases", prefix: "apk", column: "apk_releases_json", key: "apkReleases", label: "APK release" },
    { base: "/api/v1/admin/honorable-persons", prefix: "hon", column: "honorable_persons_json", key: "honorablePersons", label: "honorable person" },
    { base: "/api/v1/admin/gallery-posts", prefix: "gal", column: "gallery_posts_json", key: "galleryPosts", label: "gallery post" }
  ];
  for (const cfg of websiteListConfigs) {
    if (path === cfg.base || path.startsWith(`${cfg.base}/`)) {
      if (!canManageWebsiteCms) return forbidden();
      return await handleWebsiteCmsListRoute(actor, method, path, url, request, env, cfg);
    }
  }

  return json({ success: false, message: "Admin route not found" }, 404);
}

// ---------------- Website CMS Handlers ----------------

async function getOrCreateWebsiteCmsRow(env) {
  await env.DB.prepare(
    `INSERT OR IGNORE INTO website_cms (id, cms_json, apk_releases_json, honorable_persons_json, gallery_posts_json, updated_at_iso) VALUES ('main', '{}', '[]', '[]', '[]', ?)`
  ).bind(nowIso()).run();
  let row = await safeFirst(env, "SELECT * FROM website_cms WHERE id = 'main' LIMIT 1");
  if (!row) {
    row = await safeFirst(env, "SELECT * FROM website_cms LIMIT 1");
  }
  return row || {
    id: "main",
    cms_json: "{}",
    apk_releases_json: "[]",
    honorable_persons_json: "[]",
    gallery_posts_json: "[]",
    updated_at_iso: nowIso()
  };
}

function buildWebsiteCmsPayload(row, companyConfig = {}, ratesConfig = {}) {
  const cmsObj = safeParseJson(row?.cms_json, {});
  const apkReleases = safeParseJson(row?.apk_releases_json, []);
  const honorablePersons = safeParseJson(row?.honorable_persons_json, []);
  const galleryPosts = safeParseJson(row?.gallery_posts_json, []);
  return {
    ...(cmsObj && typeof cmsObj === "object" && !Array.isArray(cmsObj) ? cmsObj : {}),
    apkReleases: Array.isArray(apkReleases) ? apkReleases : [],
    honorablePersons: Array.isArray(honorablePersons) ? honorablePersons : [],
    galleryPosts: Array.isArray(galleryPosts) ? galleryPosts : [],
    updatedAtIso: String(row?.updated_at_iso || nowIso()),
    companyConfig,
    ratesConfig
  };
}

async function handleGetWebsiteCms(env) {
  const row = await getOrCreateWebsiteCmsRow(env);
  const companyConfig = await getSettingJson(env, "company_config", {});
  const ratesConfig = await getSettingJson(env, "rates_config", {});
  return json({
    success: true,
    data: buildWebsiteCmsPayload(row, companyConfig, ratesConfig)
  });
}

async function handleSaveWebsiteCms(actor, request, env) {
  const b = await readJson(request);
  const row = await getOrCreateWebsiteCmsRow(env);
  const rowId = String(row.id || "main");
  const existingCms = safeParseJson(row.cms_json, {});
  let nextApkReleases = safeParseJson(row.apk_releases_json, []);
  let nextHonorablePersons = safeParseJson(row.honorable_persons_json, []);
  let nextGalleryPosts = safeParseJson(row.gallery_posts_json, []);

  if (Array.isArray(b.apkReleases)) nextApkReleases = b.apkReleases;
  else if (Array.isArray(b.apk_releases)) nextApkReleases = b.apk_releases;

  if (Array.isArray(b.honorablePersons)) nextHonorablePersons = b.honorablePersons;
  else if (Array.isArray(b.honorable_persons)) nextHonorablePersons = b.honorable_persons;

  if (Array.isArray(b.galleryPosts)) nextGalleryPosts = b.galleryPosts;
  else if (Array.isArray(b.gallery_posts)) nextGalleryPosts = b.gallery_posts;

  const reservedKeys = new Set([
    "id", "cms", "apkReleases", "apk_releases", "honorablePersons", "honorable_persons",
    "galleryPosts", "gallery_posts", "updatedAtIso", "updated_at_iso", "companyConfig", "ratesConfig"
  ]);

  const nextCms = {
    ...(existingCms && typeof existingCms === "object" && !Array.isArray(existingCms) ? existingCms : {})
  };
  if (b.cms && typeof b.cms === "object" && !Array.isArray(b.cms)) {
    Object.assign(nextCms, b.cms);
  }
  if (b && typeof b === "object" && !Array.isArray(b)) {
    for (const [k, v] of Object.entries(b)) {
      if (!reservedKeys.has(k)) {
        nextCms[k] = v;
      }
    }
  }

  const updatedIso = nowIso();
  await env.DB.prepare(`
    INSERT INTO website_cms (id, cms_json, apk_releases_json, honorable_persons_json, gallery_posts_json, updated_at_iso)
    VALUES (?, ?, ?, ?, ?, ?)
    ON CONFLICT(id) DO UPDATE SET
      cms_json = excluded.cms_json,
      apk_releases_json = excluded.apk_releases_json,
      honorable_persons_json = excluded.honorable_persons_json,
      gallery_posts_json = excluded.gallery_posts_json,
      updated_at_iso = excluded.updated_at_iso
  `).bind(
    rowId,
    JSON.stringify(nextCms),
    JSON.stringify(nextApkReleases),
    JSON.stringify(nextHonorablePersons),
    JSON.stringify(nextGalleryPosts),
    updatedIso
  ).run();

  await logAudit(env, actor, "EDIT_WEBSITE_CMS", rowId, "Updated website CMS content");
  const saved = await safeFirst(env, "SELECT * FROM website_cms WHERE id = ?", [rowId]);
  const companyConfig = await getSettingJson(env, "company_config", {});
  const ratesConfig = await getSettingJson(env, "rates_config", {});
  return json({
    success: true,
    message: "Website CMS saved",
    data: buildWebsiteCmsPayload(saved || row, companyConfig, ratesConfig)
  });
}

async function handleWebsiteCmsListRoute(actor, method, path, url, request, env, cfg) {
  const row = await getOrCreateWebsiteCmsRow(env);
  const rowId = String(row.id || "main");
  const currentList = safeParseJson(row[cfg.column], []);
  const normalizedList = Array.isArray(currentList) ? currentList : [];
  const pathSuffix = path.length > cfg.base.length ? decodeURIComponent(path.slice(cfg.base.length + 1)) : "";

  if (method === "GET") {
    return json({ success: true, data: normalizedList, [cfg.key]: normalizedList });
  }

  if (method === "POST" || method === "PUT" || method === "PATCH") {
    const b = await readJson(request);
    const bulkList = Array.isArray(b)
      ? b
      : Array.isArray(b?.items)
        ? b.items
        : Array.isArray(b?.[cfg.key])
          ? b[cfg.key]
          : null;

    if (bulkList) {
      const updatedIso = nowIso();
      const cleaned = bulkList.map(item => ({
        ...(item && typeof item === "object" ? item : {}),
        id: String(item?.id || "").trim() || `${cfg.prefix}_${crypto.randomUUID().slice(0, 8)}`,
        updatedAtIso: updatedIso
      }));
      await env.DB.prepare(`UPDATE website_cms SET ${cfg.column} = ?, updated_at_iso = ? WHERE id = ?`)
        .bind(JSON.stringify(cleaned), updatedIso, rowId).run();
      await logAudit(env, actor, `UPSERT_${cfg.prefix.toUpperCase()}`, rowId, `Updated ${cfg.label} list (${cleaned.length} items)`);
      return json({ success: true, message: "Saved", data: cleaned, items: cleaned, [cfg.key]: cleaned });
    }

    const itemId = String(b?.id || pathSuffix || url.searchParams.get("id") || "").trim() || `${cfg.prefix}_${crypto.randomUUID().slice(0, 8)}`;
    const existingIdx = normalizedList.findIndex(it => String(it?.id || "") === itemId);
    const existingItem = existingIdx >= 0 && typeof normalizedList[existingIdx] === "object" ? normalizedList[existingIdx] : {};
    const updatedIso = nowIso();
    const savedItem = {
      ...existingItem,
      ...(b && typeof b === "object" ? b : {}),
      id: itemId,
      createdAtIso: String(existingItem?.createdAtIso || b?.createdAtIso || updatedIso),
      updatedAtIso: updatedIso
    };
    const nextList = [...normalizedList];
    if (existingIdx >= 0) {
      nextList[existingIdx] = savedItem;
    } else {
      nextList.unshift(savedItem);
    }

    await env.DB.prepare(`UPDATE website_cms SET ${cfg.column} = ?, updated_at_iso = ? WHERE id = ?`)
      .bind(JSON.stringify(nextList), updatedIso, rowId).run();
    await logAudit(env, actor, `UPSERT_${cfg.prefix.toUpperCase()}`, itemId, `Saved ${cfg.label}`);
    return json({
      success: true,
      message: "Saved",
      data: savedItem,
      items: nextList,
      [cfg.key]: nextList
    });
  }

  if (method === "DELETE") {
    let targetId = String(pathSuffix || url.searchParams.get("id") || "").trim();
    if (!targetId) {
      const b = await readJson(request);
      targetId = String(b?.id || "").trim();
    }
    if (!targetId) {
      return json({ success: false, message: `Missing ${cfg.label} id` }, 400);
    }
    const nextList = normalizedList.filter(it => String(it?.id || "") !== targetId);
    const updatedIso = nowIso();
    await env.DB.prepare(`UPDATE website_cms SET ${cfg.column} = ?, updated_at_iso = ? WHERE id = ?`)
      .bind(JSON.stringify(nextList), updatedIso, rowId).run();
    await logAudit(env, actor, `DELETE_${cfg.prefix.toUpperCase()}`, targetId, `Deleted ${cfg.label}`);
    return json({
      success: true,
      message: "Deleted",
      data: { id: targetId },
      items: nextList,
      [cfg.key]: nextList
    });
  }

  return json({ success: false, message: "Method not allowed" }, 405);
}

// ---------------- Crypto, JWT, TOTP & Safe Query Helpers ----------------

async function safeSelect(env, sql, params = []) {
  try {
    const res = await env.DB.prepare(sql).bind(...params).all();
    return res.results || [];
  } catch (_e) {
    return [];
  }
}

async function safeFirst(env, sql, params = []) {
  try {
    const res = await env.DB.prepare(sql).bind(...params).first();
    return res || null;
  } catch (_e) {
    return null;
  }
}

async function createSessionToken(uid, env) {
  const tokenId = crypto.randomUUID();
  const exp = Math.floor(Date.now() / 1000) + 60 * 60 * 24 * 30;
  await env.DB.prepare("INSERT INTO sessions (token_id, uid, revoked, expires_at, created_at) VALUES (?, ?, 0, ?, ?)")
    .bind(tokenId, uid, exp, Math.floor(Date.now() / 1000)).run();
  const header = base64UrlEncode(JSON.stringify({ alg: "HS256", typ: "JWT" }));
  const payload = base64UrlEncode(JSON.stringify({ sub: uid, jti: tokenId, exp }));
  const sig = await hmacSha256Base64Url(getSigningSecret(env), `${header}.${payload}`);
  return `${header}.${payload}.${sig}`;
}

async function requireAuth(request, env) {
  const authHeader = request.headers.get("Authorization") || "";
  if (!authHeader.startsWith("Bearer ")) {
    return { error: json({ success: false, message: "Authentication required" }, 401) };
  }
  const token = authHeader.slice(7).trim();
  const parts = token.split(".");
  if (parts.length !== 3) return { error: json({ success: false, message: "Invalid token" }, 401) };
  const expectedSig = await hmacSha256Base64Url(getSigningSecret(env), `${parts[0]}.${parts[1]}`);
  if (parts[2] !== expectedSig) return { error: json({ success: false, message: "Invalid signature" }, 401) };

  const payload = safeParseJson(base64UrlDecode(parts[1]), null);
  if (!payload || !payload.sub || payload.exp < Math.floor(Date.now() / 1000)) {
    return { error: json({ success: false, message: "Session expired" }, 401) };
  }
  const sess = await env.DB.prepare("SELECT * FROM sessions WHERE token_id = ? AND revoked = 0").bind(payload.jti).first();
  if (!sess) return { error: json({ success: false, message: "Session revoked" }, 401) };
  const user = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(payload.sub).first();
  if (!user) return { error: json({ success: false, message: "Account not found" }, 401) };
  return { user, tokenId: payload.jti };
}

function getSigningSecret(env) {
  return env.JWT_SECRET || env.FLEEARN_APP_CLIENT_KEY || env.CF_CALLS_TOKEN || "fleearn-ephemeral";
}

async function hashPin(pin, salt) {
  const data = new TextEncoder().encode(`${salt}:${pin}`);
  const buf = await crypto.subtle.digest("SHA-256", data);
  return [...new Uint8Array(buf)].map(b => b.toString(16).padStart(2, "0")).join("");
}

async function verifyPin(pin, salt, expectedHash) {
  if (!pin || !salt || !expectedHash) return false;
  return (await hashPin(pin, salt)) === expectedHash;
}

async function verifyTotp(secretBase32, code) {
  if (!secretBase32 || !/^\d{6}$/.test(code || "")) return false;
  const keyBytes = base32Decode(secretBase32);
  if (!keyBytes.length) return false;
  const cryptoKey = await crypto.subtle.importKey("raw", keyBytes, { name: "HMAC", hash: "SHA-1" }, false, ["sign"]);
  const nowStep = Math.floor(Date.now() / 1000 / 30);
  for (let delta = -1; delta <= 1; delta++) {
    const counter = nowStep + delta;
    const msg = new ArrayBuffer(8);
    new DataView(msg).setUint32(4, counter, false);
    const sig = new Uint8Array(await crypto.subtle.sign("HMAC", cryptoKey, msg));
    const offset = sig[sig.length - 1] & 0x0f;
    const bin = ((sig[offset] & 0x7f) << 24) | ((sig[offset + 1] & 0xff) << 16) | ((sig[offset + 2] & 0xff) << 8) | (sig[offset + 3] & 0xff);
    if (String(bin % 1000000).padStart(6, "0") === code) return true;
  }
  return false;
}

function generateBase32Secret(len = 20) {
  const alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
  const bytes = new Uint8Array(len);
  crypto.getRandomValues(bytes);
  return [...bytes].map(b => alphabet[b % 32]).join("");
}

function base32Decode(str) {
  const alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
  const clean = str.toUpperCase().replace(/[^A-Z2-7]/g, "");
  let bits = 0, value = 0;
  const out = [];
  for (const ch of clean) {
    value = (value << 5) | alphabet.indexOf(ch);
    bits += 5;
    if (bits >= 8) {
      out.push((value >>> (bits - 8)) & 255);
      bits -= 8;
    }
  }
  return new Uint8Array(out);
}

async function hmacSha256Base64Url(secret, message) {
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  const sig = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(message));
  return btoa(String.fromCharCode(...new Uint8Array(sig))).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function base64UrlEncode(str) {
  return btoa(unescape(encodeURIComponent(str))).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function base64UrlDecode(str) {
  const pad = str.replace(/-/g, "+").replace(/_/g, "/") + "===".slice((str.length + 3) % 4);
  return decodeURIComponent(escape(atob(pad)));
}

async function nextSerial(env) {
  const row = await safeFirst(env, "SELECT COALESCE(MAX(serial_number), 10) + 1 AS next_sn FROM users");
  return Number(row?.next_sn || 11);
}

function generateUid(serialNumber, mobile) {
  const digits = String(mobile || "").replace(/\D/g, "");
  const uid = digits.length > 10 ? digits.slice(1, 11) : digits.padStart(10, "0");
  return uid.padStart(10, "0");
}

function getEffectivePermissions(user) {
  const roleUpper = normalizeEnum(user.role, ["USER", "PUBLISHER", "MODERATOR", "ADMIN", "SUPER_ADMIN"], "USER");
  if (roleUpper === "SUPER_ADMIN") return new Set(ALL_ADMIN_FUNCTIONS);
  const custom = safeParseJson(user.granted_permissions_json, [])
    .map(p => String(p || "").trim().toUpperCase())
    .filter(p => ALL_ADMIN_FUNCTIONS.includes(p));
  if (roleUpper === "MODERATOR") return new Set(custom);
  if (roleUpper === "ADMIN") return custom.length ? new Set(custom) : DEFAULT_ADMIN_FUNCTIONS;
  return new Set();
}

async function insertTx(env, uid, type, title, amountBdt, isCredit, feeBdt = 0, status = "COMPLETED", refId = null) {
  await env.DB.prepare(`
    INSERT INTO transactions (id, uid, type, title, amount_bdt, is_credit, fee_bdt, status, ref_id, created_at_iso, created_at_ms)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
  `).bind(
    `tx_${crypto.randomUUID().slice(0, 10)}`,
    uid,
    type,
    title,
    safeNum(amountBdt, 0),
    isCredit ? 1 : 0,
    safeNum(feeBdt, 0),
    status,
    refId || null,
    nowIso(),
    Date.now()
  ).run();
}

async function addCompanyProfit(env, field, delta) {
  if (!delta || delta <= 0) return;
  const cur = await getSettingJson(env, "company_profit", { totalCompanyProfitBdt: 0 });
  cur[field] = safeNum(cur[field], 0) + safeNum(delta, 0);
  cur.totalCompanyProfitBdt = safeNum(cur.totalCompanyProfitBdt, 0) + safeNum(delta, 0);
  await env.DB.prepare("INSERT OR REPLACE INTO app_settings (key, value_json) VALUES ('company_profit', ?)")
    .bind(JSON.stringify(cur)).run();
}

async function logAudit(env, actor, action, targetUid, reason) {
  await env.DB.prepare("INSERT INTO audit_logs (id, actor_uid, actor_role, action, target_uid, reason, created_at_iso) VALUES (?, ?, ?, ?, ?, ?, ?)")
    .bind(`log_${crypto.randomUUID().slice(0, 8)}`, actor.uid, actor.role, action, targetUid || null, reason, nowIso()).run();
}

async function getSettingJson(env, key, fallback) {
  const row = await env.DB.prepare("SELECT value_json FROM app_settings WHERE key = ?").bind(key).first();
  return row ? safeParseJson(row.value_json, fallback) : fallback;
}

function safeParseJson(str, fallback) {
  if (str === null || str === undefined || str === "") return fallback;
  try {
    const parsed = JSON.parse(str);
    if (parsed === null || parsed === undefined) return fallback;
    if (Array.isArray(fallback) && !Array.isArray(parsed)) return fallback;
    return parsed;
  } catch {
    return fallback;
  }
}

function safeNum(v, fallback = 0) {
  const n = Number(v);
  return Number.isFinite(n) ? n : fallback;
}

function safeInt(v, fallback = 0) {
  return Math.trunc(safeNum(v, fallback));
}

function safeBool(v) {
  return v === true || v === 1 || v === "1" || String(v || "").trim().toLowerCase() === "true";
}

function normalizeEnum(val, allowed, fallback) {
  const upper = String(val || "").trim().toUpperCase();
  return allowed.includes(upper) ? upper : fallback;
}

async function readJson(request) {
  return await request.json().catch(() => ({}));
}

function sanitizeSegment(s) {
  return String(s).replace(/[^a-zA-Z0-9_-]/g, "") || "uploads";
}

function sanitizeFileName(s) {
  return String(s).replace(/[^a-zA-Z0-9._-]/g, "") || `${crypto.randomUUID()}.bin`;
}

function nowIso() {
  return new Date().toISOString().slice(0, 16).replace("T", " ");
}

function json(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json", ...corsHeaders() }
  });
}

function forbidden() {
  return json({ success: false, message: "Permission denied" }, 403);
}

function corsHeaders() {
  return {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "GET, POST, PUT, PATCH, DELETE, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type, Authorization, X-Fleearn-Client-Key, X-SuperAdmin-MFA"
  };
}

function bVal(v) {
  return v === undefined ? null : v;
}

async function requireActivePlan(env, actor) {
  const fresh = await enforcePlanLifecycle(env, actor);
  const role = normalizeEnum(fresh.role, ["USER", "PUBLISHER", "MODERATOR", "ADMIN", "SUPER_ADMIN"], "USER");
  if (["MODERATOR", "ADMIN", "SUPER_ADMIN"].includes(role)) {
    return { user: fresh };
  }
  const plan = normalizeEnum(fresh.active_plan, ["NONE", "BASIC", "STANDARD", "PREMIUM"], "NONE");
  if (plan === "NONE" || safeBool(fresh.plan_expired)) {
    return {
      error: json({
        success: false,
        message: "Please activate a membership plan first to continue."
      }, 403)
    };
  }
  return { user: fresh };
}

function getPeriodKeys(nowMs = Date.now()) {
  const bd = new Date(nowMs + 6 * 3600000);
  const y = bd.getUTCFullYear();
  const m = String(bd.getUTCMonth() + 1).padStart(2, "0");
  const d = String(bd.getUTCDate()).padStart(2, "0");
  const tmp = new Date(Date.UTC(bd.getUTCFullYear(), bd.getUTCMonth(), bd.getUTCDate()));
  const dayNum = tmp.getUTCDay() || 7;
  tmp.setUTCDate(tmp.getUTCDate() + 4 - dayNum);
  const yearStart = new Date(Date.UTC(tmp.getUTCFullYear(), 0, 1));
  const weekNo = Math.ceil((((tmp - yearStart) / 86400000) + 1) / 7);
  return {
    dayKey: `${y}-${m}-${d}`,
    weekKey: `${tmp.getUTCFullYear()}-W${String(weekNo).padStart(2, "0")}`,
    monthKey: `${y}-${m}`,
    yearKey: `${y}`
  };
}

async function getAesKey(env) {
  const secretBytes = new TextEncoder().encode(env.PIN_CRYPT_KEY || getSigningSecret(env));
  const digest = await crypto.subtle.digest("SHA-256", secretBytes);
  return await crypto.subtle.importKey("raw", digest, { name: "AES-GCM" }, false, ["encrypt", "decrypt"]);
}

async function encryptPin(pin, env) {
  try {
    if (!pin) return null;
    const key = await getAesKey(env);
    const iv = crypto.getRandomValues(new Uint8Array(12));
    const ct = await crypto.subtle.encrypt({ name: "AES-GCM", iv }, key, new TextEncoder().encode(String(pin)));
    const b64Iv = btoa(String.fromCharCode(...iv));
    const b64Ct = btoa(String.fromCharCode(...new Uint8Array(ct)));
    return `v1:${b64Iv}:${b64Ct}`;
  } catch (_) {
    return null;
  }
}

async function decryptPin(pinEnc, env) {
  try {
    if (!pinEnc || !String(pinEnc).startsWith("v1:")) return null;
    const parts = String(pinEnc).split(":");
    if (parts.length !== 3) return null;
    const iv = Uint8Array.from(atob(parts[1]), c => c.charCodeAt(0));
    const ct = Uint8Array.from(atob(parts[2]), c => c.charCodeAt(0));
    const key = await getAesKey(env);
    const plain = await crypto.subtle.decrypt({ name: "AES-GCM", iv }, key, ct);
    return new TextDecoder().decode(plain);
  } catch (_) {
    return null;
  }
}

async function deleteR2ByPublicUrl(env, publicUrl) {
  try {
    if (!env.FLEEARN_MEDIA || !publicUrl) return;
    const u = new URL(String(publicUrl));
    let key = decodeURIComponent(u.pathname.replace(/^\/+/, ""));
    if (key.startsWith("api/v1/media/file/")) {
      key = key.replace("api/v1/media/file/", "");
    }
    if (!key || key.includes("..")) return;
    await env.FLEEARN_MEDIA.delete(key);
  } catch (_) {}
}

async function createNotification(env, uid, title, body, kind = "GENERAL", refId = null) {
  if (!uid) return;
  try {
    await env.DB.prepare(`
      INSERT INTO user_notifications (id, uid, title, body, kind, ref_id, is_read, created_at_iso, created_at_ms)
      VALUES (?, ?, ?, ?, ?, ?, 0, ?, ?)
    `).bind(`ntf_${crypto.randomUUID().slice(0, 10)}`, uid, String(title || ""), String(body || ""), kind, refId, nowIso(), Date.now()).run();
  } catch (_) {}
}

let lastSweepAtMs = 0;

async function runLazyAutoSweeps(env) {
  const now = Date.now();
  if (now - lastSweepAtMs < 60000) return;
  lastSweepAtMs = now;
  const h30 = 30 * 3600000;
  const d5 = 5 * 86400000;

  try {
    await env.DB.prepare("UPDATE micro_jobs SET status = 'APPROVED' WHERE status = 'PENDING' AND created_at_ms > 0 AND (? - created_at_ms) >= ?").bind(now, h30).run();
    await env.DB.prepare("UPDATE resell_products SET status = 'APPROVED' WHERE status = 'PENDING' AND created_at_ms > 0 AND (? - created_at_ms) >= ?").bind(now, h30).run();
    await env.DB.prepare("UPDATE ad_banners SET status = 'ACTIVE' WHERE status = 'PENDING' AND created_at_ms > 0 AND (? - created_at_ms) >= ?").bind(now, h30).run();
    await env.DB.prepare("UPDATE ad_banners SET status = 'EXPIRED' WHERE status = 'ACTIVE' AND created_at_ms > 0 AND (? - created_at_ms) >= (COALESCE(NULLIF(duration_hours, 0), duration_days * 24) * 3600000)").bind(now).run();

    const expiredJobSubs = await safeSelect(
      env,
      `SELECT s.id, s.job_id, s.worker_uid, j.title AS job_title, j.price_per_slot_bdt
       FROM job_submissions s INNER JOIN micro_jobs j ON s.job_id = j.id
       WHERE s.status = 'PENDING' AND s.created_at_ms > 0 AND (? - s.created_at_ms) >= ? LIMIT 50`,
      [now, h30]
    );
    for (const s of expiredJobSubs) {
      const upd = await env.DB.prepare("UPDATE job_submissions SET status = 'APPROVED' WHERE id = ? AND status = 'PENDING'").bind(s.id).run();
      if (upd?.meta?.changes > 0) {
        await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(s.price_per_slot_bdt, s.worker_uid).run();
        await insertTx(env, s.worker_uid, "MICRO_JOB_REWARD", `Auto-Approved (30h): ${s.job_title}`, s.price_per_slot_bdt, true, 0, "COMPLETED", s.id);
        await createNotification(env, s.worker_uid, "Job Auto-Approved", `Your submission for '${s.job_title}' was auto-approved after 30 hours.`, "JOB_APPROVED", s.id);
      }
    }

    const expiredTyping = await safeSelect(
      env,
      "SELECT t.id, t.uid, COALESCE(u.active_plan, 'STANDARD') AS plan_tier FROM typing_submissions t LEFT JOIN users u ON t.uid = u.uid WHERE t.status = 'PENDING' AND t.created_at_ms > 0 AND (? - t.created_at_ms) >= ? LIMIT 50",
      [now, h30]
    );
    for (const t of expiredTyping) {
      const tier = String(t.plan_tier || "STANDARD").toUpperCase();
      const typingReward = safeNum((PLAN_CONFIG[tier] || PLAN_CONFIG.STANDARD).typingReward, 1.50);
      const upd = await env.DB.prepare("UPDATE typing_submissions SET status = 'APPROVED' WHERE id = ? AND status = 'PENDING'").bind(t.id).run();
      if (upd?.meta?.changes > 0) {
        await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(typingReward, t.uid).run();
        await insertTx(env, t.uid, "TYPING_JOB", `Typing Job Auto-Approved (${tier} · 30h)`, typingReward, true, 0, "COMPLETED", t.id);
        await createNotification(env, t.uid, "Typing Job Approved", `Auto-approved after 30h (৳${typingReward.toFixed(2)}).`, "TYPING_APPROVED", t.id);
      }
    }

    const expiredOrders = await safeSelect(
      env,
      `SELECT o.*, COALESCE(NULLIF(o.publisher_uid, ''), p.publisher_uid, '') AS eff_pub_uid,
        COALESCE(NULLIF(o.admin_price_bdt, 0), p.admin_price_bdt, o.paid_bdt) AS eff_admin_price
       FROM resell_orders o LEFT JOIN resell_products p ON o.product_code = p.product_code
       WHERE o.status = 'PENDING' AND o.created_at_ms > 0 AND (? - o.created_at_ms) >= ? LIMIT 50`,
      [now, d5]
    );
    for (const o of expiredOrders) {
      const upd = await env.DB.prepare("UPDATE resell_orders SET status = 'REFUNDED', held_released = 1 WHERE id = ? AND status = 'PENDING'").bind(o.id).run();
      if (upd?.meta?.changes > 0) {
        const pubUid = o.eff_pub_uid;
        const adminPrice = safeNum(o.eff_admin_price, 0);
        if (pubUid && adminPrice > 0) {
          await env.DB.prepare("UPDATE users SET pending_balance_bdt = MAX(0, pending_balance_bdt - ?) WHERE uid = ?").bind(adminPrice, pubUid).run();
        }
        await env.DB.prepare("UPDATE transactions SET status = 'REFUNDED' WHERE uid = ? AND type = 'RESELL_ORDER' AND status = 'PENDING' AND (ref_id = ? OR ABS(amount_bdt - ?) < 0.01)")
          .bind(o.buyer_uid, o.id, safeNum(o.paid_bdt, 0)).run();
        const refund = safeNum(o.paid_bdt, 0);
        if (refund > 0) {
          await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(refund, o.buyer_uid).run();
          await insertTx(env, o.buyer_uid, "RESELL_REFUND", `Auto-Refund (5d): ${o.product_code}`, refund, true, 0, "COMPLETED", o.id);
        }
        await env.DB.prepare("UPDATE resell_products SET stock_slots = stock_slots + 1 WHERE product_code = ?").bind(o.product_code).run();
        await createNotification(env, o.buyer_uid, "Order Auto-Refunded", "Your order was refunded because the seller did not respond within 5 days.", "RESELL_AUTO_REFUND", o.id);
      }
    }
  } catch (_) {}
}

async function handleGetFeed(env) {
  const rows = await safeSelect(env, "SELECT * FROM feed_posts ORDER BY created_at_ms DESC, created_at_iso DESC LIMIT 100");
  return json({ success: true, data: rows.map(mapFeedPost) });
}

async function handleGetAudioCatalog(env) {
  const rows = await safeSelect(env, "SELECT * FROM audio_tracks ORDER BY created_at_iso DESC");
  return json({ success: true, data: rows.map(mapAudioTrack) });
}

async function handleSetCallerTune(actor, request, env) {
  const freshActor = await enforcePlanLifecycle(env, actor);
  const role = normalizeEnum(freshActor.role, ["USER", "PUBLISHER", "MODERATOR", "ADMIN", "SUPER_ADMIN"], "USER");
  const isPrem = role === "ADMIN" || role === "SUPER_ADMIN" || (freshActor.active_plan === "PREMIUM" && !safeBool(freshActor.plan_expired));
  if (!isPrem) {
    return json({ success: false, message: "Caller Tune is available exclusively for Premium Plan members." }, 403);
  }
  const b = await readJson(request);
  const urlVal = b.audioUrl ? String(b.audioUrl).trim() : null;
  await env.DB.prepare("UPDATE users SET caller_tune_url = ? WHERE uid = ?").bind(urlVal, freshActor.uid).run();
  const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(freshActor.uid).first();
  return json({ success: true, data: mapUser(updated) });
}

async function handleGetNotifications(actor, env) {
  const rows = await safeSelect(env, "SELECT * FROM user_notifications WHERE uid = ? ORDER BY created_at_ms DESC, created_at_iso DESC LIMIT 100", [actor.uid]);
  return json({
    success: true,
    data: rows.map(n => ({
      id: n.id, uid: n.uid, title: n.title, body: n.body,
      kind: n.kind || "GENERAL", refId: n.ref_id || null,
      isRead: safeBool(n.is_read), createdAtIso: n.created_at_iso || ""
    }))
  });
}

async function handleMarkNotificationsRead(actor, env) {
  await env.DB.prepare("UPDATE user_notifications SET is_read = 1 WHERE uid = ? AND is_read = 0").bind(actor.uid).run();
  return json({ success: true, message: "Marked read" });
}

async function handleGetWithdrawBanks(env) {
  const banks = await getSettingJson(env, "withdraw_banks", { bkashEnabled: true, nagadEnabled: true, redotpayEnabled: true, swiftEnabled: true });
  return json({ success: true, data: banks });
}

async function handleGetPostedJobSubmissions(actor, env) {
  await runLazyAutoSweeps(env);
  const myJobsRows = await safeSelect(
    env,
    "SELECT * FROM micro_jobs WHERE publisher_uid = ? ORDER BY created_at_ms DESC",
    [actor.uid]
  );
  const rows = await safeSelect(
    env,
    `SELECT s.*, j.title AS job_title, j.publisher_uid AS job_pub_uid, j.price_per_slot_bdt AS reward_bdt,
      COALESCE(u.name, '') AS worker_name
     FROM job_submissions s
     INNER JOIN micro_jobs j ON s.job_id = j.id
     LEFT JOIN users u ON s.worker_uid = u.uid
     WHERE j.publisher_uid = ?
     ORDER BY s.created_at_iso DESC LIMIT 120`,
    [actor.uid]
  );
  return json({
    success: true,
    data: {
      myJobs: myJobsRows.map(mapJob),
      submissions: rows.map(s => ({
        id: s.id, jobId: s.job_id, jobTitle: s.job_title || "", publisherUid: s.job_pub_uid || actor.uid,
        workerUid: s.worker_uid, workerName: s.worker_name || "", proofText: s.proof_text || "",
        proofMediaUrl: s.proof_media_url || null,
        proofEntries: safeParseJson(s.proof_entries_json, []),
        rewardBdt: safeNum(s.reward_bdt, 0),
        status: s.status || "PENDING", createdAtIso: s.created_at_iso || ""
      }))
    }
  });
}

async function handleUserReviewJobSubmission(actor, request, env) {
  return await handlePublisherReviewJobSubmission(actor, request, env);
}

async function handleGetPublisherChats(actor, env) {
  const isPub = actor.role === "PUBLISHER";
  const rows = isPub
    ? await safeSelect(
        env,
        `SELECT c.*, u.name AS peer_name, '' AS peer_org, u.profile_photo_url AS peer_photo_url, NULL AS peer_org_photo
         FROM publisher_chats c
         LEFT JOIN users u ON c.buyer_uid = u.uid
         WHERE c.publisher_uid = ?
         ORDER BY c.created_at_iso DESC LIMIT 200`,
        [actor.uid]
      )
    : await safeSelect(
        env,
        `SELECT c.*, u.name AS peer_name, u.organization_name AS peer_org, u.profile_photo_url AS peer_photo_url, u.organization_photo_url AS peer_org_photo
         FROM publisher_chats c
         LEFT JOIN users u ON c.publisher_uid = u.uid
         WHERE c.buyer_uid = ?
         ORDER BY c.created_at_iso DESC LIMIT 200`,
        [actor.uid]
      );
  const byPeer = new Map();
  for (const r of rows) {
    const peerUid = isPub ? r.buyer_uid : r.publisher_uid;
    if (!byPeer.has(peerUid)) {
      const displayName = isPub
        ? (r.peer_name || r.sender_name || peerUid)
        : (r.peer_org || r.peer_name || peerUid);
      byPeer.set(peerUid, {
        buyerUid: peerUid,
        buyerName: displayName,
        buyerPhotoUrl: (isPub ? r.peer_photo_url : (r.peer_org_photo || r.peer_photo_url)) || null,
        lastMessage: r.message_type === "VOICE" ? "Voice Note" : String(r.content || ""),
        lastAtIso: r.created_at_iso || ""
      });
    }
  }
  return json({ success: true, data: [...byPeer.values()] });
}

function mapUser(u, adminVisiblePin = null) {
  const perms = safeParseJson(u.granted_permissions_json, [])
    .map(p => String(p || "").trim().toUpperCase())
    .filter(p => ALL_ADMIN_FUNCTIONS.includes(p));
  return {
    uid: String(u.uid ?? ""),
    role: normalizeEnum(u.role, ["USER", "PUBLISHER", "MODERATOR", "ADMIN", "SUPER_ADMIN"], "USER"),
    name: String(u.name ?? ""),
    fatherName: String(u.father_name ?? ""),
    profilePhotoUrl: u.profile_photo_url ? String(u.profile_photo_url) : null,
    mobile: String(u.mobile ?? ""),
    address: String(u.address ?? ""),
    email: String(u.email ?? ""),
    gender: String(u.gender || "Other"),
    age: safeInt(u.age, 18),
    country: String(u.country || "Bangladesh"),
    nidOrBirthReg: u.nid_or_birth_reg ? String(u.nid_or_birth_reg) : null,
    organizationName: u.organization_name ? String(u.organization_name) : null,
    organizationEmailOrWeb: u.organization_email_or_web ? String(u.organization_email_or_web) : null,
    organizationPhotoUrl: u.organization_photo_url ? String(u.organization_photo_url) : null,
    referralCodeUsed: u.referral_code_used ? String(u.referral_code_used) : null,
    teamName: u.team_name ? String(u.team_name) : null,
    activePlan: normalizeEnum(u.active_plan, ["NONE", "BASIC", "STANDARD", "PREMIUM"], "NONE"),
    planDaysRemaining: safeInt(u.plan_days_remaining, 0),
    hasBlueVerifyBadge: safeBool(u.has_blue_verify_badge),
    accountStatus: normalizeEnum(u.account_status, ["ACTIVE", "DEACTIVATED", "SUSPENDED", "BANNED"], "ACTIVE"),
    balanceBdt: safeNum(u.balance_bdt, 0),
    pendingBalanceBdt: safeNum(u.pending_balance_bdt, 0),
    totalWithdrawnBdt: safeNum(u.total_withdrawn_bdt, 0),
    loginStreakDays: safeInt(u.streak_count ?? u.login_streak_days, 1),
    accountAgeDays: computeLiveAccountAgeDays(u.created_at_iso, u.account_age_days),
    createdAtIso: String(u.created_at_iso ?? ""),
    monthlyWithdrawalsUsed: safeInt(u.monthly_withdrawals_used, 0),
    dailyActivityPercent: safeInt(u.daily_activity_percent, 0),
    mfaEnabled: safeBool(u.mfa_enabled),
    grantedPermissions: perms,
    planPurchasedAtMs: safeInt(u.plan_purchased_at_ms, 0),
    planExpiresAtMs: safeInt(u.plan_expires_at_ms, 0),
    planExpired: safeBool(u.plan_expired),
    callerTuneUrl: u.caller_tune_url ? String(u.caller_tune_url) : null,
    adminVisiblePin: adminVisiblePin ? String(adminVisiblePin) : null,
    latitude: u.latitude != null ? Number(u.latitude) : null,
    longitude: u.longitude != null ? Number(u.longitude) : null,
    locationAddress: u.location_address ? String(u.location_address) : null,
    locationUpdatedAtIso: u.location_updated_at_iso ? String(u.location_updated_at_iso) : null,
    lockedEscrowBdt: safeNum(u.locked_escrow_bdt, 0),
    kycStatus: normalizeEnum(u.kyc_status, ["NONE", "PENDING", "VERIFIED", "REJECTED"], "NONE"),
    firstLoginLocationDone: safeBool(u.first_login_location_done),
    lastStreakClaimDay: u.last_streak_claim_day ? String(u.last_streak_claim_day) : null,
    streakCount: safeInt(u.streak_count, 0),
    biometricLoginCount: safeInt(u.biometric_login_count, 0)
  };
}

function mapJob(j) {
  return {
    id: String(j.id ?? ""), publisherUid: String(j.publisher_uid ?? ""), title: String(j.title ?? ""), description: String(j.description ?? ""),
    categoryId: String(j.category_id ?? ""), categoryName: String(j.category_name ?? ""),
    thumbnails: safeParseJson(j.thumbnails_json, []),
    proofFields: safeParseJson(j.proof_fields_json, []),
    pricePerSlotBdt: safeNum(j.price_per_slot_bdt, 0), totalSlots: safeInt(j.total_slots, 0),
    remainingSlots: safeInt(j.remaining_slots, 0), status: String(j.status || "APPROVED"),
    regionType: String(j.region_type || "LOCAL")
  };
}

function mapAd(a) {
  return {
    id: String(a.id ?? ""), publisherUid: String(a.publisher_uid ?? ""), mediaUrl: String(a.media_url ?? ""),
    isVideo: safeBool(a.is_video), title: String(a.title ?? ""), durationDays: safeInt(a.duration_days, 30),
    durationHours: safeInt(a.duration_hours, safeInt(a.duration_days, 30) * 24),
    status: String(a.status || "ACTIVE"), targetUrl: a.target_url ? String(a.target_url) : null,
    viewCount: safeInt(a.view_count, 0)
  };
}

function mapProduct(p) {
  return {
    id: String(p.id ?? ""), productCode: String(p.product_code ?? ""), publisherUid: String(p.publisher_uid ?? ""),
    title: String(p.title ?? ""), description: String(p.description ?? ""), category: String(p.category ?? ""),
    images: safeParseJson(p.images_json, []),
    variants: safeParseJson(p.variants_json, []),
    adminPriceBdt: safeNum(p.admin_price_bdt, 0),
    resellPriceBdt: safeNum(p.resell_price_bdt, 0), stockSlots: safeInt(p.stock_slots, 0),
    regionType: String(p.region_type || "LOCAL"),
    status: String(p.status || "APPROVED"),
    publisherOrgName: p.pub_org_name ? String(p.pub_org_name) : null,
    publisherOrgPhotoUrl: p.pub_org_photo ? String(p.pub_org_photo) : null
  };
}

function mapFeedPost(f) {
  return {
    id: String(f.id ?? ""),
    authorUid: String(f.author_uid ?? ""),
    authorName: String(f.author_name ?? ""),
    title: String(f.title ?? ""),
    body: String(f.body ?? ""),
    mediaType: normalizeEnum(f.media_type, ["TEXT", "PHOTO", "VIDEO"], "TEXT"),
    mediaUrl: f.media_url ? String(f.media_url) : null,
    createdAtIso: String(f.created_at_iso ?? "")
  };
}

function mapAudioTrack(t) {
  return {
    id: String(t.id ?? ""),
    title: String(t.title ?? ""),
    category: normalizeEnum(t.category, ["BGM", "CALLER_TUNE", "BOTH"], "BOTH"),
    audioUrl: String(t.audio_url ?? ""),
    uploadedBy: String(t.uploaded_by ?? ""),
    createdAtIso: String(t.created_at_iso ?? "")
  };
}

function mapDrive(d) {
  return {
    id: String(d.id ?? ""), operatorName: String(d.operator_name ?? ""), title: String(d.title ?? ""), dataGb: String(d.data_gb ?? ""),
    voiceMinutes: String(d.voice_minutes ?? ""), validityDays: safeInt(d.validity_days, 30),
    priceBdt: safeNum(d.price_bdt, 0), commissionProfitBdt: safeNum(d.commission_profit_bdt, 0)
  };
}

function mapTopUp(t) {
  return {
    id: String(t.id ?? ""), gameName: String(t.game_name ?? ""), diamondsLabel: String(t.diamonds_label ?? ""),
    priceBdt: safeNum(t.price_bdt, 0), cashbackBdt: safeNum(t.cashback_bdt, 0)
  };
}

function mapSmmPlatform(s) {
  return {
    id: String(s.id ?? ""), name: String(s.name ?? ""), instructions: String(s.instructions ?? ""),
    rewardPriceBdt: safeNum(s.reward_price_bdt, 0),
    tutorialVideoUrl: s.tutorial_video_url ? String(s.tutorial_video_url) : null,
    credentialFields: safeParseJson(s.credential_fields_json, ["Credential", "Password"]),
    creatorUid: String(s.creator_uid ?? ""),
    totalSlots: safeInt(s.total_slots, 0),
    remainingSlots: safeInt(s.remaining_slots, 0),
    availableEmailCount: safeInt(s.avail_emails, 0),
    logoUrl: s.logo_url ? String(s.logo_url) : null,
    dailyLimitPerUser: safeInt(s.daily_limit_per_user, 0)
  };
}

function mapDiscoverGroup(g) {
  return {
    id: String(g.id ?? ""),
    code5: String(g.code5 ?? "10001"),
    name: String(g.name ?? ""),
    description: String(g.description ?? ""),
    avatarUrl: g.avatar_url ? String(g.avatar_url) : null,
    allowedPlans: safeParseJson(g.allowed_plans_json, ["PREMIUM"]),
    allowMemberMessages: safeBool(g.allow_member_messages),
    creatorUid: String(g.creator_uid ?? ""),
    activeCallRoomId: g.active_call_room_id ? String(g.active_call_room_id) : null,
    activeCallIsVideo: safeBool(g.active_call_is_video),
    memberCount: safeInt(g.member_count, 0),
    createdAtIso: String(g.created_at_iso ?? "")
  };
}

function mapP2pCall(c) {
  const calleeRole = normalizeEnum(c.callee_role, ["USER", "PUBLISHER", "MODERATOR", "ADMIN", "SUPER_ADMIN"], "USER");
  const calleeIsPremOrStaff = ["ADMIN", "SUPER_ADMIN", "MODERATOR"].includes(calleeRole) ||
    (normalizeEnum(c.callee_plan, ["NONE", "BASIC", "STANDARD", "PREMIUM"], "NONE") === "PREMIUM" && !safeBool(c.callee_plan_expired));
  return {
    callId: String(c.call_id ?? ""),
    callerUid: String(c.caller_uid ?? ""),
    callerName: String(c.caller_name ?? ""),
    calleeUid: String(c.callee_uid ?? ""),
    calleeName: String(c.callee_name ?? ""),
    isVideo: safeBool(c.is_video),
    sdpOffer: c.sdp_offer || null,
    sdpAnswer: c.sdp_answer || null,
    callerIceCandidates: safeParseJson(c.caller_ice_json, []),
    calleeIceCandidates: safeParseJson(c.callee_ice_json, []),
    status: String(c.status || "RINGING"),
    calleeCallerTuneUrl: (calleeIsPremOrStaff && c.callee_caller_tune_url) ? String(c.callee_caller_tune_url) : null
  };
}

function mapSfuCall(c) {
  return {
    callId: String(c.call_id ?? ""), callerUid: String(c.caller_uid ?? ""), callerName: String(c.caller_name ?? ""),
    calleeUid: String(c.callee_uid ?? ""), calleeName: String(c.callee_name ?? ""), isVideo: safeBool(c.is_video),
    callerSessionId: String(c.caller_session_id ?? ""), callerTrackName: String(c.caller_track_name ?? ""),
    calleeSessionId: c.callee_session_id || null, calleeTrackName: c.callee_track_name || null,
    status: String(c.status || "RINGING")
  };
}

// ---------------- Winterlands 2026 Core Helpers & Modules ----------------

function getPlanReferralMatrix(planTier, rates = {}) {
  const tier = String(planTier || "").toUpperCase();
  if (tier === "BASIC") {
    return [
      safeNum(rates.basicRefGen1, 80.0),
      safeNum(rates.basicRefGen2, 30.0),
      safeNum(rates.basicRefGen3, 20.0),
      safeNum(rates.basicRefGen4, 10.0),
      safeNum(rates.basicRefGen5, 5.0)
    ];
  }
  if (tier === "STANDARD") {
    return [
      safeNum(rates.standardRefGen1, 120.0),
      safeNum(rates.standardRefGen2, 50.0),
      safeNum(rates.standardRefGen3, 30.0),
      safeNum(rates.standardRefGen4, 20.0),
      safeNum(rates.standardRefGen5, 10.0)
    ];
  }
  if (tier === "PREMIUM") {
    return [
      safeNum(rates.premiumRefGen1, 200.0),
      safeNum(rates.premiumRefGen2, 100.0),
      safeNum(rates.premiumRefGen3, 50.0),
      safeNum(rates.premiumRefGen4, 30.0),
      safeNum(rates.premiumRefGen5, 15.0)
    ];
  }
  return [0, 0, 0, 0, 0];
}

function computeLiveAccountAgeDays(createdAtIso, fallback = 1) {
  if (!createdAtIso) return Math.max(1, safeInt(fallback, 1));
  const parsed = Date.parse(String(createdAtIso).replace(" ", "T"));
  if (!Number.isFinite(parsed)) return Math.max(1, safeInt(fallback, 1));
  const diffDays = Math.floor((Date.now() - parsed) / 86400000) + 1;
  return Math.max(1, diffDays);
}

async function migrateUidAtomically(env, oldUid, newUid) {
  await env.DB.batch([
    env.DB.prepare("UPDATE users SET uid = ? WHERE uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE users SET referral_code_used = ? WHERE referral_code_used = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE transactions SET uid = ? WHERE uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE pending_deposits SET uid = ? WHERE uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE withdrawals SET uid = ? WHERE uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE micro_jobs SET publisher_uid = ? WHERE publisher_uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE job_submissions SET worker_uid = ? WHERE worker_uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE ad_banners SET publisher_uid = ? WHERE publisher_uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE resell_products SET publisher_uid = ? WHERE publisher_uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE resell_orders SET buyer_uid = ? WHERE buyer_uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE resell_orders SET publisher_uid = ? WHERE publisher_uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE smm_platforms SET creator_uid = ? WHERE creator_uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE smm_submissions SET creator_uid = ? WHERE creator_uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE smm_submissions SET user_uid = ? WHERE user_uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE typing_submissions SET uid = ? WHERE uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE quiz_claims SET uid = ? WHERE uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE target_claims SET uid = ? WHERE uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE referral_verifications SET referrer_uid = ? WHERE referrer_uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE referral_verifications SET referred_uid = ? WHERE referred_uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE support_tickets SET uid = ? WHERE uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE feedbacks SET uid = ? WHERE uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE teams SET leader_uid = ? WHERE leader_uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE user_notifications SET uid = ? WHERE uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE user_location_history SET uid = ? WHERE uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE kyc_requests SET uid = ? WHERE uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE freelance_gigs SET seller_uid = ? WHERE seller_uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE freelance_orders SET buyer_uid = ? WHERE buyer_uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE freelance_orders SET seller_uid = ? WHERE seller_uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE courses SET creator_uid = ? WHERE creator_uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE course_purchases SET buyer_uid = ? WHERE buyer_uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE course_purchases SET creator_uid = ? WHERE creator_uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE user_ad_windows SET uid = ? WHERE uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE roasting_submissions SET uid = ? WHERE uid = ?").bind(newUid, oldUid),
    env.DB.prepare("UPDATE sessions SET uid = ? WHERE uid = ?").bind(newUid, oldUid)
  ]);
}

function mapKycRequest(k) {
  return {
    id: String(k.id ?? ""),
    uid: String(k.uid ?? ""),
    userName: String(k.user_name ?? ""),
    docType: String(k.doc_type ?? ""),
    frontPhotoUrl: String(k.front_photo_url ?? ""),
    backPhotoUrl: String(k.back_photo_url ?? ""),
    selfiePhotoUrl: String(k.selfie_photo_url ?? ""),
    otpPhone: String(k.otp_phone ?? ""),
    adminOtpCode: k.admin_otp_code ? String(k.admin_otp_code) : null,
    status: normalizeEnum(k.status, ["PENDING", "VERIFIED", "REJECTED"], "PENDING"),
    rejectionReason: k.rejection_reason ? String(k.rejection_reason) : null,
    feeBdt: safeNum(k.fee_bdt, 10.0),
    createdAtIso: String(k.created_at_iso ?? ""),
    updatedAtIso: String(k.updated_at_iso ?? "")
  };
}

function mapLocalBank(b) {
  return {
    id: String(b.id ?? ""),
    name: String(b.name ?? ""),
    providerKey: String(b.provider_key ?? "BKASH"),
    accountNumber: String(b.account_number ?? ""),
    instructions: String(b.instructions ?? ""),
    logoUrl: b.logo_url ? String(b.logo_url) : null,
    cardColorHex: String(b.card_color_hex || "#E2136E"),
    buttonColorHex: String(b.button_color_hex || "#E2136E"),
    active: safeBool(b.active),
    sortOrder: safeInt(b.sort_order, 0)
  };
}

function mapSmsLog(s) {
  return {
    id: String(s.id ?? ""),
    provider: String(s.provider ?? ""),
    sender: String(s.sender ?? ""),
    trxId: String(s.trx_id ?? ""),
    amountBdt: safeNum(s.amount_bdt, 0),
    rawTimestampMs: safeInt(s.raw_timestamp_ms, 0),
    consumed: safeBool(s.consumed),
    matchedUid: s.matched_uid ? String(s.matched_uid) : null,
    matchedRef: s.matched_ref ? String(s.matched_ref) : null,
    createdAtIso: String(s.created_at_iso ?? "")
  };
}

function mapGig(g) {
  return {
    id: String(g.id ?? ""),
    sellerUid: String(g.seller_uid ?? ""),
    sellerName: String(g.seller_name ?? ""),
    title: String(g.title ?? ""),
    description: String(g.description ?? ""),
    category: String(g.category || "General"),
    priceBdt: safeNum(g.price_bdt, 0),
    deliveryDays: safeInt(g.delivery_days, 3),
    thumbnailUrl: g.thumbnail_url ? String(g.thumbnail_url) : null,
    status: String(g.status || "ACTIVE"),
    createdAtIso: String(g.created_at_iso ?? "")
  };
}

function mapFreelanceOrder(o) {
  return {
    id: String(o.id ?? ""),
    gigId: String(o.gig_id ?? ""),
    gigTitle: String(o.gig_title ?? ""),
    buyerUid: String(o.buyer_uid ?? ""),
    buyerName: String(o.buyer_name ?? ""),
    sellerUid: String(o.seller_uid ?? ""),
    sellerName: String(o.seller_name ?? ""),
    requirementsNote: String(o.requirements_note ?? ""),
    deliveryNote: String(o.delivery_note ?? ""),
    escrowAmountBdt: safeNum(o.escrow_amount_bdt, 0),
    status: String(o.status || "ACTIVE"),
    createdAtIso: String(o.created_at_iso ?? ""),
    updatedAtIso: String(o.updated_at_iso ?? "")
  };
}

function mapCourse(c, purchasedSet = new Set(), actorUid = "") {
  const isOwner = actorUid && c.creator_uid === actorUid;
  const isPurchased = purchasedSet.has(c.id) || isOwner;
  return {
    id: String(c.id ?? ""),
    creatorUid: String(c.creator_uid ?? ""),
    creatorName: String(c.creator_name ?? ""),
    title: String(c.title ?? ""),
    description: String(c.description ?? ""),
    videoUrl: isPurchased ? String(c.video_url ?? "") : "",
    thumbnailUrl: c.thumbnail_url ? String(c.thumbnail_url) : null,
    creatorPriceBdt: safeNum(c.creator_price_bdt, 0),
    buyerPriceBdt: safeNum(c.buyer_price_bdt, 0),
    isPurchased,
    createdAtIso: String(c.created_at_iso ?? "")
  };
}

// --- KYC Endpoints ---

async function handleGetMyKyc(actor, env) {
  const row = await safeFirst(env, "SELECT * FROM kyc_requests WHERE uid = ? ORDER BY created_at_iso DESC LIMIT 1", [actor.uid]);
  return json({
    success: true,
    data: {
      kycStatus: normalizeEnum(actor.kyc_status, ["NONE", "PENDING", "VERIFIED", "REJECTED"], "NONE"),
      request: row ? mapKycRequest({ ...row, user_name: actor.name }) : null
    }
  });
}

async function handleSubmitKyc(actor, request, env) {
  if (actor.kyc_status === "VERIFIED") {
    return json({ success: false, message: "Your account is already KYC Verified." }, 400);
  }
  const b = await readJson(request);
  const docType = String(b.docType || "").trim();
  const frontUrl = String(b.frontPhotoUrl || "").trim();
  const backUrl = String(b.backPhotoUrl || "").trim();
  const selfieUrl = String(b.selfiePhotoUrl || "").trim();
  const otpPhone = String(b.otpPhone || "").trim();
  if (!docType || !frontUrl || !backUrl || !selfieUrl || !otpPhone) {
    return json({ success: false, message: "Please upload front photo, back photo, recent photo, document type, and OTP phone number." }, 400);
  }
  const rates = await getSettingJson(env, "rates_config", { kycFeeBdt: 10.0 });
  const fee = safeNum(rates.kycFeeBdt, 10.0);
  if (safeNum(actor.balance_bdt, 0) < fee) {
    return json({ success: false, message: `Insufficient balance (${fee.toFixed(0)} BDT required). Please deposit first.` }, 400);
  }
  const id = `kyc_${crypto.randomUUID().slice(0, 10)}`;
  const now = nowIso();
  await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt - ?, kyc_status = 'PENDING' WHERE uid = ?").bind(fee, actor.uid).run();
  await env.DB.prepare(`
    INSERT INTO kyc_requests (id, uid, doc_type, front_photo_url, back_photo_url, selfie_photo_url, otp_phone, status, fee_bdt, fee_tx_ref, created_at_iso, updated_at_iso)
    VALUES (?, ?, ?, ?, ?, ?, ?, 'PENDING', ?, ?, ?, ?)
  `).bind(id, actor.uid, docType, frontUrl, backUrl, selfieUrl, otpPhone, fee, id, now, now).run();
  await insertTx(env, actor.uid, "KYC_FEE", `KYC Verification Fee (${docType})`, fee, false, 0);
  await addCompanyProfit(env, "kycFeesBdt", fee);
  const saved = await safeFirst(env, "SELECT * FROM kyc_requests WHERE id = ?", [id]);
  return json({
    success: true,
    message: "KYC is waiting for approval, Once Approved you will notified. N:B - please Verify OTP for confirmation",
    data: mapKycRequest({ ...saved, user_name: actor.name })
  });
}

async function handleVerifyKycOtp(actor, request, env) {
  const { otpCode } = await readJson(request);
  const clean = String(otpCode || "").trim();
  if (!/^\d{5}$/.test(clean)) {
    return json({ success: false, message: "Please enter the valid 5-digit OTP sent by Admin." }, 400);
  }
  const req = await safeFirst(env, "SELECT * FROM kyc_requests WHERE uid = ? ORDER BY created_at_iso DESC LIMIT 1", [actor.uid]);
  if (!req) return json({ success: false, message: "No KYC request found." }, 404);
  if (req.status === "VERIFIED") return json({ success: true, message: "KYC already verified." });
  if (!req.admin_otp_code || String(req.admin_otp_code).trim() !== clean) {
    return json({ success: false, message: "Invalid OTP code. Please check the 5-digit OTP sent to your phone." }, 400);
  }
  await env.DB.batch([
    env.DB.prepare("UPDATE kyc_requests SET status = 'VERIFIED', updated_at_iso = ? WHERE id = ?").bind(nowIso(), req.id),
    env.DB.prepare("UPDATE users SET kyc_status = 'VERIFIED', has_blue_verify_badge = 1 WHERE uid = ?").bind(actor.uid)
  ]);
  await createNotification(env, actor.uid, "KYC Verified", "Your identity verification is now complete.", "KYC_VERIFIED", req.id);
  const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(actor.uid).first();
  return json({ success: true, message: "KYC Verified successfully!", data: mapUser(updated) });
}

async function handleAdminListKyc(env) {
  const rows = await safeSelect(
    env,
    "SELECT k.*, COALESCE(u.name, '') AS user_name FROM kyc_requests k LEFT JOIN users u ON k.uid = u.uid ORDER BY k.created_at_iso DESC LIMIT 150"
  );
  return json({ success: true, data: rows.map(mapKycRequest) });
}

async function handleAdminReviewKyc(actor, request, env) {
  const b = await readJson(request);
  const req = await safeFirst(env, "SELECT * FROM kyc_requests WHERE id = ?", [b.requestId || b.targetId]);
  if (!req) return json({ success: false, message: "KYC request not found." }, 404);
  const action = String(b.action || "").toUpperCase();
  if (action === "REJECT") {
    const reason = String(b.reason || "Documents could not be verified").trim();
    await env.DB.batch([
      env.DB.prepare("UPDATE kyc_requests SET status = 'REJECTED', rejection_reason = ?, updated_at_iso = ? WHERE id = ?").bind(reason, nowIso(), req.id),
      env.DB.prepare("UPDATE users SET kyc_status = 'REJECTED' WHERE uid = ?").bind(req.uid)
    ]);
    await createNotification(env, req.uid, "KYC Rejected", `Reason: ${reason}`, "KYC_REJECTED", req.id);
    await logAudit(env, actor, "KYC_REJECT", req.uid, reason);
    return json({ success: true, message: "KYC rejected." });
  }
  const otp = String(b.otpCode || "").trim();
  if (!/^\d{5}$/.test(otp)) {
    return json({ success: false, message: "Please enter a 5-digit numeric OTP to send to the user." }, 400);
  }
  await env.DB.prepare("UPDATE kyc_requests SET admin_otp_code = ?, status = 'PENDING', updated_at_iso = ? WHERE id = ?")
    .bind(otp, nowIso(), req.id).run();
  await createNotification(env, req.uid, "KYC OTP Ready", "Admin has prepared your 5-digit verification OTP. Please check your phone and enter it in Settings → KYC.", "KYC_OTP", req.id);
  await logAudit(env, actor, "KYC_SET_OTP", req.uid, "Set 5-digit KYC OTP");
  return json({ success: true, message: "5-digit OTP saved. Send it to the user's phone number manually." });
}

// --- Unique UID Marketplace ---

async function handleCheckUniqueUid(url, env) {
  const candidate = String(url.searchParams.get("uid") || "").trim();
  if (!/^\d{4,12}$/.test(candidate)) {
    return json({ success: true, data: { uid: candidate, available: false, priceBdt: 150.0, message: "Enter 4 to 12 digits only." } });
  }
  const exists = await safeFirst(env, "SELECT 1 FROM users WHERE uid = ?", [candidate]);
  const rates = await getSettingJson(env, "rates_config", { customUidFeeBdt: 150.0 });
  const priceBdt = safeNum(rates.customUidFeeBdt, 150.0);
  return json({
    success: true,
    data: {
      uid: candidate,
      available: !exists,
      priceBdt,
      message: exists ? "This UID is already taken. Try another!" : "Available! Make it yours now."
    }
  });
}

async function handlePurchaseUniqueUid(actor, request, env) {
  const { newUid } = await readJson(request);
  const candidate = String(newUid || "").trim();
  if (!/^\d{4,12}$/.test(candidate)) {
    return json({ success: false, message: "UID must contain 4 to 12 digits." }, 400);
  }
  const exists = await safeFirst(env, "SELECT 1 FROM users WHERE uid = ?", [candidate]);
  if (exists) return json({ success: false, message: "This UID is already taken." }, 409);

  const rates = await getSettingJson(env, "rates_config", { customUidFeeBdt: 150.0 });
  const fee = safeNum(rates.customUidFeeBdt, 150.0);
  if (safeNum(actor.balance_bdt, 0) < fee) {
    return json({ success: false, message: `Insufficient balance (৳${fee.toFixed(2)} needed).` }, 400);
  }
  const oldUid = actor.uid;
  await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt - ? WHERE uid = ?").bind(fee, oldUid).run();
  await migrateUidAtomically(env, oldUid, candidate);
  await env.DB.prepare("INSERT INTO uid_migrations (id, old_uid, new_uid, fee_bdt, payment_ref, created_at_iso) VALUES (?, ?, ?, ?, ?, ?)")
    .bind(`uidm_${crypto.randomUUID().slice(0, 10)}`, oldUid, candidate, fee, "WALLET", nowIso()).run();
  await insertTx(env, candidate, "UNIQUE_UID", `Custom UID Upgrade (${oldUid} → ${candidate})`, fee, false, 0);
  await addCompanyProfit(env, "customUidFeesBdt", fee);
  const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(candidate).first();
  return json({ success: true, message: `Congratulations! Your new UID is ${candidate}.`, data: mapUser(updated) });
}

// --- Local Automated Payments & Admin-Only SMS Ledger ---

async function handleGetLocalPaymentBanks(env) {
  const rows = await safeSelect(env, "SELECT * FROM local_payment_banks WHERE active = 1 ORDER BY sort_order ASC, name ASC");
  return json({ success: true, data: rows.map(mapLocalBank) });
}

async function handleVerifyLocalPayment(actor, request, env) {
  const b = await readJson(request);
  const trxId = String(b.trxId || "").trim().toUpperCase();
  const baseAmount = safeNum(b.amountBdt, 0);
  const rates = await getSettingJson(env, "rates_config", { localPaymentFlatFeeBdt: 5.0 });
  const flatFee = safeNum(rates.localPaymentFlatFeeBdt, 5.0);
  if (!trxId || baseAmount <= 0) {
    return json({ success: false, message: "Valid TrxID and amount are required." }, 400);
  }
  const sms = await safeFirst(env, "SELECT * FROM sms_payment_logs WHERE UPPER(trx_id) = ?", [trxId]);
  if (!sms) {
    return json({ success: false, message: "Transaction ID not found yet. Please wait a moment after sending money and try again." }, 404);
  }
  if (safeBool(sms.consumed)) {
    return json({ success: false, message: "This Transaction ID has already been used." }, 409);
  }
  const expectedTotal = baseAmount + flatFee;
  if (safeNum(sms.amount_bdt, 0) + 0.01 < expectedTotal) {
    return json({
      success: false,
      message: `Amount mismatch: Received ৳${safeNum(sms.amount_bdt, 0).toFixed(2)}, expected ৳${expectedTotal.toFixed(2)} (includes ৳${flatFee.toFixed(2)} fee).`
    }, 400);
  }
  const claimRes = await env.DB.prepare(
    "UPDATE sms_payment_logs SET consumed = 1, matched_uid = ?, matched_ref = ? WHERE id = ? AND consumed = 0"
  ).bind(actor.uid, String(b.purpose || "DEPOSIT"), sms.id).run();
  if (!claimRes?.meta?.changes) {
    return json({ success: false, message: "This Transaction ID was already redeemed." }, 409);
  }
  const creditAmount = Math.max(0, safeNum(sms.amount_bdt, 0) - flatFee);
  await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(creditAmount, actor.uid).run();
  await insertTx(env, actor.uid, "LOCAL_DEPOSIT", `Local Deposit via ${sms.provider} (${trxId})`, creditAmount, true, flatFee);
  await addCompanyProfit(env, "localPaymentFeesBdt", flatFee);
  const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(actor.uid).first();
  return json({
    success: true,
    message: `Payment verified! ৳${creditAmount.toFixed(2)} added to wallet (৳${flatFee.toFixed(2)} fee).`,
    data: {
      profile: mapUser(updated),
      creditedBdt: creditAmount,
      feeBdt: flatFee,
      totalPaidBdt: safeNum(sms.amount_bdt, 0),
      trxId,
      provider: sms.provider
    }
  });
}

async function handleAdminIngestSmsPayment(actor, request, env) {
  if (!["ADMIN", "SUPER_ADMIN"].includes(actor.role)) return forbidden();
  const b = await readJson(request);
  const provider = String(b.provider || "UNKNOWN").trim().toUpperCase();
  const sender = String(b.sender || "").trim();
  const trxId = String(b.trxId || "").trim().toUpperCase();
  const amount = safeNum(b.amountBdt, 0);
  if (!trxId || amount <= 0) {
    return json({ success: false, message: "Valid TrxID and positive amount are required." }, 400);
  }
  const id = `sms_${crypto.randomUUID().slice(0, 10)}`;
  await env.DB.prepare(`
    INSERT OR IGNORE INTO sms_payment_logs (id, provider, sender, trx_id, amount_bdt, raw_timestamp_ms, ingested_by_uid, consumed, created_at_iso)
    VALUES (?, ?, ?, ?, ?, ?, ?, 0, ?)
  `).bind(id, provider, sender, trxId, amount, safeInt(b.rawTimestampMs, Date.now()), actor.uid, nowIso()).run();
  return json({ success: true, message: "Payment SMS ingested." });
}

async function handleAdminListSmsLogs(actor, env) {
  if (!["ADMIN", "SUPER_ADMIN"].includes(actor.role)) return forbidden();
  const rows = await safeSelect(env, "SELECT * FROM sms_payment_logs ORDER BY created_at_iso DESC LIMIT 150");
  return json({ success: true, data: rows.map(mapSmsLog) });
}

async function handleAdminUpsertLocalBank(actor, request, env) {
  if (!["ADMIN", "SUPER_ADMIN"].includes(String(actor.role || "").toUpperCase())) return forbidden();
  const b = await readJson(request);
  const id = b.id || `lp_${crypto.randomUUID().slice(0, 8)}`;
  await env.DB.prepare(`
    INSERT INTO local_payment_banks (id, name, provider_key, account_number, instructions, logo_url, card_color_hex, button_color_hex, active, sort_order)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    ON CONFLICT(id) DO UPDATE SET name=excluded.name, provider_key=excluded.provider_key, account_number=excluded.account_number,
    instructions=excluded.instructions, logo_url=excluded.logo_url, card_color_hex=excluded.card_color_hex,
    button_color_hex=excluded.button_color_hex, active=excluded.active, sort_order=excluded.sort_order
  `).bind(
    id, String(b.name || "").trim(), String(b.providerKey || "BKASH").toUpperCase(),
    String(b.accountNumber || "").trim(), String(b.instructions || "").trim(), bVal(b.logoUrl),
    String(b.cardColorHex || "#E2136E"), String(b.buttonColorHex || "#E2136E"),
    b.active === false ? 0 : 1, safeInt(b.sortOrder, 0)
  ).run();
  const saved = await safeFirst(env, "SELECT * FROM local_payment_banks WHERE id = ?", [id]);
  return json({ success: true, data: mapLocalBank(saved) });
}

async function handleAdminDeleteLocalBank(actor, id, env) {
  if (!["ADMIN", "SUPER_ADMIN"].includes(String(actor.role || "").toUpperCase())) return forbidden();
  await env.DB.prepare("DELETE FROM local_payment_banks WHERE id = ?").bind(id).run();
  return json({ success: true, message: "Deleted" });
}

// --- Freelancing Gigs & Escrow Orders ---

async function handleGetFreelanceGigs(url, env) {
  const q = String(url.searchParams.get("q") || "").trim().toLowerCase();
  const rows = q
    ? await safeSelect(env, "SELECT * FROM freelance_gigs WHERE status = 'ACTIVE' AND (LOWER(title) LIKE ? OR LOWER(description) LIKE ?) ORDER BY created_at_ms DESC", [`%${q}%`, `%${q}%`])
    : await safeSelect(env, "SELECT * FROM freelance_gigs WHERE status = 'ACTIVE' ORDER BY created_at_ms DESC LIMIT 100");
  return json({ success: true, data: rows.map(mapGig) });
}

async function handleGetMyFreelanceGigs(actor, env) {
  const rows = await safeSelect(env, "SELECT * FROM freelance_gigs WHERE seller_uid = ? ORDER BY created_at_ms DESC", [actor.uid]);
  return json({ success: true, data: rows.map(mapGig) });
}

async function handleCreateFreelanceGig(actor, request, env) {
  if (actor.kyc_status !== "VERIFIED") {
    return json({ success: false, message: "KYC Verification is required before posting a gig." }, 403);
  }
  const b = await readJson(request);
  const price = safeNum(b.priceBdt, 0);
  if (!b.title || !b.description || price <= 0) {
    return json({ success: false, message: "Title, description, and valid price are required." }, 400);
  }
  const id = `gig_${crypto.randomUUID().slice(0, 10)}`;
  await env.DB.prepare(`
    INSERT INTO freelance_gigs (id, seller_uid, seller_name, title, description, category, price_bdt, delivery_days, thumbnail_url, status, created_at_iso, created_at_ms)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'ACTIVE', ?, ?)
  `).bind(id, actor.uid, actor.name || "Seller", String(b.title).trim(), String(b.description).trim(), String(b.category || "General"), price, Math.max(1, safeInt(b.deliveryDays, 3)), bVal(b.thumbnailUrl), nowIso(), Date.now()).run();
  const saved = await safeFirst(env, "SELECT * FROM freelance_gigs WHERE id = ?", [id]);
  return json({ success: true, data: mapGig(saved) });
}

async function handleDeleteFreelanceGig(actor, gigId, env) {
  const gig = await safeFirst(env, "SELECT * FROM freelance_gigs WHERE id = ?", [gigId]);
  if (!gig) return json({ success: false, message: "Gig not found." }, 404);
  if (gig.seller_uid !== actor.uid && actor.role !== "SUPER_ADMIN" && actor.role !== "ADMIN") return forbidden();
  await env.DB.prepare("DELETE FROM freelance_gigs WHERE id = ?").bind(gigId).run();
  return json({ success: true, message: "Gig deleted." });
}

async function handleCreateFreelanceOrder(actor, request, env) {
  const b = await readJson(request);
  const gig = await safeFirst(env, "SELECT * FROM freelance_gigs WHERE id = ? AND status = 'ACTIVE'", [b.gigId]);
  if (!gig) return json({ success: false, message: "Gig not found." }, 404);
  if (gig.seller_uid === actor.uid) return json({ success: false, message: "You cannot order your own gig." }, 400);
  const amount = safeNum(gig.price_bdt, 0);
  if (safeNum(actor.balance_bdt, 0) < amount) {
    return json({ success: false, message: `Insufficient balance (৳${amount.toFixed(2)} needed).` }, 400);
  }
  const id = `ford_${crypto.randomUUID().slice(0, 10)}`;
  const now = nowIso();
  await env.DB.batch([
    env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt - ?, locked_escrow_bdt = locked_escrow_bdt + ? WHERE uid = ?").bind(amount, amount, actor.uid),
    env.DB.prepare(`
      INSERT INTO freelance_orders (id, gig_id, gig_title, buyer_uid, buyer_name, seller_uid, seller_name, requirements_note, delivery_note, escrow_amount_bdt, status, created_at_iso, updated_at_iso)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, '', ?, 'ACTIVE', ?, ?)
    `).bind(id, gig.id, gig.title, actor.uid, actor.name || "Buyer", gig.seller_uid, gig.seller_name || "Seller", String(b.requirementsNote || "").trim(), amount, now, now)
  ]);
  await insertTx(env, actor.uid, "ESCROW_LOCK", `Escrow Locked: ${gig.title}`, amount, false, 0, "LOCKED", id);
  await createNotification(env, gig.seller_uid, "New Freelance Order", `${actor.name} ordered '${gig.title}' (৳${amount.toFixed(2)} held in escrow).`, "FREELANCE_ORDER", id);
  const saved = await safeFirst(env, "SELECT * FROM freelance_orders WHERE id = ?", [id]);
  return json({ success: true, data: mapFreelanceOrder(saved) });
}

async function handleGetMyFreelanceOrders(actor, env) {
  const rows = await safeSelect(
    env,
    "SELECT * FROM freelance_orders WHERE buyer_uid = ? OR seller_uid = ? ORDER BY created_at_iso DESC",
    [actor.uid, actor.uid]
  );
  return json({ success: true, data: rows.map(mapFreelanceOrder) });
}

async function handleDeliverFreelanceOrder(actor, request, env) {
  const { orderId, deliveryNote } = await readJson(request);
  const ord = await safeFirst(env, "SELECT * FROM freelance_orders WHERE id = ?", [orderId]);
  if (!ord) return json({ success: false, message: "Order not found." }, 404);
  if (ord.seller_uid !== actor.uid) return forbidden();
  if (ord.status !== "ACTIVE") return json({ success: false, message: "Order cannot be delivered in its current state." }, 400);
  await env.DB.prepare("UPDATE freelance_orders SET status = 'DELIVERED', delivery_note = ?, updated_at_iso = ? WHERE id = ?")
    .bind(String(deliveryNote || "Delivered").trim(), nowIso(), ord.id).run();
  await createNotification(env, ord.buyer_uid, "Order Delivered", `Seller delivered '${ord.gig_title}'. Tap Order Received to release escrow.`, "FREELANCE_DELIVERED", ord.id);
  return json({ success: true, message: "Order marked as Delivered." });
}

async function handleReceiveFreelanceOrder(actor, request, env) {
  const { orderId } = await readJson(request);
  const ord = await safeFirst(env, "SELECT * FROM freelance_orders WHERE id = ?", [orderId]);
  if (!ord) return json({ success: false, message: "Order not found." }, 404);
  if (ord.buyer_uid !== actor.uid) return forbidden();
  if (!["ACTIVE", "DELIVERED"].includes(ord.status)) return json({ success: false, message: "Order already completed." }, 400);
  const amount = safeNum(ord.escrow_amount_bdt, 0);
  const upd = await env.DB.prepare("UPDATE freelance_orders SET status = 'RECEIVED', updated_at_iso = ? WHERE id = ? AND status IN ('ACTIVE', 'DELIVERED')")
    .bind(nowIso(), ord.id).run();
  if (!upd?.meta?.changes) return json({ success: false, message: "Order already completed." }, 400);
  await env.DB.batch([
    env.DB.prepare("UPDATE users SET locked_escrow_bdt = MAX(0, locked_escrow_bdt - ?) WHERE uid = ?").bind(amount, ord.buyer_uid),
    env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(amount, ord.seller_uid),
    env.DB.prepare(`
      UPDATE transactions SET status = 'COMPLETED'
      WHERE uid = ? AND type = 'ESCROW_LOCK' AND status = 'LOCKED' AND (ref_id = ? OR ABS(amount_bdt - ?) < 0.01)
    `).bind(ord.buyer_uid, ord.id, amount)
  ]);
  await insertTx(env, ord.seller_uid, "FREELANCE_EARNING", `Escrow Released: ${ord.gig_title}`, amount, true, 0, "COMPLETED", ord.id);
  await createNotification(env, ord.seller_uid, "Escrow Released!", `Buyer confirmed '${ord.gig_title}'. ৳${amount.toFixed(2)} credited to your wallet.`, "FREELANCE_RELEASED", ord.id);
  const updated = await env.DB.prepare("SELECT * FROM users WHERE uid = ?").bind(actor.uid).first();
  return json({ success: true, message: "Order received! Funds released to freelancer.", data: mapUser(updated) });
}

// --- Courses Marketplace (+10% Company Markup) ---

async function handleGetCourses(actor, url, env) {
  const q = String(url.searchParams.get("q") || "").trim().toLowerCase();
  const rows = q
    ? await safeSelect(env, "SELECT * FROM courses WHERE status = 'ACTIVE' AND (LOWER(title) LIKE ? OR LOWER(description) LIKE ?) ORDER BY created_at_ms DESC", [`%${q}%`, `%${q}%`])
    : await safeSelect(env, "SELECT * FROM courses WHERE status = 'ACTIVE' ORDER BY created_at_ms DESC LIMIT 100");
  const boughtRows = await safeSelect(env, "SELECT course_id FROM course_purchases WHERE buyer_uid = ?", [actor.uid]);
  const boughtSet = new Set(boughtRows.map(r => r.course_id));
  return json({ success: true, data: rows.map(c => mapCourse(c, boughtSet, actor.uid)) });
}

async function handleGetMyCourses(actor, env) {
  const rows = await safeSelect(env, "SELECT * FROM courses WHERE creator_uid = ? ORDER BY created_at_ms DESC", [actor.uid]);
  const boughtSet = new Set(rows.map(r => r.id));
  return json({ success: true, data: rows.map(c => mapCourse(c, boughtSet, actor.uid)) });
}

async function handleCreateCourse(actor, request, env) {
  const freshActor = await enforcePlanLifecycle(env, actor);
  if (freshActor.kyc_status !== "VERIFIED") {
    return json({ success: false, message: "KYC Verification is required to post a course." }, 403);
  }
  if (!["STANDARD", "PREMIUM"].includes(freshActor.active_plan) || safeBool(freshActor.plan_expired)) {
    return json({ success: false, message: "Standard or Premium Plan is required to post a course." }, 403);
  }
  const b = await readJson(request);
  const creatorPrice = safeNum(b.priceBdt, 0);
  if (!b.title || !b.description || !b.videoUrl || creatorPrice <= 0) {
    return json({ success: false, message: "Title, description, video, and price are required." }, 400);
  }
  const buyerPrice = Math.round(creatorPrice * 1.10 * 100) / 100;
  const id = `crs_${crypto.randomUUID().slice(0, 10)}`;
  await env.DB.prepare(`
    INSERT INTO courses (id, creator_uid, creator_name, title, description, video_url, thumbnail_url, creator_price_bdt, buyer_price_bdt, status, created_at_iso, created_at_ms)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'ACTIVE', ?, ?)
  `).bind(id, freshActor.uid, freshActor.name || "Instructor", String(b.title).trim(), String(b.description).trim(), String(b.videoUrl).trim(), bVal(b.thumbnailUrl), creatorPrice, buyerPrice, nowIso(), Date.now()).run();
  const saved = await safeFirst(env, "SELECT * FROM courses WHERE id = ?", [id]);
  return json({ success: true, data: mapCourse(saved, new Set([id]), freshActor.uid) });
}

async function handleDeleteCourse(actor, courseId, env) {
  const c = await safeFirst(env, "SELECT * FROM courses WHERE id = ?", [courseId]);
  if (!c) return json({ success: false, message: "Course not found." }, 404);
  if (c.creator_uid !== actor.uid && actor.role !== "SUPER_ADMIN" && actor.role !== "ADMIN") return forbidden();
  await env.DB.prepare("DELETE FROM courses WHERE id = ?").bind(courseId).run();
  return json({ success: true, message: "Course deleted." });
}

async function handlePurchaseCourse(actor, request, env) {
  const freshActor = await enforcePlanLifecycle(env, actor);
  if (freshActor.active_plan === "NONE" || safeBool(freshActor.plan_expired)) {
    return json({ success: false, message: "Basic Plan or higher is required to explore and buy courses." }, 403);
  }
  const { courseId } = await readJson(request);
  const c = await safeFirst(env, "SELECT * FROM courses WHERE id = ?", [courseId]);
  if (!c) return json({ success: false, message: "Course not found." }, 404);
  if (c.creator_uid === freshActor.uid) {
    return json({ success: true, message: "You own this course.", data: mapCourse(c, new Set([c.id]), freshActor.uid) });
  }
  const already = await safeFirst(env, "SELECT 1 FROM course_purchases WHERE course_id = ? AND buyer_uid = ?", [c.id, freshActor.uid]);
  if (already) {
    return json({ success: true, message: "Already purchased.", data: mapCourse(c, new Set([c.id]), freshActor.uid) });
  }
  const total = safeNum(c.buyer_price_bdt, 0);
  const creatorPayout = safeNum(c.creator_price_bdt, 0);
  const platformFee = Math.max(0, Math.round((total - creatorPayout) * 100) / 100);
  if (safeNum(freshActor.balance_bdt, 0) < total) {
    return json({ success: false, message: `Insufficient balance (৳${total.toFixed(2)} needed).` }, 400);
  }
  const pid = `cp_${crypto.randomUUID().slice(0, 10)}`;
  await env.DB.batch([
    env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt - ? WHERE uid = ?").bind(total, freshActor.uid),
    env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(creatorPayout, c.creator_uid),
    env.DB.prepare("INSERT INTO course_purchases (id, course_id, buyer_uid, creator_uid, creator_payout_bdt, platform_fee_bdt, paid_total_bdt, created_at_iso) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")
      .bind(pid, c.id, freshActor.uid, c.creator_uid, creatorPayout, platformFee, total, nowIso())
  ]);
  await insertTx(env, freshActor.uid, "COURSE_BUY", `Purchased Course: ${c.title}`, total, false, 0);
  await insertTx(env, c.creator_uid, "COURSE_SALE", `Course Sale: ${c.title}`, creatorPayout, true, 0);
  await addCompanyProfit(env, "courseFeesBdt", platformFee);
  return json({ success: true, message: "Course unlocked! You can now watch or download.", data: mapCourse(c, new Set([c.id]), freshActor.uid) });
}

// --- Admin Daily Quiz, Operators, Games, Team Delete, Company Profit ---

async function handleAdminListLocalBanks(actor, env) {
  if (!["ADMIN", "SUPER_ADMIN"].includes(String(actor.role || "").toUpperCase())) return forbidden();
  const rows = await safeSelect(env, "SELECT * FROM local_payment_banks ORDER BY sort_order ASC, name ASC");
  return json({ success: true, data: rows.map(mapLocalBank) });
}

function mapRoastingSubmission(r) {
  return {
    id: String(r.id ?? ""),
    uid: String(r.uid ?? ""),
    userName: String(r.user_name ?? ""),
    planTier: String(r.plan_tier || "NONE"),
    commentText: String(r.comment_text ?? ""),
    rewardBdt: safeNum(r.reward_bdt, 1.0),
    status: normalizeEnum(r.status, ["PENDING", "APPROVED", "REJECTED"], "PENDING"),
    dateKey: String(r.date_key ?? ""),
    createdAtIso: String(r.created_at_iso ?? "")
  };
}

async function handleGetCurrentRoasting(actor, env) {
  const cfg = await getSettingJson(env, "roasting_campaign", {
    title: "Daily Roasting Campaign",
    promptText: "Drop your funniest roast or witty comment on today's featured photo!",
    imageUrl: "",
    active: true,
    rewardBdt: 1.0
  });
  const todayKey = nowIso().slice(0, 10);
  const todaySub = await safeFirst(
    env,
    "SELECT 1 FROM roasting_submissions WHERE uid = ? AND date_key = ?",
    [actor.uid, todayKey]
  );
  const myRows = await safeSelect(
    env,
    "SELECT r.*, ? AS user_name, ? AS plan_tier FROM roasting_submissions r WHERE r.uid = ? ORDER BY r.created_at_ms DESC LIMIT 30",
    [actor.name || actor.uid, actor.active_plan || "NONE", actor.uid]
  );
  return json({
    success: true,
    data: {
      config: {
        title: String(cfg.title || "Daily Roasting Campaign"),
        promptText: String(cfg.promptText || ""),
        imageUrl: String(cfg.imageUrl || ""),
        active: cfg.active !== false,
        rewardBdt: safeNum(cfg.rewardBdt, 1.0)
      },
      submittedToday: Boolean(todaySub),
      mySubmissions: myRows.map(mapRoastingSubmission)
    }
  });
}

async function handleSubmitRoasting(actor, request, env) {
  const gate = await requireActivePlan(env, actor);
  if (gate.error) return gate.error;
  const freshActor = gate.user;
  const cfg = await getSettingJson(env, "roasting_campaign", {
    title: "Daily Roasting Campaign",
    promptText: "",
    imageUrl: "",
    active: true,
    rewardBdt: 1.0
  });
  if (cfg.active === false) {
    return json({ success: false, message: "Roasting Campaign is currently paused by Admin." }, 400);
  }
  const b = await readJson(request);
  const commentText = String(b.commentText || "").trim();
  if (commentText.length < 4) {
    return json({ success: false, message: "Please write a comment (at least 4 characters)." }, 400);
  }
  const todayKey = nowIso().slice(0, 10);
  const existing = await safeFirst(
    env,
    "SELECT 1 FROM roasting_submissions WHERE uid = ? AND date_key = ?",
    [freshActor.uid, todayKey]
  );
  if (existing) {
    return json({ success: false, message: "You have already submitted today's Roasting comment. Come back tomorrow!" }, 400);
  }
  const id = `rst_${crypto.randomUUID().slice(0, 10)}`;
  const nowMs = Date.now();
  const iso = nowIso();
  const reward = safeNum(cfg.rewardBdt, 1.0);
  const campaignId = String(cfg.campaignId || "rc_default");
  await env.DB.prepare(`
    INSERT INTO roasting_submissions (id, campaign_id, uid, comment_text, reward_bdt, status, date_key, created_at_iso, created_at_ms)
    VALUES (?, ?, ?, ?, ?, 'PENDING', ?, ?, ?)
  `).bind(id, campaignId, freshActor.uid, commentText, reward, todayKey, iso, nowMs).run();
  const saved = await safeFirst(
    env,
    "SELECT r.*, ? AS user_name, ? AS plan_tier FROM roasting_submissions r WHERE r.id = ?",
    [freshActor.name || freshActor.uid, freshActor.active_plan || "NONE", id]
  );
  return json({
    success: true,
    message: `Comment submitted for review (+৳${reward.toFixed(2)} upon approval).`,
    data: mapRoastingSubmission(saved)
  });
}

async function handleAdminUpsertRoastingConfig(actor, request, env) {
  if (!permsAllowedRoasting(actor)) return forbidden();
  const b = await readJson(request);
  const payload = {
    campaignId: String(b.campaignId || "rc_default").trim() || "rc_default",
    title: String(b.title || "Daily Roasting Campaign").trim(),
    promptText: String(b.promptText || "").trim(),
    imageUrl: String(b.imageUrl || "").trim(),
    active: b.active !== false,
    rewardBdt: Math.max(0.1, safeNum(b.rewardBdt, 1.0)),
    updatedAtIso: nowIso()
  };
  await env.DB.prepare("INSERT OR REPLACE INTO app_settings (key, value_json) VALUES ('roasting_campaign', ?)")
    .bind(JSON.stringify(payload)).run();
  await logAudit(env, actor, "UPSERT_ROASTING_CAMPAIGN", null, `Updated Roasting Campaign (${payload.active ? "Active" : "Paused"})`);
  return json({ success: true, data: payload });
}

function permsAllowedRoasting(actor) {
  const r = String(actor.role || "").toUpperCase();
  return ["ADMIN", "SUPER_ADMIN", "MODERATOR"].includes(r);
}

async function handleAdminReviewRoasting(actor, request, env) {
  if (!permsAllowedRoasting(actor)) return forbidden();
  const b = await readJson(request);
  const sub = await safeFirst(env, "SELECT * FROM roasting_submissions WHERE id = ?", [b.targetId]);
  if (!sub) return json({ success: false, message: "Roasting submission not found." }, 404);
  if (sub.status !== "PENDING") return json({ success: false, message: "Already reviewed." }, 400);
  const nextStatus = String(b.status || "").toUpperCase() === "APPROVED" ? "APPROVED" : "REJECTED";
  const upd = await env.DB.prepare("UPDATE roasting_submissions SET status = ? WHERE id = ? AND status = 'PENDING'")
    .bind(nextStatus, sub.id).run();
  if (!upd?.meta?.changes) return json({ success: false, message: "Already reviewed." }, 400);
  const reward = safeNum(sub.reward_bdt, 1.0);
  if (nextStatus === "APPROVED") {
    await env.DB.prepare("UPDATE users SET balance_bdt = balance_bdt + ? WHERE uid = ?").bind(reward, sub.uid).run();
    await insertTx(env, sub.uid, "ROASTING_CAMPAIGN", `Roasting Campaign Approved (+৳${reward.toFixed(2)})`, reward, true, 0, "COMPLETED", sub.id);
    await createNotification(env, sub.uid, "Roasting Approved!", `Your Roasting Campaign comment was approved and +৳${reward.toFixed(2)} credited.`, "ROASTING_APPROVED", sub.id);
  } else {
    await createNotification(env, sub.uid, "Roasting Rejected", "Your Roasting Campaign submission was not approved.", "ROASTING_REJECTED", sub.id);
  }
  return json({ success: true, message: `Roasting submission ${nextStatus}.` });
}

async function handleAdminUpsertDailyQuiz(actor, request, env) {
  if (!["ADMIN", "SUPER_ADMIN", "MODERATOR"].includes(actor.role)) return forbidden();
  const b = await readJson(request);
  const dateKey = String(b.dateKey || nowIso().slice(0, 10)).trim();
  const questions = Array.isArray(b.questions) ? b.questions.slice(0, 12) : [];
  if (questions.length !== 12) {
    return json({ success: false, message: "Please provide all 12 questions with 4 answer options each." }, 400);
  }
  const rates = await getSettingJson(env, "rates_config", {});
  const reward = safeNum(b.rewardBdt, safeNum(rates.quizRewardStandardBdt, 4.0));
  if (b.basicRewardBdt != null || b.standardRewardBdt != null || b.premiumRewardBdt != null) {
    if (b.basicRewardBdt != null) rates.quizRewardBasicBdt = safeNum(b.basicRewardBdt, 2.0);
    if (b.standardRewardBdt != null) rates.quizRewardStandardBdt = safeNum(b.standardRewardBdt, 4.0);
    if (b.premiumRewardBdt != null) rates.quizRewardPremiumBdt = safeNum(b.premiumRewardBdt, 6.0);
    await env.DB.prepare("INSERT OR REPLACE INTO app_settings (key, value_json) VALUES ('rates_config', ?)")
      .bind(JSON.stringify(rates)).run();
  }
  await env.DB.prepare(`
    INSERT OR REPLACE INTO daily_quizzes (date_key, questions_json, reward_bdt, updated_by_uid, updated_at_iso)
    VALUES (?, ?, ?, ?, ?)
  `).bind(dateKey, JSON.stringify(questions), reward, actor.uid, nowIso()).run();
  return json({ success: true, message: `12-question Daily Quiz saved for ${dateKey}.` });
}

async function handleGetDriveOperators(env) {
  const rows = await safeSelect(env, "SELECT * FROM drive_operators WHERE active = 1 ORDER BY name ASC");
  return json({ success: true, data: rows.map(o => ({ id: o.id, name: o.name, active: safeBool(o.active) })) });
}

async function handleAdminUpsertDriveOperator(actor, request, env) {
  const b = await readJson(request);
  const name = String(b.name || "").trim();
  if (!name) return json({ success: false, message: "Operator name required." }, 400);
  const id = b.id || `op_${crypto.randomUUID().slice(0, 8)}`;
  await env.DB.prepare("INSERT OR REPLACE INTO drive_operators (id, name, active) VALUES (?, ?, ?)").bind(id, name, b.active === false ? 0 : 1).run();
  return json({ success: true, data: { id, name, active: b.active !== false } });
}

async function handleAdminDeleteDriveOperator(actor, id, env) {
  await env.DB.prepare("DELETE FROM drive_operators WHERE id = ?").bind(id).run();
  return json({ success: true, message: "Deleted" });
}

async function handleGetTopUpGames(env) {
  const rows = await safeSelect(env, "SELECT * FROM topup_games WHERE active = 1 ORDER BY name ASC");
  return json({ success: true, data: rows.map(g => ({ id: g.id, name: g.name, unitLabel: g.unit_label, active: safeBool(g.active) })) });
}

async function handleAdminUpsertTopUpGame(actor, request, env) {
  const b = await readJson(request);
  const name = String(b.name || "").trim();
  const unitLabel = String(b.unitLabel || "Diamonds").trim();
  if (!name) return json({ success: false, message: "Game name required." }, 400);
  const id = b.id || `game_${crypto.randomUUID().slice(0, 8)}`;
  await env.DB.prepare("INSERT OR REPLACE INTO topup_games (id, name, unit_label, active) VALUES (?, ?, ?, ?)").bind(id, name, unitLabel, b.active === false ? 0 : 1).run();
  return json({ success: true, data: { id, name, unitLabel, active: b.active !== false } });
}

async function handleAdminDeleteTopUpGame(actor, id, env) {
  await env.DB.prepare("DELETE FROM topup_games WHERE id = ?").bind(id).run();
  return json({ success: true, message: "Deleted" });
}

async function handleAdminDeleteTeam(actor, idOrName, env) {
  if (!["ADMIN", "SUPER_ADMIN"].includes(actor.role)) return forbidden();
  const team = await safeFirst(env, "SELECT * FROM teams WHERE id = ? OR name = ?", [idOrName, idOrName]);
  if (!team) return json({ success: false, message: "Team not found." }, 404);
  await env.DB.batch([
    env.DB.prepare("UPDATE users SET team_name = NULL WHERE team_name = ?").bind(team.name),
    env.DB.prepare("DELETE FROM teams WHERE id = ?").bind(team.id)
  ]);
  await logAudit(env, actor, "DELETE_TEAM", null, `Deleted team: ${team.name}`);
  return json({ success: true, message: `Team '${team.name}' deleted.` });
}

async function handleAdminSetCompanyProfit(actor, request, env) {
  if (actor.role !== "SUPER_ADMIN") return forbidden();
  const b = await readJson(request);
  const nextTotal = safeNum(b.totalCompanyProfitBdt, 1500.0);
  const cur = await getSettingJson(env, "company_profit", { totalCompanyProfitBdt: 1500.0 });
  cur.totalCompanyProfitBdt = Math.max(0, nextTotal);
  await env.DB.prepare("INSERT OR REPLACE INTO app_settings (key, value_json) VALUES ('company_profit', ?)")
    .bind(JSON.stringify(cur)).run();
  await logAudit(env, actor, "SET_COMPANY_PROFIT", null, `Set Company Profit to ${cur.totalCompanyProfitBdt}`);
  return json({ success: true, data: cur });
}

