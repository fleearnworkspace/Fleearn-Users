package com.example.core.rtc

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import com.example.core.audio.AudioPlayerManager
import com.example.data.remote.FleearnApiService
import com.example.data.remote.GroupCallSignalRequest
import com.example.data.remote.GroupRtcSignalRequest
import com.example.data.remote.P2pCallAnswerRequest
import com.example.data.remote.P2pCallInviteRequest
import com.example.data.remote.P2pCallSignalInfo
import com.example.data.remote.P2pIceCandidateRequest
import com.example.data.remote.SfuCallAnswerRequest
import com.example.data.remote.SfuCallSessionInfo
import com.example.data.remote.SfuRenegotiateRequest
import com.example.data.remote.SfuTracksRequest
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import org.webrtc.*
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface CallUiState {
    data object Idle : CallUiState
    data class Connecting(
        val peerUid: String,
        val peerName: String,
        val isVideo: Boolean,
        val isGroupCall: Boolean = false,
        val calleeCallerTuneUrl: String? = null
    ) : CallUiState

    data class Connected(
        val peerUid: String,
        val peerName: String,
        val isVideo: Boolean,
        val sessionId: String,
        val isMuted: Boolean = false,
        val isCameraEnabled: Boolean = true,
        val isSpeakerOn: Boolean = false,
        val isGroupCall: Boolean = false,
        val participantCount: Int = 2
    ) : CallUiState

    data class Error(val message: String) : CallUiState
}

/**
 * Dual-mode WebRTC manager:
 * - 1-to-1 private calls use Direct P2P WebRTC via Fleearn Worker D1 signaling (/api/v1/rtc/p2p/...)
 *   so 1-to-1 audio & video calls work cleanly without requiring SFU credentials.
 * - Group Audio/Video calls use Cloudflare Calls Serverless SFU (/api/v1/sfu/... + /api/v1/discover/groups/call/...).
 */
