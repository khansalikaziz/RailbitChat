package com.railbit.railbitchat.group;

import android.content.Context;
import android.util.Log;

import org.webrtc.AudioSource;
import org.webrtc.AudioTrack;
import org.webrtc.Camera1Enumerator;
import org.webrtc.CandidatePairChangeEvent;
import org.webrtc.DataChannel;
import org.webrtc.DefaultVideoDecoderFactory;
import org.webrtc.DefaultVideoEncoderFactory;
import org.webrtc.EglBase;
import org.webrtc.IceCandidate;
import org.webrtc.IceCandidateErrorEvent;
import org.webrtc.MediaConstraints;
import org.webrtc.MediaStream;
import org.webrtc.PeerConnection;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.RtpReceiver;
import org.webrtc.RtpTransceiver;
import org.webrtc.SdpObserver;
import org.webrtc.SessionDescription;
import org.webrtc.SurfaceTextureHelper;
import org.webrtc.SurfaceViewRenderer;
import org.webrtc.VideoCapturer;
import org.webrtc.VideoSource;
import org.webrtc.VideoTrack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class SimpleWebRTCClient {

    public interface Listener {
        void onLocalStreamReady();
        void onRemoteStreamReady();
        void onLocalSdp(SessionDescription sdp, boolean isOffer);
        void onIceCandidate(IceCandidate candidate);
    }

    private static final String TAG = "SimpleWebRTCClient";

    private final Context context;
    private final Listener listener;

    private PeerConnectionFactory factory;
    private PeerConnection peerConnection;

    // --- STATIC/SHARED STATE TO PREVENT CAMERA RESET ---
    private static VideoTrack sharedVideoTrack;
    private static VideoCapturer sharedCapturer;
    private static boolean isCapturing = false;

    private VideoTrack localVideoTrack;
    private AudioTrack localAudioTrack;

    private SurfaceViewRenderer localRenderer;
    private SurfaceViewRenderer remoteRenderer;

    public SimpleWebRTCClient(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
    }

    public void init(SurfaceViewRenderer localView, SurfaceViewRenderer remoteView, EglBase.Context sharedEglContext) {

        // 1. Initialize PeerConnectionFactory
        PeerConnectionFactory.InitializationOptions initOpts =
                PeerConnectionFactory.InitializationOptions.builder(context).createInitializationOptions();
        PeerConnectionFactory.initialize(initOpts);

        // Use the SHARED Context for Encoders/Decoders
        DefaultVideoEncoderFactory encoderFactory =
                new DefaultVideoEncoderFactory(sharedEglContext, true, true);
        DefaultVideoDecoderFactory decoderFactory =
                new DefaultVideoDecoderFactory(sharedEglContext);

        factory = PeerConnectionFactory.builder()
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory();

        // 2. Store View References
        localRenderer = localView;
        remoteRenderer = remoteView;

        // Init Remote View (ONLY IF PROVIDED)
        if (remoteRenderer != null) {
            remoteRenderer.init(sharedEglContext, null);
            remoteRenderer.setMirror(false);
            remoteRenderer.setZOrderMediaOverlay(true);
            remoteRenderer.setEnableHardwareScaler(true);
        }

        // 3. Create Local Media (Video/Audio)
        MediaConstraints constraints = new MediaConstraints();

        // --- FIXED CAMERA LOGIC ---
        // We only create the capturer and source ONCE (Global Singleton)
        if (sharedCapturer == null) {
            // First time setup: Create Capturer and Source
            sharedCapturer = createCameraCapturer();

            if (sharedCapturer != null) {
                VideoSource videoSource = factory.createVideoSource(false);
                SurfaceTextureHelper textureHelper = SurfaceTextureHelper.create("CaptureThread", sharedEglContext);

                sharedCapturer.initialize(textureHelper, context, videoSource.getCapturerObserver());

                try {
                    sharedCapturer.startCapture(640, 480, 30);
                    isCapturing = true;
                } catch (Exception e) {
                    Log.e(TAG, "startCapture failed", e);
                }

                sharedVideoTrack = factory.createVideoTrack("LOCAL_VIDEO", videoSource);
            }
        }

        // Reuse the shared track for this instance
        this.localVideoTrack = sharedVideoTrack;

        // --- CRITICAL FIX: ALWAYS ATTACH LOCAL RENDERER ---
        // Even if sharedVideoTrack was created by a previous peer, we must attach
        // the current localRenderer (preview view) to it.
        if (this.localVideoTrack != null && localRenderer != null) {
            this.localVideoTrack.addSink(localRenderer);
        }
        // --------------------------------------------------

        // Audio
        AudioSource audioSource = factory.createAudioSource(constraints);
        localAudioTrack = factory.createAudioTrack("LOCAL_AUDIO", audioSource);

        if (listener != null) listener.onLocalStreamReady();

        // 4. Create PeerConnection
        if (remoteRenderer != null) {
            createPeerConnection();
        }
    }

    private void createPeerConnection() {
        List<PeerConnection.IceServer> iceServers = new ArrayList<>();
        // Add STUN servers
        iceServers.add(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer());

        PeerConnection.RTCConfiguration rtcConfig = new PeerConnection.RTCConfiguration(iceServers);
        rtcConfig.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;

        peerConnection = factory.createPeerConnection(rtcConfig, new PeerConnection.Observer() {
            @Override
            public void onIceCandidate(IceCandidate iceCandidate) {
                if (listener != null) listener.onIceCandidate(iceCandidate);
            }

            @Override
            public void onTrack(RtpTransceiver transceiver) {
                // Unified Plan (Standard)
                if (transceiver.getReceiver().track() instanceof VideoTrack) {
                    VideoTrack remoteVideoTrack = (VideoTrack) transceiver.getReceiver().track();
                    remoteVideoTrack.setEnabled(true);
                    if (remoteRenderer != null) {
                        remoteVideoTrack.addSink(remoteRenderer);
                        if (listener != null) listener.onRemoteStreamReady();
                    }
                }
            }

            @Override
            public void onAddStream(MediaStream mediaStream) {
                // Plan B (Legacy, fallback)
                if (!mediaStream.videoTracks.isEmpty() && remoteRenderer != null) {
                    mediaStream.videoTracks.get(0).addSink(remoteRenderer);
                    if (listener != null) listener.onRemoteStreamReady();
                }
            }

            // Boilerplate overrides
            @Override public void onIceCandidateError(IceCandidateErrorEvent event) {}
            @Override public void onIceCandidatesRemoved(IceCandidate[] candidates) {}
            @Override public void onSelectedCandidatePairChanged(CandidatePairChangeEvent event) {}
            @Override public void onSignalingChange(PeerConnection.SignalingState state) {}
            @Override public void onIceConnectionChange(PeerConnection.IceConnectionState state) {}
            @Override public void onStandardizedIceConnectionChange(PeerConnection.IceConnectionState newState) {}
            @Override public void onConnectionChange(PeerConnection.PeerConnectionState newState) {}
            @Override public void onIceConnectionReceivingChange(boolean b) {}
            @Override public void onIceGatheringChange(PeerConnection.IceGatheringState state) {}
            @Override public void onRemoveStream(MediaStream stream) {}
            @Override public void onRenegotiationNeeded() {}
            @Override public void onAddTrack(RtpReceiver receiver, MediaStream[] mediaStreams) {}
            @Override public void onRemoveTrack(RtpReceiver receiver) {}
            @Override public void onDataChannel(DataChannel channel) {}
        });

        // Add Local Tracks to this Peer Connection
        List<String> streamIds = Collections.singletonList("ARDAMS");
        if (localAudioTrack != null) peerConnection.addTrack(localAudioTrack, streamIds);
        if (localVideoTrack != null) peerConnection.addTrack(localVideoTrack, streamIds);
    }

    public void release() {
        if (peerConnection != null) {
            peerConnection.close();
            peerConnection = null;
        }
        // IMPORTANT: We do NOT stop sharedCapturer here.
        // We also DO NOT remove sinks here because multiple peers might be using the same renderer object
        // (if passed in multiple times) or the same track.
        // Cleanup happens in releaseGlobalResources.
    }

    // Call this only when the entire call (Activity) is ending
    public static void releaseGlobalResources() {
        if (sharedCapturer != null) {
            try {
                sharedCapturer.stopCapture();
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
            sharedCapturer.dispose();
            sharedCapturer = null;
        }
        sharedVideoTrack = null;
        isCapturing = false;
    }

    private VideoCapturer createCameraCapturer() {
        Camera1Enumerator enumerator = new Camera1Enumerator(false);
        String[] names = enumerator.getDeviceNames();
        // Try Front Camera
        for (String name : names) {
            if (enumerator.isFrontFacing(name)) {
                VideoCapturer vc = enumerator.createCapturer(name, null);
                if (vc != null) return vc;
            }
        }
        // Fallback to Back Camera
        for (String name : names) {
            if (!enumerator.isFrontFacing(name)) {
                VideoCapturer vc = enumerator.createCapturer(name, null);
                if (vc != null) return vc;
            }
        }
        return null;
    }

    public void createOffer() {
        if (peerConnection == null) return;
        MediaConstraints sdpMediaConstraints = new MediaConstraints();
        sdpMediaConstraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"));
        sdpMediaConstraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"));

        peerConnection.createOffer(new SdpObserver() {
            @Override
            public void onCreateSuccess(SessionDescription sessionDescription) {
                peerConnection.setLocalDescription(new SimpleSdpObserver() {
                    @Override public void onSetSuccess() {
                        if (listener != null) listener.onLocalSdp(sessionDescription, true);
                    }
                }, sessionDescription);
            }
            @Override public void onSetSuccess() {}
            @Override public void onCreateFailure(String s) {}
            @Override public void onSetFailure(String s) {}
        }, sdpMediaConstraints);
    }

    public void createAnswer(SessionDescription remoteSdp) {
        if (peerConnection == null) return;
        peerConnection.setRemoteDescription(new SimpleSdpObserver() {
            @Override
            public void onSetSuccess() {
                MediaConstraints constraints = new MediaConstraints();
                constraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"));
                constraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"));
                peerConnection.createAnswer(new SdpObserver() {
                    @Override
                    public void onCreateSuccess(SessionDescription sessionDescription) {
                        peerConnection.setLocalDescription(new SimpleSdpObserver() {
                            @Override public void onSetSuccess() {
                                if (listener != null) listener.onLocalSdp(sessionDescription, false);
                            }
                        }, sessionDescription);
                    }
                    @Override public void onSetSuccess() {}
                    @Override public void onCreateFailure(String s) {}
                    @Override public void onSetFailure(String s) {}
                }, constraints);
            }
            @Override public void onSetFailure(String s) {}
            @Override public void onCreateFailure(String s) {}
//            @Override public void onSetSuccess() {}
        }, remoteSdp);
    }

    public void setRemoteDescription(SessionDescription sdp) {
        if (peerConnection == null) return;
        peerConnection.setRemoteDescription(new SimpleSdpObserver(), sdp);
    }

    public void addIceCandidate(IceCandidate c) {
        if (peerConnection == null) return;
        peerConnection.addIceCandidate(c);
    }

    public void muteAudio(boolean mute) {
        if (localAudioTrack != null) localAudioTrack.setEnabled(!mute);
    }

    public void muteVideo(boolean mute) {
        if (localVideoTrack != null) localVideoTrack.setEnabled(!mute);
    }

    // Helper class for SDP observers
    private static class SimpleSdpObserver implements SdpObserver {
        @Override public void onCreateSuccess(SessionDescription sessionDescription) {}
        @Override public void onSetSuccess() {}
        @Override public void onCreateFailure(String s) {}
        @Override public void onSetFailure(String s) {}
    }

    // ... existing code ...

    public void switchCamera() {
        if (sharedCapturer instanceof org.webrtc.CameraVideoCapturer) {
            org.webrtc.CameraVideoCapturer cameraVideoCapturer = (org.webrtc.CameraVideoCapturer) sharedCapturer;
            cameraVideoCapturer.switchCamera(new org.webrtc.CameraVideoCapturer.CameraSwitchHandler() {
                @Override
                public void onCameraSwitchDone(boolean isFrontCamera) {
                    Log.d(TAG, "Camera switched. Front: " + isFrontCamera);
                }
                @Override
                public void onCameraSwitchError(String errorDescription) {
                    Log.e(TAG, "Camera switch error: " + errorDescription);
                }
            });
        } else {
            Log.e(TAG, "Cannot switch camera: Capturer is not a CameraVideoCapturer");
        }
    }



}

