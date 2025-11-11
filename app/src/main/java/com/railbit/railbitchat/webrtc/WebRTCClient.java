package com.railbit.railbitchat.webrtc;

//import android.content.Context;
//import android.util.Log;
//import org.webrtc.*;
//import java.util.ArrayList;
//import java.util.List;
//
//public class WebRTCClient {
//    private EglBase eglBase;
//
//    private static final String TAG = "WebRTCClient";
//    private static WebRTCClient instance;
//
//    private PeerConnectionFactory peerConnectionFactory;
//    private PeerConnection peerConnection;
//    private VideoCapturer videoCapturer;
//    private VideoTrack localVideoTrack;
//    private AudioTrack localAudioTrack;
//    private SurfaceViewRenderer localVideoView;
//    private SurfaceViewRenderer remoteVideoView;
//
//    private WebRTCListener listener;
//
//    public interface WebRTCListener {
//        void onIceCandidate(IceCandidate candidate);
//        void onConnectionStateChange(PeerConnection.PeerConnectionState state);
//    }
//
//    private WebRTCClient() {}
//
//    public static synchronized WebRTCClient getInstance() {
//        if (instance == null) {
//            instance = new WebRTCClient();
//        }
//        return instance;
//    }
//
//    public void initialize(Context context, WebRTCListener listener) {
//        this.listener = listener;
//
//        // Initialize PeerConnectionFactory
//        PeerConnectionFactory.InitializationOptions initOptions =
//                PeerConnectionFactory.InitializationOptions.builder(context)
//                        .setEnableInternalTracer(true)
//                        .createInitializationOptions();
//
//        PeerConnectionFactory.initialize(initOptions);
//
//        PeerConnectionFactory.Options options = new PeerConnectionFactory.Options();
//
//        peerConnectionFactory = PeerConnectionFactory.builder()
//                .setOptions(options)
//                .createPeerConnectionFactory();
//        eglBase = EglBase.create();
//
//    }
//
//    public void initializeSurfaceViews(SurfaceViewRenderer localView, SurfaceViewRenderer remoteView) {
//        this.localVideoView = localView;
//        this.remoteVideoView = remoteView;
//
//        localVideoView.init(eglBase.getEglBaseContext(), null);
//        remoteVideoView.init(eglBase.getEglBaseContext(), null);
//
//        localVideoView.setMirror(true);
//        remoteVideoView.setMirror(false);
//    }
//
//    public void startLocalVideoCapture(Context context, boolean isFrontCamera) {
//        // Create video capturer
//        videoCapturer = createVideoCapturer(context, isFrontCamera);
//
//        if (videoCapturer == null) {
//            Log.e(TAG, "Failed to create video capturer");
//            return;
//        }
//
//        // Create video source
//        VideoSource videoSource = peerConnectionFactory.createVideoSource(videoCapturer.isScreencast());
//        videoCapturer.initialize(
//                SurfaceTextureHelper.create("CaptureThread", eglBase.getEglBaseContext()),
//                context,
//                videoSource.getCapturerObserver()
//        );
//
//        videoCapturer.startCapture(1280, 720, 30);
//
//        // Create video track
//        localVideoTrack = peerConnectionFactory.createVideoTrack("local_video", videoSource);
//        localVideoTrack.setEnabled(true);
//        localVideoTrack.addSink(localVideoView);
//
//        // Create audio source and track
//        AudioSource audioSource = peerConnectionFactory.createAudioSource(new MediaConstraints());
//        localAudioTrack = peerConnectionFactory.createAudioTrack("local_audio", audioSource);
//        localAudioTrack.setEnabled(true);
//    }
//
//    private VideoCapturer createVideoCapturer(Context context, boolean isFrontCamera) {
//        Camera2Enumerator enumerator = new Camera2Enumerator(context);
//
//        String[] deviceNames = enumerator.getDeviceNames();
//        for (String deviceName : deviceNames) {
//            if (isFrontCamera && enumerator.isFrontFacing(deviceName)) {
//                return enumerator.createCapturer(deviceName, null);
//            } else if (!isFrontCamera && enumerator.isBackFacing(deviceName)) {
//                return enumerator.createCapturer(deviceName, null);
//            }
//        }
//
//        return null;
//    }
//
//    public void createPeerConnection(List<PeerConnection.IceServer> iceServers) {
//        PeerConnection.RTCConfiguration rtcConfig = new PeerConnection.RTCConfiguration(iceServers);
//        rtcConfig.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;
//
//        peerConnection = peerConnectionFactory.createPeerConnection(rtcConfig, new PeerConnectionObserver());
//
//        // Add local tracks to peer connection
//        if (localVideoTrack != null) {
//            peerConnection.addTrack(localVideoTrack, List.of("stream_id"));
//        }
//        if (localAudioTrack != null) {
//            peerConnection.addTrack(localAudioTrack, List.of("stream_id"));
//        }
//    }
//
//    public void createOffer(final SdpObserver observer) {
//        MediaConstraints constraints = new MediaConstraints();
//        constraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"));
//        constraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"));
//
//        peerConnection.createOffer(observer, constraints);
//    }
//
//    public void createAnswer(final SdpObserver observer) {
//        MediaConstraints constraints = new MediaConstraints();
//        constraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"));
//        constraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"));
//
//        peerConnection.createAnswer(observer, constraints);
//    }
//
//    public void setLocalDescription(SessionDescription sdp) {
//        peerConnection.setLocalDescription(new SimpleSdpObserver(), sdp);
//    }
//
//    public void setRemoteDescription(SessionDescription sdp) {
//        peerConnection.setRemoteDescription(new SimpleSdpObserver(), sdp);
//    }
//
//    public void addIceCandidate(IceCandidate candidate) {
//        if (peerConnection != null) {
//            peerConnection.addIceCandidate(candidate);
//        }
//    }
//
//    public void toggleAudio(boolean enable) {
//        if (localAudioTrack != null) {
//            localAudioTrack.setEnabled(enable);
//        }
//    }
//
//    public void toggleVideo(boolean enable) {
//        if (localVideoTrack != null) {
//            localVideoTrack.setEnabled(enable);
//        }
//    }
//
//    public void switchCamera() {
//        if (videoCapturer instanceof CameraVideoCapturer) {
//            ((CameraVideoCapturer) videoCapturer).switchCamera(null);
//        }
//    }
//
//    public void close() {
//        if (videoCapturer != null) {
//            try {
//                videoCapturer.stopCapture();
//            } catch (InterruptedException e) {
//                e.printStackTrace();
//            }
//            videoCapturer.dispose();
//            videoCapturer = null;
//        }
//
//        if (localVideoTrack != null) {
//            localVideoTrack.dispose();
//            localVideoTrack = null;
//        }
//
//        if (localAudioTrack != null) {
//            localAudioTrack.dispose();
//            localAudioTrack = null;
//        }
//
//        if (peerConnection != null) {
//            peerConnection.close();
//            peerConnection = null;
//        }
//
//        if (localVideoView != null) {
//            localVideoView.release();
//        }
//
//        if (remoteVideoView != null) {
//            remoteVideoView.release();
//        }
//    }
//
//    // PeerConnection Observer
//    private class PeerConnectionObserver implements PeerConnection.Observer {
//
//        @Override
//        public void onSignalingChange(PeerConnection.SignalingState signalingState) {
//            Log.d(TAG, "onSignalingChange: " + signalingState);
//        }
//
//        @Override
//        public void onIceConnectionChange(PeerConnection.IceConnectionState iceConnectionState) {
//            Log.d(TAG, "onIceConnectionChange: " + iceConnectionState);
//        }
//
//        @Override
//        public void onIceConnectionReceivingChange(boolean b) {
//            Log.d(TAG, "onIceConnectionReceivingChange: " + b);
//        }
//
//        @Override
//        public void onIceGatheringChange(PeerConnection.IceGatheringState iceGatheringState) {
//            Log.d(TAG, "onIceGatheringChange: " + iceGatheringState);
//        }
//
//        @Override
//        public void onIceCandidate(IceCandidate iceCandidate) {
//            Log.d(TAG, "onIceCandidate: " + iceCandidate);
//            if (listener != null) {
//                listener.onIceCandidate(iceCandidate);
//            }
//        }
//
//        @Override
//        public void onIceCandidatesRemoved(IceCandidate[] iceCandidates) {
//            Log.d(TAG, "onIceCandidatesRemoved");
//        }
//
//        @Override
//        public void onAddStream(MediaStream mediaStream) {
//            Log.d(TAG, "onAddStream");
//        }
//
//        @Override
//        public void onRemoveStream(MediaStream mediaStream) {
//            Log.d(TAG, "onRemoveStream");
//        }
//
//        @Override
//        public void onDataChannel(DataChannel dataChannel) {
//            Log.d(TAG, "onDataChannel");
//        }
//
//        @Override
//        public void onRenegotiationNeeded() {
//            Log.d(TAG, "onRenegotiationNeeded");
//        }
//
//        @Override
//        public void onAddTrack(RtpReceiver rtpReceiver, MediaStream[] mediaStreams) {
//            Log.d(TAG, "onAddTrack");
//            MediaStreamTrack track = rtpReceiver.track();
//            if (track instanceof VideoTrack) {
//                VideoTrack remoteVideoTrack = (VideoTrack) track;
//                remoteVideoTrack.setEnabled(true);
//                remoteVideoTrack.addSink(remoteVideoView);
//            }
//        }
//
//        @Override
//        public void onConnectionChange(PeerConnection.PeerConnectionState newState) {
//            Log.d(TAG, "onConnectionChange: " + newState);
//            if (listener != null) {
//                listener.onConnectionStateChange(newState);
//            }
//        }
//    }
//
//    // Simple SDP Observer
//    private static class SimpleSdpObserver implements SdpObserver {
//        @Override
//        public void onCreateSuccess(SessionDescription sessionDescription) {
//            Log.d(TAG, "SDP onCreateSuccess");
//        }
//
//        @Override
//        public void onSetSuccess() {
//            Log.d(TAG, "SDP onSetSuccess");
//        }
//
//        @Override
//        public void onCreateFailure(String s) {
//            Log.e(TAG, "SDP onCreateFailure: " + s);
//        }
//
//        @Override
//        public void onSetFailure(String s) {
//            Log.e(TAG, "SDP onSetFailure: " + s);
//        }
//    }
//}