class CloudflareSfuManager(
    private val context: Context,
    private val apiService: FleearnApiService
) {
    private val rtcExceptionHandler = CoroutineExceptionHandler { _, t ->
        _callState.value = CallUiState.Error(t.localizedMessage ?: "Call session ended unexpectedly")
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + rtcExceptionHandler)
    private val _callState = MutableStateFlow<CallUiState>(CallUiState.Idle)
    val callState: StateFlow<CallUiState> = _callState.asStateFlow()

    val eglBase: EglBase by lazy { EglBase.create() }
    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var localAudioTrack: AudioTrack? = null
    private var localVideoTrack: VideoTrack? = null
    private var remoteVideoTrack: VideoTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null

    private var activeSessionId: String? = null
    private var activeCallId: String? = null
    private var activeSfuCallId: String? = null
    private var activeGroupId: String? = null
    private var activeCallJob: Job? = null

    private val groupPeerConnections = ConcurrentHashMap<String, PeerConnection>()
    private val groupRemoteVideoTracks = ConcurrentHashMap<String, VideoTrack>()
    private val pendingGroupRemoteIce = ConcurrentHashMap<String, MutableList<IceCandidate>>()
    private val seenGroupSignalIds = Collections.synchronizedSet(HashSet<String>())

    private var attachedLocalRenderer: SurfaceViewRenderer? = null
    private var attachedRemoteRenderer: SurfaceViewRenderer? = null

    private fun ensureFactory(): PeerConnectionFactory {
        factory?.let { return it }
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(context.applicationContext)
                .createInitializationOptions()
        )
        val created = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(eglBase.eglBaseContext))
            .createPeerConnectionFactory()
        factory = created
        return created
    }

    fun attachRenderers(
        localRenderer: SurfaceViewRenderer?,
        remoteRenderer: SurfaceViewRenderer?
    ) {
        attachedLocalRenderer = localRenderer
        attachedRemoteRenderer = remoteRenderer
        localRenderer?.let { renderer ->
            runCatching { localVideoTrack?.addSink(renderer) }
        }
        remoteRenderer?.let { renderer ->
            val track = remoteVideoTrack ?: groupRemoteVideoTracks.values.firstOrNull()
            if (track != null) {
                remoteVideoTrack = track
                runCatching { track.addSink(renderer) }
            }
        }
    }

    fun detachRenderers(
        localRenderer: SurfaceViewRenderer?,
        remoteRenderer: SurfaceViewRenderer?
    ) {
        if (localRenderer != null) {
            runCatching { localVideoTrack?.removeSink(localRenderer) }
            if (attachedLocalRenderer === localRenderer) attachedLocalRenderer = null
        }
        if (remoteRenderer != null) {
            runCatching { remoteVideoTrack?.removeSink(remoteRenderer) }
            if (attachedRemoteRenderer === remoteRenderer) attachedRemoteRenderer = null
        }
    }

    // -------------------------------------------------------------------------
    // 1-to-1 Direct P2P WebRTC Calls
    // -------------------------------------------------------------------------
    fun startCall(
        peerUid: String,
        peerName: String,
        isVideo: Boolean,
        localRenderer: SurfaceViewRenderer? = null,
        remoteRenderer: SurfaceViewRenderer? = null
    ) {
        cleanupMediaOnly()
        attachedLocalRenderer = localRenderer
        attachedRemoteRenderer = remoteRenderer
        _callState.value = CallUiState.Connecting(peerUid, peerName, isVideo, isGroupCall = false)

        activeCallJob = scope.launch {
            try {
                val pcf = ensureFactory()
                val pendingLocalIce = mutableListOf<IceCandidate>()
                var createdCallId: String? = null

                val pc = createP2pPeerConnection(pcf, isVideo) { cand ->
                    val cid = createdCallId
                    if (cid.isNullOrBlank()) {
                        synchronized(pendingLocalIce) { pendingLocalIce.add(cand) }
                    } else {
                        scope.launch {
                            runCatching {
                                apiService.sendP2pIceCandidate(
                                    P2pIceCandidateRequest(cid, cand.sdpMid ?: "0", cand.sdpMLineIndex, cand.sdp)
                                )
                            }
                        }
                    }
                }
                peerConnection = pc
                addLocalMediaTracks(pcf, pc, isVideo)

                val offer = createOfferSuspend(pc)
                setLocalDescriptionSuspend(pc, offer)

                val inviteResp = apiService.inviteP2pCall(
                    P2pCallInviteRequest(peerUid = peerUid, isVideo = isVideo, sdpOffer = offer.description)
                )
                val info = inviteResp.data?.takeIf { inviteResp.success }
                if (info == null) {
                    AudioPlayerManager.onCallConnected(false, context)
                    _callState.value = CallUiState.Error(inviteResp.message ?: "Unable to initiate call")
                    return@launch
                }
                createdCallId = info.callId
                activeCallId = info.callId
                if (!info.calleeCallerTuneUrl.isNullOrBlank()) {
                    _callState.value = CallUiState.Connecting(
                        peerUid = peerUid,
                        peerName = peerName,
                        isVideo = isVideo,
                        isGroupCall = false,
                        calleeCallerTuneUrl = info.calleeCallerTuneUrl
                    )
                    AudioPlayerManager.playCallerTune(context, info.calleeCallerTuneUrl)
                }

                val bufferedIce = synchronized(pendingLocalIce) {
                    pendingLocalIce.toList().also { pendingLocalIce.clear() }
                }
                bufferedIce.forEach { cand ->
                    runCatching {
                        apiService.sendP2pIceCandidate(
                            P2pIceCandidateRequest(info.callId, cand.sdpMid ?: "0", cand.sdpMLineIndex, cand.sdp)
                        )
                    }
                }

                var remoteAnswerApplied = false
                val seenRemoteIce = HashSet<String>()
                var pollCount = 0

                while (isActive && activeCallId == info.callId) {
                    delay(if (remoteAnswerApplied) 2200L else 1200L)
                    pollCount++
                    val statusResp = runCatching { apiService.getP2pCallStatus(info.callId) }.getOrNull()
                    val current = statusResp?.data ?: continue

                    if (current.status.equals("ENDED", ignoreCase = true)) {
                        AudioPlayerManager.onCallConnected(false, context)
                        _callState.value = if (remoteAnswerApplied) {
                            CallUiState.Idle
                        } else {
                            CallUiState.Error("$peerName declined or ended the call.")
                        }
                        cleanupMediaOnly()
                        activeCallId = null
                        return@launch
                    }

                    if (!remoteAnswerApplied &&
                        current.status.equals("ANSWERED", ignoreCase = true) &&
                        !current.sdpAnswer.isNullOrBlank()
                    ) {
                        AudioPlayerManager.onCallConnected(true, context)
                        setRemoteDescriptionSuspend(
                            pc,
                            SessionDescription(SessionDescription.Type.ANSWER, current.sdpAnswer)
                        )
                        remoteAnswerApplied = true
                        val defaultSpeaker = isVideo
                        applyAudioRouting(defaultSpeaker)
                        _callState.value = CallUiState.Connected(
                            peerUid = peerUid,
                            peerName = peerName,
                            isVideo = isVideo,
                            sessionId = info.callId,
                            isSpeakerOn = defaultSpeaker,
                            isGroupCall = false,
                            participantCount = 2
                        )
                    }

                    if (remoteAnswerApplied) {
                        current.calleeIceCandidates.forEach { ice ->
                            val key = "${ice.sdpMid}:${ice.sdpMLineIndex}:${ice.candidate}"
                            if (seenRemoteIce.add(key)) {
                                pc.addIceCandidate(IceCandidate(ice.sdpMid, ice.sdpMLineIndex, ice.candidate))
                            }
                        }
                    } else if (pollCount >= 40) {
                        AudioPlayerManager.onCallConnected(false, context)
                        runCatching { apiService.endP2pCall(info.callId) }
                        _callState.value = CallUiState.Error("$peerName did not answer.")
                        cleanupMediaOnly()
                        activeCallId = null
                        return@launch
                    }
                }
            } catch (t: Throwable) {
                AudioPlayerManager.onCallConnected(false, context)
                _callState.value = CallUiState.Error(t.message ?: "Unable to connect call")
            }
        }
    }

    fun answerIncomingP2pCall(
        callInfo: P2pCallSignalInfo,
        localRenderer: SurfaceViewRenderer? = null,
        remoteRenderer: SurfaceViewRenderer? = null
    ) {
        cleanupMediaOnly()
        attachedLocalRenderer = localRenderer
        attachedRemoteRenderer = remoteRenderer
        activeCallId = callInfo.callId
        _callState.value = CallUiState.Connecting(callInfo.callerUid, callInfo.callerName, callInfo.isVideo, isGroupCall = false)

        activeCallJob = scope.launch {
            try {
                val offerSdp = callInfo.sdpOffer
                if (offerSdp.isNullOrBlank()) {
                    _callState.value = CallUiState.Error("Missing caller WebRTC offer")
                    return@launch
                }
                val pcf = ensureFactory()
                val pendingLocalIce = mutableListOf<IceCandidate>()
                var answered = false

                val pc = createP2pPeerConnection(pcf, callInfo.isVideo) { cand ->
                    if (!answered) {
                        synchronized(pendingLocalIce) { pendingLocalIce.add(cand) }
                    } else {
                        scope.launch {
                            runCatching {
                                apiService.sendP2pIceCandidate(
                                    P2pIceCandidateRequest(callInfo.callId, cand.sdpMid ?: "0", cand.sdpMLineIndex, cand.sdp)
                                )
                            }
                        }
                    }
                }
                peerConnection = pc
                addLocalMediaTracks(pcf, pc, callInfo.isVideo)

                setRemoteDescriptionSuspend(pc, SessionDescription(SessionDescription.Type.OFFER, offerSdp))

                val seenRemoteIce = HashSet<String>()
                callInfo.callerIceCandidates.forEach { ice ->
                    val key = "${ice.sdpMid}:${ice.sdpMLineIndex}:${ice.candidate}"
                    if (seenRemoteIce.add(key)) {
                        pc.addIceCandidate(IceCandidate(ice.sdpMid, ice.sdpMLineIndex, ice.candidate))
                    }
                }

                val answer = createAnswerSuspend(pc)
                setLocalDescriptionSuspend(pc, answer)

                val ansResp = apiService.answerP2pCall(
                    P2pCallAnswerRequest(callId = callInfo.callId, sdpAnswer = answer.description)
                )
                if (!ansResp.success) {
                    _callState.value = CallUiState.Error(ansResp.message ?: "Failed to answer call")
                    return@launch
                }
                answered = true

                val bufferedIce = synchronized(pendingLocalIce) {
                    pendingLocalIce.toList().also { pendingLocalIce.clear() }
                }
                bufferedIce.forEach { cand ->
                    runCatching {
                        apiService.sendP2pIceCandidate(
                            P2pIceCandidateRequest(callInfo.callId, cand.sdpMid ?: "0", cand.sdpMLineIndex, cand.sdp)
                        )
                    }
                }

                val defaultSpeaker = callInfo.isVideo
                applyAudioRouting(defaultSpeaker)
                AudioPlayerManager.onCallConnected(true, context)
                _callState.value = CallUiState.Connected(
                    peerUid = callInfo.callerUid,
                    peerName = callInfo.callerName,
                    isVideo = callInfo.isVideo,
                    sessionId = callInfo.callId,
                    isSpeakerOn = defaultSpeaker,
                    isGroupCall = false,
                    participantCount = 2
                )

                while (isActive && activeCallId == callInfo.callId) {
                    delay(2000L)
                    val statusResp = runCatching { apiService.getP2pCallStatus(callInfo.callId) }.getOrNull()
                    val current = statusResp?.data ?: continue
                    if (current.status.equals("ENDED", ignoreCase = true)) {
                        AudioPlayerManager.onCallConnected(false, context)
                        cleanupMediaOnly()
                        activeCallId = null
                        _callState.value = CallUiState.Idle
                        return@launch
                    }
                    current.callerIceCandidates.forEach { ice ->
                        val key = "${ice.sdpMid}:${ice.sdpMLineIndex}:${ice.candidate}"
                        if (seenRemoteIce.add(key)) {
                            pc.addIceCandidate(IceCandidate(ice.sdpMid, ice.sdpMLineIndex, ice.candidate))
                        }
                    }
                }
            } catch (t: Throwable) {
                AudioPlayerManager.onCallConnected(false, context)
                _callState.value = CallUiState.Error(t.message ?: "Unable to answer call")
            }
        }
    }

    // Legacy 1-to-1 SFU fallback (kept if an SFU invite arrives)
    fun answerIncomingCall(
        callInfo: SfuCallSessionInfo,
        localRenderer: SurfaceViewRenderer? = null,
        remoteRenderer: SurfaceViewRenderer? = null
    ) {
        cleanupMediaOnly()
        attachedLocalRenderer = localRenderer
        attachedRemoteRenderer = remoteRenderer
        activeSfuCallId = callInfo.callId
        _callState.value = CallUiState.Connecting(callInfo.callerUid, callInfo.callerName, callInfo.isVideo)

        activeCallJob = scope.launch {
            try {
                val (pc, sessionId, trackName) = initializeSfuSessionAndPublishLocal(callInfo.isVideo)
                activeSessionId = sessionId

                val ansResp = apiService.answerSfuCall(
                    SfuCallAnswerRequest(
                        callId = callInfo.callId,
                        calleeSessionId = sessionId,
                        trackName = trackName
                    )
                )
                if (!ansResp.success) {
                    _callState.value = CallUiState.Error(ansResp.message ?: "Failed to answer call")
                    return@launch
                }

                pullRemoteTracks(
                    pc = pc,
                    sessionId = sessionId,
                    remotePublisherSessionId = callInfo.callerSessionId,
                    remoteTrackName = callInfo.callerTrackName,
                    isVideo = callInfo.isVideo
                )

                val defaultSpeaker = callInfo.isVideo
                applyAudioRouting(speakerOn = defaultSpeaker)
                _callState.value = CallUiState.Connected(
                    peerUid = callInfo.callerUid,
                    peerName = callInfo.callerName,
                    isVideo = callInfo.isVideo,
                    sessionId = sessionId,
                    isSpeakerOn = defaultSpeaker
                )
            } catch (t: Throwable) {
                _callState.value = CallUiState.Error(t.message ?: "Unable to answer SFU call")
            }
        }
    }

    // -------------------------------------------------------------------------
    // Group Audio/Video Calls via Direct Multi-Peer WebRTC Mesh (No SFU needed)
    // -------------------------------------------------------------------------
    fun startOrJoinGroupCall(
        groupId: String,
        groupName: String,
        myUid: String,
        isVideo: Boolean,
        localRenderer: SurfaceViewRenderer? = null,
        remoteRenderer: SurfaceViewRenderer? = null
    ) {
        cleanupMediaOnly()
        attachedLocalRenderer = localRenderer
        attachedRemoteRenderer = remoteRenderer
        activeGroupId = groupId
        _callState.value = CallUiState.Connecting(groupId, groupName, isVideo, isGroupCall = true)

        activeCallJob = scope.launch {
            try {
                val pcf = ensureFactory()
                prepareSharedLocalTracks(pcf, isVideo)

                val joinResp = apiService.joinGroupCall(
                    GroupCallSignalRequest(
                        groupId = groupId,
                        isVideo = isVideo,
                        sfuSessionId = "webrtc",
                        trackName = myUid
                    )
                )
                if (!joinResp.success) {
                    _callState.value = CallUiState.Error(joinResp.message ?: "Unable to join WebRTC group call")
                    return@launch
                }

                val defaultSpeaker = true
                applyAudioRouting(speakerOn = defaultSpeaker)
                val initialCount = joinResp.data?.participants?.size?.coerceAtLeast(1) ?: 1
                _callState.value = CallUiState.Connected(
                    peerUid = groupId,
                    peerName = groupName,
                    isVideo = isVideo,
                    sessionId = "webrtc_$groupId",
                    isSpeakerOn = defaultSpeaker,
                    isGroupCall = true,
                    participantCount = initialCount
                )

                var lastSignalTs = 0L

                suspend fun ensureGroupPeerAndOffer(peerUid: String, initiator: Boolean): PeerConnection {
                    groupPeerConnections[peerUid]?.let { return it }
                    val pc = createGroupMeshPeerConnection(pcf, groupId, peerUid, isVideo)
                    attachSharedTracksToPeer(pc)
                    groupPeerConnections[peerUid] = pc
                    if (initiator) {
                        val offer = createOfferSuspend(pc)
                        setLocalDescriptionSuspend(pc, offer)
                        apiService.sendGroupCallSignal(
                            GroupRtcSignalRequest(
                                groupId = groupId,
                                toUid = peerUid,
                                signalType = "OFFER",
                                payloadJson = offer.description
                            )
                        )
                    }
                    return pc
                }

                joinResp.data?.participants
                    .orEmpty()
                    .filter { it.uid != myUid && it.uid.isNotBlank() }
                    .forEach { p ->
                        if (myUid < p.uid) {
                            runCatching { ensureGroupPeerAndOffer(p.uid, initiator = true) }
                        }
                    }

                while (isActive && activeGroupId == groupId) {
                    delay(900L)
                    val roomResp = runCatching { apiService.pollGroupCallRoom(groupId, lastSignalTs) }.getOrNull()
                    val room = roomResp?.data ?: continue

                    // Handle incoming WebRTC mesh signals
                    room.signals.forEach { sig ->
                        if (sig.createdAt > lastSignalTs) lastSignalTs = sig.createdAt
                        if (!seenGroupSignalIds.add(sig.id)) return@forEach
                        val fromUid = sig.fromUid
                        if (fromUid.isBlank() || fromUid == myUid) return@forEach

                        when (sig.signalType.uppercase()) {
                            "OFFER" -> {
                                runCatching {
                                    groupPeerConnections.remove(fromUid)?.let { old ->
                                        runCatching { old.close(); old.dispose() }
                                    }
                                    val pc = ensureGroupPeerAndOffer(fromUid, initiator = false)
                                    setRemoteDescriptionSuspend(
                                        pc,
                                        SessionDescription(SessionDescription.Type.OFFER, sig.payloadJson)
                                    )
                                    pendingGroupRemoteIce.remove(fromUid)?.forEach { cand ->
                                        pc.addIceCandidate(cand)
                                    }
                                    val answer = createAnswerSuspend(pc)
                                    setLocalDescriptionSuspend(pc, answer)
                                    apiService.sendGroupCallSignal(
                                        GroupRtcSignalRequest(
                                            groupId = groupId,
                                            toUid = fromUid,
                                            signalType = "ANSWER",
                                            payloadJson = answer.description
                                        )
                                    )
                                }
                            }
                            "ANSWER" -> {
                                runCatching {
                                    val pc = groupPeerConnections[fromUid] ?: return@runCatching
                                    setRemoteDescriptionSuspend(
                                        pc,
                                        SessionDescription(SessionDescription.Type.ANSWER, sig.payloadJson)
                                    )
                                    pendingGroupRemoteIce.remove(fromUid)?.forEach { cand ->
                                        pc.addIceCandidate(cand)
                                    }
                                }
                            }
                            "ICE" -> {
                                runCatching {
                                    val json = JSONObject(sig.payloadJson)
                                    val cand = IceCandidate(
                                        json.optString("sdpMid", "0"),
                                        json.optInt("sdpMLineIndex", 0),
                                        json.optString("candidate", "")
                                    )
                                    val pc = groupPeerConnections[fromUid]
                                    if (pc != null && pc.remoteDescription != null) {
                                        pc.addIceCandidate(cand)
                                    } else {
                                        pendingGroupRemoteIce.getOrPut(fromUid) { Collections.synchronizedList(mutableListOf()) }
                                            .add(cand)
                                    }
                                }
                            }
                        }
                    }

                    // Initiate offers to newly joined peers where myUid < peerUid
                    val activePeerUids = room.participants.map { it.uid }.filter { it != myUid && it.isNotBlank() }.toSet()
                    activePeerUids.forEach { peerUid ->
                        if (!groupPeerConnections.containsKey(peerUid) && myUid < peerUid) {
                            runCatching { ensureGroupPeerAndOffer(peerUid, initiator = true) }
                        }
                    }

                    // Clean up departed peers
                    val departed = groupPeerConnections.keys.filter { it !in activePeerUids }
                    departed.forEach { goneUid ->
                        groupPeerConnections.remove(goneUid)?.let { old ->
                            runCatching { old.close(); old.dispose() }
                        }
                        val removedTrack = groupRemoteVideoTracks.remove(goneUid)
                        if (removedTrack != null && removedTrack == remoteVideoTrack) {
                            attachedRemoteRenderer?.let { r -> runCatching { removedTrack.removeSink(r) } }
                            val replacement = groupRemoteVideoTracks.values.firstOrNull()
                            remoteVideoTrack = replacement
                            if (replacement != null) {
                                attachedRemoteRenderer?.let { r -> runCatching { replacement.addSink(r) } }
                            }
                        }
                        pendingGroupRemoteIce.remove(goneUid)
                    }

                    val cur = _callState.value
                    if (cur is CallUiState.Connected && cur.isGroupCall) {
                        _callState.value = cur.copy(participantCount = room.participants.size.coerceAtLeast(1))
                    }
                }
            } catch (t: Throwable) {
                _callState.value = CallUiState.Error(t.message ?: "Unable to connect WebRTC group call")
            }
        }
    }

    private fun prepareSharedLocalTracks(
        pcf: PeerConnectionFactory,
        isVideo: Boolean
    ) {
        if (localAudioTrack == null) {
            val audioSource = pcf.createAudioSource(MediaConstraints())
            localAudioTrack = pcf.createAudioTrack("fleearn_audio", audioSource)
        }
        if (isVideo && localVideoTrack == null) {
            val capturer = createCameraCapturer()
            if (capturer != null) {
                videoCapturer = capturer
                val helper = SurfaceTextureHelper.create("CaptureThread", eglBase.eglBaseContext)
                surfaceTextureHelper = helper
                val videoSource = pcf.createVideoSource(capturer.isScreencast)
                capturer.initialize(helper, context, videoSource.capturerObserver)
                capturer.startCapture(720, 1280, 24)
                val vTrack = pcf.createVideoTrack("fleearn_video", videoSource)
                localVideoTrack = vTrack
                attachedLocalRenderer?.let { renderer ->
                    runCatching { vTrack.addSink(renderer) }
                }
            }
        }
    }

    private fun attachSharedTracksToPeer(pc: PeerConnection) {
        localAudioTrack?.let { audio -> pc.addTrack(audio, listOf("fleearn_stream")) }
        localVideoTrack?.let { video -> pc.addTrack(video, listOf("fleearn_stream")) }
    }

    private fun createGroupMeshPeerConnection(
        pcf: PeerConnectionFactory,
        groupId: String,
        peerUid: String,
        isVideo: Boolean
    ): PeerConnection {
        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer()
        )
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }
        return pcf.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate == null) return
                val payload = JSONObject().apply {
                    put("sdpMid", candidate.sdpMid ?: "0")
                    put("sdpMLineIndex", candidate.sdpMLineIndex)
                    put("candidate", candidate.sdp)
                }.toString()
                scope.launch {
                    runCatching {
                        apiService.sendGroupCallSignal(
                            GroupRtcSignalRequest(
                                groupId = groupId,
                                toUid = peerUid,
                                signalType = "ICE",
                                payloadJson = payload
                            )
                        )
                    }
                }
            }
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
            override fun onSignalingChange(state: PeerConnection.SignalingState?) = Unit
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) = Unit
            override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) = Unit
            override fun onAddStream(stream: MediaStream?) = Unit
            override fun onRemoveStream(stream: MediaStream?) = Unit
            override fun onDataChannel(channel: DataChannel?) = Unit
            override fun onRenegotiationNeeded() = Unit
            override fun onTrack(transceiver: RtpTransceiver?) {
                val track = transceiver?.receiver?.track()
                if (track is VideoTrack && isVideo) {
                    groupRemoteVideoTracks[peerUid] = track
                    if (remoteVideoTrack == null) {
                        remoteVideoTrack = track
                        attachedRemoteRenderer?.let { renderer ->
                            runCatching { track.addSink(renderer) }
                        }
                    }
                }
            }
        }) ?: throw IllegalStateException("Could not initialize group WebRTC peer connection")
    }

    private fun createP2pPeerConnection(
        pcf: PeerConnectionFactory,
        isVideo: Boolean,
        onLocalIceCandidate: (IceCandidate) -> Unit
    ): PeerConnection {
        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer()
        )
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }
        return pcf.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate != null) onLocalIceCandidate(candidate)
            }
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
            override fun onSignalingChange(state: PeerConnection.SignalingState?) = Unit
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) = Unit
            override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) = Unit
            override fun onAddStream(stream: MediaStream?) = Unit
            override fun onRemoveStream(stream: MediaStream?) = Unit
            override fun onDataChannel(channel: DataChannel?) = Unit
            override fun onRenegotiationNeeded() = Unit
            override fun onTrack(transceiver: RtpTransceiver?) {
                val track = transceiver?.receiver?.track()
                if (track is VideoTrack && isVideo) {
                    remoteVideoTrack = track
                    attachedRemoteRenderer?.let { renderer ->
                        runCatching { track.addSink(renderer) }
                    }
                }
            }
        }) ?: throw IllegalStateException("Could not initialize RTCPeerConnection")
    }

    private fun addLocalMediaTracks(
        pcf: PeerConnectionFactory,
        pc: PeerConnection,
        isVideo: Boolean
    ) {
        val audioSource = pcf.createAudioSource(MediaConstraints())
        val audioTrack = pcf.createAudioTrack("fleearn_audio", audioSource)
        localAudioTrack = audioTrack
        pc.addTrack(audioTrack, listOf("fleearn_stream"))

        if (isVideo) {
            val capturer = createCameraCapturer()
            if (capturer != null) {
                videoCapturer = capturer
                val helper = SurfaceTextureHelper.create("CaptureThread", eglBase.eglBaseContext)
                surfaceTextureHelper = helper
                val videoSource = pcf.createVideoSource(capturer.isScreencast)
                capturer.initialize(helper, context, videoSource.capturerObserver)
                capturer.startCapture(720, 1280, 24)
                val vTrack = pcf.createVideoTrack("fleearn_video", videoSource)
                localVideoTrack = vTrack
                attachedLocalRenderer?.let { renderer ->
                    runCatching { vTrack.addSink(renderer) }
                }
                pc.addTrack(vTrack, listOf("fleearn_stream"))
            }
        }
    }

    private suspend fun initializeSfuSessionAndPublishLocal(
        isVideo: Boolean
    ): Triple<PeerConnection, String, String> {
        val pcf = ensureFactory()
        val sessionResp = apiService.createSfuSession()
        val sessionId = sessionResp.data?.sessionId
            ?.takeIf { sessionResp.success && it.isNotBlank() }
            ?: throw IllegalStateException(sessionResp.message ?: "Unable to start SFU call session")

        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer()
        )
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }

        val pc = pcf.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onIceCandidate(candidate: IceCandidate?) = Unit
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
            override fun onSignalingChange(state: PeerConnection.SignalingState?) = Unit
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) = Unit
            override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) = Unit
            override fun onAddStream(stream: MediaStream?) = Unit
            override fun onRemoveStream(stream: MediaStream?) = Unit
            override fun onDataChannel(channel: DataChannel?) = Unit
            override fun onRenegotiationNeeded() = Unit
            override fun onTrack(transceiver: RtpTransceiver?) {
                val track = transceiver?.receiver?.track()
                if (track is VideoTrack) {
                    remoteVideoTrack = track
                    attachedRemoteRenderer?.let { renderer ->
                        runCatching { track.addSink(renderer) }
                    }
                }
            }
        }) ?: throw IllegalStateException("Could not initialize RTCPeerConnection")

        peerConnection = pc
        addLocalMediaTracks(pcf, pc, isVideo)

        val trackName = if (isVideo) "fleearn_av_${System.currentTimeMillis() % 10000}" else "fleearn_audio_${System.currentTimeMillis() % 10000}"
        val offer = createOfferSuspend(pc)
        setLocalDescriptionSuspend(pc, offer)

        val trackResponse = apiService.addSfuTracks(
            SfuTracksRequest(
                sessionId = sessionId,
                sdpOffer = offer.description,
                trackName = trackName
            )
        )
        val sfuData = trackResponse.data
            ?.takeIf { trackResponse.success }
            ?: throw IllegalStateException(trackResponse.message ?: "SFU track negotiation failed")

        val remoteType = if (sfuData.sessionDescriptionType.equals("offer", ignoreCase = true)) {
            SessionDescription.Type.OFFER
        } else {
            SessionDescription.Type.ANSWER
        }
        setRemoteDescriptionSuspend(pc, SessionDescription(remoteType, sfuData.sessionDescriptionSdp))

        if (sfuData.requiresImmediateRenegotiation && remoteType == SessionDescription.Type.OFFER) {
            val answer = createAnswerSuspend(pc)
            setLocalDescriptionSuspend(pc, answer)
            apiService.renegotiateSfu(SfuRenegotiateRequest(sessionId, answer.description))
        }

        return Triple(pc, sessionId, trackName)
    }

    private suspend fun pullRemoteTracks(
        pc: PeerConnection,
        sessionId: String,
        remotePublisherSessionId: String,
        remoteTrackName: String,
        isVideo: Boolean
    ) {
        runCatching {
            pc.addTransceiver(
                MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO,
                RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.RECV_ONLY)
            )
            if (isVideo) {
                pc.addTransceiver(
                    MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO,
                    RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.RECV_ONLY)
                )
            }
            val pullOffer = createOfferSuspend(pc)
            setLocalDescriptionSuspend(pc, pullOffer)

            val resp = apiService.addSfuTracks(
                SfuTracksRequest(
                    sessionId = sessionId,
                    sdpOffer = pullOffer.description,
                    trackName = remoteTrackName,
                    remotePublisherSessionId = remotePublisherSessionId,
                    remoteTrackName = remoteTrackName
                )
            )
            val sfuData = resp.data ?: return
            val remoteType = if (sfuData.sessionDescriptionType.equals("offer", ignoreCase = true)) {
                SessionDescription.Type.OFFER
            } else {
                SessionDescription.Type.ANSWER
            }
            setRemoteDescriptionSuspend(pc, SessionDescription(remoteType, sfuData.sessionDescriptionSdp))
            if (sfuData.requiresImmediateRenegotiation && remoteType == SessionDescription.Type.OFFER) {
                val answer = createAnswerSuspend(pc)
                setLocalDescriptionSuspend(pc, answer)
                apiService.renegotiateSfu(SfuRenegotiateRequest(sessionId, answer.description))
            }
        }
    }

    fun toggleMute() {
        val current = _callState.value as? CallUiState.Connected ?: return
        val nextMuted = !current.isMuted
        localAudioTrack?.setEnabled(!nextMuted)
        _callState.value = current.copy(isMuted = nextMuted)
    }

    fun toggleCamera() {
        val current = _callState.value as? CallUiState.Connected ?: return
        val nextEnabled = !current.isCameraEnabled
        localVideoTrack?.setEnabled(nextEnabled)
        _callState.value = current.copy(isCameraEnabled = nextEnabled)
    }

    fun toggleSpeaker() {
        val current = _callState.value as? CallUiState.Connected ?: return
        val nextSpeaker = !current.isSpeakerOn
        applyAudioRouting(nextSpeaker)
        _callState.value = current.copy(isSpeakerOn = nextSpeaker)
    }

    fun switchCamera() {
        runCatching { videoCapturer?.switchCamera(null) }
    }

    private fun applyAudioRouting(speakerOn: Boolean) {
        runCatching {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val targetType = if (speakerOn) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                } else {
                    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                }
                val device = audioManager.availableCommunicationDevices.firstOrNull { it.type == targetType }
                if (device != null) {
                    audioManager.setCommunicationDevice(device)
                } else {
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = speakerOn
                }
            } else {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = speakerOn
            }
        }
    }

    private fun resetAudioRouting() {
        runCatching {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = false
            }
            audioManager.mode = AudioManager.MODE_NORMAL
        }
    }

    fun endCall() {
        val endingP2pCallId = activeCallId
        val endingSfuCallId = activeSfuCallId
        val endingGroupId = activeGroupId
        activeCallId = null
        activeSfuCallId = null
        activeGroupId = null
        activeCallJob?.cancel()
        activeCallJob = null
        scope.launch {
            if (!endingP2pCallId.isNullOrBlank()) {
                runCatching { apiService.endP2pCall(endingP2pCallId) }
            }
            if (!endingSfuCallId.isNullOrBlank()) {
                runCatching { apiService.endSfuCall(endingSfuCallId) }
            }
            if (!endingGroupId.isNullOrBlank()) {
                runCatching { apiService.leaveGroupCall(endingGroupId) }
            }
        }
        AudioPlayerManager.onCallConnected(false, context)
        cleanupMediaOnly()
        _callState.value = CallUiState.Idle
    }

    private fun cleanupMediaOnly() {
        resetAudioRouting()
        try {
            videoCapturer?.stopCapture()
            videoCapturer?.dispose()
        } catch (_: Throwable) {
        }
        videoCapturer = null
        runCatching { surfaceTextureHelper?.dispose() }
        surfaceTextureHelper = null
        attachedLocalRenderer?.let { r -> runCatching { localVideoTrack?.removeSink(r) } }
        attachedRemoteRenderer?.let { r ->
            runCatching { remoteVideoTrack?.removeSink(r) }
            groupRemoteVideoTracks.values.forEach { t -> runCatching { t.removeSink(r) } }
        }
        groupRemoteVideoTracks.clear()
        pendingGroupRemoteIce.clear()
        seenGroupSignalIds.clear()
        groupPeerConnections.values.forEach { pc ->
            runCatching { pc.close(); pc.dispose() }
        }
        groupPeerConnections.clear()
        localVideoTrack?.dispose()
        localVideoTrack = null
        remoteVideoTrack = null
        localAudioTrack?.dispose()
        localAudioTrack = null
        peerConnection?.close()
        peerConnection?.dispose()
        peerConnection = null
        activeSessionId = null
    }

    private fun createCameraCapturer(): CameraVideoCapturer? {
        val enumerator = Camera2Enumerator(context)
        val front = enumerator.deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
        val chosen = front ?: enumerator.deviceNames.firstOrNull() ?: return null
        return enumerator.createCapturer(chosen, null)
    }

    private suspend fun createOfferSuspend(pc: PeerConnection): SessionDescription =
        suspendCancellableCoroutine { cont ->
            pc.createOffer(object : SdpObserver {
                override fun onCreateSuccess(sdp: SessionDescription) = cont.resume(sdp)
                override fun onCreateFailure(err: String?) = cont.resumeWithException(IllegalStateException(err))
                override fun onSetSuccess() = Unit
                override fun onSetFailure(err: String?) = Unit
            }, MediaConstraints())
        }

    private suspend fun createAnswerSuspend(pc: PeerConnection): SessionDescription =
        suspendCancellableCoroutine { cont ->
            pc.createAnswer(object : SdpObserver {
                override fun onCreateSuccess(sdp: SessionDescription) = cont.resume(sdp)
                override fun onCreateFailure(err: String?) = cont.resumeWithException(IllegalStateException(err))
                override fun onSetSuccess() = Unit
                override fun onSetFailure(err: String?) = Unit
            }, MediaConstraints())
        }

    private suspend fun setLocalDescriptionSuspend(pc: PeerConnection, sdp: SessionDescription) =
        suspendCancellableCoroutine<Unit> { cont ->
            pc.setLocalDescription(object : SdpObserver {
                override fun onSetSuccess() = cont.resume(Unit)
                override fun onSetFailure(err: String?) = cont.resumeWithException(IllegalStateException(err))
                override fun onCreateSuccess(p0: SessionDescription?) = Unit
                override fun onCreateFailure(p0: String?) = Unit
            }, sdp)
        }

    private suspend fun setRemoteDescriptionSuspend(pc: PeerConnection, sdp: SessionDescription) =
        suspendCancellableCoroutine<Unit> { cont ->
            pc.setRemoteDescription(object : SdpObserver {
                override fun onSetSuccess() = cont.resume(Unit)
                override fun onSetFailure(err: String?) = cont.resumeWithException(IllegalStateException(err))
                override fun onCreateSuccess(p0: SessionDescription?) = Unit
                override fun onCreateFailure(p0: String?) = Unit
            }, sdp)
        }
}
