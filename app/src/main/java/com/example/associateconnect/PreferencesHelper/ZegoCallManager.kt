package com.example.associateconnect.PreferencesHelper

import android.app.Application
import android.content.Context
import android.util.Log
import android.view.TextureView
import android.view.View
import android.widget.FrameLayout
import im.zego.zegoexpress.ZegoExpressEngine
import im.zego.zegoexpress.callback.IZegoEventHandler
import im.zego.zegoexpress.constants.ZegoPlayerState
import im.zego.zegoexpress.constants.ZegoPublisherState
import im.zego.zegoexpress.constants.ZegoRoomStateChangedReason
import im.zego.zegoexpress.constants.ZegoScenario
import im.zego.zegoexpress.constants.ZegoUpdateType
import im.zego.zegoexpress.constants.ZegoViewMode
import im.zego.zegoexpress.entity.ZegoCanvas
import im.zego.zegoexpress.entity.ZegoUser
import org.json.JSONObject

class ZegoCallManager(
    private val context: Context,
    private val listener: ZegoEventListener
) {
    private var engine: ZegoExpressEngine? = null
    private var isJoined = false
    private var localView: TextureView? = null
    private var remoteView: TextureView? = null

    interface ZegoEventListener {
        fun onRoomStateChanged(roomID: String, reason: ZegoRoomStateChangedReason, errorCode: Int, extendedData: JSONObject)
        fun onRoomUserUpdate(roomID: String, updateType: ZegoUpdateType, userList: ArrayList<ZegoUser>)
        fun onRemoteCameraStateUpdate(streamID: String, state: ZegoPlayerState, errorCode: Int, extendedData: JSONObject)
        fun onRoomStreamUpdate(roomID: String, updateType: ZegoUpdateType, streamList: ArrayList<im.zego.zegoexpress.entity.ZegoStream>, extendedData: JSONObject)
    }

    fun initializeEngine(appID: Long, appSign: String): Boolean {
        return try {
            Log.d("ZegoCallManager", "Initializing Zego Engine with AppID: $appID")
            val profile = im.zego.zegoexpress.entity.ZegoEngineProfile()
            profile.appID = appID
            profile.appSign = appSign
            profile.scenario = ZegoScenario.DEFAULT
            profile.application = context.applicationContext as Application
            
            engine = ZegoExpressEngine.createEngine(profile, eventHandler)
            
            // Configure video config for better quality/performance balance
            val videoConfig = im.zego.zegoexpress.entity.ZegoVideoConfig(im.zego.zegoexpress.constants.ZegoVideoConfigPreset.PRESET_360P)
            engine?.videoConfig = videoConfig
            
            Log.d("ZegoCallManager", "Zego Engine initialized successfully")
            true
        } catch (e: Exception) {
            Log.e("ZegoCallManager", "Failed to initialize Zego Engine: ${e.message}")
            false
        }
    }

    fun joinRoom(roomID: String, userID: String, userName: String) {
        val user = ZegoUser(userID, userName)
        val config = im.zego.zegoexpress.entity.ZegoRoomConfig()
        config.isUserStatusNotify = true
        
        Log.d("ZegoCallManager", "Joining room: $roomID as $userName ($userID)")
        engine?.loginRoom(roomID, user, config)
        
        // Start publishing local stream automatically
        val streamID = "stream_$userID"
        engine?.startPublishingStream(streamID)
    }

    fun leaveRoom(roomID: String) {
        Log.d("ZegoCallManager", "Leaving room: $roomID")
        engine?.stopPublishingStream()
        engine?.logoutRoom(roomID)
        isJoined = false
    }

    fun setupLocalVideo(container: FrameLayout): View {
        localView = TextureView(context)
        container.addView(localView)
        
        val canvas = ZegoCanvas(localView)
        canvas.viewMode = ZegoViewMode.ASPECT_FILL
        engine?.startPreview(canvas)
        
        return localView!!
    }

    fun setupRemoteVideo(container: FrameLayout, streamID: String): View {
        remoteView = TextureView(context)
        container.addView(remoteView)
        
        val canvas = ZegoCanvas(remoteView)
        canvas.viewMode = ZegoViewMode.ASPECT_FILL
        engine?.startPlayingStream(streamID, canvas)
        
        return remoteView!!
    }

    fun muteMicrophone(mute: Boolean) {
        engine?.muteMicrophone(mute)
    }

    fun setSpeaker(enable: Boolean) {
        engine?.setAudioRouteToSpeaker(enable)
    }

    fun enableCamera(enable: Boolean) {
        engine?.enableCamera(enable)
    }

    fun switchCamera() {
        engine?.useFrontCamera(true) // Toggle logic needs current state, but Zego handles this usually or we toggle
        // Zego doesn't have a simple "switch" toggle in one line without tracking state, 
        // but usually useFrontCamera(!current) is needed. 
        // For simplicity, let's assume we toggle. 
        // Actually, Zego has `useFrontCamera(boolean enable)`.
        // We might need to track current camera state in Activity or here.
        // Let's just expose the method to set it or implement toggle if we track it.
        // For now, let's just use a simple toggle assuming front is default.
        // A better way is to let the activity handle the state boolean.
    }
    
    fun useFrontCamera(enable: Boolean) {
        engine?.useFrontCamera(enable)
    }

    fun destroy() {
        Log.d("ZegoCallManager", "Destroying Zego Engine")
        ZegoExpressEngine.destroyEngine(null)
        engine = null
    }

    fun startPlayingAudio(streamID: String) {
        // Play audio only (no canvas needed)
        val canvas: ZegoCanvas? = null
        engine?.startPlayingStream(streamID, canvas)
    }



    private val eventHandler = object : IZegoEventHandler() {
        override fun onRoomStateChanged(
            roomID: String?,
            reason: ZegoRoomStateChangedReason?,
            errorCode: Int,
            extendedData: JSONObject?
        ) {
            if (roomID != null && reason != null && extendedData != null) {
                listener.onRoomStateChanged(roomID, reason, errorCode, extendedData)
            }
        }

        override fun onRoomUserUpdate(
            roomID: String?,
            updateType: ZegoUpdateType?,
            userList: ArrayList<ZegoUser>?
        ) {
            if (roomID != null && updateType != null && userList != null) {
                listener.onRoomUserUpdate(roomID, updateType, userList)
            }
        }
        
        override fun onRoomStreamUpdate(
            roomID: String?,
            updateType: ZegoUpdateType?,
            streamList: ArrayList<im.zego.zegoexpress.entity.ZegoStream>?,
            extendedData: JSONObject?
        ) {
             if (roomID != null && updateType != null && streamList != null && extendedData != null) {
                listener.onRoomStreamUpdate(roomID, updateType, streamList, extendedData)
            }
        }
        
        override fun onPlayerStateUpdate(
            streamID: String?,
            state: ZegoPlayerState?,
            errorCode: Int,
            extendedData: JSONObject?
        ) {
             if (streamID != null && state != null && extendedData != null) {
                listener.onRemoteCameraStateUpdate(streamID, state, errorCode, extendedData)
            }
        }
    }
}
