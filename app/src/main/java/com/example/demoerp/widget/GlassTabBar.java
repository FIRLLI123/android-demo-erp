package com.example.demoerp.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RecordingCanvas;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import com.example.demoerp.R;

/**
 * Tab bar Neumorphism dengan indikator Frosted Glass Pill berpegas ganda.
 * Acuan geometri stage: 470 x 108.
 */
public class GlassTabBar extends FrameLayout implements Choreographer.FrameCallback {

    public interface OnTabSelectedListener {
        void onTabSelected(int index);
    }

    // Konstanta Geometri Stage (470 x 108)
    private static final float STAGE_WIDTH = 470f;
    private static final float STAGE_HEIGHT = 108f;
    private static final float MAX_STAGE_WIDTH_DP = 480f;

    private static final float BAR_LEFT = 30f;
    private static final float BAR_RIGHT = 440f;
    private static final float BAR_HEIGHT = 84f;
    private static final float BAR_RADIUS = 42f;
    private static final float CENTER_Y = 54f;

    private static final float PILL_MIN_X = 38f;
    private static final float PILL_MAX_X = 432f;
    private static final float PILL_BASE_WIDTH = 86f;
    private static final float PILL_HALF_WIDTH = 43f;
    private static final float PILL_BASE_HEIGHT = 64f;

    private static final float TAB_FIRST_X = 81f;
    private static final float TAB_SPAN_X = 308f; // 389 - 81
    private static final float ICON_SIZE = 32f;
    private static final float TOUCH_WIDTH = 96f;
    private static final float TOUCH_HEIGHT = 84f;

    // Konstanta Pegas (rad/s & damping ratio)
    private static final float OMEGA_FRONT = 19f;
    private static final float ZETA_FRONT = 0.55f;
    private static final float OMEGA_BACK = 11f;
    private static final float ZETA_BACK = 0.72f;

    private static final int TAB_COUNT = 4;

    private static final int[] TAB_ICONS = {
            R.drawable.ic_home,
            R.drawable.ic_chart,
            R.drawable.ic_bell,
            R.drawable.ic_user
    };

    private static final int[] TAB_DESCRIPTIONS = {
            R.string.tab_home,
            R.string.tab_stats,
            R.string.tab_notif,
            R.string.tab_profile
    };

    private final Drawable[] iconDrawables = new Drawable[TAB_COUNT];
    private final View[] a11yTabViews = new View[TAB_COUNT];

    private final SpringValue leftSpring = new SpringValue(0f, OMEGA_BACK, ZETA_BACK);
    private final SpringValue rightSpring = new SpringValue(0f, OMEGA_FRONT, ZETA_FRONT);

    private int selectedIndex = 0;
    private boolean animating = false;
    private long lastFrameNanos = 0L;
    private OnTabSelectedListener listener;

    private float scale = 1f;
    private float stageOffsetX = 0f;

    private int colorBg;
    private int colorShadowLight;
    private int colorShadowDark;
    private int colorGlassStart;
    private int colorGlassEnd;
    private int colorGlassRim;

    private final Paint barLightShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barDarkShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint frostPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF barRect = new RectF();
    private final RectF pillRect = new RectF();
    private final Path pillPath = new Path();

    // RenderNode untuk efek blur kaca pada Android 12+ (API 31+)
    private Object blurRenderNodeObj;

    public GlassTabBar(Context context) {
        this(context, null);
    }

