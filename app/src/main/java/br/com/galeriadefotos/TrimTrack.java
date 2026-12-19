package br.com.galeriadefotos;

import static br.com.galeriadefotos.Ui.*;

import android.graphics.*;
import android.view.*;

/** Trim handles live just outside the selected interval, so even short ranges stay draggable. */
final class TrimTrack extends View {
    private final MovieEditor edit;
    private final MainActivity a;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final int grip;
    private final Rect src = new Rect();
    private final RectF dst = new RectF();
    private int drag;
    private float offset;
    long position;

    TrimTrack(MovieEditor edit) {
        super(edit.a);
        this.edit = edit;
        a = edit.a;
        grip = a.dp(18);
        setContentDescription("Arraste as pontas para cortar ou toque para visualizar");
        setFocusable(true);
    }

    private float x(long at) {
        return grip + (getWidth() - 2f * grip) * at / edit.duration;
    }

    private long ms(float x) {
        return Math.round((x - grip) * edit.duration / Math.max(1f, getWidth() - 2f * grip));
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        int h = getHeight(), w = getWidth();
        float step = (w - 2f * grip) / edit.frames.length;
        paint.setColor(STAGE);
        c.drawRect(grip, 0, w - grip, h, paint);
        paint.setColor(WHITE);
        for (int i = 0; i < edit.frames.length; i++) {
            Bitmap b = edit.frames[i];
            if (b == null) continue;
            float scale = Math.max(step / b.getWidth(), (float) h / b.getHeight());
            int dx = Math.max(0, (int) ((b.getWidth() - step / scale) / 2));
            int dy = Math.max(0, (int) ((b.getHeight() - h / scale) / 2));
            src.set(dx, dy, b.getWidth() - dx, b.getHeight() - dy);
            dst.set(grip + i * step, 0, grip + (i + 1) * step, h);
            c.drawBitmap(b, src, dst, paint);
        }
        float left = x(edit.start), right = x(edit.end);
        paint.setColor(0xb9101014);
        c.drawRect(grip, 0, left, h, paint);
        c.drawRect(right, 0, w - grip, h, paint);
        int line = a.dp(2);
        paint.setColor(ICE);
        c.drawRect(left, 0, right, line, paint);
        c.drawRect(left, h - line, right, h, paint);
        handle(c, left - grip, h);
        handle(c, right, h);
        float at = x(Math.min(edit.duration, Math.max(0, position)));
        paint.setColor(0x88000000);
        c.drawRect(at - line, 0, at + line, h, paint);
        paint.setColor(WHITE);
        c.drawRect(at - line * .6f, 0, at + line * .6f, h, paint);
    }

    private void handle(Canvas c, float x, int h) {
        paint.setColor(ICE);
        c.drawRoundRect(x, 0, x + grip, h, a.dp(4), a.dp(4), paint);
        paint.setColor(BLACK);
        c.drawRoundRect(x + grip * .44f, h * .32f, x + grip * .56f, h * .68f, 2, 2, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float p = e.getX();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                edit.pane.pause();
                float left = x(edit.start), right = x(edit.end);
                if (p >= left - 1.5f * grip && p <= left + grip * .4f && p < (left + right) / 2) {
                    drag = -1;
                    offset = p - left;
                } else if (p <= right + 1.5f * grip && p >= right - grip * .4f) {
                    drag = 1;
                    offset = p - right;
                } else {
                    drag = 0;
                    offset = 0;
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                return true;
            case MotionEvent.ACTION_UP:
                performClick();
                break;
            case MotionEvent.ACTION_MOVE:
                break;
            default:
                return true;
        }
        long at = ms(p - offset);
        if (drag == 0) edit.pane.seekTo(at);
        else edit.mark(drag < 0, at);
        invalidate();
        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }
}
