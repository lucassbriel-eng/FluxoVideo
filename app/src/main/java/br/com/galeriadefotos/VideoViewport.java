package br.com.galeriadefotos;

/** Geometry shared by the video surface and the frame exported to PNG or print. */
final class VideoViewport {
    static final float MAX_ZOOM = 10f;
    private int width, height;
    int baseWidth, baseHeight;
    float zoom = 1f, dx, dy;

    void resize(int w, int h, int videoWidth, int videoHeight) {
        if (w <= 0 || h <= 0 || videoWidth <= 0 || videoHeight <= 0) return;
        width = w;
        height = h;
        float fit = Math.min((float) w / videoWidth, (float) h / videoHeight);
        int newWidth = Math.max(1, Math.round(videoWidth * fit));
        int newHeight = Math.max(1, Math.round(videoHeight * fit));
        // Keep the same point in the middle of the screen after rotation.
        if (baseWidth > 0) {
            dx *= (float) newWidth / baseWidth;
            dy *= (float) newHeight / baseHeight;
        }
        baseWidth = newWidth;
        baseHeight = newHeight;
        clamp();
    }

    boolean zoomed() {
        return zoom > 1f;
    }

    void reset() {
        zoom = 1f;
        dx = dy = 0;
    }

    void scaleTo(float level, float x, float y) {
        transform(level, x, y, x, y);
    }

    void transform(float level, float fromX, float fromY, float toX, float toY) {
        if (baseWidth == 0 || !Float.isFinite(level)) return;
        if (level <= 1f) {
            reset();
            return;
        }
        float next = Math.min(MAX_ZOOM, level);
        // Move the point under the old pinch midpoint to the new midpoint.
        dx = (dx + width * .5f - fromX) * (next / zoom) + toX - width * .5f;
        dy = (dy + height * .5f - fromY) * (next / zoom) + toY - height * .5f;
        zoom = next;
        clamp();
    }

    void pan(float x, float y) {
        dx += x;
        dy += y;
        clamp();
    }

    private void clamp() {
        float maxX = Math.max(0, (baseWidth * zoom - width) * .5f);
        float maxY = Math.max(0, (baseHeight * zoom - height) * .5f);
        dx = Math.max(-maxX, Math.min(maxX, dx));
        dy = Math.max(-maxY, Math.min(maxY, dy));
    }

    /** Visible rectangle in source pixels, returned as x, y, width, height. */
    int[] crop(int w, int h) {
        if (!zoomed() || baseWidth == 0) return new int[] {0, 0, w, h};
        float sx = w / (zoom * baseWidth), sy = h / (zoom * baseHeight);
        int left = Math.min(w - 1, Math.max(0, Math.round(w * .5f - (width * .5f + dx) * sx)));
        int top = Math.min(h - 1, Math.max(0, Math.round(h * .5f - (height * .5f + dy) * sy)));
        int right = Math.min(w, Math.round(w * .5f + (width * .5f - dx) * sx));
        int bottom = Math.min(h, Math.round(h * .5f + (height * .5f - dy) * sy));
        return new int[] {left, top, Math.max(1, right - left), Math.max(1, bottom - top)};
    }
}
