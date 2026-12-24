package io.github.hadewin666.tiefenlicht;

/** A tiny pinhole camera. x points right, y up, z towards the viewer, all in pixels. */
final class Space {
    float cx, cy, distance;
    private float sinP, cosP, sinY, cosY;
    /** Result of the last projection. */
    float sx, sy, scale, depth;

    void look(float cx, float cy, float distance, float pitch, float yaw) {
        this.cx = cx;
        this.cy = cy;
        this.distance = distance;
        sinP = (float) Math.sin(pitch);
        cosP = (float) Math.cos(pitch);
        sinY = (float) Math.sin(yaw);
        cosY = (float) Math.cos(yaw);
    }

    void project(float x, float y, float z) {
        float x1 = x * cosY + z * sinY;
        float z1 = z * cosY - x * sinY;
        float y2 = y * cosP - z1 * sinP;
        depth = y * sinP + z1 * cosP;
        scale = distance / Math.max(distance * 0.1f, distance - depth);
        sx = cx + x1 * scale;
        sy = cy - y2 * scale;
    }
}
