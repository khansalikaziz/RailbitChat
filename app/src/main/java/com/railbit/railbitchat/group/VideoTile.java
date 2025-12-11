package com.railbit.railbitchat.group;
import org.webrtc.SurfaceViewRenderer;

public class VideoTile {
    public String label;
    public SurfaceViewRenderer renderer;
    public VideoTile(String label, SurfaceViewRenderer renderer) {
        this.label = label;
        this.renderer = renderer;
    }
}
