package br.com.galeriadefotos;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Small stroke icons in a shared 24-unit coordinate space. */
final class Glyph extends View {
    private String name;

    void symbol(String value) {
        if (!name.equals(value)) {
            name = value;
            invalidate();
        }
    }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int ink;
    private final float size;
    private Canvas c;
    private final Path contour = new Path();

    Glyph(Context context, String name, int ink, float dp) {
        super(context);
        this.name = name;
        this.ink = ink;
        size = dp * getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        p.setStrokeWidth(1.85f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    private void line(float... a) {
        Path path = contour;
        path.rewind();
        path.moveTo(a[0], a[1]);
        for (int i = 2; i < a.length; i += 2) path.lineTo(a[i], a[i + 1]);
        c.drawPath(path, p);
    }

    private void box(float l, float t, float r, float b, float rad) {
        c.drawRoundRect(l, t, r, b, rad, rad, p);
    }

    private void dot(float x, float y, float r) {
        c.drawCircle(x, y, r, p);
    }

    private void fill() {
        p.setStyle(Paint.Style.FILL);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        c = canvas;
        c.save();
        c.translate((getWidth() - size) / 2, (getHeight() - size) / 2);
        c.scale(size / 24, size / 24);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(ink);
        switch (name) {
            case "photo":
                box(2.5f, 3.5f, 21.5f, 20.5f, 4);
                dot(8.5f, 9, 1.7f);
                line(4, 18, 9, 13, 12, 16, 17, 10.5f, 21, 15);
                break;
            case "album":
                box(3, 8, 21, 22, 3);
                line(5, 5, 19, 5);
                line(8, 2, 16, 2);
                break;
            case "heart":
            case "love":
                if (name.equals("love")) fill();
                Path h = contour;
                h.rewind();
                h.moveTo(12, 21);
                h.cubicTo(9, 19, 2, 14, 2, 8.5f);
                h.cubicTo(2, 3, 8, 1.1f, 12, 6.2f);
                h.cubicTo(16, 1.1f, 22, 3, 22, 8.5f);
                h.cubicTo(22, 14, 15, 19, 12, 21);
                h.close();
                c.drawPath(h, p);
                break;
            case "zoom":
            case "search":
                if ("zoom".equals(name)) {
                    line(7, 10.3f, 13.6f, 10.3f);
                    line(10.3f, 7, 10.3f, 13.6f);
                }
                dot(10.3f, 10.3f, 7.2f);
                line(16, 16, 21, 21);
                break;
            case "camera":
                line(
                        3, 7, 7, 7, 9, 4, 15, 4, 17, 7, 21, 7, 22, 8, 22, 19, 21, 20, 3, 20, 2, 19,
                        2, 8, 3, 7);
                dot(12, 13, 4);
                break;
            case "more":
                fill();
                for (int x = 5; x <= 19; x += 7) dot(x, 12, 1.7f);
                break;
            case "back":
                line(11, 5, 4, 12, 11, 19);
                line(4, 12, 21, 12);
                break;
            case "next":
                line(9, 5, 16, 12, 9, 19);
                break;
            case "plus":
                line(12, 4, 12, 20);
                line(4, 12, 20, 12);
                break;
            case "close":
                line(5, 5, 19, 19);
                line(19, 5, 5, 19);
                break;
            case "circle":
                dot(12, 12, 9);
                break;
            case "checked":
                dot(12, 12, 9);
                line(7.8f, 12, 11, 15.2f, 16.6f, 9);
                break;
            case "check":
                line(4, 12, 9, 17, 20, 6);
                break;
            case "select":
                box(3, 3, 21, 21, 5);
                line(7, 12, 10.5f, 15.5f, 17, 9);
                break;
            case "grid":
                for (int x = 3; x < 20; x += 10)
                    for (int y = 3; y < 20; y += 10) box(x, y, x + 7, y + 7, 1.5f);
                break;
            case "sort":
                line(3, 6, 16, 6);
                line(3, 11, 12, 11);
                line(3, 16, 9, 16);
                line(18, 10, 18, 21);
                line(14, 17, 18, 21, 22, 17);
                break;
            case "filter":
                line(3, 7, 6, 7);
                dot(9, 7, 2.8f);
                line(12, 7, 21, 7);
                line(3, 17, 12, 17);
                dot(15, 17, 2.8f);
                line(18, 17, 21, 17);
                break;
            case "print":
                box(6, 14, 18, 22, 1);
                line(6, 18, 2, 18, 2, 8, 22, 8, 22, 18, 18, 18);
                line(6, 8, 6, 2, 18, 2, 18, 8);
                line(17, 11, 18, 11);
                break;
            case "capture":
                line(3, 9, 3, 4, 9, 4);
                line(15, 4, 21, 4, 21, 9);
                line(3, 15, 3, 20, 9, 20);
                line(15, 20, 21, 20, 21, 15);
                dot(12, 12, 4);
                break;
            case "share":
                dot(5, 12, 2.8f);
                dot(18, 5, 2.8f);
                dot(18, 19, 2.8f);
                line(7.5f, 10.7f, 15.5f, 6.3f);
                line(7.5f, 13.3f, 15.5f, 17.7f);
                break;
            case "edit":
                line(3, 21, 4, 15.8f, 16.8f, 3, 18, 2.6f, 21.4f, 6, 21, 7.3f, 8.2f, 20, 3, 21);
                line(14.5f, 5.5f, 18.5f, 9.5f);
                line(14, 21, 21, 21);
                break;
            case "delete":
            case "trash":
                line(3, 6, 21, 6);
                line(9, 6, 9, 3, 15, 3, 15, 6);
                line(5, 6, 6.2f, 21, 17.8f, 21, 19, 6);
                if (name.equals("delete")) {
                    line(9.5f, 11, 14.5f, 16);
                    line(14.5f, 11, 9.5f, 16);
                } else {
                    line(10, 10, 10, 17);
                    line(14, 10, 14, 17);
                }
                break;
            case "info":
                dot(12, 12, 9.5f);
                line(12, 11, 12, 16);
                fill();
                dot(12, 7.5f, 1.2f);
                break;
            case "sound":
            case "mute":
                line(2, 9, 6, 9, 11, 4, 11, 20, 6, 15, 2, 15, 2, 9);
                if (name.equals("sound")) {
                    c.drawArc(7, 6, 17, 18, -53, 106, false, p);
                    c.drawArc(4, 2, 21, 22, -52, 104, false, p);
                } else {
                    line(15, 9, 21, 15);
                    line(15, 15, 21, 9);
                }
                break;
            case "start":
                line(5, 4, 5, 20);
                line(19, 5, 10, 12, 19, 19);
                break;
            case "end":
                line(19, 4, 19, 20);
                line(5, 5, 14, 12, 5, 19);
                break;
            case "play":
                line(6, 3, 21, 12, 6, 21, 6, 3);
                break;
            case "pause":
                line(8, 4, 8, 20);
                line(16, 4, 16, 20);
                break;
            case "theme":
                dot(12, 12, 9.5f);
                fill();
                c.drawArc(2.5f, 2.5f, 21.5f, 21.5f, 90, 180, true, p);
                break;
            case "archive":
                box(2, 4, 22, 9, 1.5f);
                line(4, 9, 4, 20, 20, 20, 20, 9);
                line(10, 13, 14, 13);
                break;
            case "undo":
                line(8, 4, 3, 9, 8, 14);
                line(3, 9, 15, 9);
                c.drawArc(10, 9, 21, 20, -90, 180, false, p);
                line(10, 20, 15.5f, 20);
                break;
            case "rotate":
                c.drawArc(3, 3, 21, 21, 200, 285, false, p);
                line(2.6f, 3, 3, 9, 9, 8);
                break;
            case "crop":
                line(6, 2, 6, 18, 22, 18);
                line(2, 6, 18, 6, 18, 22);
                break;
            case "flip":
                line(12, 2, 12, 22);
                line(2, 18, 8, 6, 8, 18, 2, 18);
                line(22, 18, 16, 6, 16, 18, 22, 18);
                break;
            case "folder":
                line(2, 5, 9, 5, 11, 8, 22, 8, 22, 20, 2, 20, 2, 5);
                break;
            case "palette":
                dot(12, 8, 5);
                dot(8, 15, 5);
                dot(16, 15, 5);
                break;
            case "eye":
                Path eye = contour;
                eye.rewind();
                eye.moveTo(2, 12);
                eye.quadTo(12, -2, 22, 12);
                eye.quadTo(12, 26, 2, 12);
                c.drawPath(eye, p);
                dot(12, 12, 3);
                break;
            case "lock":
                box(5, 10, 19, 21, 2);
                c.drawArc(8, 3, 16, 11, 180, 180, false, p);
                line(8, 7, 8, 10);
                line(16, 7, 16, 10);
                line(12, 14, 12, 16);
                break;
            case "refresh":
                c.drawArc(3, 3, 21, 21, -45, 282, false, p);
                line(21, 2, 21, 8, 15, 8);
                break;
            case "logo":
                fill();
                p.setColor(0xffff9a50);
                dot(13.2f, 6.3f, 4.2f);
                p.setColor(0xffef82be);
                line(0, 20, 8, 7.5f, 17, 20);
                p.setColor(0xff8451ef);
                line(4.5f, 20, 16.6f, 10, 24, 20);
                p.setColor(0xffffc084);
                line(4.5f, 20, 12.6f, 13.3f, 17, 20);
                break;
        }
        c.restore();
        c = null;
    }
}
