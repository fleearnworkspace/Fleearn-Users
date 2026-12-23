package com.example.ui.user

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.core.localization.LocalFleearnStrings
import com.example.core.rtc.CallUiState
import com.example.data.local.BlockedUidEntity
import com.example.data.local.CallLogEntity
import com.example.data.local.E2EMessageEntity
import com.example.data.local.UserAppPreferences
import com.example.data.remote.PeerKeyLookupResponse
import com.example.domain.model.DiscoverGroup
import com.example.domain.model.DiscoverGroupInfoResponse
import com.example.domain.model.DiscoverGroupMessage
import com.example.domain.model.PlanTier
import com.example.domain.model.PublisherChatThreadSummary
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.ui.components.*
import com.example.ui.theme.FleearnMagenta
import com.example.ui.theme.FleearnMagentaBright
import com.example.ui.theme.LocalFleearnColors
import com.example.ui.theme.LocalFleearnFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import org.webrtc.EglBase
import org.webrtc.SurfaceViewRenderer
import java.io.File
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UserDiscoverScreen(
    me: UserProfile?,
    preferences: UserAppPreferences,
    unreadNotificationCount: Int = 0,
    publisherChats: List<PublisherChatThreadSummary> = emptyList(),
    onOpenPublisherChat: (buyerUid: String, publisherUid: String, title: String) -> Unit = { _, _, _ -> },
    @Suppress("UNUSED_PARAMETER") recentThreads: List<E2EMessageEntity> = emptyList(),
    @Suppress("UNUSED_PARAMETER") callLogs: List<CallLogEntity> = emptyList(),
    blockedUids: List<BlockedUidEntity> = emptyList(),
    blockedUsersRemote: List<com.example.domain.model.BlockedUserItem> = emptyList(),
    onLoadBlockedUsers: () -> Unit = {},
    activePeerLookup: PeerKeyLookupResponse? = null,
    @Suppress("UNUSED_PARAMETER") discoverAdmins: List<PeerKeyLookupResponse> = emptyList(),
    discoverGroups: List<DiscoverGroup> = emptyList(),
    activeGroupMessages: List<DiscoverGroupMessage> = emptyList(),
    activeGroupInfo: DiscoverGroupInfoResponse? = null,
    callState: CallUiState,
    eglBase: EglBase? = null,
    onAttachRenderers: (local: SurfaceViewRenderer?, remote: SurfaceViewRenderer?) -> Unit = { _, _ -> },
    onDetachRenderers: (local: SurfaceViewRenderer?, remote: SurfaceViewRenderer?) -> Unit = { _, _ -> },
    @Suppress("UNUSED_PARAMETER") observeMessagesForPeer: ((String) -> Flow<List<E2EMessageEntity>>)? = null,
    onNotificationsClick: () -> Unit,
    onDepositClick: () -> Unit,
    onUpgradeToPremiumClick: () -> Unit = {},
    onLookupUid: (String) -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onLoadAdmins: () -> Unit = {},
    onLoadGroups: (String?) -> Unit = {},
    onLoadGroupMessages: (String) -> Unit = {},
    onLoadGroupInfo: (String) -> Unit = {},
    onDismissGroupInfo: () -> Unit = {},
    onSendGroupMessage: (groupId: String, text: String) -> Unit = { _, _ -> },
    onSendGroupAttachment: (groupId: String, uri: Uri, kind: String) -> Unit = { _, _, _ -> },
    onSendGroupVoiceNote: (groupId: String, audioFile: File, durationSec: Int) -> Unit = { _, _, _ -> },
    onStartGroupCall: (groupId: String, groupName: String, isVideo: Boolean) -> Unit = { _, _, _ -> },
    @Suppress("UNUSED_PARAMETER") onSendMessage: (peerUid: String, peerName: String, peerPubKey: String, text: String) -> Unit = { _, _, _, _ -> },
    @Suppress("UNUSED_PARAMETER") onSendAttachment: (peerUid: String, peerName: String, peerPubKey: String, uri: Uri, kind: String) -> Unit = { _, _, _, _, _ -> },
    @Suppress("UNUSED_PARAMETER") onSendVoiceNote: (peerUid: String, peerName: String, peerPubKey: String, audioFile: File, durationSec: Int) -> Unit = { _, _, _, _, _ -> },
    @Suppress("UNUSED_PARAMETER") onStartCall: (peerUid: String, peerName: String, isVideo: Boolean) -> Unit = { _, _, _ -> },
    onPermissionDenied: (String) -> Unit = {},
    onToggleMute: () -> Unit,
    onToggleCamera: () -> Unit,
    onToggleSpeaker: () -> Unit = {},
    onSwitchCamera: () -> Unit = {},
    onEndCall: () -> Unit,
    onUpdatePrivacy: (lastSeen: Boolean, photo: Boolean, typing: Boolean, read: Boolean, blockIncomingMessages: Boolean) -> Unit = { _, _, _, _, _ -> },
    onBlockUid: (uid: String, name: String) -> Unit = { _, _ -> },
    onUnblockUid: (uid: String) -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onDeleteThread: (peerUid: String) -> Unit = {},
    onToggleMuteThread: (uid: String) -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onRenameThread: (uid: String, customName: String) -> Unit = { _, _ -> },
    onJoinGroupInbox: (groupId: String) -> Unit = {},
    onLeaveGroupInbox: (groupId: String) -> Unit = {},
    onChatActiveChanged: (Boolean) -> Unit = {}
) {
    val ext = LocalFleearnColors.current
    val context = LocalContext.current

    var groupSearch by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Groups, 1=Publisher Chats
    var activeGroup by remember { mutableStateOf<DiscoverGroup?>(null) }
    var selectedGroupForMenu by remember { mutableStateOf<DiscoverGroup?>(null) }
    var pendingGroupCallRequest by remember { mutableStateOf<Triple<String, String, Boolean>?>(null) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    val hasPremiumAccess = me?.activePlan == PlanTier.PREMIUM && !me.planExpired

    LaunchedEffect(activeGroup) {
        onChatActiveChanged(activeGroup != null)
    }
    DisposableEffect(Unit) {
        onDispose { onChatActiveChanged(false) }
    }

    LaunchedEffect(hasPremiumAccess) {
        if (hasPremiumAccess) {
            onLoadGroups(null)
        }
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val pendingGroup = pendingGroupCallRequest
        pendingGroupCallRequest = null
        if (pendingGroup != null) {
            val audioGranted = grants[Manifest.permission.RECORD_AUDIO] == true ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            val cameraGranted = !pendingGroup.third ||
                grants[Manifest.permission.CAMERA] == true ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            if (audioGranted && cameraGranted) {
                onStartGroupCall(pendingGroup.first, pendingGroup.second, pendingGroup.third)
            } else {
                onPermissionDenied(
                    if (pendingGroup.third) "Microphone and camera permissions are required for group video calls."
                    else "Microphone permission is required for group voice calls."
                )
            }
        }
    }

    val launchGroupCallWithPermission: (String, String, Boolean) -> Unit = { groupId, groupName, isVideo ->
        if (!hasPremiumAccess) {
            onPermissionDenied("Group calls require an active Premium plan.")
        } else {
            val required = buildList {
                add(Manifest.permission.RECORD_AUDIO)
                if (isVideo) add(Manifest.permission.CAMERA)
            }
            val missing = required.filter {
                ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
            }
            if (missing.isEmpty()) {
                onStartGroupCall(groupId, groupName, isVideo)
            } else {
                pendingGroupCallRequest = Triple(groupId, groupName, isVideo)
                callPermissionLauncher.launch(missing.toTypedArray())
            }
        }
    }

    if (callState !is CallUiState.Idle) {
        ActiveSfuCallOverlay(
            callState = callState,
            eglBase = eglBase,
            onAttachRenderers = onAttachRenderers,
            onDetachRenderers = onDetachRenderers,
            onToggleMute = onToggleMute,
            onToggleCamera = onToggleCamera,
            onToggleSpeaker = onToggleSpeaker,
            onSwitchCamera = onSwitchCamera,
            onEndCall = onEndCall
        )
        return
    }

    if (!hasPremiumAccess) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                FleearnTopUserHeader(
                    profile = me,
                    onNotificationsClick = onNotificationsClick,
                    onDepositClick = onDepositClick,
                    unreadNotificationCount = unreadNotificationCount
                )
            }
            item {
                FleearnLuxuryCard(
                    borderColor = FleearnMagenta,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("discover_premium_lock_card")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(ext.softAccentBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.WorkspacePremium,
                                contentDescription = "Premium Required",
                                tint = FleearnMagentaBright,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (me?.planExpired == true) "Premium Plan Expired" else "Discover Groups Exclusive to Premium",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Activate or renew the Premium Plan (1,000 BDT) to join 5-digit Discover Groups, Voice Notes, Attachments, and Audio/Video Group Calls.\n\nReselling Publisher Conversations below are unlocked on all plans.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(16.dp))
                        FleearnPrimaryButton(
                            text = if (me?.planExpired == true) "Renew / Manage Plan" else "Upgrade to Premium (1,000 BDT)",
                            onClick = onUpgradeToPremiumClick,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "discover_upgrade_premium_btn"
                        )
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Conversations (${publisherChats.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = {
                            onLoadBlockedUsers()
                            showPrivacyDialog = true
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("discover_privacy_settings_btn")
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = "Chat Privacy & Blocked Users", tint = FleearnMagentaBright)
                    }
                }
            }
            if (publisherChats.isEmpty()) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        DashedEmptyStateCard(
                            icon = Icons.Outlined.ChatBubbleOutline,
                            title = "No publisher chats yet",
                            subtitle = "Message a Publisher from any Reselling product or order to see your thread here."
                        )
                    }
                }
            } else {
                items(publisherChats, key = { it.buyerUid }) { thread ->
                    PublisherChatThreadCard(
                        thread = thread,
                        onClick = {
                            val myUid = me?.uid.orEmpty()
                            if (myUid.isNotBlank()) {
                                onOpenPublisherChat(myUid, thread.buyerUid, thread.buyerName.ifBlank { "Publisher" })
                            }
                        },
                        onToggleMute = { onToggleMuteThread(thread.buyerUid) },
                        onToggleBlock = { onBlockUid(thread.buyerUid, thread.buyerName.ifBlank { thread.buyerUid }) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
        if (showPrivacyDialog) {
            DiscoverPrivacyAndBlocksDialog(
                me = me,
                preferences = preferences,
                blockedLocal = blockedUids,
                blockedRemote = blockedUsersRemote,
                onSavePrivacy = onUpdatePrivacy,
                onUnblock = onUnblockUid,
                onDismiss = { showPrivacyDialog = false }
            )
        }
        return
    }

    activeGroup?.let { group ->
        DiscoverGroupChatScreen(
            group = group,
            me = me,
            messages = activeGroupMessages,
            onBack = { activeGroup = null },
            onRefresh = { onLoadGroupMessages(group.id) },
            onShowInfo = { onLoadGroupInfo(group.id) },
            onSendText = { txt -> onSendGroupMessage(group.id, txt) },
            onSendAttachment = { uri, kind -> onSendGroupAttachment(group.id, uri, kind) },
            onSendVoiceNote = { file, dur -> onSendGroupVoiceNote(group.id, file, dur) },
            onStartAudioCall = { launchGroupCallWithPermission(group.id, group.name, false) },
            onStartVideoCall = { launchGroupCallWithPermission(group.id, group.name, true) },
            onNotice = onPermissionDenied
        )
        activeGroupInfo?.let { info ->
            DiscoverGroupInfoDialog(
                info = info,
                onJoin = { onJoinGroupInbox(info.groupId) },
                onLeave = {
                    onLeaveGroupInbox(info.groupId)
                    if (activeGroup?.id == info.groupId) {
                        activeGroup = null
                    }
                    onDismissGroupInfo()
                },
                onDismiss = onDismissGroupInfo
            )
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        FleearnTopUserHeader(
            profile = me,
            onNotificationsClick = onNotificationsClick,
            onDepositClick = onDepositClick,
            unreadNotificationCount = unreadNotificationCount
        )

        // 5-digit Group ID OR User UID Search Bar (Premium)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FleearnCompactSearchField(
                value = groupSearch,
                onValueChange = {
                    val clean = it.filter { ch -> ch.isLetterOrDigit() || ch == '_' }.take(16)
                    groupSearch = clean
                    when {
                        clean.isEmpty() -> {
                            onLoadGroups(null)
                            onLookupUid("")
                        }
                        clean.length == 5 && clean.all(Char::isDigit) -> {
                            onLoadGroups(clean)
                            onLookupUid("")
                        }
                        clean.length >= 6 -> {
                            onLookupUid(clean)
                        }
                    }
                },
                placeholder = "Search Group ID (5) or User UID",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                modifier = Modifier.weight(1f),
                testTag = "discover_uid_search"
            )
            if (groupSearch.isNotEmpty()) {
                IconButton(
                    onClick = {
                        groupSearch = ""
                        onLoadGroups(null)
                        onLookupUid("")
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear Search")
                }
            }
            if (groupSearch.length >= 5) {
                FleearnPrimaryButton(
                    text = "Find",
                    onClick = {
                        if (groupSearch.length == 5 && groupSearch.all(Char::isDigit)) {
                            onLoadGroups(groupSearch)
                        } else {
                            onLookupUid(groupSearch.trim())
                        }
                    }
                )
            }
            IconButton(
                onClick = {
                    onLoadBlockedUsers()
                    showPrivacyDialog = true
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("discover_privacy_settings_btn")
            ) {
                Icon(Icons.Filled.Settings, contentDescription = "Chat Privacy & Blocked Users", tint = FleearnMagentaBright)
            }
        }

        // Direct Private Chat result when Premium user searches a User UID
        if (groupSearch.length >= 6 && activePeerLookup != null && activePeerLookup.uid != me?.uid) {
            Spacer(Modifier.height(10.dp))
            FleearnLuxuryCard(
                borderColor = if (activePeerLookup.canMessage) FleearnMagenta.copy(alpha = 0.55f) else MaterialTheme.colorScheme.error.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("discover_peer_search_result_${activePeerLookup.uid}")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    UserAvatarCircle(
                        photoUrl = activePeerLookup.photoUrl,
                        displayName = activePeerLookup.name,
                        size = 44.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activePeerLookup.name,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "UID: ${activePeerLookup.uid} • ${activePeerLookup.activePlan}" +
                                if (activePeerLookup.isOnline) " • Online" else "",
                            fontFamily = LocalFleearnFontFamily.current,
                            style = MaterialTheme.typography.labelSmall,
                            color = FleearnMagentaBright
                        )
                    }
                    if (activePeerLookup.canMessage) {
                        IconButton(
                            onClick = { onBlockUid(activePeerLookup.uid, activePeerLookup.name.ifBlank { activePeerLookup.uid }) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.Block, contentDescription = "Block User", tint = MaterialTheme.colorScheme.error)
                        }
                        FleearnPrimaryButton(
                            text = "Message",
                            icon = Icons.Filled.Chat,
                            onClick = {
                                val myUid = me?.uid.orEmpty()
                                if (myUid.isNotBlank()) {
                                    onOpenPublisherChat(
                                        myUid,
                                        activePeerLookup.uid,
                                        activePeerLookup.name.ifBlank { activePeerLookup.uid }
                                    )
                                }
                            },
                            testTag = "discover_peer_message_btn"
                        )
                    } else if (activePeerLookup.isBlocked) {
                        OutlinedButton(
                            onClick = { onUnblockUid(activePeerLookup.uid) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Unblock")
                        }
                    }
                }
                if (!activePeerLookup.canMessage) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = activePeerLookup.privacyMessage.ifBlank {
                            "Due to this user's privacy settings, you cannot message them."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("discover_peer_privacy_blocked_note")
                    )
                }
            }
        }

        val matchedSearchGroups = remember(discoverGroups, groupSearch) {
            if (groupSearch.length == 5) {
                discoverGroups.filter { it.code5 == groupSearch }
            } else {
                emptyList()
            }
        }
        matchedSearchGroups.forEach { grp ->
            Spacer(Modifier.height(10.dp))
            FleearnLuxuryCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("discover_group_search_result_${grp.code5}")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    UserAvatarCircle(photoUrl = grp.avatarUrl, displayName = grp.name, size = 44.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(grp.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "Group #${grp.code5} • ${grp.memberCount} members",
                            fontFamily = LocalFleearnFontFamily.current,
                            style = MaterialTheme.typography.labelSmall,
                            color = FleearnMagentaBright
                        )
                    }
                    IconButton(onClick = { onLoadGroupInfo(grp.id) }) {
                        Icon(Icons.Filled.Info, contentDescription = "Group Info", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = {
                        onJoinGroupInbox(grp.id)
                        activeGroup = grp
                    }) {
                        Icon(Icons.Filled.Chat, contentDescription = "Open Group Chat", tint = FleearnMagenta)
                    }
                    IconButton(onClick = {
                        onJoinGroupInbox(grp.id)
                        launchGroupCallWithPermission(grp.id, grp.name, false)
                    }) {
                        Icon(Icons.Filled.Call, contentDescription = "Group Audio Call", tint = ext.goldAccent)
                    }
                    IconButton(onClick = {
                        onJoinGroupInbox(grp.id)
                        launchGroupCallWithPermission(grp.id, grp.name, true)
                    }) {
                        Icon(Icons.Filled.Videocam, contentDescription = "Group Video Call", tint = ext.goldAccent)
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Sponsor Box
        FleearnLuxuryCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clickable {
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.fleearn.site"))
                        context.startActivity(intent)
                    }
                }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = FleearnMagenta.copy(alpha = 0.2f),
                    modifier = Modifier.size(54.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "Sponsor",
                            tint = FleearnMagentaBright,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = FleearnMagenta
                        ) {
                            Text(
                                text = "SPONSORED",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Verified Community",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.goldAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Secure Daily Earning & Instant Withdrawals",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Join 5-digit Discover Groups or message verified Publishers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        val joinedGroups = remember(discoverGroups, preferences.joinedGroupIds) {
            discoverGroups.filter { it.id in preferences.joinedGroupIds }
        }

        // 2-Tab Segmented Pill Bar (Discover Groups | Publisher Chats)
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 0.dp,
            border = BorderStroke(1.dp, ext.glassBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("Groups (${joinedGroups.size})", "Publishers (${publisherChats.size})").forEachIndexed { idx, label ->
                    val selected = selectedTab == idx
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) ext.segmentedActivePill else Color.Transparent,
                        tonalElevation = 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable {
                                selectedTab = idx
                                if (idx == 0) onLoadGroups(null)
                            }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (joinedGroups.isEmpty()) {
                        item {
                            DashedEmptyStateCard(
                                icon = Icons.Outlined.ChatBubbleOutline,
                                title = "No groups joined yet",
                                subtitle = "Search a 5-digit Group ID above to join a group chat and audio/video calls."
                            )
                        }
                    } else {
                        items(joinedGroups, key = { "grp_${it.id}" }) { grp ->
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, ext.glassBorder),
                                tonalElevation = 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .combinedClickable(
                                        onClick = { activeGroup = grp },
                                        onLongClick = { selectedGroupForMenu = grp }
                                    )
                                    .testTag("inbox_group_${grp.code5}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp)
                                ) {
                                    UserAvatarCircle(photoUrl = grp.avatarUrl, displayName = grp.name, size = 40.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = grp.name,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Surface(shape = RoundedCornerShape(50), color = ext.softAccentBg) {
                                                Text(
                                                    text = "#${grp.code5}",
                                                    color = FleearnMagentaBright,
                                                    fontFamily = LocalFleearnFontFamily.current,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (grp.allowMemberMessages) "${grp.memberCount} members · Group Chat & Calls" else "${grp.memberCount} members · Admin Broadcast",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (grp.activeCallRoomId != null) ext.profitGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onLoadGroupInfo(grp.id) }) {
                                        Icon(Icons.Filled.Info, contentDescription = "Group Details", tint = FleearnMagentaBright, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (publisherChats.isEmpty()) {
                        item {
                            DashedEmptyStateCard(
                                icon = Icons.Outlined.ChatBubbleOutline,
                                title = "No publisher chats yet",
                                subtitle = "Tap Chat with Publisher on any Reselling product or order to start a conversation."
                            )
                        }
                    } else {
                        items(publisherChats, key = { it.buyerUid }) { thread ->
                            PublisherChatThreadCard(
                                thread = thread,
                                onClick = {
                                    val myUid = me?.uid.orEmpty()
                                    if (myUid.isNotBlank()) {
                                        onOpenPublisherChat(myUid, thread.buyerUid, thread.buyerName.ifBlank { "Publisher" })
                                    }
                                },
                                onToggleMute = { onToggleMuteThread(thread.buyerUid) },
                                onToggleBlock = { onBlockUid(thread.buyerUid, thread.buyerName.ifBlank { thread.buyerUid }) }
                            )
                        }
                    }
                }
            }
        }
    }

    selectedGroupForMenu?.let { grp ->
        AlertDialog(
            onDismissRequest = { selectedGroupForMenu = null },
            title = { Text("${grp.name} (#${grp.code5})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = grp.description.ifBlank { "Community group with ${grp.memberCount} members." },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            onLoadGroupInfo(grp.id)
                            selectedGroupForMenu = null
                        },
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("View Group Info & Members")
                    }
                    OutlinedButton(
                        onClick = {
                            onLeaveGroupInbox(grp.id)
                            selectedGroupForMenu = null
                        },
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.ExitToApp, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text("Leave & Remove Group", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedGroupForMenu = null }) { Text("Close") }
            }
        )
    }

    activeGroupInfo?.let { info ->
        DiscoverGroupInfoDialog(
            info = info,
            onJoin = { onJoinGroupInbox(info.groupId) },
            onLeave = { onLeaveGroupInbox(info.groupId) },
            onDismiss = onDismissGroupInfo
        )
    }

    if (showPrivacyDialog) {
        DiscoverPrivacyAndBlocksDialog(
            me = me,
            preferences = preferences,
            blockedLocal = blockedUids,
            blockedRemote = blockedUsersRemote,
            onSavePrivacy = onUpdatePrivacy,
            onUnblock = onUnblockUid,
            onDismiss = { showPrivacyDialog = false }
        )
    }
}

@Composable
private fun PublisherChatThreadCard(
    thread: PublisherChatThreadSummary,
    onClick: () -> Unit,
    onToggleMute: (() -> Unit)? = null,
    onToggleBlock: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalFleearnColors.current
    var showMenu by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, ext.glassBorder),
        tonalElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("discover_pub_chat_${thread.buyerUid}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Box {
                UserAvatarCircle(photoUrl = thread.buyerPhotoUrl, displayName = thread.buyerName.ifBlank { "User" }, size = 42.dp)
                if (thread.isOnline) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(ext.profitGreen)
                            .border(2.dp, MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = thread.buyerName.ifBlank { thread.buyerUid },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (thread.isMuted) {
                        Icon(
                            Icons.Filled.NotificationsOff,
                            contentDescription = "Muted",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Text(
                    text = thread.lastMessage.ifBlank { "Tap to open chat" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onToggleMute != null || onToggleBlock != null) {
                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Thread Options", tint = FleearnMagentaBright)
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        if (onToggleMute != null) {
                            DropdownMenuItem(
                                text = { Text(if (thread.isMuted) "Unmute Notifications" else "Mute Notifications") },
                                onClick = {
                                    showMenu = false
                                    onToggleMute()
                                }
                            )
                        }
                        if (onToggleBlock != null) {
                            DropdownMenuItem(
                                text = { Text("Block User", color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    showMenu = false
                                    onToggleBlock()
                                }
                            )
                        }
                    }
                }
            } else {
                Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = "Open Chat", tint = FleearnMagentaBright)
            }
        }
    }
}

@Composable
private fun DiscoverPrivacyAndBlocksDialog(
    me: UserProfile?,
    preferences: UserAppPreferences,
    blockedLocal: List<BlockedUidEntity>,
    blockedRemote: List<com.example.domain.model.BlockedUserItem>,
    onSavePrivacy: (lastSeen: Boolean, photo: Boolean, typing: Boolean, read: Boolean, blockIncomingMessages: Boolean) -> Unit,
    onUnblock: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var blockIncoming by remember(me?.privacyBlockMessages, preferences.privacyBlockMessages) {
        mutableStateOf(me?.privacyBlockMessages ?: preferences.privacyBlockMessages)
    }
    var showRead by remember(me?.privacyShowReadReceipts, preferences.showReadReceipts) {
        mutableStateOf(me?.privacyShowReadReceipts ?: preferences.showReadReceipts)
    }
    var showTyping by remember(me?.privacyShowTyping, preferences.showTypingIndicator) {
        mutableStateOf(me?.privacyShowTyping ?: preferences.showTypingIndicator)
    }
    var showLastSeen by remember(me?.privacyShowLastSeen, preferences.showLastSeen) {
        mutableStateOf(me?.privacyShowLastSeen ?: preferences.showLastSeen)
    }
    var showPhoto by remember(me?.privacyShowPhoto, preferences.showProfilePhoto) {
        mutableStateOf(me?.privacyShowPhoto ?: preferences.showProfilePhoto)
    }

    val mergedBlocked = remember(blockedRemote, blockedLocal) {
        val byUid = linkedMapOf<String, Pair<String, String?>>()
        blockedRemote.forEach { byUid[it.uid] = it.name.ifBlank { it.uid } to it.photoUrl }
        blockedLocal.forEach { if (!byUid.containsKey(it.uid)) byUid[it.uid] = it.name.ifBlank { it.uid } to null }
        byUid.entries.map { Triple(it.key, it.value.first, it.value.second) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chat Privacy & Blocked Users", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PrivacySwitchRow("Block incoming direct messages", blockIncoming) { blockIncoming = it }
                PrivacySwitchRow("Show Read Receipts", showRead) { showRead = it }
                PrivacySwitchRow("Show Typing Indicator", showTyping) { showTyping = it }
                PrivacySwitchRow("Show Last Seen / Online", showLastSeen) { showLastSeen = it }
                PrivacySwitchRow("Show Profile Photo", showPhoto) { showPhoto = it }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "Blocked Accounts (${mergedBlocked.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                if (mergedBlocked.isEmpty()) {
                    Text(
                        text = "No blocked accounts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    mergedBlocked.forEach { (uid, name, photo) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                UserAvatarCircle(photoUrl = photo, displayName = name, size = 30.dp)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("UID $uid", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            TextButton(
                                onClick = { onUnblock(uid) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Unblock")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            FleearnPrimaryButton(
                text = "Save Privacy",
                onClick = {
                    onSavePrivacy(showLastSeen, showPhoto, showTyping, showRead, blockIncoming)
                    onDismiss()
                },
                testTag = "save_discover_privacy_btn"
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Suppress("unused")
private fun formatThreadPreview(msg: E2EMessageEntity): String = when (msg.messageType.uppercase()) {
    "IMAGE" -> "Photo"
    "VIDEO" -> "Video"
    "FILE" -> "File: ${msg.content.substringAfter('|', "Attachment")}"
    "VOICE" -> {
        val dur = msg.voiceDurationSec.takeIf { it > 0 } ?: (msg.content.substringAfter('|', "0").toIntOrNull() ?: 0)
        "Voice message (${dur}s)"
    }
    else -> msg.content
}

@Composable
private fun PrivacySwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f).padding(end = 8.dp), style = MaterialTheme.typography.bodySmall)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun UserAvatarCircle(
    photoUrl: String?,
    displayName: String,
    size: Dp = 40.dp
) {
    val ext = LocalFleearnColors.current
    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(ext.softAccentBg)
            .border(1.dp, ext.glassBorder, CircleShape)
    ) {
        Text(
            text = initial,
            color = FleearnMagentaBright,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.4f).sp
        )
        if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        }
    }
}

@Composable
private fun DiscoverGroupInfoDialog(
    info: DiscoverGroupInfoResponse,
    onJoin: () -> Unit,
    onLeave: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalFleearnColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                UserAvatarCircle(photoUrl = info.avatarUrl, displayName = info.name, size = 44.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(info.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "Group #${info.code5} • ${info.memberCount} members",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = LocalFleearnFontFamily.current,
                        color = FleearnMagentaBright
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, ext.glassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Description", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = FleearnMagentaBright)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = info.description.ifBlank { "No group description provided." },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Text(
                    text = "Members (${info.members.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                if (info.members.isEmpty()) {
                    Text(
                        text = "No members joined yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(info.members) { member ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                UserAvatarCircle(photoUrl = null, displayName = member.name, size = 28.dp)
                                Text(
                                    text = member.name.ifBlank { "Member" },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "UID ••••${member.uidLast4}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = LocalFleearnFontFamily.current,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (info.isJoined) {
                OutlinedButton(onClick = onLeave) {
                    Text("Leave Group", color = MaterialTheme.colorScheme.error)
                }
            } else {
                FleearnPrimaryButton(text = "Join Group", onClick = onJoin)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Suppress("unused")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun E2EChatThreadScreen(
    peerUid: String,
    peerName: String,
    peerPhotoUrl: String? = null,
    peerPubKey: String,
    me: UserProfile?,
    messagesFlow: Flow<List<E2EMessageEntity>>,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    onSendAttachment: (Uri, String) -> Unit,
    onSendVoiceNote: (File, Int) -> Unit,
    onStartAudioCall: () -> Unit,
    onStartVideoCall: () -> Unit,
    onBlock: () -> Unit,
    onNotice: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val ext = LocalFleearnColors.current
    val messages by messagesFlow.collectAsState(initial = emptyList())
    val listState = rememberLazyListState()
    var draft by remember { mutableStateOf("") }
    var showAttachMenu by remember { mutableStateOf(false) }

    val isPremium = me?.activePlan == PlanTier.PREMIUM && !me.planExpired
    val canMessage = isPremium

    // Voice recording state
    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingFile by remember { mutableStateOf<File?>(null) }

    // Voice playback state
    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopPlayback() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        playingMessageId = null
    }

    DisposableEffect(Unit) {
        onDispose {
            stopPlayback()
            runCatching { recorder?.release() }
            recorder = null
        }
    }

    fun startPlayback(msgId: String, audioUrl: String) {
        if (playingMessageId == msgId) {
            stopPlayback()
            return
        }
        stopPlayback()
        runCatching {
            val player = MediaPlayer().apply {
                setDataSource(audioUrl)
                setOnPreparedListener {
                    playingMessageId = msgId
                    start()
                }
                setOnCompletionListener {
                    stopPlayback()
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    onNotice("Unable to play voice note.")
                    true
                }
                prepareAsync()
            }
            mediaPlayer = player
        }.onFailure {
            stopPlayback()
            onNotice("Unable to play voice note.")
        }
    }

    fun beginVoiceRecording() {
        if (peerPubKey.isBlank()) {
            onNotice("Recipient E2E key is still loading.")
            return
        }
        val outFile = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
        runCatching {
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(96000)
            mr.setAudioSamplingRate(44100)
            mr.setOutputFile(outFile.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            recordingFile = outFile
            recordSeconds = 0
            isRecording = true
        }.onFailure {
            runCatching { outFile.delete() }
            onNotice("Unable to start microphone recording.")
        }
    }

    fun stopVoiceRecording(send: Boolean) {
        val activeRecorder = recorder
        val file = recordingFile
        val elapsed = recordSeconds.coerceAtLeast(1)
        recorder = null
        recordingFile = null
        isRecording = false
        recordSeconds = 0
        runCatching {
            activeRecorder?.stop()
        }
        runCatching {
            activeRecorder?.release()
        }
        if (send && file != null && file.exists() && file.length() > 0L) {
            onSendVoiceNote(file, elapsed)
        } else {
            runCatching { file?.delete() }
        }
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            delay(1000L)
            recordSeconds += 1
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopPlayback()
            runCatching {
                recorder?.stop()
                recorder?.release()
            }
            recorder = null
            runCatching { recordingFile?.delete() }
            recordingFile = null
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginVoiceRecording()
        } else {
            onNotice("Microphone permission is required to record voice notes.")
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            if (peerPubKey.isBlank()) onNotice("Recipient E2E key is still loading.")
            else onSendAttachment(uri, "IMAGE")
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            if (peerPubKey.isBlank()) onNotice("Recipient E2E key is still loading.")
            else onSendAttachment(uri, "VIDEO")
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            if (peerPubKey.isBlank()) onNotice("Recipient E2E key is still loading.")
            else onSendAttachment(uri, "FILE")
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0),
                title = {
                    Column {
                        Text(peerName, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("E2E • UID $peerUid", style = MaterialTheme.typography.labelSmall)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onStartAudioCall, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.Call, contentDescription = "Voice Call")
                    }
                    IconButton(onClick = onStartVideoCall, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.Videocam, contentDescription = "Video Call")
                    }
                    IconButton(onClick = onBlock, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.Block, contentDescription = "Block")
                    }
                }
            )
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .navigationBarsPadding()
                .imePadding()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val senderLabel = if (msg.isOutgoing) {
                        me?.name?.ifBlank { "You" } ?: "You"
                    } else {
                        peerName
                    }
                    val senderPhoto = if (msg.isOutgoing) me?.profilePhotoUrl else peerPhotoUrl
                    ChatMessageBubble(
                        msg = msg,
                        senderName = senderLabel,
                        senderPhotoUrl = senderPhoto,
                        isPlayingVoice = playingMessageId == msg.id,
                        onToggleVoice = { url -> startPlayback(msg.id, url) },
                        onOpenExternal = { url -> openExternalUrl(context, url, onNotice) }
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.glassBorder),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isRecording) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        IconButton(
                            onClick = { stopVoiceRecording(send = false) },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f))
                                .testTag("voice_cancel_btn")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel Recording", tint = MaterialTheme.colorScheme.error)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Recording ${formatDurationSeconds(recordSeconds)}",
                                fontFamily = LocalFleearnFontFamily.current,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = { stopVoiceRecording(send = true) },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .brandGradientBackground(enabled = true)
                                .testTag("voice_send_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send Voice Note", tint = Color.White)
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Box {
                            IconButton(
                                onClick = {
                                    if (!isPremium) {
                                        onNotice("Attachments (photo, video, file) require the Premium plan.")
                                    } else if (peerPubKey.isBlank()) {
                                        onNotice("Fetching recipient E2E key...")
                                    } else {
                                        showAttachMenu = true
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .testTag("chat_attach_btn")
                            ) {
                                Icon(
                                    Icons.Filled.AttachFile,
                                    contentDescription = "Attach Media or File",
                                    tint = if (isPremium) FleearnMagentaBright else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DropdownMenu(
                                expanded = showAttachMenu,
                                onDismissRequest = { showAttachMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Photo") },
                                    leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null) },
                                    onClick = {
                                        showAttachMenu = false
                                        imagePicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Video") },
                                    leadingIcon = { Icon(Icons.Filled.Videocam, contentDescription = null) },
                                    onClick = {
                                        showAttachMenu = false
                                        videoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("File / Document") },
                                    leadingIcon = { Icon(Icons.Filled.InsertDriveFile, contentDescription = null) },
                                    onClick = {
                                        showAttachMenu = false
                                        documentPicker.launch(arrayOf("*/*"))
                                    }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = {
                                Text(
                                    when {
                                        !canMessage -> "Premium plan required for messaging"
                                        peerPubKey.isBlank() -> "Fetching recipient E2E key..."
                                        else -> "Encrypted message..."
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_message_input")
                        )

                        if (draft.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    if (!canMessage) {
                                        onNotice("Messaging is exclusive to the active Premium plan.")
                                    } else if (peerPubKey.isBlank()) {
                                        onNotice("Fetching recipient E2E key...")
                                    } else {
                                        onSend(draft.trim())
                                        draft = ""
                                    }
                                },
                                enabled = canMessage && peerPubKey.isNotBlank(),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .brandGradientBackground(enabled = canMessage && peerPubKey.isNotBlank())
                                    .testTag("chat_send_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White)
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    if (!isPremium) {
                                        onNotice("Voice messages require the Premium plan.")
                                    } else if (peerPubKey.isBlank()) {
                                        onNotice("Fetching recipient E2E key...")
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            beginVoiceRecording()
                                        } else {
                                            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .brandGradientBackground(enabled = isPremium && peerPubKey.isNotBlank())
                                    .testTag("chat_voice_btn")
                            ) {
                                Icon(
                                    Icons.Filled.Mic,
                                    contentDescription = "Record Voice Message",
                                    tint = if (isPremium && peerPubKey.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    msg: E2EMessageEntity,
    senderName: String = "",
    senderPhotoUrl: String? = null,
    isPlayingVoice: Boolean,
    onToggleVoice: (String) -> Unit,
    onOpenExternal: (String) -> Unit
) {
    val textColor = if (msg.isOutgoing) Color.White else MaterialTheme.colorScheme.onSurface
    val bubbleColor = if (msg.isOutgoing) FleearnMagenta else MaterialTheme.colorScheme.surfaceVariant
    val type = msg.messageType.uppercase()
    val url = msg.content.substringBefore('|')
    val meta = msg.content.substringAfter('|', "")
    val resolvedSender = senderName.ifBlank { if (msg.isOutgoing) "You" else msg.peerName }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (msg.isOutgoing) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!msg.isOutgoing) {
            UserAvatarCircle(photoUrl = senderPhotoUrl, displayName = resolvedSender, size = 30.dp)
            Spacer(Modifier.width(8.dp))
        }
        Column(
            horizontalAlignment = if (msg.isOutgoing) Alignment.End else Alignment.Start
        ) {
            Text(
                text = resolvedSender,
                style = MaterialTheme.typography.labelSmall,
                color = if (msg.isOutgoing) MaterialTheme.colorScheme.onSurfaceVariant else FleearnMagentaBright,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = bubbleColor,
                modifier = Modifier.widthIn(max = 264.dp)
            ) {
            when (type) {
                "IMAGE" -> {
                    Column(
                        modifier = Modifier
                            .clickable { onOpenExternal(url) }
                            .padding(8.dp)
                    ) {
                        AsyncImage(
                            model = url,
                            contentDescription = meta.ifBlank { "Photo attachment" },
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 220.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        if (meta.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = meta,
                                color = textColor.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                "VIDEO" -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable { onOpenExternal(url) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Filled.PlayCircleFilled, contentDescription = "Play Video", tint = textColor, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = meta.ifBlank { "Video attachment" },
                                color = textColor,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Tap to open video",
                                color = textColor.copy(alpha = 0.78f),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                "FILE" -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable { onOpenExternal(url) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Filled.InsertDriveFile, contentDescription = "File", tint = textColor, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = meta.ifBlank { "Document" },
                                color = textColor,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Tap to open file",
                                color = textColor.copy(alpha = 0.78f),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                "VOICE" -> {
                    val dur = msg.voiceDurationSec.takeIf { it > 0 } ?: (meta.toIntOrNull() ?: 0)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable { onToggleVoice(url) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            if (isPlayingVoice) Icons.Filled.PauseCircle else Icons.Filled.PlayCircle,
                            contentDescription = if (isPlayingVoice) "Pause Voice Note" else "Play Voice Note",
                            tint = textColor,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = textColor.copy(alpha = 0.85f), modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = formatDurationSeconds(dur),
                            color = textColor,
                            fontFamily = LocalFleearnFontFamily.current,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                else -> {
                    Text(
                        text = msg.content,
                        color = textColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
        }
        if (msg.isOutgoing) {
            Spacer(Modifier.width(8.dp))
            UserAvatarCircle(photoUrl = senderPhotoUrl, displayName = resolvedSender, size = 30.dp)
        }
    }
}

private fun openExternalUrl(context: Context, url: String, onError: (String) -> Unit) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        onError("No app available to open this attachment.")
    }
}

private fun formatDurationSeconds(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

@Composable
fun ActiveSfuCallOverlay(
    callState: CallUiState,
    eglBase: org.webrtc.EglBase?,
    onAttachRenderers: (local: org.webrtc.SurfaceViewRenderer?, remote: org.webrtc.SurfaceViewRenderer?) -> Unit,
    onDetachRenderers: (local: org.webrtc.SurfaceViewRenderer?, remote: org.webrtc.SurfaceViewRenderer?) -> Unit,
    onToggleMute: () -> Unit,
    onToggleCamera: () -> Unit,
    onToggleSpeaker: () -> Unit = {},
    onSwitchCamera: () -> Unit = {},
    onEndCall: () -> Unit
) {
    BackHandler(onBack = onEndCall)
    val isVideoCall = when (callState) {
        is CallUiState.Connecting -> callState.isVideo
        is CallUiState.Connected -> callState.isVideo
        else -> false
    }
    val localRendererRef = remember { mutableStateOf<org.webrtc.SurfaceViewRenderer?>(null) }
    val remoteRendererRef = remember { mutableStateOf<org.webrtc.SurfaceViewRenderer?>(null) }
    var elapsedSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(callState is CallUiState.Connected) {
        if (callState is CallUiState.Connected) {
            elapsedSec = 0
            while (true) {
                delay(1000L)
                elapsedSec += 1
            }
        } else {
            elapsedSec = 0
        }
    }

    DisposableEffect(isVideoCall, eglBase) {
        onDispose {
            onDetachRenderers(localRendererRef.value, remoteRendererRef.value)
            runCatching { localRendererRef.value?.release() }
            runCatching { remoteRendererRef.value?.release() }
            localRendererRef.value = null
            remoteRendererRef.value = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF110A0E))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        if (isVideoCall && eglBase != null) {
            androidx.compose.ui.viewinterop.AndroidView(
                factory = { ctx ->
                    org.webrtc.SurfaceViewRenderer(ctx).apply {
                        init(eglBase.eglBaseContext, null)
                        setEnableHardwareScaler(true)
                        remoteRendererRef.value = this
                        onAttachRenderers(localRendererRef.value, this)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            androidx.compose.ui.viewinterop.AndroidView(
                factory = { ctx ->
                    org.webrtc.SurfaceViewRenderer(ctx).apply {
                        init(eglBase.eglBaseContext, null)
                        setMirror(true)
                        setZOrderMediaOverlay(true)
                        setEnableHardwareScaler(true)
                        localRendererRef.value = this
                        onAttachRenderers(this, remoteRendererRef.value)
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(width = 112.dp, height = 156.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.5.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp)
        ) {
            if (!isVideoCall) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                        .background(FleearnMagenta.copy(alpha = 0.18f))
                        .border(1.5.dp, FleearnMagenta.copy(alpha = 0.45f), CircleShape)
                ) {
                    Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = FleearnMagenta, modifier = Modifier.size(48.dp))
                }
                Spacer(Modifier.height(8.dp))
            }

            when (callState) {
                is CallUiState.Connecting -> {
                    Text(
                        if (callState.isGroupCall) "Joining Group Call..." else "Connecting call...",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Text(
                        if (callState.isGroupCall) callState.peerName else "${callState.peerName} (${callState.peerUid})",
                        color = Color.White.copy(alpha = 0.75f)
                    )
                }
                is CallUiState.Connected -> {
                    Text(
                        when {
                            callState.isGroupCall && callState.isVideo -> "Live Group Video"
                            callState.isGroupCall -> "Live Group Audio"
                            callState.isVideo -> "Live Video Call"
                            else -> "Live Voice Call"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Text(
                        if (callState.isGroupCall) "${callState.peerName} (${callState.participantCount} joined)"
                        else "${callState.peerName} (${callState.peerUid})",
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Text(
                        text = buildString {
                            append(formatDurationSeconds(elapsedSec))
                            if (callState.isMuted) append(" • Muted")
                            if (callState.isSpeakerOn) append(" • Speaker")
                        },
                        fontFamily = LocalFleearnFontFamily.current,
                        color = Color.White.copy(alpha = 0.72f)
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CallControlActionButton(
                            icon = if (callState.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                            label = if (callState.isMuted) "Unmute" else "Mute",
                            active = callState.isMuted,
                            onClick = onToggleMute,
                            testTag = "sfu_mute_btn"
                        )
                        CallControlActionButton(
                            icon = if (callState.isSpeakerOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeDown,
                            label = "Speaker",
                            active = callState.isSpeakerOn,
                            onClick = onToggleSpeaker,
                            testTag = "sfu_speaker_btn"
                        )
                        if (callState.isVideo) {
                            CallControlActionButton(
                                icon = if (callState.isCameraEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                label = if (callState.isCameraEnabled) "Camera On" else "Camera Off",
                                active = !callState.isCameraEnabled,
                                onClick = onToggleCamera,
                                testTag = "sfu_camera_btn"
                            )
                            CallControlActionButton(
                                icon = Icons.Filled.Cameraswitch,
                                label = "Flip",
                                active = false,
                                onClick = onSwitchCamera,
                                testTag = "sfu_flip_camera_btn"
                            )
                        }
                    }
                }
                is CallUiState.Error -> {
                    Text("Call Error", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.error)
                    Text(callState.message, color = Color.White)
                }
                CallUiState.Idle -> Unit
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onEndCall,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFE53935),
                    contentColor = Color.White
                ),
                shape = CircleShape,
                modifier = Modifier
                    .height(56.dp)
                    .widthIn(min = 160.dp)
                    .testTag("sfu_end_call_btn")
            ) {
                Icon(Icons.Filled.CallEnd, contentDescription = "End Call")
                Spacer(Modifier.width(8.dp))
                Text("End Call", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun CallControlActionButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(if (active) FleearnMagenta else Color.White.copy(alpha = 0.18f))
                .testTag(testTag)
        ) {
            Icon(icon, contentDescription = label, tint = Color.White)
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiscoverGroupChatScreen(
    group: DiscoverGroup,
    me: UserProfile?,
    messages: List<DiscoverGroupMessage>,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onShowInfo: () -> Unit = {},
    onSendText: (String) -> Unit,
    onSendAttachment: (Uri, String) -> Unit,
    onSendVoiceNote: (File, Int) -> Unit,
    onStartAudioCall: () -> Unit,
    onStartVideoCall: () -> Unit,
    onNotice: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val ext = LocalFleearnColors.current
    val listState = rememberLazyListState()
    var draft by remember { mutableStateOf("") }
    var showAttachMenu by remember { mutableStateOf(false) }

    val hasPremium = me?.activePlan == PlanTier.PREMIUM && !me.planExpired
    val canPost = hasPremium && (group.allowMemberMessages || me?.role != UserRole.USER)

    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingFile by remember { mutableStateOf<File?>(null) }
    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    LaunchedEffect(group.id) {
        while (true) {
            onRefresh()
            delay(4000L)
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            delay(1000L)
            recordSeconds += 1
        }
    }

    fun stopPlayback() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        playingMessageId = null
    }

    DisposableEffect(Unit) {
        onDispose {
            stopPlayback()
            runCatching { recorder?.release() }
            recorder = null
        }
    }

    fun startPlayback(msgId: String, audioUrl: String) {
        if (playingMessageId == msgId) {
            stopPlayback()
            return
        }
        stopPlayback()
        runCatching {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(audioUrl)
                setOnPreparedListener {
                    playingMessageId = msgId
                    start()
                }
                setOnCompletionListener { stopPlayback() }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    onNotice("Unable to play voice note.")
                    true
                }
                prepareAsync()
            }
        }.onFailure {
            stopPlayback()
            onNotice("Unable to play voice note.")
        }
    }

    fun beginRecording() {
        val outFile = File(context.cacheDir, "grp_voice_${System.currentTimeMillis()}.m4a")
        runCatching {
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context)
            else @Suppress("DEPRECATION") MediaRecorder()
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(96000)
            mr.setAudioSamplingRate(44100)
            mr.setOutputFile(outFile.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            recordingFile = outFile
            recordSeconds = 0
            isRecording = true
        }.onFailure {
            runCatching { outFile.delete() }
            onNotice("Unable to start microphone recording.")
        }
    }

    fun stopRecording(send: Boolean) {
        val mr = recorder
        val file = recordingFile
        val elapsed = recordSeconds.coerceAtLeast(1)
        recorder = null
        recordingFile = null
        isRecording = false
        recordSeconds = 0
        runCatching { mr?.stop() }
        runCatching { mr?.release() }
        if (send && file != null && file.exists() && file.length() > 0L) {
            onSendVoiceNote(file, elapsed)
        } else {
            runCatching { file?.delete() }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopPlayback()
            runCatching { recorder?.stop(); recorder?.release() }
            recorder = null
            runCatching { recordingFile?.delete() }
            recordingFile = null
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) beginRecording() else onNotice("Microphone permission is required.")
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onSendAttachment(uri, "IMAGE")
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onSendAttachment(uri, "VIDEO")
    }
    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onSendAttachment(uri, "FILE")
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0),
                title = {
                    Column(modifier = Modifier.clickable { onShowInfo() }) {
                        Text(group.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "Group #${group.code5} • ${group.memberCount} members • Tap for info",
                            style = MaterialTheme.typography.labelSmall,
                            color = FleearnMagentaBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onShowInfo, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.Info, contentDescription = "Group Info")
                    }
                    IconButton(onClick = onStartAudioCall, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.Call, contentDescription = "Group Audio Call")
                    }
                    IconButton(onClick = onStartVideoCall, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.Videocam, contentDescription = "Group Video Call")
                    }
                }
            )
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .navigationBarsPadding()
                .imePadding()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isMine = msg.senderUid == me?.uid
                    val synthetic = E2EMessageEntity(
                        id = msg.id,
                        peerUid = group.id,
                        peerName = msg.senderName,
                        isOutgoing = isMine,
                        messageType = msg.messageType,
                        content = msg.content,
                        voiceDurationSec = msg.voiceDurationSec,
                        timestampMillis = 0L
                    )
                    val senderDisplay = if (isMine) {
                        me?.name?.ifBlank { "You" } ?: "You"
                    } else {
                        "${msg.senderName.ifBlank { msg.senderUid }} · ${msg.senderPlan}"
                    }
                    val senderPhoto = if (isMine) {
                        me?.profilePhotoUrl ?: msg.senderPhotoUrl
                    } else {
                        msg.senderPhotoUrl
                    }
                    ChatMessageBubble(
                        msg = synthetic,
                        senderName = senderDisplay,
                        senderPhotoUrl = senderPhoto,
                        isPlayingVoice = playingMessageId == msg.id,
                        onToggleVoice = { url -> startPlayback(msg.id, url) },
                        onOpenExternal = { url -> openExternalUrl(context, url, onNotice) }
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.glassBorder),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!canPost) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Only Admin/Moderators can post messages in this group.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (isRecording) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        IconButton(onClick = { stopRecording(send = false) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel", tint = MaterialTheme.colorScheme.error)
                        }
                        Text(
                            text = "Recording ${formatDurationSeconds(recordSeconds)}",
                            fontFamily = LocalFleearnFontFamily.current,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { stopRecording(send = true) },
                            modifier = Modifier.size(48.dp).clip(CircleShape).brandGradientBackground(true)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send Voice", tint = Color.White)
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Box {
                            IconButton(
                                onClick = { showAttachMenu = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Icon(Icons.Filled.AttachFile, contentDescription = "Attach", tint = FleearnMagentaBright)
                            }
                            DropdownMenu(expanded = showAttachMenu, onDismissRequest = { showAttachMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Photo") },
                                    leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null) },
                                    onClick = {
                                        showAttachMenu = false
                                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Video") },
                                    leadingIcon = { Icon(Icons.Filled.Videocam, contentDescription = null) },
                                    onClick = {
                                        showAttachMenu = false
                                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("File / Document") },
                                    leadingIcon = { Icon(Icons.Filled.InsertDriveFile, contentDescription = null) },
                                    onClick = {
                                        showAttachMenu = false
                                        docPicker.launch(arrayOf("*/*"))
                                    }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = { Text("Message group...") },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.weight(1f)
                        )

                        if (draft.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    onSendText(draft.trim())
                                    draft = ""
                                },
                                modifier = Modifier.size(48.dp).clip(CircleShape).brandGradientBackground(true)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White)
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                        beginRecording()
                                    } else {
                                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                modifier = Modifier.size(48.dp).clip(CircleShape).brandGradientBackground(true)
                            ) {
                                Icon(Icons.Filled.Mic, contentDescription = "Voice Note", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}
