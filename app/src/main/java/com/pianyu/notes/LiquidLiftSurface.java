package com.pianyu.notes;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.LinearLayout;
import java.util.function.BooleanSupplier;

/** Composer-only, opt-in glass lift. No editor or child click semantics are changed. */
final class LiquidLiftSurface extends LinearLayout {
    static final float MAX_LIFT_DP = 14f;
    static final float ELASTICITY = .75f;
    private final float density, slop;
    private final BooleanSupplier motionEnabled;
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private float downY, downX, lift, velocity;
    private boolean dragging;
    private ValueAnimator returnAnimator;

    LiquidLiftSurface(Context context, BooleanSupplier motionEnabled) {
        super(context);
        this.motionEnabled = motionEnabled;
        density = getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        setOrientation(HORIZONTAL);
        setWillNotDraw(false);
        setClipChildren(false);
        setClipToPadding(false);
    }

    private void stopReturn() { if (returnAnimator != null) { returnAnimator.cancel(); returnAnimator = null; } }
    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        if (!motionEnabled.getAsBoolean()) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                stopReturn(); downY = e.getY(); downX = e.getX(); dragging = false; return false;
            case MotionEvent.ACTION_MOVE:
                if (e.getPointerCount() != 1) return false;
                float dy = e.getY() - downY;
                if (dy < -slop && Math.abs(dy) > Math.abs(e.getX() - downX) * 1.2f) {
                    dragging = true; getParent().requestDisallowInterceptTouchEvent(true); return true;
                }
                return false;
            default: return false;
        }
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (!motionEnabled.getAsBoolean()) { resetNow(); return super.onTouchEvent(e); }
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: stopReturn(); downY = e.getY(); downX = e.getX(); return true;
            case MotionEvent.ACTION_MOVE:
                if (e.getPointerCount() != 1) { release(); return true; }
                float delta = Math.max(0, downY - e.getY());
                if (!dragging && delta < slop) return true;
                dragging = true;
                // Diminishing returns: strong pull cannot exceed the 14dp cap.
                float cap = MAX_LIFT_DP * density;
                float desired = cap * (1f - (float)Math.exp(-delta / (cap * 1.5f)));
                setLift(desired);
                return true;
            case MotionEvent.ACTION_UP:
                boolean wasDrag = dragging;
                release();
                if (!wasDrag) performClick();
                return true;
            case MotionEvent.ACTION_CANCEL: release(); return true;
            default: return true;
        }
    }
    @Override public boolean performClick() { super.performClick(); return true; }
    private void setLift(float pixels) {
        lift = Math.max(0f, Math.min(MAX_LIFT_DP * density, pixels));
        setTranslationY(-lift);
        invalidate();
    }
    private void resetNow() { stopReturn(); dragging = false; setLift(0); }
    private void release() {
        dragging = false;
        if (lift <= .1f || !motionEnabled.getAsBoolean()) { resetNow(); return; }
        stopReturn();
        final float start = lift;
        returnAnimator = ValueAnimator.ofFloat(0f, 1f);
        returnAnimator.setDuration(380);
        returnAnimator.setInterpolator(t -> {
            // One restrained overshoot, damped toward the resting position.
            double decay = Math.exp(-8.0 * t);
            return (float)(1.0 - decay * Math.cos((7.0 + ELASTICITY * 3.0) * t));
        });
        returnAnimator.addUpdateListener(a -> setLift(Math.max(0f, start * (1f - (float)a.getAnimatedValue()))));
        returnAnimator.start();
    }
    @Override protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        // Optical rim only: text/icons are never scaled or warped.
        float progress = lift / (MAX_LIFT_DP * density);
        float inset = 1.1f * density;
        float stretch = progress * 3.2f * density;
        bounds.set(inset - stretch, inset - progress * density, getWidth() - inset + stretch, getHeight() - inset + progress * .7f * density);
        float radius = Math.min(bounds.height() / 2f, 999f);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth((1.0f + progress * .7f) * density);
        rim.setColor(Color.argb((int)(125 + progress * 75), 255, 255, 255));
        canvas.drawRoundRect(bounds, radius, radius, rim);
        rim.setStrokeWidth(.65f * density);
        rim.setColor(Color.argb((int)(35 + progress * 48), 73, 137, 113));
        bounds.inset(1.3f * density, 1.3f * density);
        canvas.drawRoundRect(bounds, radius, radius, rim);
    }
    @Override protected void onDetachedFromWindow() { resetNow(); super.onDetachedFromWindow(); }
}
