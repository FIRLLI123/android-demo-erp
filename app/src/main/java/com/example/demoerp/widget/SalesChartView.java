package com.example.demoerp.widget;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import com.example.demoerp.R;

/**
 * Grafik garis penjualan 7 hari (rasio 300x64):
 * - Garis chart_line (#FF7A90) tebal 2.5 stage, ujung bulat, tanpa isian area
 * - Animasi garis tergambar 1.600 ms ease-out
 * - Titik hari ini (indeks terakhir) lingkaran putih radius 4 + denyut chart_line (skala 1->3, alpha 0.7->0, 1.800 ms)
 * - Tanpa alokasi objek di onDraw
 */
public class SalesChartView extends View {

    private static final float STAGE_WIDTH = 300f;
    private static final float STAGE_HEIGHT = 52f;
    private static final float[] STAGE_X = {8f, 55f, 103f, 150f, 198f, 245f, 292f};

    private static final long LINE_DRAW_DURATION_MS = 1600L;
    private static final long PULSE_DURATION_MS = 1800L;

    private final float[] values = {
            780_000f, 945_000f, 1_200_000f, 1_500_000f, 1_320_000f, 900_000f, 1_250_000f
    };
    private final float[] pxX = new float[7];
    private final float[] pxY = new float[7];

    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pulsePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path fullPath = new Path();
    private final Path partialPath = new Path();
    private final PathMeasure pathMeasure = new PathMeasure();

    private float totalPathLength = 0f;
    private float scale = 1f;
    private float lineProgress = 1f;
    private float pulseProgress = 0f;
    private boolean hostActive = true;

    private int chartLineRed;
    private int chartLineGreen;
    private int chartLineBlue;

    private ValueAnimator lineAnimator;
    private ValueAnimator pulseAnimator;

    public SalesChartView(Context context) {
        this(context, null);
    }

    public SalesChartView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SalesChartView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        int chartColor = context.getColor(R.color.chart_line);
        chartLineRed = Color.red(chartColor);
        chartLineGreen = Color.green(chartColor);
        chartLineBlue = Color.blue(chartColor);

        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setColor(chartColor);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStrokeJoin(Paint.Join.ROUND);

        dotPaint.setStyle(Paint.Style.FILL);
        dotPaint.setColor(context.getColor(R.color.white));