import android.content.Context;
import android.util.Log;

import com.google.gson.Gson;

import org.webrtc.*;

import java.util.ArrayList;
import java.util.List;

public class WebRTCClient {

    private static final String TAG = "WebRTCClient";

    private PeerConnectionFactory peerConnectionFactory;
    private PeerConnection peerConnection;
    private VideoTrack localVideoTrack;
    private AudioTrack localAudioTrack;
    private VideoCapturer videoCapturer;

    private EglBase rootEglBase;
    private Context context;
    private Gson gson;

    // Callbacks
    private WebRTCCallbacks callbacks;

    // Google's public STUN servers
    private static final String STUN_SERVER = "stun:stun.l.google.com:19302";

    private VideoSource videoSource; // ✅ Keep reference
    private AudioSource audioSource;

    private boolean isDisposed = false;

    public interface WebRTCCallbacks {
        void onIceCandidate(IceCandidate iceCandidate);
        void onAddStream(MediaStream mediaStream);
        void onRemoveStream(MediaStream mediaStream);
        void onConnectionChange(PeerConnection.PeerConnectionState state);
    }

    public WebRTCClient(Context context, WebRTCCallbacks callbacks) {
        this.context = context;
        this.callbacks = callbacks;
        this.gson = new Gson();
        this.rootEglBase = EglBase.create();

        initializePeerConnectionFactory();
    }

