package com.example.demoerp.widget;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.animation.LinearInterpolator;

import com.example.demoerp.R;

/**
 * Skeleton shimmer (1.800 ms saat Dashboard pertama dibuka, siklus kilau putih 1.200 ms linear).
 */
public class SkeletonView extends View {

    private static final long SHIMMER_DURATION_MS = 1200L;

    private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shimmerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path blocksPath = new Path();
    private final RectF tempRect = new RectF();
    private final Matrix gradientMatrix = new Matrix();

    private LinearGradient shimmerShader;
    private int lastShaderWidth = 0;
    private float shimmerFraction = 0f;
    private ValueAnimator animator;

    public SkeletonView(Context context) {
        this(context, null);
    }

    public SkeletonView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SkeletonView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        basePaint.setStyle(Paint.Style.FILL);
        basePaint.setColor(context.getColor(R.color.skeleton));
        shimmerPaint.setStyle(Paint.Style.FILL);
        setContentDescription(context.getString(R.string.loading));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        // 24 + 20 + 12 + 14 + 28 + 130 + 26 + 80 + 16 + 80 + 26 + 56 + 24 = 536 dp
        int desiredHeight = Math.round(dp(536f));
        setMeasuredDimension(
                resolveSize(width, widthMeasureSpec),
                resolveSize(desiredHeight, heightMeasureSpec)
        );
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        rebuildBlocksPath(w);
        ensureShader(w);
    }

    private void rebuildBlocksPath(int viewWidth) {
        blocksPath.reset();
        if (viewWidth <= 0) return;

        float padH = dp(14f);
        float padV = dp(24f);
        float radius = dp(16f);
        float contentW = Math.max(0f, viewWidth - 2f * padH);

        float y = padV;

        // Baris 1: lebar 55%, tinggi 20 dp
        float h1 = dp(20f);
        tempRect.set(padH, y, padH + contentW * 0.55f, y + h1);
        blocksPath.addRoundRect(tempRect, radius, radius, Path.Direction.CW);
        y += h1;

        // Baris 2: lebar 40%, tinggi 14 dp, jarak atas 12, bawah 28 dp
        y += dp(12f);
        float h2 = dp(14f);
        tempRect.set(padH, y, padH + contentW * 0.40f, y + h2);
        blocksPath.addRoundRect(tempRect, radius, radius, Path.Direction.CW);
        y += h2 + dp(28f);

        // Kartu: lebar penuh, tinggi 130 dp
        float hCard = dp(130f);
        tempRect.set(padH, y, padH + contentW, y + hCard);
        blocksPath.addRoundRect(tempRect, radius, radius, Path.Direction.CW);
        y += hCard;

        // Grid 3x2: tinggi 80 dp, jarak 16 dp, margin vertikal 26 dp
        y += dp(26f);
        float gap = dp(16f);
        float cellW = Math.max(0f, (contentW - 2f * gap) / 3f);
        float cellH = dp(80f);

        for (int row = 0; row < 2; row++) {
            float rowTop = y + row * (cellH + gap);
            for (int col = 0; col < 3; col++) {
                float colLeft = padH + col * (cellW + gap);
                tempRect.set(colLeft, rowTop, colLeft + cellW, rowTop + cellH);
                blocksPath.addRoundRect(tempRect, radius, radius, Path.Direction.CW);
            }
        }
        y += 2f * cellH + gap + dp(26f);

        // Baris akhir: lebar penuh, tinggi 56 dp
        float hEnd = dp(56f);
        tempRect.set(padH, y, padH + contentW, y + hEnd);
        blocksPath.addRoundRect(tempRect, radius, radius, Path.Direction.CW);
    }

    private void ensureShader(int viewWidth) {
        if (viewWidth <= 0 || viewWidth == lastShaderWidth) return;
        lastShaderWidth = viewWidth;
        float bandWidth = viewWidth * 0.55f;
        shimmerShader = new LinearGradient(
                0f, 0f, bandWidth, 0f,
                new int[]{0x00FFFFFF, 0x99FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP
        );
        shimmerPaint.setShader(shimmerShader);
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
        if (animator != null && animator.isRunning()) return;
        if (animator == null) {
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(SHIMMER_DURATION_MS);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setRepeatMode(ValueAnimator.RESTART);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(a -> {
                shimmerFraction = (float) a.getAnimatedValue();
                invalidate();
            });
        }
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
        if (w <= 0) return;

        canvas.drawPath(blocksPath, basePaint);

        if (shimmerShader != null) {
            float bandWidth = w * 0.55f;
            float translateX = -bandWidth + shimmerFraction * (w + 2f * bandWidth);
            gradientMatrix.reset();
            gradientMatrix.setTranslate(translateX, 0f);
            shimmerShader.setLocalMatrix(gradientMatrix);

            canvas.save();
            canvas.clipPath(blocksPath);
            canvas.drawRect(0, 0, w, getHeight(), shimmerPaint);
            canvas.restore();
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