        pulsePaint.setStyle(Paint.Style.FILL);
        pulsePaint.setColor(chartColor);
    }

    public void setValues(float[] newValues) {
        if (newValues == null || newValues.length != 7) return;
        System.arraycopy(newValues, 0, values, 0, 7);
        rebuildGeometry(getWidth(), getHeight());
        invalidate();
    }

    /**
     * Putar animasi garis grafik (1.600 ms ease-out) dan aktifkan denyut titik hari ini.
     */
    public void playMotion() {
        cancelLineAnimator();
        if (!ValueAnimator.areAnimatorsEnabled()) {
            lineProgress = 1f;
            stopPulse();
            invalidate();
            return;
        }

        lineProgress = 0f;
        invalidate();

        lineAnimator = ValueAnimator.ofFloat(0f, 1f);
        lineAnimator.setDuration(LINE_DRAW_DURATION_MS);
        lineAnimator.setInterpolator(new DecelerateInterpolator());
        lineAnimator.addUpdateListener(anim -> {
            lineProgress = (float) anim.getAnimatedValue();
            invalidate();
        });
        lineAnimator.start();

        updatePulseState();
    }

    public void setHostActive(boolean active) {
        this.hostActive = active;
        updatePulseState();
    }

    public void stopAllAnimations() {
        cancelLineAnimator();
        stopPulse();
    }

    private void cancelLineAnimator() {
        if (lineAnimator != null) {
            lineAnimator.cancel();
            lineAnimator = null;
        }
    }

    private void updatePulseState() {
        boolean shouldRun = hostActive
                && isAttachedToWindow()
                && isShown()
                && getWindowVisibility() == VISIBLE
                && ValueAnimator.areAnimatorsEnabled();
        if (shouldRun) {
            startPulse();
        } else {
            stopPulse();
        }
    }

    private void startPulse() {
        if (pulseAnimator != null && pulseAnimator.isRunning()) return;
        if (pulseAnimator == null) {
            pulseAnimator = ValueAnimator.ofFloat(0f, 1f);
            pulseAnimator.setDuration(PULSE_DURATION_MS);
            pulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
            pulseAnimator.setRepeatMode(ValueAnimator.RESTART);
            pulseAnimator.setInterpolator(new DecelerateInterpolator());
            pulseAnimator.addUpdateListener(anim -> {
                pulseProgress = (float) anim.getAnimatedValue();
                invalidate();
            });
        }
        pulseAnimator.start();
    }

    private void stopPulse() {
        if (pulseAnimator != null) {
            pulseAnimator.cancel();
            pulseAnimator = null;
        }
        pulseProgress = 0f;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updatePulseState();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAllAnimations();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        updatePulseState();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        updatePulseState();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        if (width <= 0) {
            width = Math.round(300f * getResources().getDisplayMetrics().density);
        }
        int desiredHeight = Math.round(width * (STAGE_HEIGHT / STAGE_WIDTH));
        setMeasuredDimension(
                resolveSize(width, widthMeasureSpec),
                resolveSize(desiredHeight, heightMeasureSpec)
        );
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        rebuildGeometry(w, h);
    }

    private void rebuildGeometry(int w, int h) {
        if (w <= 0 || h <= 0) return;
        scale = w / STAGE_WIDTH;
        float scaleY = h / STAGE_HEIGHT;
        linePaint.setStrokeWidth(2.5f * scale);

        float min = values[0];
        float max = values[0];
        for (int i = 1; i < 7; i++) {
            if (values[i] < min) min = values[i];
            if (values[i] > max) max = values[i];
        }

        float span = max - min;
        fullPath.reset();
        for (int i = 0; i < 7; i++) {
            float stageY = (span == 0f) ? 26f : (42f - ((values[i] - min) / span) * 32f);
            pxX[i] = STAGE_X[i] * scale;
            pxY[i] = stageY * scaleY;
            if (i == 0) {
                fullPath.moveTo(pxX[i], pxY[i]);
            } else {
                fullPath.lineTo(pxX[i], pxY[i]);
            }
        }

        pathMeasure.setPath(fullPath, false);
        totalPathLength = pathMeasure.getLength();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (totalPathLength <= 0f) return;

        // Gambar garis grafik sesuai progres
        if (lineProgress >= 0.999f) {
            canvas.drawPath(fullPath, linePaint);
        } else if (lineProgress > 0f) {
            partialPath.rewind();
            pathMeasure.getSegment(0f, totalPathLength * lineProgress, partialPath, true);
            canvas.drawPath(partialPath, linePaint);
        }

        // Titik hari ini (indeks ke-6) & denyutnya
        float dotVisibility = Math.max(0f, Math.min(1f, (lineProgress - 0.82f) / 0.18f));
        if (dotVisibility > 0f) {
            float todayX = pxX[6];
            float todayY = pxY[6];
            float baseDotRadius = 4f * scale;

            if (pulseAnimator != null && pulseAnimator.isRunning() && lineProgress >= 0.95f) {
                float pulseScale = 1f + 2f * pulseProgress; // 1 -> 3
                int pulseAlpha = Math.round(255f * 0.7f * (1f - pulseProgress)); // 0.7 -> 0
                if (pulseAlpha > 0) {
                    pulsePaint.setColor(Color.argb(pulseAlpha, chartLineRed, chartLineGreen, chartLineBlue));
                    canvas.drawCircle(todayX, todayY, baseDotRadius * pulseScale, pulsePaint);
                }
            }

            canvas.drawCircle(todayX, todayY, baseDotRadius * dotVisibility, dotPaint);
        }
    }
}
