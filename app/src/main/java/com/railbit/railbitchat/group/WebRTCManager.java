package com.railbit.railbitchat.group;
import android.content.Context;
import android.util.Log;

import org.webrtc.AudioSource;
import org.webrtc.AudioTrack;
import org.webrtc.CandidatePairChangeEvent;
import org.webrtc.DefaultVideoEncoderFactory;
import org.webrtc.DefaultVideoDecoderFactory;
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
import org.webrtc.SurfaceViewRenderer;
import org.webrtc.VideoCapturer;
import org.webrtc.VideoSource;
import org.webrtc.VideoTrack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class WebRTCManager {

    public interface Listener {
        void onLocalVideoReady(SurfaceViewRenderer renderer);
        void onRemoteTrackAdded(String peerId, SurfaceViewRenderer renderer);
        void onIceCandidate(String peerId, IceCandidate candidate);
        void onOfferCreated(String peerId, SessionDescription sdp);
        void onAnswerCreated(String peerId, SessionDescription sdp);
    }

    private static final String TAG = "WebRTCManager";

    private final Context context;
    private final Listener listener;

    private PeerConnectionFactory factory;
    private EglBase eglBase;
    private VideoTrack localVideoTrack;
    private AudioTrack localAudioTrack;
    private VideoCapturer videoCapturer;
    private SurfaceViewRenderer localRenderer;

    private final Map<String, PeerConnection> peers = new HashMap<>();

    public WebRTCManager(Context ctx, Listener listener) {
        this.context = ctx.getApplicationContext();
        this.listener = listener;
    }

    public void init(SurfaceViewRenderer localView) {
        eglBase = EglBase.create();
        PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(context)
                        .createInitializationOptions()
        );

        PeerConnectionFactory.Options options = new PeerConnectionFactory.Options();
        DefaultVideoEncoderFactory encoderFactory =
                new DefaultVideoEncoderFactory(eglBase.getEglBaseContext(), true, true);
        DefaultVideoDecoderFactory decoderFactory =
                new DefaultVideoDecoderFactory(eglBase.getEglBaseContext());

        factory = PeerConnectionFactory.builder()
                .setOptions(options)
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory();

        localRenderer = localView;
        localRenderer.init(eglBase.getEglBaseContext(), null);
        localRenderer.setZOrderMediaOverlay(true);

        MediaConstraints constraints = new MediaConstraints();
        VideoSource videoSource = factory.createVideoSource(false);

        videoCapturer = WebRTCHelper.createCameraCapturer(context);
        if (videoCapturer == null) {
            Log.e(TAG, "init: videoCapturer is null (no camera or no permission)");
            return;
        }

        try {
            videoCapturer.initialize(
                    WebRTCHelper.createSurfaceTextureHelper(context, eglBase),
                    context,
                    videoSource.getCapturerObserver()
            );
        } catch (Exception e) {
            Log.e(TAG, "init: videoCapturer.initialize failed", e);
            return;
        }

        try {
            videoCapturer.startCapture(720, 1280, 30);
        } catch (Exception e) {
            Log.e(TAG, "init: startCapture failed", e);
            return;
        }

        localVideoTrack = factory.createVideoTrack("LOCAL_VIDEO", videoSource);
        localVideoTrack.addSink(localRenderer);

        AudioSource audioSource = factory.createAudioSource(constraints);
        localAudioTrack = factory.createAudioTrack("LOCAL_AUDIO", audioSource);

        if (listener != null) listener.onLocalVideoReady(localRenderer);
    }

    public PeerConnection createPeer(String peerId) {
        if (factory == null) return null;
        if (peers.containsKey(peerId)) return peers.get(peerId);

        List<PeerConnection.IceServer> iceServers = new ArrayList<>();
        iceServers.add(PeerConnection.IceServer
                .builder("stun:stun.l.google.com:19302")
                .createIceServer());

        PeerConnection.RTCConfiguration config = new PeerConnection.RTCConfiguration(iceServers);
        // ✅ Explicitly use Unified Plan
        config.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;

        PeerConnection pc = factory.createPeerConnection(config, new PeerConnection.Observer() {
            @Override
            public void onIceCandidate(IceCandidate iceCandidate) {
                if (listener != null) listener.onIceCandidate(peerId, iceCandidate);
            }

            @Override public void onIceCandidateError(IceCandidateErrorEvent event) {
                PeerConnection.Observer.super.onIceCandidateError(event);
            }
            @Override public void onIceCandidatesRemoved(IceCandidate[] candidates) {}
            @Override public void onSelectedCandidatePairChanged(CandidatePairChangeEvent event) {
                PeerConnection.Observer.super.onSelectedCandidatePairChanged(event);
            }
            @Override public void onIceConnectionChange(PeerConnection.IceConnectionState newState) {}
            @Override public void onStandardizedIceConnectionChange(PeerConnection.IceConnectionState newState) {
                PeerConnection.Observer.super.onStandardizedIceConnectionChange(newState);
            }
            @Override public void onConnectionChange(PeerConnection.PeerConnectionState newState) {}
            @Override public void onSignalingChange(PeerConnection.SignalingState signalingState) {}
            @Override public void onIceConnectionReceivingChange(boolean b) {}
            @Override public void onIceGatheringChange(PeerConnection.IceGatheringState newState) {}
            @Override public void onAddStream(MediaStream mediaStream) {}
            @Override public void onRemoveStream(MediaStream mediaStream) {}
            @Override public void onDataChannel(org.webrtc.DataChannel dataChannel) {}
            @Override public void onRenegotiationNeeded() {}

            @Override
            public void onAddTrack(RtpReceiver receiver, MediaStream[] ms) {
                org.webrtc.VideoTrack remoteVideo =
                        receiver == null ? null : (org.webrtc.VideoTrack) receiver.track();
                if (remoteVideo != null) {
                    SurfaceViewRenderer remoteRenderer =
                            WebRTCHelper.createRenderer(context, eglBase);
                    remoteVideo.addSink(remoteRenderer);
                    if (listener != null) listener.onRemoteTrackAdded(peerId, remoteRenderer);
                }
            }

            @Override public void onRemoveTrack(RtpReceiver receiver) {
                PeerConnection.Observer.super.onRemoveTrack(receiver);
            }

            @Override public void onTrack(RtpTransceiver transceiver) {
                PeerConnection.Observer.super.onTrack(transceiver);
            }
        });

        // Local stream & tracks
        MediaStream stream = factory.createLocalMediaStream("LOCAL_STREAM");
        if (localAudioTrack != null) stream.addTrack(localAudioTrack);
        if (localVideoTrack != null) stream.addTrack(localVideoTrack);

        // ✅ Unified Plan: add tracks, not stream
        if (localAudioTrack != null) {
            pc.addTrack(localAudioTrack,
                    java.util.Collections.singletonList(stream.getId()));
        }
        if (localVideoTrack != null) {
            pc.addTrack(localVideoTrack,
                    java.util.Collections.singletonList(stream.getId()));
        }

        peers.put(peerId, pc);
        return pc;
    }

    public void createOffer(String peerId) {
        PeerConnection pc = createPeer(peerId);
        if (pc == null) return;
        MediaConstraints sdpConstraints = new MediaConstraints();
        sdpConstraints.mandatory.add(
                new MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"));
        sdpConstraints.mandatory.add(
                new MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"));
        pc.createOffer(new SdpObserver() {
            @Override public void onCreateSuccess(SessionDescription sdp) {
                pc.setLocalDescription(this, sdp);
                if (listener != null) listener.onOfferCreated(peerId, sdp);
            }
            @Override public void onSetSuccess() {}
            @Override public void onCreateFailure(String s) {
                Log.e(TAG, "Offer fail " + s);
            }
            @Override public void onSetFailure(String s) {
                Log.e(TAG, "Set fail " + s);
            }
        }, sdpConstraints);
    }

    public void createAnswer(String peerId, SessionDescription remoteSdp) {
        PeerConnection pc = createPeer(peerId);
        if (pc == null) return;
        pc.setRemoteDescription(new SimpleSdpObserver(), remoteSdp);
        MediaConstraints constraints = new MediaConstraints();
        pc.createAnswer(new SdpObserver() {
            @Override public void onCreateSuccess(SessionDescription sdp) {
                pc.setLocalDescription(this, sdp);
                if (listener != null) listener.onAnswerCreated(peerId, sdp);
            }
            @Override public void onSetSuccess() {}
            @Override public void onCreateFailure(String s) { Log.e(TAG, "Answer fail " + s); }
            @Override public void onSetFailure(String s) { Log.e(TAG, "Set fail " + s); }
        }, constraints);
    }

    public void setRemoteDescription(String peerId, SessionDescription sdp) {
        PeerConnection pc = createPeer(peerId);
        if (pc == null) return;
        pc.setRemoteDescription(new SimpleSdpObserver(), sdp);
    }

    public void addIceCandidate(String peerId, IceCandidate candidate) {
        PeerConnection pc = createPeer(peerId);
        if (pc == null) return;
        pc.addIceCandidate(candidate);
    }

    public void toggleMic(boolean mute) {
        if (localAudioTrack != null) localAudioTrack.setEnabled(!mute);
    }

    public void toggleCamera(boolean mute) {
        if (localVideoTrack != null) localVideoTrack.setEnabled(!mute);
    }

    public void release() {
        for (PeerConnection pc : peers.values()) {
            pc.close();
        }
        peers.clear();

        if (videoCapturer != null) {
            try {
                videoCapturer.stopCapture();
            } catch (Exception ignored) {}
            videoCapturer.dispose();
            videoCapturer = null;
        }
        if (localRenderer != null) {
            localRenderer.release();
            localRenderer = null;
        }
        if (factory != null) {
            factory.dispose();
            factory = null;
        }
        if (eglBase != null) {
            eglBase.release();
            eglBase = null;
        }
    }
}

