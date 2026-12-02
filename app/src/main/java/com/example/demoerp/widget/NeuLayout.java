package com.example.demoerp.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.widget.LinearLayout;

import com.example.demoerp.R;

/**
 * Kontainer custom Neumorphism (raised, inset, accent, dark, logo, gradient, gradient_logo)
 * menggunakan Paint.setShadowLayer pada hardware canvas (API 28+).
 */
public class NeuLayout extends LinearLayout {

    public static final int STYLE_RAISED = 0;
    public static final int STYLE_INSET = 1;
    public static final int STYLE_ACCENT = 2;
    public static final int STYLE_DARK = 3;
    public static final int STYLE_LOGO = 4;
    public static final int STYLE_GRADIENT = 5;
    public static final int STYLE_GRADIENT_LOGO = 6;

    private static final int COLOR_ACCENT_END = 0xFFD62B38;

    private int neuStyle = STYLE_RAISED;
    private float cornerRadiusPx;
    private float customDepthPx = -1f;
    private boolean interactive = false;
    private float shadowProgress = 1f;

    private int gutterPx = 0;
    private int basePadLeft, basePadTop, basePadRight, basePadBottom;

    private int colorBg;
    private int colorShadowLight;
    private int colorShadowDark;
    private int colorMaroon;
    private int colorMaroonPressed;
    private int colorCardDark;
    private int colorPillStart;
    private int colorPillEnd;
    private int colorPillGlow;

    private final Paint lightShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint darkShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint surfacePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint insetRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF surfaceRect = new RectF();
    private final RectF rimRect = new RectF();
    private final Path clipPath = new Path();
    private final Path ringPath = new Path();

    public NeuLayout(Context context) {
        this(context, null);
    }

    public NeuLayout(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public NeuLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setWillNotDraw(false);
        init(context, attrs);
    }

