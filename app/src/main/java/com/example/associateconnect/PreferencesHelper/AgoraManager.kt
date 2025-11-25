package com.example.associateconnect.PreferencesHelper

import android.content.Context
import android.util.Log
import android.view.SurfaceView
import android.widget.FrameLayout
import io.agora.rtc2.*
import io.agora.rtc2.IRtcEngineEventHandler.RtcStats
import io.agora.rtc2.video.VideoCanvas
import io.agora.rtc2.video.VideoEncoderConfiguration

class AgoraManager(
    private val context: Context,
    private val listener: AgoraEventListener


) {
    private var agoraEngine: RtcEngine? = null
    private var isJoined = false
    private var remoteVideoEnabled = true
    private var remoteUid: Int? = null
    interface AgoraEventListener {
        fun onUserJoined(uid: Int)
        fun onUserOffline(uid: Int, reason: Int)
        fun onJoinChannelSuccess(channel: String, uid: Int, elapsed: Int)
        fun onLeaveChannel(stats: RtcStats)
        fun onError(err: Int)
        fun onRemoteVideoStateChanged(uid: Int, state: Int, reason: Int, elapsed: Int)
    }

    fun initializeAgoraEngine(appId: String): Boolean {
        return try {
            Log.d("AgoraManager", "Initializing Agora engine with AppId: ${appId.take(10)}...")

            val config = RtcEngineConfig()
            config.mContext = context
            config.mAppId = appId
            config.mEventHandler = mRtcEventHandler

            agoraEngine = RtcEngine.create(config)
            setupVideoConfig()
            Log.d("AgoraManager", "Agora engine initialized successfully")
            true
        } catch (e: Exception) {
            Log.e("AgoraManager", "Failed to initialize Agora: ${e.message}")
            false
        }
    }

    // Add this method to track remote video state
    fun isRemoteVideoEnabled(): Boolean {
        return remoteVideoEnabled
    }

    fun getRemoteUid(): Int? {
        return remoteUid
    }

    private fun setupVideoConfig() {
        agoraEngine?.apply {
            // Enable video
            enableVideo()

            // Configure video encoder with better settings
            setVideoEncoderConfiguration(VideoEncoderConfiguration().apply {
                dimensions = VideoEncoderConfiguration.VD_640x360
//                frameRate = VideoEncoderConfiguration.FRAME_RATE.FRAME_RATE_FPS_15
                bitrate = VideoEncoderConfiguration.STANDARD_BITRATE
                orientationMode = VideoEncoderConfiguration.ORIENTATION_MODE.ORIENTATION_MODE_ADAPTIVE
            })

            // Enable audio with better configuration
            enableAudio()
            setAudioProfile(Constants.AUDIO_PROFILE_DEFAULT, Constants.AUDIO_SCENARIO_CHATROOM)

            // IMPORTANT: Set channel profile for communication
            setChannelProfile(Constants.CHANNEL_PROFILE_COMMUNICATION)

            // Enable speakerphone by default for better audio
            setEnableSpeakerphone(true)

            Log.d("AgoraManager", "Video and audio configuration completed")
        }
    }

    fun joinChannel(channelName: String = "ASSOCIATE"): Int {
        Log.d("AgoraManager", "Joining channel: $channelName")
        return agoraEngine?.joinChannel(null, channelName, "", 0) ?: -1
    }

    fun leaveChannel() {
        Log.d("AgoraManager", "Leaving channel")
        agoraEngine?.leaveChannel()
        isJoined = false
    }

    fun setupLocalVideo(container: FrameLayout): SurfaceView {
        val surfaceView = SurfaceView(context)
        surfaceView.setZOrderMediaOverlay(true)
        container.addView(surfaceView)

        // FIX: Use FIT mode instead of HIDDEN for better video display
        val canvas = VideoCanvas(surfaceView, Constants.RENDER_MODE_FIT, 0)
        agoraEngine?.setupLocalVideo(canvas)

        // IMPORTANT: Start local preview to see your own video
        agoraEngine?.startPreview()

        return surfaceView
    }

    fun setupRemoteVideo(container: FrameLayout, uid: Int): SurfaceView {
        val surfaceView = SurfaceView(context)
        container.addView(surfaceView)

        // FIX: Use FIT mode instead of HIDDEN for better video display
        val canvas = VideoCanvas(surfaceView, Constants.RENDER_MODE_FIT, uid)
        agoraEngine?.setupRemoteVideo(canvas)

        return surfaceView
    }

    fun muteLocalAudio(mute: Boolean): Int {
        Log.d("AgoraManager", "Mute local audio: $mute")
        return agoraEngine?.muteLocalAudioStream(mute) ?: -1
    }

    fun enableLocalVideo(enable: Boolean): Int {
        Log.d("AgoraManager", "Enable local video: $enable")
        return agoraEngine?.enableLocalVideo(enable) ?: -1
    }

    fun switchCamera(): Int {
        Log.d("AgoraManager", "Switching camera")
        return agoraEngine?.switchCamera() ?: -1
    }

    // NEW: Start/stop local preview
    fun startPreview(): Int {
        Log.d("AgoraManager", "Starting local preview")
        return agoraEngine?.startPreview() ?: -1
    }

    fun stopPreview(): Int {
        Log.d("AgoraManager", "Stopping local preview")
        return agoraEngine?.stopPreview() ?: -1
    }

    // NEW: Audio management methods
    fun setEnableSpeakerphone(enable: Boolean): Int {
        Log.d("AgoraManager", "Set speakerphone: $enable")
        return agoraEngine?.setEnableSpeakerphone(enable) ?: -1
    }

    // NEW: Get connection state
    fun getConnectionState(): Int {
        return agoraEngine?.connectionState ?: Constants.CONNECTION_STATE_DISCONNECTED
    }

    fun destroy() {
        Log.d("AgoraManager", "Destroying Agora engine")
        try {
            agoraEngine?.stopPreview()
            agoraEngine?.leaveChannel()
            RtcEngine.destroy()
            agoraEngine = null
        } catch (e: Exception) {
            Log.e("AgoraManager", "Error destroying Agora: ${e.message}")
        }
    }

    private val mRtcEventHandler = object : IRtcEngineEventHandler() {
        override fun onJoinChannelSuccess(channel: String, uid: Int, elapsed: Int) {
            Log.d("AgoraManager", "Join channel success: $channel, UID: $uid, elapsed: $elapsed ms")
            isJoined = true
            listener.onJoinChannelSuccess(channel, uid, elapsed)
        }

        override fun onUserJoined(uid: Int, elapsed: Int) {
            Log.d("AgoraManager", "User joined: $uid, elapsed: $elapsed ms")
            listener.onUserJoined(uid)
        }

        override fun onUserOffline(uid: Int, reason: Int) {
            Log.d("AgoraManager", "User offline: $uid, reason: $reason")
            listener.onUserOffline(uid, reason)
        }

        override fun onLeaveChannel(stats: RtcStats) {
            Log.d("AgoraManager", "Left channel: duration=${stats.totalDuration}ms")
            isJoined = false
            listener.onLeaveChannel(stats)
        }

        override fun onError(err: Int) {
            Log.e("AgoraManager", "Agora error: $err")
            listener.onError(err)
        }

        override fun onRemoteVideoStateChanged(uid: Int, state: Int, reason: Int, elapsed: Int) {
            Log.d("AgoraManager", "Remote video state - UID: $uid, State: $state, Reason: $reason")
            listener.onRemoteVideoStateChanged(uid, state, reason, elapsed)
        }

        // NEW: Audio state callbacks for better debugging
        override fun onRemoteAudioStateChanged(uid: Int, state: Int, reason: Int, elapsed: Int) {
            when (state) {
                Constants.REMOTE_AUDIO_STATE_STARTING -> {
                    Log.d("AgoraManager", "Remote audio starting - UID: $uid")
                }
                Constants.REMOTE_AUDIO_STATE_DECODING -> {
                    Log.d("AgoraManager", "Remote audio active - UID: $uid")
                }
                Constants.REMOTE_AUDIO_STATE_STOPPED -> {
                    Log.d("AgoraManager", "Remote audio stopped - UID: $uid")
                }
            }
        }

        override fun onLocalAudioStateChanged(state: Int, error: Int) {
            when (state) {
                Constants.LOCAL_AUDIO_STREAM_STATE_RECORDING -> {
                    Log.d("AgoraManager", "Local audio recording started")
                }
                Constants.LOCAL_AUDIO_STREAM_STATE_FAILED -> {
                    Log.e("AgoraManager", "Local audio failed: $error")
                }
            }
        }
    }
}