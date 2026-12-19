package br.com.galeriadefotos;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Scalable, entirely local illustration for the permission screen. */
final class Postcards extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Canvas canvas;
    private final Path tree = new Path();

    Postcards(Context context) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private void color(int rgb) {
        p.setShader(null);
        p.setColor(rgb);
    }

    private void gradient(int top, int bottom, float height) {
        p.setShader(new LinearGradient(0, 0, 0, height, top, bottom, Shader.TileMode.CLAMP));
    }

    private void ridge(int c, float... xy) {
        color(c);
        Path path = new Path();
        path.moveTo(0, 200);
        for (int i = 0; i < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
        path.lineTo(170, 200);
        path.close();
        canvas.drawPath(path, p);
    }

    private void star(int c, int x, int y, float r) {
        color(c);
        Path path = new Path();
        path.moveTo(x, y - r);
        path.quadTo(x, y, x + r * .8f, y);
        path.quadTo(x, y, x, y + r);
        path.quadTo(x, y, x - r * .8f, y);
        path.quadTo(x, y, x, y - r);
        canvas.drawPath(path, p);
    }

    private void frame(int x, int y, int angle) {
        canvas.save();
        canvas.translate(x, y);
        canvas.rotate(angle, 84, 98);
        for (int i = 10; i > 0; i--) {
            color(0x041c0c3c);
            canvas.drawRoundRect(-7 - i, 1 - i, 175 + i, 208 + i, 22 + i, 22 + i, p);
        }
        color(0xffffffff);
        canvas.drawRoundRect(-7, -7, 175, 202, 23, 23, p);
        Path clip = new Path();
        clip.addRoundRect(new RectF(0, 0, 168, 195), 17, 17, Path.Direction.CW);
        canvas.clipPath(clip);
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        canvas = c;
        float s = Math.min(getWidth() / 340f, getHeight() / 264f);
        c.save();
        c.translate((getWidth() - 340 * s) / 2, (getHeight() - 264 * s) / 2);
        c.scale(s, s);
        frame(39, 33, -14);
        gradient(0xff87bbee, 0xffffeaae, 140);
        c.drawRect(0, 0, 170, 195, p);
        color(0xfffff5bd);
        c.drawCircle(47, 56, 22, p);
        ridge(0xff829fc7, 0, 108, 35, 83, 71, 93, 120, 78, 168, 94);
        ridge(0xff386c82, 0, 90, 25, 99, 51, 118, 91, 99, 168, 130);
        color(0xff4cafa9);
        c.drawRect(0, 126, 169, 200, p);
        ridge(0xff214056, 0, 130, 30, 141, 68, 165, 90, 195, 168, 195);
        c.restore();
        frame(124, 33, 10);
        gradient(0xffa987ea, 0xfffa95a4, 93);
        c.drawRect(0, 0, 170, 100, p);
        color(0xffffb47f);
        c.drawRect(0, 90, 170, 195, p);
        color(0xffffe7ae);
        c.drawCircle(104, 78, 32, p);
        ridge(0xffbc719c, 0, 72, 32, 87, 57, 75, 91, 108, 123, 96, 168, 66);
        ridge(0xff78599f, 0, 97, 23, 84, 52, 105, 81, 110, 99, 119, 150, 78, 168, 80);
        gradient(0xfffcb0b8, 0xffaa85da, 192);
        c.drawRect(0, 119, 170, 195, p);
        color(0xffffcfaa);
        for (int i = 0; i < 9; i++) {
            float a = 20 - (i * 1.5f);
            c.drawRoundRect(97 - a, 121 + i * 5, 101 + a, 123 + i * 5, 2, 2, p);
        }
        ridge(0xff423472, 0, 101, 25, 109, 42, 124, 54, 136, 79, 148, 93, 149, 125, 142, 168, 106);
        ridge(0xff241c4f, 0, 135, 26, 129, 48, 151, 94, 170, 118, 156, 168, 143);
        for (int i = 0; i < 6; i++) {
            int x = 8 + i * 12;
            int y = 78 + (i % 2) * 8 + i * 11;
            color(0xff241c4f);
            for (int j = 0; j < 3; j++) {
                Path pine = tree;
                pine.rewind();
                pine.moveTo(x, y + 10 * j);
                pine.lineTo(x - 7 - j * 3, y + 24 + j * 13);
                pine.lineTo(x + 7 + j * 3, y + 24 + j * 13);
                pine.close();
                c.drawPath(pine, p);
            }
            c.drawRect(x - 1, y + 36, x + 1, 166, p);
        }
        star(0xffffebcb, 36, 33, 5);
        star(0xffffebcb, 56, 48, 3);
        star(0xffffebcb, 132, 26, 4);
        c.restore();
        star(0xfff59b4b, 32, 30, 15);
        star(0xff8b5ee2, 295, 224, 19);
        star(0xfff085a6, 317, 200, 7);
        c.restore();
        canvas = null;
    }
}