    private void initializePeerConnectionFactory() {
        PeerConnectionFactory.InitializationOptions initOptions =
                PeerConnectionFactory.InitializationOptions.builder(context)
                        .setEnableInternalTracer(true)
                        .createInitializationOptions();

        PeerConnectionFactory.initialize(initOptions);

        PeerConnectionFactory.Options options = new PeerConnectionFactory.Options();

        peerConnectionFactory = PeerConnectionFactory.builder()
                .setOptions(options)
                .setVideoDecoderFactory(new DefaultVideoDecoderFactory(rootEglBase.getEglBaseContext()))
                .setVideoEncoderFactory(new DefaultVideoEncoderFactory(
                        rootEglBase.getEglBaseContext(), true, true))
                .createPeerConnectionFactory();
    }

    public void createPeerConnection() {
        List<PeerConnection.IceServer> iceServers = new ArrayList<>();
        iceServers.add(PeerConnection.IceServer.builder(STUN_SERVER).createIceServer());

        PeerConnection.RTCConfiguration rtcConfig = new PeerConnection.RTCConfiguration(iceServers);
        rtcConfig.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;
        rtcConfig.continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY;

        peerConnection = peerConnectionFactory.createPeerConnection(rtcConfig, new PeerConnectionObserver());
    }

