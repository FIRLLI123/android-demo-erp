package com.example.demoerp.widget;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.animation.LinearInterpolator;

import com.example.demoerp.R;

/**
 * Animasi loading tiga titik (64x20 dp, diameter 10 dp, jarak tepi 9 dp, siklus 900 ms).
 */
public class DotsLoadingView extends View {

    private static final long CYCLE_MS = 900L;
    private static final long[] DELAYS_MS = {0L, 150L, 300L};

    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int dotColor;
    private ValueAnimator animator;
    private long elapsedMs = 0L;

    public DotsLoadingView(Context context) {
        this(context, null);
    }

    public DotsLoadingView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public DotsLoadingView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        dotColor = context.getColor(R.color.maroon);
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.DotsLoadingView);
            dotColor = a.getColor(R.styleable.DotsLoadingView_dotColor, dotColor);
            a.recycle();
        }
        dotPaint.setStyle(Paint.Style.FILL);
        if (getContentDescription() == null) {
            setContentDescription(context.getString(R.string.loading));
        }
    }

    public void setDotColor(int color) {
        this.dotColor = color;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int desiredW = Math.round(dp(64f));
        int desiredH = Math.round(dp(20f));
        setMeasuredDimension(
                resolveSize(desiredW, widthMeasureSpec),
                resolveSize(desiredH, heightMeasureSpec)
        );
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateAnimationState();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnimation();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        updateAnimationState();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        updateAnimationState();
    }

    private void updateAnimationState() {
        if (isAttachedToWindow() && isShown() && getWindowVisibility() == VISIBLE) {
            startAnimation();
        } else {
            stopAnimation();
        }
    }

    private void startAnimation() {
        if (animator != null && animator.isRunning()) {
            return;
        }
        if (animator == null) {
            animator = ValueAnimator.ofInt(0, (int) CYCLE_MS);
            animator.setDuration(CYCLE_MS);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setRepeatMode(ValueAnimator.RESTART);
            animator.setInterpolator(new LinearInterpolator());
            final long startNano = System.nanoTime();
            animator.addUpdateListener(anim -> {
                elapsedMs = (System.nanoTime() - startNano) / 1_000_000L;
                invalidate();
            });
        }
        elapsedMs = 0L;
        animator.start();
    }

    public void stopAnimation() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float baseRadius = dp(5f); // diameter 10 dp
        float gap = dp(9f);        // jarak antar tepi 9 dp
        float step = (baseRadius * 2f) + gap; // 19 dp jarak antar pusat
        float centerX = w / 2f;
        float centerY = h / 2f;

        int r = Color.red(dotColor);
        int g = Color.green(dotColor);
        int b = Color.blue(dotColor);

        for (int i = 0; i < 3; i++) {
            float cx = centerX + (i - 1) * step;
            float wave = 0f;
            if (elapsedMs >= DELAYS_MS[i]) {
                float phase = ((elapsedMs - DELAYS_MS[i]) % CYCLE_MS) / (float) CYCLE_MS;
                // Ease-in-out sinusoidal: 0 -> 1 -> 0
                wave = 0.5f * (1f - (float) Math.cos(2.0 * Math.PI * phase));
            }
            float scale = 0.55f + 0.45f * wave;
            float alpha = 0.40f + 0.60f * wave;

            dotPaint.setColor(Color.argb(Math.round(alpha * 255f), r, g, b));
            canvas.drawCircle(cx, centerY, baseRadius * scale, dotPaint);
        }
    }

    private float dp(float value) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                getResources().getDisplayMetrics()
        );
    }
}
