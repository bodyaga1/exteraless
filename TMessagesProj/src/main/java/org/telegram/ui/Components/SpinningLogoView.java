package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.LinearInterpolator;

import org.telegram.messenger.R;

/**
 * Логотип materialless: тёмный круг, бежевая печенька и тёмный самолётик.
 * Печенька вращается без остановки, самолётик остаётся на месте.
 */
public class SpinningLogoView extends View {

    public static final int BACKGROUND_COLOR = 0xFF1B1A16;
    private static final long ROTATION_PERIOD_MS = 6000;

    private final Paint circlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Drawable cookie;
    private final Drawable plane;
    private ValueAnimator animator;
    private float angle;

    public SpinningLogoView(Context context) {
        super(context);
        circlePaint.setColor(BACKGROUND_COLOR);
        cookie = context.getResources().getDrawable(R.drawable.materialless_logo_cookie).mutate();
        plane = context.getResources().getDrawable(R.drawable.materialless_logo_plane).mutate();
        cookie.setFilterBitmap(true);
        plane.setFilterBitmap(true);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        cookie.setBounds(0, 0, w, h);
        plane.setBounds(0, 0, w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        canvas.drawCircle(cx, cy, Math.min(cx, cy), circlePaint);
        canvas.save();
        canvas.rotate(angle, cx, cy);
        cookie.draw(canvas);
        canvas.restore();
        plane.draw(canvas);
    }

    private void start() {
        if (animator != null) {
            return;
        }
        animator = ValueAnimator.ofFloat(angle, angle + 360f);
        animator.setDuration(ROTATION_PERIOD_MS);
        animator.setInterpolator(new LinearInterpolator());
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.addUpdateListener(a -> {
            angle = ((float) a.getAnimatedValue()) % 360f;
            invalidate();
        });
        animator.start();
    }

    private void stop() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        start();
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE && isAttachedToWindow()) {
            start();
        } else if (visibility != VISIBLE) {
            stop();
        }
    }
}
