package com.example.demoerp.widget;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import com.example.demoerp.R;

/**
 * Batang progres horizontal dengan animasi memanjang halus (tanpa alokasi objek di onDraw).
 * Dipakai pada progres produk di Beranda (tinggi 8 dp, radius 4 dp) dan Omzet Harian di Statistik (tinggi 9 dp).
 */
public class AnimatedBarView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF trackRect = new RectF();
    private final RectF fillRect = new RectF();
    private final Path clipPath = new Path();

    private float targetFraction = 0f;
    private float currentFraction = 0f;
    private float defaultHeightDp = 8f;
    private ValueAnimator animator;

    public AnimatedBarView(Context context) {
        this(context, null);
    }

    public AnimatedBarView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public AnimatedBarView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        trackPaint.setStyle(Paint.Style.FILL);
        trackPaint.setColor(context.getColor(R.color.skeleton));

        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(context.getColor(R.color.maroon));
    }

    public void setTargetPercent(int percent) {
        this.targetFraction = Math.max(0f, Math.min(1f, percent / 100f));
        this.currentFraction = this.targetFraction;
        invalidate();
    }

    public void playMotion(long durationMs, long startDelayMs) {
        stopAnimation();
        if (!ValueAnimator.areAnimatorsEnabled()) {
            currentFraction = targetFraction;
            invalidate();
            return;
        }

        currentFraction = 0f;
        invalidate();

        animator = ValueAnimator.ofFloat(0f, targetFraction);
        animator.setStartDelay(startDelayMs);
        animator.setDuration(durationMs);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a -> {
            currentFraction = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    public void stopAnimation() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnimation();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int desiredH = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                defaultHeightDp,
                getResources().getDisplayMetrics()
        ));
        setMeasuredDimension(
                getDefaultSize(getSuggestedMinimumWidth(), widthMeasureSpec),
                resolveSize(desiredH, heightMeasureSpec)
        );
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        trackRect.set(0f, 0f, w, h);
        float r = h * 0.5f;
        clipPath.reset();
        clipPath.addRoundRect(trackRect, r, r, Path.Direction.CW);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float r = h * 0.5f;
        canvas.drawRoundRect(trackRect, r, r, trackPaint);

        float fillW = w * currentFraction;
        if (fillW > 0.5f) {
            canvas.save();
            canvas.clipPath(clipPath);
            fillRect.set(0f, 0f, fillW, h);
            canvas.drawRoundRect(fillRect, r, r, fillPaint);
            canvas.restore();
        }
    }
}
