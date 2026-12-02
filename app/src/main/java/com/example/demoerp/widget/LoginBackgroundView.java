package com.example.demoerp.widget;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

/**
 * Background hidup untuk layar Login: garis kontur tipis bergelombang yang mengalir pelan
 * di atas gradien Light Neumorphism, dengan wash merah lembut di sudut kanan atas.
 * Ringan: satu Path dipakai ulang, ~30 fps, berhenti otomatis saat layar tidak terlihat,
 * dan statis bila animasi sistem dimatikan.
 */
public class LoginBackgroundView extends View {

    private static final int LINES = 9;
    private static final long FRAME_DELAY_MS = 33L;

    private final Paint basePaint = new Paint();
    private final Paint washPaint = new Paint();
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    private float energy = 0f;
    private long lastNs = 0L;
    private boolean animating = false;
    private boolean animEnabled = true;

    public LoginBackgroundView(Context context) {
        this(context, null);
    }

    public LoginBackgroundView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public LoginBackgroundView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(dp(1.2f));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** Denyut singkat saat PIN salah atau login berhasil. */
    public void pulse() {
        energy = 1f;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;
        basePaint.setShader(new LinearGradient(0f, 0f, w, h, 0xFFF2F4FA, 0xFFE2E7F2, Shader.TileMode.CLAMP));
        washPaint.setShader(new LinearGradient(w, 0f, 0f, h * 0.65f, 0xFFEE3124, 0x00EE3124, Shader.TileMode.CLAMP));
    }

    private void updateAnimating() {
        boolean visible = isAttachedToWindow() && isShown() && getWindowVisibility() == VISIBLE;
        animEnabled = ValueAnimator.areAnimatorsEnabled();
        boolean want = visible && animEnabled;
        if (want && !animating) {
            animating = true;
            lastNs = 0L;
            postInvalidateOnAnimation();
        } else if (!want) {
            animating = false;
        }
        if (visible) invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateAnimating();
    }

    @Override
    protected void onDetachedFromWindow() {
        animating = false;
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        updateAnimating();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        updateAnimating();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        long nowNs = System.nanoTime();
        float dt = lastNs == 0L ? 0.033f : Math.min((nowNs - lastNs) / 1_000_000_000f, 0.1f);
        lastNs = nowNs;
        energy = Math.max(0f, energy - dt * 0.45f);
        float t = animEnabled ? (nowNs / 1_000_000_000f) % 10000f : 0f;
        float e = energy;

        canvas.drawRect(0f, 0f, w, h, basePaint);
        washPaint.setAlpha(Math.round((0.11f + 0.06f * e) * 255f));
        canvas.drawRect(0f, 0f, w, h, washPaint);

        float d = getResources().getDisplayMetrics().density;
        float step = dp(10f);
        float fScale = 264f / w; // jumlah gelombang per lebar layar tetap sama di semua HP

        for (int i = 0; i < LINES; i++) {
            float y0 = h * (0.05f + i * 0.105f);
            float amp = (10f + 5f * (float) Math.sin(i * 1.7) + e * 9f) * d * 1.2f;
            float f = (0.016f + 0.002f * i) * fScale;
            float sp = 0.5f + 0.07f * i;

            path.reset();
            for (float x = 0f; x <= w + step; x += step) {
                float y = y0
                        + (float) Math.sin(x * f + t * sp + i) * amp
                        + (float) Math.sin(x * f * 2.3f - t * sp * 0.7f) * amp * 0.35f;
                if (x == 0f) path.moveTo(x, y);
                else path.lineTo(x, y);
            }
            float alpha = 0.07f + 0.015f * (i % 3) + 0.06f * e;
            linePaint.setColor((Math.round(alpha * 255f) << 24) | 0x00A0243C);
            canvas.drawPath(path, linePaint);
        }

        if (animating) postInvalidateDelayed(FRAME_DELAY_MS);
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
}
