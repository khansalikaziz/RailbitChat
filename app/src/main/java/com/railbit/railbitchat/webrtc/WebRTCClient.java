package com.railbit.railbitchat.webrtc;

import android.content.Context;
import android.util.Log;
import org.webrtc.*;
import java.util.ArrayList;
import java.util.List;

public class WebRTCClient {
    private EglBase eglBase;

    private static final String TAG = "WebRTCClient";
    private static WebRTCClient instance;

    private PeerConnectionFactory peerConnectionFactory;
    private PeerConnection peerConnection;
    private VideoCapturer videoCapturer;
    private VideoTrack localVideoTrack;
    private AudioTrack localAudioTrack;
    private SurfaceViewRenderer localVideoView;
    private SurfaceViewRenderer remoteVideoView;

    private WebRTCListener listener;

    public interface WebRTCListener {
        void onIceCandidate(IceCandidate candidate);
        void onConnectionStateChange(PeerConnection.PeerConnectionState state);
    }

    private WebRTCClient() {}

    public static synchronized WebRTCClient getInstance() {
        if (instance == null) {
            instance = new WebRTCClient();
        }
        return instance;
    }

    public void initialize(Context context, WebRTCListener listener) {
        this.listener = listener;

        // Initialize PeerConnectionFactory
        PeerConnectionFactory.InitializationOptions initOptions =
                PeerConnectionFactory.InitializationOptions.builder(context)
                        .setEnableInternalTracer(true)
                        .createInitializationOptions();

        PeerConnectionFactory.initialize(initOptions);

        PeerConnectionFactory.Options options = new PeerConnectionFactory.Options();

        peerConnectionFactory = PeerConnectionFactory.builder()
                .setOptions(options)
                .createPeerConnectionFactory();
        eglBase = EglBase.create();

    }

    public void initializeSurfaceViews(SurfaceViewRenderer localView, SurfaceViewRenderer remoteView) {
        this.localVideoView = localView;
        this.remoteVideoView = remoteView;

        localVideoView.init(eglBase.getEglBaseContext(), null);
        remoteVideoView.init(eglBase.getEglBaseContext(), null);

        localVideoView.setMirror(true);
        remoteVideoView.setMirror(false);
    }

    public void startLocalVideoCapture(Context context, boolean isFrontCamera) {
        // Create video capturer
        videoCapturer = createVideoCapturer(context, isFrontCamera);

        if (videoCapturer == null) {
            Log.e(TAG, "Failed to create video capturer");
            return;
        }

        // Create video source
        VideoSource videoSource = peerConnectionFactory.createVideoSource(videoCapturer.isScreencast());
        videoCapturer.initialize(
                SurfaceTextureHelper.create("CaptureThread", eglBase.getEglBaseContext()),
                context,
                videoSource.getCapturerObserver()
        );

        videoCapturer.startCapture(1280, 720, 30);

        // Create video track
        localVideoTrack = peerConnectionFactory.createVideoTrack("local_video", videoSource);
        localVideoTrack.setEnabled(true);
        localVideoTrack.addSink(localVideoView);

        // Create audio source and track
        AudioSource audioSource = peerConnectionFactory.createAudioSource(new MediaConstraints());
        localAudioTrack = peerConnectionFactory.createAudioTrack("local_audio", audioSource);
        localAudioTrack.setEnabled(true);
    }

    private VideoCapturer createVideoCapturer(Context context, boolean isFrontCamera) {
        Camera2Enumerator enumerator = new Camera2Enumerator(context);

        String[] deviceNames = enumerator.getDeviceNames();
        for (String deviceName : deviceNames) {
            if (isFrontCamera && enumerator.isFrontFacing(deviceName)) {
                return enumerator.createCapturer(deviceName, null);
            } else if (!isFrontCamera && enumerator.isBackFacing(deviceName)) {
                return enumerator.createCapturer(deviceName, null);
            }
        }

        return null;
    }