    private void init(Context context, AttributeSet attrs) {
        colorBg = context.getColor(R.color.bg);
        colorShadowLight = context.getColor(R.color.shadow_light);
        colorShadowDark = context.getColor(R.color.shadow_dark);
        colorMaroon = context.getColor(R.color.maroon);
        colorMaroonPressed = context.getColor(R.color.maroon_pressed);
        colorCardDark = context.getColor(R.color.card_dark);
        colorPillStart = context.getColor(R.color.pill_start);
        colorPillEnd = context.getColor(R.color.pill_end);
        colorPillGlow = context.getColor(R.color.pill_glow);

        basePadLeft = super.getPaddingLeft();
        basePadTop = super.getPaddingTop();
        basePadRight = super.getPaddingRight();
        basePadBottom = super.getPaddingBottom();

        float defaultRadiusDp = 18f;
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.NeuLayout);
            neuStyle = a.getInt(R.styleable.NeuLayout_neuStyle, STYLE_RAISED);
            defaultRadiusDp = getDefaultRadiusDp(neuStyle);
            cornerRadiusPx = a.getDimension(R.styleable.NeuLayout_neuRadius, dp(defaultRadiusDp));
            if (a.hasValue(R.styleable.NeuLayout_neuDepth)) {
                customDepthPx = a.getDimension(R.styleable.NeuLayout_neuDepth, -1f);
            }
            interactive = a.getBoolean(R.styleable.NeuLayout_neuInteractive, false);
            a.recycle();
        } else {
            cornerRadiusPx = dp(defaultRadiusDp);
        }

        surfacePaint.setStyle(Paint.Style.FILL);
        sheenPaint.setStyle(Paint.Style.FILL);
        rimPaint.setStyle(Paint.Style.STROKE);
        lightShadowPaint.setStyle(Paint.Style.FILL);
        darkShadowPaint.setStyle(Paint.Style.FILL);
        insetRingPaint.setStyle(Paint.Style.FILL);

        updateGutterAndPadding();
    }

    private float getDefaultRadiusDp(int style) {
        switch (style) {
            case STYLE_INSET:
                return 16f;
            case STYLE_DARK:
                return 24f;
            case STYLE_LOGO:
            case STYLE_GRADIENT_LOGO:
                return 40f;
            case STYLE_ACCENT:
            case STYLE_GRADIENT:
            case STYLE_RAISED:
            default:
                return 18f;
        }
    }

    private float getBaseOffsetPx() {
        if (customDepthPx >= 0f) {
            return customDepthPx;
        }
        switch (neuStyle) {
            case STYLE_INSET:
                return dp(4f);
            case STYLE_LOGO:
            case STYLE_GRADIENT_LOGO:
                return dp(8f);
            case STYLE_RAISED:
            case STYLE_ACCENT:
            case STYLE_DARK:
            case STYLE_GRADIENT:
            default:
                return dp(5f);
        }
    }

    private float getBaseBlurPx() {
        if (customDepthPx >= 0f) {
            return customDepthPx * 2f;
        }
        switch (neuStyle) {
            case STYLE_INSET:
                return dp(6f);
            case STYLE_LOGO:
            case STYLE_GRADIENT_LOGO:
                return dp(15f);
            case STYLE_RAISED:
            case STYLE_ACCENT:
            case STYLE_DARK:
            case STYLE_GRADIENT:
            default:
                return dp(10f);
        }
    }

    private void updateGutterAndPadding() {
        if (neuStyle == STYLE_INSET) {
            gutterPx = 0;
        } else if (neuStyle == STYLE_LOGO || neuStyle == STYLE_GRADIENT_LOGO) {
            gutterPx = Math.round(dp(20f));
        } else {
            float offset = getBaseOffsetPx();
            gutterPx = Math.round(offset * 2.2f);
        }
        super.setPadding(
                basePadLeft + gutterPx,
                basePadTop + gutterPx,
                basePadRight + gutterPx,
                basePadBottom + gutterPx
        );
    }

    @Override
    public void setPadding(int left, int top, int right, int bottom) {
        basePadLeft = left;
        basePadTop = top;
        basePadRight = right;
        basePadBottom = bottom;
        super.setPadding(
                left + gutterPx,
                top + gutterPx,
                right + gutterPx,
                bottom + gutterPx
        );
    }

    public int getGutterPx() {
        return gutterPx;
    }

    public void setShadowProgress(float progress) {
        this.shadowProgress = Math.max(0f, Math.min(1f, progress));
        invalidate();
    }

    public float getShadowProgress() {
        return shadowProgress;
    }

    public void setNeuStyle(int style) {
        if (this.neuStyle != style) {
            this.neuStyle = style;
            updateGutterAndPadding();
            requestLayout();
            invalidate();
        }
    }

    @Override
    public void setPressed(boolean pressed) {
        boolean changed = isPressed() != pressed;
        super.setPressed(pressed);
        if (changed && (interactive || isClickable())) {
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            super.onDraw(canvas);
            return;
        }

        surfaceRect.set(gutterPx, gutterPx, w - gutterPx, h - gutterPx);
        if (surfaceRect.width() <= 0 || surfaceRect.height() <= 0) {
            super.onDraw(canvas);
            return;
        }

        boolean activePress = isPressed() && isEnabled() && (interactive || isClickable());

        if (neuStyle == STYLE_INSET || (neuStyle == STYLE_RAISED && activePress)) {
            drawInset(canvas, surfaceRect, cornerRadiusPx);
        } else if (neuStyle == STYLE_GRADIENT || neuStyle == STYLE_GRADIENT_LOGO) {
            drawGradientBox(canvas, surfaceRect, cornerRadiusPx);
        } else {
            drawOuter(canvas, surfaceRect, cornerRadiusPx, activePress);
        }

        super.onDraw(canvas);
    }

    private void drawGradientBox(Canvas canvas, RectF rect, float radius) {
        float offset = getBaseOffsetPx() * shadowProgress;
        float blur = getBaseBlurPx() * shadowProgress;

        if (shadowProgress > 0.01f && blur > 0.1f) {
            lightShadowPaint.setColor(colorPillStart);
            lightShadowPaint.setShadowLayer(blur * 0.9f, -offset * 0.7f, -offset * 0.7f, colorShadowLight);
            canvas.drawRoundRect(rect, radius, radius, lightShadowPaint);

            darkShadowPaint.setColor(colorPillStart);
            darkShadowPaint.setShadowLayer(blur * 1.15f, 0f, offset * 0.85f, colorPillGlow);
            canvas.drawRoundRect(rect, radius, radius, darkShadowPaint);
        }

        surfacePaint.setShader(new LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                colorPillStart, colorPillEnd,
                Shader.TileMode.CLAMP
        ));
        canvas.drawRoundRect(rect, radius, radius, surfacePaint);
        surfacePaint.setShader(null);

        // Kilau atas tipis (top sheen) agar kotak gradien merah punya dimensi 3D
        sheenPaint.setShader(new LinearGradient(
                0f, rect.top, 0f, rect.bottom,
                new int[]{0x38FFFFFF, 0x00FFFFFF, 0x14000000},
                new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP
        ));
        canvas.save();
        clipPath.reset();
        clipPath.addRoundRect(rect, radius, radius, Path.Direction.CW);
        canvas.clipPath(clipPath);
        canvas.drawRect(rect, sheenPaint);
        canvas.restore();

        float rimInset = dp(0.5f);
        rimRect.set(rect.left + rimInset, rect.top + rimInset, rect.right - rimInset, rect.bottom - rimInset);
        rimPaint.setColor(0x38FFFFFF);
        rimPaint.setStrokeWidth(dp(1f));
        canvas.drawRoundRect(rimRect, Math.max(0f, radius - rimInset), Math.max(0f, radius - rimInset), rimPaint);
    }

    private void drawOuter(Canvas canvas, RectF rect, float radius, boolean activePress) {
        int fillColor;
        boolean useAccentGrad = false;
        if (neuStyle == STYLE_ACCENT) {
            fillColor = activePress ? colorMaroonPressed : colorMaroon;
            useAccentGrad = !activePress;
        } else if (neuStyle == STYLE_DARK) {
            fillColor = colorCardDark;
        } else {
            fillColor = colorBg;
        }

        float offset = getBaseOffsetPx() * shadowProgress;
        float blur = getBaseBlurPx() * shadowProgress;

        if (shadowProgress > 0.01f && blur > 0.1f) {
            lightShadowPaint.setColor(fillColor);
            lightShadowPaint.setShadowLayer(blur, -offset, -offset, colorShadowLight);
            canvas.drawRoundRect(rect, radius, radius, lightShadowPaint);

            darkShadowPaint.setColor(fillColor);
            if (neuStyle == STYLE_ACCENT) {
                darkShadowPaint.setShadowLayer(blur * 1.1f, 0f, offset * 0.85f, colorPillGlow);
            } else {
                darkShadowPaint.setShadowLayer(blur, offset, offset, colorShadowDark);
            }
            canvas.drawRoundRect(rect, radius, radius, darkShadowPaint);
        }

        if (useAccentGrad) {
            surfacePaint.setShader(new LinearGradient(
                    rect.left, rect.top, rect.right, rect.top,
                    colorMaroon, COLOR_ACCENT_END,
                    Shader.TileMode.CLAMP
            ));
            canvas.drawRoundRect(rect, radius, radius, surfacePaint);
            surfacePaint.setShader(null);
        } else {
            surfacePaint.setColor(fillColor);
            canvas.drawRoundRect(rect, radius, radius, surfacePaint);
        }
    }

    private void drawInset(Canvas canvas, RectF rect, float radius) {
        float offset = dp(4f);
        float blur = dp(6f);
        float spread = dp(32f);

        canvas.save();

        clipPath.reset();
        clipPath.addRoundRect(rect, radius, radius, Path.Direction.CW);
        canvas.clipPath(clipPath);

        surfacePaint.setColor(colorBg);
        canvas.drawRect(rect, surfacePaint);

        ringPath.reset();
        ringPath.setFillType(Path.FillType.EVEN_ODD);
        ringPath.addRect(
                rect.left - spread,
                rect.top - spread,
                rect.right + spread,
                rect.bottom + spread,
                Path.Direction.CW
        );
        ringPath.addRoundRect(rect, radius, radius, Path.Direction.CW);

        insetRingPaint.setColor(colorBg);
        insetRingPaint.setShadowLayer(blur, offset, offset, colorShadowDark);
        canvas.drawPath(ringPath, insetRingPaint);

        insetRingPaint.setShadowLayer(blur, -offset, -offset, colorShadowLight);
        canvas.drawPath(ringPath, insetRingPaint);

        canvas.restore();
    }

    private float dp(float value) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                getResources().getDisplayMetrics()
        );
    }
}
