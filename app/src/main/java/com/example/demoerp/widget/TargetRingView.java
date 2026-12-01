package com.example.demoerp.widget;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import com.example.demoerp.R;

/**
 * Cincin target omzet (76 dp, kanvas virtual 80, radius 32, tebal 9):
 * - Jalur skeleton, isi maroon, ujung bulat, mulai dari atas (-90 derajat) searah jarum jam
 * - Teks persen 15 sp Medium di tengah
 * - Animasi 1.400 ms ease-out dengan tunda 300 ms, tanpa alokasi objek di onDraw
 */
public class TargetRingView extends View {

    private static final float STAGE_SIZE = 80f;
    private static final float RING_RADIUS = 32f;
    private static final float RING_STROKE = 9f;

    private static final long RING_DURATION_MS = 1400L;
    private static final long RING_DELAY_MS = 300L;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcRect = new RectF();
    private final Paint.FontMetrics fontMetrics = new Paint.FontMetrics();

    private int targetPercent = 83;
    private int displayedPercent = 83;
    private float currentSweepAngle = 0f;
    private String percentLabel = "83%";
    private ValueAnimator animator;

    public TargetRingView(Context context) {
        this(context, null);
    }

    public TargetRingView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public TargetRingView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);

        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setColor(context.getColor(R.color.skeleton));

        fillPaint.setStyle(Paint.Style.STROKE);
        fillPaint.setColor(context.getColor(R.color.maroon));
        fillPaint.setStrokeCap(Paint.Cap.ROUND);

        textPaint.setColor(context.getColor(R.color.ink));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        textPaint.setFontFeatureSettings("tnum");
        textPaint.setTextSize(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP,
                15f,
                getResources().getDisplayMetrics()
        ));
    }

    public void setTargetPercent(int percent) {
        this.targetPercent = Math.max(0, Math.min(100, percent));
        this.displayedPercent = this.targetPercent;
        this.percentLabel = this.targetPercent + "%";
        this.currentSweepAngle = 360f * (this.targetPercent / 100f);
        invalidate();
    }

    public void playMotion() {
        stopAnimation();
        float endSweep = 360f * (targetPercent / 100f);

        if (!ValueAnimator.areAnimatorsEnabled()) {
            currentSweepAngle = endSweep;
            displayedPercent = targetPercent;
            percentLabel = targetPercent + "%";
            invalidate();
            return;
        }

        currentSweepAngle = 0f;
        displayedPercent = 0;
        percentLabel = "0%";
        invalidate();

        animator = ValueAnimator.ofFloat(0f, endSweep);
        animator.setStartDelay(RING_DELAY_MS);
        animator.setDuration(RING_DURATION_MS);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a -> {
            currentSweepAngle = (float) a.getAnimatedValue();
            int p = Math.round((currentSweepAngle / 360f) * 100f);
            if (p != displayedPercent) {
                displayedPercent = p;
                percentLabel = p + "%";
            }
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
        int desired = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                76f,
                getResources().getDisplayMetrics()
        ));
        setMeasuredDimension(
                resolveSize(desired, widthMeasureSpec),
                resolveSize(desired, heightMeasureSpec)
        );
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        int minSide = Math.min(w, h);
        if (minSide <= 0) return;

        float scale = minSide / STAGE_SIZE;
        float strokePx = RING_STROKE * scale;
        float radiusPx = RING_RADIUS * scale;

        trackPaint.setStrokeWidth(strokePx);
        fillPaint.setStrokeWidth(strokePx);

        float cx = w * 0.5f;
        float cy = h * 0.5f;
        arcRect.set(cx - radiusPx, cy - radiusPx, cx + radiusPx, cy + radiusPx);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (arcRect.isEmpty()) return;

        // Jalur skeleton penuh
        canvas.drawOval(arcRect, trackPaint);

        // Isi maroon searah jarum jam dari atas (-90 derajat)
        if (currentSweepAngle > 0.1f) {
            canvas.drawArc(arcRect, -90f, currentSweepAngle, false, fillPaint);
        }

        // Teks persen di tengah cincin
        textPaint.getFontMetrics(fontMetrics);
        float textBaselineY = (getHeight() * 0.5f) - ((fontMetrics.ascent + fontMetrics.descent) * 0.5f);
        canvas.drawText(percentLabel, getWidth() * 0.5f, textBaselineY, textPaint);
    }
}
