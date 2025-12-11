package com.railbit.railbitchat.group;

import android.content.Context;

import org.webrtc.Camera1Enumerator;
import org.webrtc.EglBase;
import org.webrtc.SurfaceTextureHelper;
import org.webrtc.SurfaceViewRenderer;
import org.webrtc.VideoCapturer;

public class WebRTCHelper {

    public static VideoCapturer createCameraCapturer(Context ctx) {
        Camera1Enumerator enumerator = new Camera1Enumerator(false);
        String[] deviceNames = enumerator.getDeviceNames();
        for (String name : deviceNames) {
            if (enumerator.isFrontFacing(name)) {
                VideoCapturer capturer = enumerator.createCapturer(name, null);
                if (capturer != null) return capturer;
            }
        }
        for (String name : deviceNames) {
            if (!enumerator.isFrontFacing(name)) {
                VideoCapturer capturer = enumerator.createCapturer(name, null);
                if (capturer != null) return capturer;
            }
        }
        return null;
    }

    public static SurfaceTextureHelper createSurfaceTextureHelper(Context ctx, EglBase eglBase) {
        return SurfaceTextureHelper.create("CaptureThread", eglBase.getEglBaseContext());
    }

    public static SurfaceViewRenderer createRenderer(Context ctx, EglBase eglBase) {
        SurfaceViewRenderer r = new SurfaceViewRenderer(ctx);
        r.init(eglBase.getEglBaseContext(), null);
        return r;
    }
}