    public void startLocalVideoCapture(SurfaceViewRenderer localView, boolean isVideoCall) {
        localView.init(rootEglBase.getEglBaseContext(), null);
        localView.setMirror(true);
        localView.setEnableHardwareScaler(true);

        if (isVideoCall) {
            videoCapturer = createCameraCapturer(true);
            VideoSource videoSource = peerConnectionFactory.createVideoSource(videoCapturer.isScreencast());
            videoCapturer.initialize(SurfaceTextureHelper.create("CaptureThread", rootEglBase.getEglBaseContext()),
                    context, videoSource.getCapturerObserver());
            videoCapturer.startCapture(720, 1280, 30);

            localVideoTrack = peerConnectionFactory.createVideoTrack("local_video", videoSource);
            localVideoTrack.addSink(localView);

            if (peerConnection != null) {
                peerConnection.addTrack(localVideoTrack, List.of("stream"));
            }
        }

        // Audio track
        AudioSource audioSource = peerConnectionFactory.createAudioSource(new MediaConstraints());
        localAudioTrack = peerConnectionFactory.createAudioTrack("local_audio", audioSource);

        if (peerConnection != null) {
            peerConnection.addTrack(localAudioTrack, List.of("stream"));
        }
    }

    private VideoCapturer createCameraCapturer(boolean isFrontFacing) {
        Camera2Enumerator enumerator = new Camera2Enumerator(context);

        String[] deviceNames = enumerator.getDeviceNames();
        for (String deviceName : deviceNames) {
            if (isFrontFacing && enumerator.isFrontFacing(deviceName)) {
                return enumerator.createCapturer(deviceName, null);
            } else if (!isFrontFacing && enumerator.isBackFacing(deviceName)) {
                return enumerator.createCapturer(deviceName, null);
            }
        }
        return null;
    }

    public void createOffer(final OfferAnswerCallback callback) {
        MediaConstraints constraints = new MediaConstraints();
        constraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"));
        constraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"));

        peerConnection.createOffer(new SdpObserver() {
            @Override
            public void onCreateSuccess(SessionDescription sessionDescription) {
                peerConnection.setLocalDescription(new SdpObserver() {
                    @Override
                    public void onCreateSuccess(SessionDescription sd) {}

                    @Override
                    public void onSetSuccess() {
                        callback.onSuccess(sessionDescription);
                    }

                    @Override
                    public void onCreateFailure(String s) {}

                    @Override
                    public void onSetFailure(String s) {
                        Log.e(TAG, "Set local description failed: " + s);
                    }
                }, sessionDescription);
            }

            @Override
            public void onSetSuccess() {}

            @Override
            public void onCreateFailure(String s) {
                Log.e(TAG, "Create offer failed: " + s);
                callback.onFailure(s);
            }

            @Override
            public void onSetFailure(String s) {}
        }, constraints);
    }