    public GlassTabBar(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public GlassTabBar(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setWillNotDraw(false);
        setClipChildren(false);
        setClipToPadding(false);
        init(context);
    }

    private void init(Context context) {
        colorBg = context.getColor(R.color.bg);
        colorShadowLight = context.getColor(R.color.shadow_light);
        colorShadowDark = context.getColor(R.color.shadow_dark);
        colorGlassStart = context.getColor(R.color.glass_start);
        colorGlassEnd = context.getColor(R.color.glass_end);
        colorGlassRim = context.getColor(R.color.glass_rim);

        barLightShadowPaint.setStyle(Paint.Style.FILL);
        barLightShadowPaint.setColor(colorBg);

        barDarkShadowPaint.setStyle(Paint.Style.FILL);
        barDarkShadowPaint.setColor(colorBg);

        barFillPaint.setStyle(Paint.Style.FILL);
        barFillPaint.setColor(colorBg);

        tintPaint.setStyle(Paint.Style.FILL);
        frostPaint.setStyle(Paint.Style.FILL);
        glossPaint.setStyle(Paint.Style.FILL);

        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setColor(colorGlassRim);

        for (int i = 0; i < TAB_COUNT; i++) {
            Drawable d = context.getDrawable(TAB_ICONS[i]);
            if (d != null) {
                d = d.mutate();
            }
            iconDrawables[i] = d;

            // View transparan untuk aksesibilitas (TalkBack & contentDescription) dan area sentuh >= 48dp
            final int tabIdx = i;
            View tabTarget = new View(context);
            tabTarget.setContentDescription(context.getString(TAB_DESCRIPTIONS[i]));
            tabTarget.setClickable(true);
            tabTarget.setFocusable(true);
            tabTarget.setSelected(i == selectedIndex);
            tabTarget.setOnClickListener(v -> selectTab(tabIdx, true));
            addView(tabTarget, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
            a11yTabViews[i] = tabTarget;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            blurRenderNodeObj = new RenderNode("GlassPillBlur");
        }
    }

    public void setOnTabSelectedListener(OnTabSelectedListener listener) {
        this.listener = listener;
    }

    public int getSelectedIndex() {
        return selectedIndex;
    }

    /**
     * Pilih tab secara langsung tanpa animasi (misalnya saat rotasi layar).
     */
    public void setSelectedTabImmediate(int index) {
        if (index < 0 || index >= TAB_COUNT) return;
        stopSpringLoop();
        selectedIndex = index;
        leftSpring.snapTo(index);
        rightSpring.snapTo(index);
        updateA11ySelection();
        invalidate();
    }

    /**
     * Pilih tab dengan animasi pegas pill kaca.
     */
    public void selectTab(int index, boolean notify) {
        if (index < 0 || index >= TAB_COUNT) return;
        if (index == selectedIndex) {
            // Menyentuh tab aktif tidak melakukan apa pun
            return;
        }

        float currentMid = 0.5f * (leftSpring.getValue() + rightSpring.getValue());
        boolean movingRight = index > currentMid || (index == currentMid && index > selectedIndex);

        if (movingRight) {
            // Ujung kanan adalah ujung depan
            rightSpring.setParams(OMEGA_FRONT, ZETA_FRONT);
            leftSpring.setParams(OMEGA_BACK, ZETA_BACK);
        } else {
            // Ujung kiri adalah ujung depan
            leftSpring.setParams(OMEGA_FRONT, ZETA_FRONT);
            rightSpring.setParams(OMEGA_BACK, ZETA_BACK);
        }

        selectedIndex = index;
        leftSpring.setTarget(index);
        rightSpring.setTarget(index);
        updateA11ySelection();

        startSpringLoop();

        if (notify && listener != null) {
            listener.onTabSelected(index);
        }
    }

    private void updateA11ySelection() {
        for (int i = 0; i < TAB_COUNT; i++) {
            if (a11yTabViews[i] != null) {
                a11yTabViews[i].setSelected(i == selectedIndex);
            }
        }
    }

    private void startSpringLoop() {
        if (!animating) {
            animating = true;
            lastFrameNanos = 0L;
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    public void stopSpringLoop() {
        if (animating) {
            animating = false;
            Choreographer.getInstance().removeFrameCallback(this);
        }
        lastFrameNanos = 0L;
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        if (!animating) return;

        if (lastFrameNanos == 0L) {
            lastFrameNanos = frameTimeNanos;
            Choreographer.getInstance().postFrameCallback(this);
            return;
        }

        float dt = (frameTimeNanos - lastFrameNanos) / 1_000_000_000f;
        lastFrameNanos = frameTimeNanos;

        boolean leftDone = leftSpring.step(dt);
        boolean rightDone = rightSpring.step(dt);

        invalidate();

        if (leftDone && rightDone) {
            animating = false;
            lastFrameNanos = 0L;
        } else {
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        stopSpringLoop();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int availableWidth = MeasureSpec.getSize(widthMeasureSpec);
        if (availableWidth <= 0) {
            availableWidth = getResources().getDisplayMetrics().widthPixels;
        }
        float maxStagePx = Math.min(availableWidth, dp(MAX_STAGE_WIDTH_DP));
        scale = maxStagePx / STAGE_WIDTH;
        stageOffsetX = (availableWidth - maxStagePx) * 0.5f;

        int desiredHeight = Math.round(STAGE_HEIGHT * scale);
        int finalHeight = resolveSize(desiredHeight, heightMeasureSpec);

        int touchW = Math.max(Math.round(dp(48f)), Math.round(TOUCH_WIDTH * scale));
        int touchH = Math.max(Math.round(dp(48f)), Math.round(TOUCH_HEIGHT * scale));
        int childWSpec = MeasureSpec.makeMeasureSpec(touchW, MeasureSpec.EXACTLY);
        int childHSpec = MeasureSpec.makeMeasureSpec(touchH, MeasureSpec.EXACTLY);
        for (int i = 0; i < TAB_COUNT; i++) {
            if (a11yTabViews[i] != null) {
                a11yTabViews[i].measure(childWSpec, childHSpec);
            }
        }

        setMeasuredDimension(availableWidth, finalHeight);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        float cy = CENTER_Y * scale;
        for (int i = 0; i < TAB_COUNT; i++) {
            View child = a11yTabViews[i];
            if (child == null) continue;
            float cx = stageXToPx(tabCenterXStage(i));
            int cw = child.getMeasuredWidth();
            int ch = child.getMeasuredHeight();
            int cl = Math.round(cx - cw * 0.5f);
            int ct = Math.round(cy - ch * 0.5f);
            child.layout(cl, ct, cl + cw, ct + ch);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_UP) {
            float xStage = (event.getX() - stageOffsetX) / scale;
            float yStage = event.getY() / scale;
            if (yStage >= (CENTER_Y - TOUCH_HEIGHT * 0.5f) && yStage <= (CENTER_Y + TOUCH_HEIGHT * 0.5f)) {
                for (int i = 0; i < TAB_COUNT; i++) {
                    float cx = tabCenterXStage(i);
                    if (Math.abs(xStage - cx) <= TOUCH_WIDTH * 0.5f) {
                        selectTab(i, true);
                        performClick();
                        return true;
                    }
                }
            }
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private float tabCenterXStage(float tabIndex) {
        return TAB_FIRST_X + tabIndex * (TAB_SPAN_X / 3f);
    }

    private float stageXToPx(float stageX) {
        return stageOffsetX + stageX * scale;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0 || scale <= 0f) {
            super.onDraw(canvas);
            return;
        }

        float barTopPx = (CENTER_Y - BAR_HEIGHT * 0.5f) * scale;
        float barBottomPx = (CENTER_Y + BAR_HEIGHT * 0.5f) * scale;
        barRect.set(stageXToPx(BAR_LEFT), barTopPx, stageXToPx(BAR_RIGHT), barBottomPx);
        float barRadiusPx = BAR_RADIUS * scale;

        // 1. Gambar Bar (raised: offset 5, blur 12 -> radius shadow 10 * scale) dan Ikon
        float shadowOffset = 5f * scale;
        float shadowBlur = 10f * scale;

        barLightShadowPaint.setShadowLayer(shadowBlur, -shadowOffset, -shadowOffset, colorShadowLight);
        canvas.drawRoundRect(barRect, barRadiusPx, barRadiusPx, barLightShadowPaint);

        barDarkShadowPaint.setShadowLayer(shadowBlur, shadowOffset, shadowOffset, colorShadowDark);
        canvas.drawRoundRect(barRect, barRadiusPx, barRadiusPx, barDarkShadowPaint);

        canvas.drawRoundRect(barRect, barRadiusPx, barRadiusPx, barFillPaint);
        drawIcons(canvas);

        // Hitung geometri Pill dalam satuan stage
        float posL = Math.min(leftSpring.getValue(), rightSpring.getValue());
        float posR = Math.max(leftSpring.getValue(), rightSpring.getValue());

        float leftStage = Math.max(PILL_MIN_X, tabCenterXStage(posL) - PILL_HALF_WIDTH);
        float rightStage = Math.min(PILL_MAX_X, tabCenterXStage(posR) + PILL_HALF_WIDTH);
        float wStage = Math.max(PILL_BASE_WIDTH * 0.75f, rightStage - leftStage);
        float s = clamp((wStage - PILL_BASE_WIDTH) / PILL_BASE_WIDTH, 0f, 1f);
        float hStage = PILL_BASE_HEIGHT * (1f - 0.1f * s);

        float avgVel = 0.5f * (leftSpring.getVelocity() + rightSpring.getVelocity());
        float sn = clamp(Math.abs(avgVel) / 7f, 0f, 1f);
        float blurStage = 1.5f + 6.5f * sn;

        float pillLeftPx = stageXToPx(leftStage);
        float pillRightPx = stageXToPx(rightStage);
        float pillTopPx = (CENTER_Y - hStage * 0.5f) * scale;
        float pillBottomPx = (CENTER_Y + hStage * 0.5f) * scale;
        pillRect.set(pillLeftPx, pillTopPx, pillRightPx, pillBottomPx);
        float pillRadiusPx = (hStage * 0.5f) * scale;

        pillPath.reset();
        pillPath.addRoundRect(pillRect, pillRadiusPx, pillRadiusPx, Path.Direction.CW);

        canvas.save();
        canvas.clipPath(pillPath);

        // 2. Blur latar yang dipotong sesuai bentuk pill (Android 12 / API 31+ saja)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && canvas.isHardwareAccelerated() && blurRenderNodeObj instanceof RenderNode) {
            RenderNode blurNode = (RenderNode) blurRenderNodeObj;
            blurNode.setPosition(0, 0, w, h);
            RecordingCanvas rc = blurNode.beginRecording(w, h);
            rc.drawColor(colorBg);
            rc.drawRoundRect(barRect, barRadiusPx, barRadiusPx, barFillPaint);
            drawIcons(rc);
            blurNode.endRecording();

            float blurRadiusPx = Math.max(0.5f, blurStage * scale);
            blurNode.setRenderEffect(RenderEffect.createBlurEffect(
                    blurRadiusPx, blurRadiusPx, Shader.TileMode.CLAMP
            ));

            canvas.drawColor(colorBg);
            canvas.drawRenderNode(blurNode);
        }

        // 3. Tint horizontal glass_start -> glass_end
        tintPaint.setShader(new LinearGradient(
                pillRect.left, 0f, pillRect.right, 0f,
                colorGlassStart, colorGlassEnd,
                Shader.TileMode.CLAMP
        ));
        canvas.drawRect(pillRect, tintPaint);

        // 4. Frost rgba(225, 225, 245, 0.14 * sn)
        int frostAlpha = Math.round(255f * 0.14f * sn);
        if (frostAlpha > 0) {
            frostPaint.setColor(Color.argb(frostAlpha, 225, 225, 245));
            canvas.drawRect(pillRect, frostPaint);
        }

        // 5. Gloss vertikal putih: alpha 0.50 di atas -> 0.06 di 55% -> 0.19 di bawah
        glossPaint.setShader(new LinearGradient(
                0f, pillRect.top, 0f, pillRect.bottom,
                new int[]{
                        Color.argb(Math.round(0.50f * 255f), 255, 255, 255),
                        Color.argb(Math.round(0.06f * 255f), 255, 255, 255),
                        Color.argb(Math.round(0.19f * 255f), 255, 255, 255)
                },
                new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP
        ));
        canvas.drawRect(pillRect, glossPaint);

        canvas.restore();

        // 6. Garis tepi glass_rim, tebal 1.5 (satuan stage)
        float strokePx = 1.5f * scale;
        rimPaint.setStrokeWidth(strokePx);
        float halfStroke = strokePx * 0.5f;
        pillRect.inset(halfStroke, halfStroke);
        canvas.drawRoundRect(pillRect, Math.max(0f, pillRadiusPx - halfStroke), Math.max(0f, pillRadiusPx - halfStroke), rimPaint);

        super.onDraw(canvas);
    }

    private void drawIcons(Canvas targetCanvas) {
        float halfIconPx = (ICON_SIZE * 0.5f) * scale;
        float cyPx = CENTER_Y * scale;
        for (int i = 0; i < TAB_COUNT; i++) {
            Drawable d = iconDrawables[i];
            if (d == null) continue;
            float cxPx = stageXToPx(tabCenterXStage(i));
            d.setBounds(
                    Math.round(cxPx - halfIconPx),
                    Math.round(cyPx - halfIconPx),
                    Math.round(cxPx + halfIconPx),
                    Math.round(cyPx + halfIconPx)
            );
            d.draw(targetCanvas);
        }
    }

    private static float clamp(float val, float min, float max) {
        return Math.max(min, Math.min(max, val));
    }

    private float dp(float value) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                getResources().getDisplayMetrics()
        );
    }
}
