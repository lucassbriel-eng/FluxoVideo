package br.com.galeriadefotos;

import java.util.Arrays;
import java.util.Random;

public final class VideoViewportTest {
    private static void rect(VideoViewport view, int w, int h, int... expected) {
        int[] actual = view.crop(w, h);
        if (!Arrays.equals(actual, expected))
            throw new AssertionError(Arrays.toString(actual) + " != " + Arrays.toString(expected));
    }

    public static void main(String[] args) {
        VideoViewport v = new VideoViewport();
        v.resize(400, 800, 1600, 900);
        rect(v, 1600, 900, 0, 0, 1600, 900);
        v.scaleTo(2, 100, 400);
        rect(v, 1600, 900, 200, 0, 800, 900);
        v.pan(-800, 850);
        rect(v, 1600, 900, 800, 0, 800, 900);
        v.pan(900, -300);
        rect(v, 1600, 900, 0, 0, 800, 900);
        v.reset();
        v.resize(400, 400, 900, 900);
        v.transform(2, 130, 250, 100, 240);
        rect(v, 800, 800, 160, 260, 400, 400);
        v.resize(800, 800, 900, 900);
        rect(v, 800, 800, 160, 260, 400, 400);
        v.scaleTo(1, 400, 400);
        v.resize(800, 400, 900, 1600);
        v.scaleTo(12, 400, 200);
        rect(v, 900, 1600, 290, 720, 320, 160);
        v.pan(2000, -2000);
        rect(v, 900, 1600, 0, 1440, 320, 160);
        v.scaleTo(.25f, 400, 200);
        rect(v, 900, 1600, 0, 0, 900, 1600);
        Random r = new Random(9791);
        for (int i = 0; i < 10000; i++) {
            int w = 1 + r.nextInt(4096), h = 1 + r.nextInt(4096);
            int x = 1 + r.nextInt(2000), y = 1 + r.nextInt(2000);
            v.resize(x, y, w, h);
            v.transform(r.nextFloat() * 15, r.nextInt(x), r.nextInt(y), r.nextInt(x), r.nextInt(y));
            v.pan(r.nextInt(4000) - 2000, r.nextInt(4000) - 2000);
            int[] c = v.crop(w, h);
            if (!(c[0] >= 0
                    && c[1] >= 0
                    && c[2] > 0
                    && c[3] > 0
                    && c[0] + c[2] <= w
                    && c[1] + c[3] <= h)) throw new AssertionError("Crop out of bounds");
            if (v.zoom < 1 || v.zoom > 10) throw new AssertionError("Invalid zoom");
            if (Math.abs(v.dx) > Math.max(0, (v.zoom * v.baseWidth - x) / 2)
                    || Math.abs(v.dy) > Math.max(0, (v.zoom * v.baseHeight - y) / 2))
                throw new AssertionError("Pan out of bounds");
        }
        System.out.println("VideoViewport OK");
    }
}