    public void createPeerConnection(List<PeerConnection.IceServer> iceServers) {
        PeerConnection.RTCConfiguration rtcConfig = new PeerConnection.RTCConfiguration(iceServers);
        rtcConfig.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;

        peerConnection = peerConnectionFactory.createPeerConnection(rtcConfig, new PeerConnectionObserver());

        // Add local tracks to peer connection
        if (localVideoTrack != null) {
            peerConnection.addTrack(localVideoTrack, List.of("stream_id"));
        }
        if (localAudioTrack != null) {
            peerConnection.addTrack(localAudioTrack, List.of("stream_id"));
        }
    }

    public void createOffer(final SdpObserver observer) {
        MediaConstraints constraints = new MediaConstraints();
        constraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"));
        constraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"));

        peerConnection.createOffer(observer, constraints);
    }

    public void createAnswer(final SdpObserver observer) {
        MediaConstraints constraints = new MediaConstraints();
        constraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"));
        constraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"));

        peerConnection.createAnswer(observer, constraints);
    }

    public void setLocalDescription(SessionDescription sdp) {
        peerConnection.setLocalDescription(new SimpleSdpObserver(), sdp);
    }

    public void setRemoteDescription(SessionDescription sdp) {
        peerConnection.setRemoteDescription(new SimpleSdpObserver(), sdp);
    }

    public void addIceCandidate(IceCandidate candidate) {
        if (peerConnection != null) {
            peerConnection.addIceCandidate(candidate);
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

    public void switchCamera() {
        if (videoCapturer instanceof CameraVideoCapturer) {
            ((CameraVideoCapturer) videoCapturer).switchCamera(null);
        }
    }

    public void close() {
        if (videoCapturer != null) {
            try {
                videoCapturer.stopCapture();
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
            videoCapturer.dispose();
            videoCapturer = null;
        }

        if (localVideoTrack != null) {
            localVideoTrack.dispose();
            localVideoTrack = null;
        }

        if (localAudioTrack != null) {
            localAudioTrack.dispose();
            localAudioTrack = null;
        }

        if (peerConnection != null) {
            peerConnection.close();
            peerConnection = null;
        }

        if (localVideoView != null) {
            localVideoView.release();
        }

        if (remoteVideoView != null) {
            remoteVideoView.release();
        }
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
            if (listener != null) {
                listener.onIceCandidate(iceCandidate);
            }
        }

        @Override
        public void onIceCandidatesRemoved(IceCandidate[] iceCandidates) {
            Log.d(TAG, "onIceCandidatesRemoved");
        }

        @Override
        public void onAddStream(MediaStream mediaStream) {
            Log.d(TAG, "onAddStream");
        }

        @Override
        public void onRemoveStream(MediaStream mediaStream) {
            Log.d(TAG, "onRemoveStream");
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
            MediaStreamTrack track = rtpReceiver.track();
            if (track instanceof VideoTrack) {
                VideoTrack remoteVideoTrack = (VideoTrack) track;
                remoteVideoTrack.setEnabled(true);
                remoteVideoTrack.addSink(remoteVideoView);
            }
        }

        @Override
        public void onConnectionChange(PeerConnection.PeerConnectionState newState) {
            Log.d(TAG, "onConnectionChange: " + newState);
            if (listener != null) {
                listener.onConnectionStateChange(newState);
            }
        }
    }

    // Simple SDP Observer
    private static class SimpleSdpObserver implements SdpObserver {
        @Override
        public void onCreateSuccess(SessionDescription sessionDescription) {
            Log.d(TAG, "SDP onCreateSuccess");
        }

        @Override
        public void onSetSuccess() {
            Log.d(TAG, "SDP onSetSuccess");
        }

        @Override
        public void onCreateFailure(String s) {
            Log.e(TAG, "SDP onCreateFailure: " + s);
        }

        @Override
        public void onSetFailure(String s) {
            Log.e(TAG, "SDP onSetFailure: " + s);
        }
    }
}