    public void createAnswer(final OfferAnswerCallback callback) {
        MediaConstraints constraints = new MediaConstraints();
        constraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"));
        constraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"));

        peerConnection.createAnswer(new SdpObserver() {
            @Override
            public void onCreateSuccess(SessionDescription sessionDescription) {
                peerConnection.setLocalDescription(new SdpObserver() {
                    @Override
                    public void onCreateSuccess(SessionDescription sd) {}

                    @Override
                    public void onSetSuccess() {
                        callback.onSuccess(sessionDescription);
                    }

                    @Override
                    public void onCreateFailure(String s) {}

                    @Override
                    public void onSetFailure(String s) {
                        Log.e(TAG, "Set local description failed: " + s);
                    }
                }, sessionDescription);
            }

            @Override
            public void onSetSuccess() {}

            @Override
            public void onCreateFailure(String s) {
                Log.e(TAG, "Create answer failed: " + s);
                callback.onFailure(s);
            }

            @Override
            public void onSetFailure(String s) {}
        }, constraints);
    }

    public void setRemoteDescription(SessionDescription sessionDescription) {
        peerConnection.setRemoteDescription(new SdpObserver() {
            @Override
            public void onCreateSuccess(SessionDescription sessionDescription) {}

            @Override
            public void onSetSuccess() {
                Log.d(TAG, "Remote description set successfully");
            }

            @Override
            public void onCreateFailure(String s) {}

            @Override
            public void onSetFailure(String s) {
                Log.e(TAG, "Set remote description failed: " + s);
            }
        }, sessionDescription);
    }

    public void addIceCandidate(IceCandidate iceCandidate) {
        if (peerConnection != null) {
            peerConnection.addIceCandidate(iceCandidate);
        }
    }

    public void switchCamera() {
        if (videoCapturer != null && videoCapturer instanceof CameraVideoCapturer) {
            ((CameraVideoCapturer) videoCapturer).switchCamera(null);
        }
    }

    public void toggleAudio(boolean enable) {
        if (localAudioTrack != null) {
            localAudioTrack.setEnabled(enable);
        }
    }

    public void toggleVideo(boolean enable) {
        if (localVideoTrack != null) {
            localVideoTrack.setEnabled(enable);
        }
    }

    public void close() {
        Log.d(TAG, "Closing WebRTC connection");

        // Stop video capturer
        if (videoCapturer != null) {
            try {
                videoCapturer.stopCapture();
            } catch (InterruptedException e) {
                Log.e(TAG, "Error stopping video capturer", e);
            }
        }

        // Close peer connection (this handles track cleanup internally)
        if (peerConnection != null) {
            peerConnection.close();
            peerConnection = null;
        }
    }

    public void dispose() {
        if (isDisposed) {
            Log.w(TAG, "Already disposed, skipping");
            return;
        }

        isDisposed = true;
        Log.d(TAG, "Disposing WebRTC resources");

        // 1. Dispose video capturer
        if (videoCapturer != null) {
            try {
                videoCapturer.dispose();
                videoCapturer = null;
            } catch (Exception e) {
                Log.e(TAG, "Error disposing video capturer", e);
            }
        }

        // 2. Dispose video source
        if (videoSource != null) {
            try {
                videoSource.dispose();
                videoSource = null;
            } catch (Exception e) {
                Log.e(TAG, "Error disposing video source", e);
            }
        }

        // 3. Dispose audio source
        if (audioSource != null) {
            try {
                audioSource.dispose();
                audioSource = null;
            } catch (Exception e) {
                Log.e(TAG, "Error disposing audio source", e);
            }
        }

        // 4. Dispose video track (with try-catch for double disposal)
        if (localVideoTrack != null) {
            try {
                localVideoTrack.dispose();
                localVideoTrack = null;
            } catch (IllegalStateException e) {
                Log.w(TAG, "VideoTrack already disposed: " + e.getMessage());
                localVideoTrack = null;
            } catch (Exception e) {
                Log.e(TAG, "Error disposing video track", e);
            }
        }

        // 5. Dispose audio track (with try-catch for double disposal)
        if (localAudioTrack != null) {
            try {
                localAudioTrack.dispose();
                localAudioTrack = null;
            } catch (IllegalStateException e) {
                Log.w(TAG, "AudioTrack already disposed: " + e.getMessage());
                localAudioTrack = null;
            } catch (Exception e) {
                Log.e(TAG, "Error disposing audio track", e);
            }
        }

        // 6. Close peer connection if not already closed
        if (peerConnection != null) {
            try {
                peerConnection.close();
                peerConnection = null;
            } catch (Exception e) {
                Log.e(TAG, "Error closing peer connection", e);
            }
        }

        // 7. Dispose peer connection factory
        if (peerConnectionFactory != null) {
            try {
                peerConnectionFactory.dispose();
                peerConnectionFactory = null;
            } catch (Exception e) {
                Log.e(TAG, "Error disposing peer connection factory", e);
            }
        }

        // 8. Release EGL base (must be last)
        if (rootEglBase != null) {
            try {
                rootEglBase.release();
                rootEglBase = null;
            } catch (Exception e) {
                Log.e(TAG, "Error releasing EGL base", e);
            }
        }

        Log.d(TAG, "WebRTC disposal complete");
    }

    public EglBase.Context getEglBaseContext() {
        return rootEglBase.getEglBaseContext();
    }

    // Interface for offer/answer callbacks
    public interface OfferAnswerCallback {
        void onSuccess(SessionDescription sessionDescription);
        void onFailure(String error);
    }

    // PeerConnection Observer
    private class PeerConnectionObserver implements PeerConnection.Observer {

        @Override
        public void onSignalingChange(PeerConnection.SignalingState signalingState) {
            Log.d(TAG, "onSignalingChange: " + signalingState);
        }

        @Override
        public void onIceConnectionChange(PeerConnection.IceConnectionState iceConnectionState) {
            Log.d(TAG, "onIceConnectionChange: " + iceConnectionState);
        }

        @Override
        public void onIceConnectionReceivingChange(boolean b) {
            Log.d(TAG, "onIceConnectionReceivingChange: " + b);
        }

        @Override
        public void onIceGatheringChange(PeerConnection.IceGatheringState iceGatheringState) {
            Log.d(TAG, "onIceGatheringChange: " + iceGatheringState);
        }

        @Override
        public void onIceCandidate(IceCandidate iceCandidate) {
            Log.d(TAG, "onIceCandidate: " + iceCandidate);
            if (callbacks != null) {
                callbacks.onIceCandidate(iceCandidate);
            }
        }

        @Override
        public void onIceCandidatesRemoved(IceCandidate[] iceCandidates) {
            Log.d(TAG, "onIceCandidatesRemoved");
        }

        @Override
        public void onAddStream(MediaStream mediaStream) {
            Log.d(TAG, "onAddStream");
            if (callbacks != null) {
                callbacks.onAddStream(mediaStream);
            }
        }

        @Override
        public void onRemoveStream(MediaStream mediaStream) {
            Log.d(TAG, "onRemoveStream");
            if (callbacks != null) {
                callbacks.onRemoveStream(mediaStream);
            }
        }

        @Override
        public void onDataChannel(DataChannel dataChannel) {
            Log.d(TAG, "onDataChannel");
        }

        @Override
        public void onRenegotiationNeeded() {
            Log.d(TAG, "onRenegotiationNeeded");
        }

        @Override
        public void onAddTrack(RtpReceiver rtpReceiver, MediaStream[] mediaStreams) {
            Log.d(TAG, "onAddTrack");
        }

        @Override
        public void onConnectionChange(PeerConnection.PeerConnectionState newState) {
            Log.d(TAG, "onConnectionChange: " + newState);
            if (callbacks != null) {
                callbacks.onConnectionChange(newState);
            }
        }
    }
}

