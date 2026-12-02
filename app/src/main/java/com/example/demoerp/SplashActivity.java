package com.example.demoerp;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.TextPaint;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.TextView;
import android.window.SplashScreenView;

import com.example.demoerp.widget.NeuLayout;
import com.example.demoerp.widget.WindowHelper;

/**
 * Splash Screen WAHANA POS (3.600 ms):
 * Tiga kartu produk (Perdana, Voucher, Orbit) terbang masuk, berjajar, menyatu ke tengah,
 * berubah menjadi logo dengan kilau miring 100°, diikuti judul per huruf, tagline, dan teks loading.
 */
public class SplashActivity extends Activity {

    // Skala waktu acuan timeline (0..3600) & durasi putar nyata (4.200 ms agar responsif namun tiap tahap tetap terbaca)
    private static final float TIMELINE_SPAN_MS = 3600f;
    private static final long PLAYBACK_DURATION_MS = 4200L;
    private static final long REDUCED_MOTION_DELAY_MS = 1000L;
    private static final int CARD_COUNT = 3;

    private static final float[] CARD_DELAY_MS = {0f, 120f, 240f};
    private static final float[] CARD_START_X_DP = {-220f, 0f, 220f};
    private static final float[] CARD_START_Y_DP = {-160f, 220f, -160f};
    private static final float[] CARD_ROW_X_DP = {-76f, 0f, 76f};

    private final TimeInterpolator easeInOut = new PathInterpolator(0.42f, 0f, 0.58f, 1f);
    private final TimeInterpolator ease = new PathInterpolator(0.25f, 0.1f, 0.25f, 1f);
    private final TimeInterpolator easeOut = new PathInterpolator(0f, 0f, 0.58f, 1f);

    private View splashRoot;
    private final NeuLayout[] cards = new NeuLayout[CARD_COUNT];
    private View logoWrapper;
    private NeuLayout logoBox;
    private LogoShimmerView logoShimmer;
    private StaggerTitleView titleView;
    private TextView taglineView;
    private TextView loadingTextView;

    private final float[] cardStartXPx = new float[CARD_COUNT];
    private final float[] cardStartYPx = new float[CARD_COUNT];
    private final float[] cardRowXPx = new float[CARD_COUNT];
    private float riseOffsetPx;

    private ValueAnimator masterAnimator;
    private boolean animatorCancelled = false;
    private boolean isStarted = false;
    private boolean navigated = false;

    private final Runnable reducedMotionNavigateRunnable = this::navigateToNextScreen;
    private final Runnable startAnimationRunnable = () -> {
        if (!isStarted || navigated || isFinishing() || isDestroyed()) return;
        if (!ValueAnimator.areAnimatorsEnabled()) {
            applyTimeline(TIMELINE_SPAN_MS);
            splashRoot.postDelayed(reducedMotionNavigateRunnable, REDUCED_MOTION_DELAY_MS);
        } else if (masterAnimator != null) {
            applyTimeline(0f);
            masterAnimator.start();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSplashScreen().setOnExitAnimationListener(SplashScreenView::remove);
        }
        setContentView(R.layout.activity_splash);

        splashRoot = findViewById(R.id.splashRoot);
        WindowHelper.setupSystemBarsAndInsets(this, splashRoot);

        cards[0] = findViewById(R.id.splashCard1);
        cards[1] = findViewById(R.id.splashCard2);
        cards[2] = findViewById(R.id.splashCard3);
        logoWrapper = findViewById(R.id.splashLogoWrapper);
        logoBox = findViewById(R.id.splashLogoBox);
        logoShimmer = findViewById(R.id.splashLogoShimmer);
        titleView = findViewById(R.id.splashTitleView);
        taglineView = findViewById(R.id.splashTaglineView);
        loadingTextView = findViewById(R.id.splashLoadingTextView);

        // Pastikan ukuran bidang permukaan kartu tepat 64x84 dp & logo tepat 124x124 dp di semua densitas layar
        int cardSurfaceW = Math.round(dp(64f));
        int cardSurfaceH = Math.round(dp(84f));
        for (int i = 0; i < CARD_COUNT; i++) {
            int g = cards[i].getGutterPx();
            ViewGroup.LayoutParams lp = cards[i].getLayoutParams();
            lp.width = cardSurfaceW + g * 2;
            lp.height = cardSurfaceH + g * 2;
            cards[i].setLayoutParams(lp);

            cardStartXPx[i] = dp(CARD_START_X_DP[i]);
            cardStartYPx[i] = dp(CARD_START_Y_DP[i]);
            cardRowXPx[i] = dp(CARD_ROW_X_DP[i]);
        }

        int logoGutter = logoBox.getGutterPx();
        int logoTotal = Math.round(dp(124f)) + logoGutter * 2;
        ViewGroup.LayoutParams logoWrapLp = logoWrapper.getLayoutParams();
        logoWrapLp.width = logoTotal;
        logoWrapLp.height = logoTotal;
        logoWrapper.setLayoutParams(logoWrapLp);

        ViewGroup.LayoutParams logoBoxLp = logoBox.getLayoutParams();
        logoBoxLp.width = logoTotal;
        logoBoxLp.height = logoTotal;
        logoBox.setLayoutParams(logoBoxLp);

        riseOffsetPx = dp(16f);

        titleView.setText(getString(R.string.splash_title), riseOffsetPx);

        masterAnimator = ValueAnimator.ofFloat(0f, TIMELINE_SPAN_MS);
        masterAnimator.setDuration(PLAYBACK_DURATION_MS);
        masterAnimator.setInterpolator(new LinearInterpolator());
        masterAnimator.addUpdateListener(anim -> applyTimeline((float) anim.getAnimatedValue()));
        masterAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationStart(Animator animation) {
                animatorCancelled = false;
            }

            @Override
            public void onAnimationCancel(Animator animation) {
                animatorCancelled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (!animatorCancelled) {
                    navigateToNextScreen();
                }
            }
        });

        applyTimeline(0f);
    }

    @Override
    protected void onStart() {
        super.onStart();
        isStarted = true;
        if (navigated) return;

        splashRoot.removeCallbacks(startAnimationRunnable);
        splashRoot.removeCallbacks(reducedMotionNavigateRunnable);
        if (masterAnimator != null && masterAnimator.isRunning()) {
            masterAnimator.cancel();
        }

        applyTimeline(0f);
        splashRoot.post(startAnimationRunnable);
    }

    @Override
    protected void onStop() {
        isStarted = false;
        splashRoot.removeCallbacks(startAnimationRunnable);
        splashRoot.removeCallbacks(reducedMotionNavigateRunnable);
        if (masterAnimator != null && masterAnimator.isRunning()) {
            masterAnimator.cancel();
        }
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (splashRoot != null) {
            splashRoot.removeCallbacks(startAnimationRunnable);
            splashRoot.removeCallbacks(reducedMotionNavigateRunnable);
        }
        if (masterAnimator != null) {
            masterAnimator.removeAllUpdateListeners();
            masterAnimator.removeAllListeners();
            masterAnimator.cancel();
            masterAnimator = null;
        }
        super.onDestroy();
    }

    private void navigateToNextScreen() {
        if (navigated || isFinishing() || isDestroyed()) return;
        navigated = true;
        Intent intent = new Intent(SplashActivity.this, LoginActivity.class);
        startActivity(intent);
        finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    private void applyTimeline(float t) {
        // 1. Tiga Kartu Produk (tunda 0, 120, 240 ms)
        for (int i = 0; i < CARD_COUNT; i++) {
            float u = t - CARD_DELAY_MS[i];
            float tx;
            float ty;
            float rot;
            float scale;
            float alpha;

            if (u <= 0f) {
                tx = cardStartXPx[i];
                ty = cardStartYPx[i];
                rot = -25f;
                scale = 0.6f;
                alpha = 0f;
            } else if (u <= 660f) {
                float k = easeInOut.getInterpolation(progress(u, 0f, 660f));
                tx = lerp(cardStartXPx[i], cardRowXPx[i], k);
                ty = lerp(cardStartYPx[i], 0f, k);
                rot = lerp(-25f, 0f, k);
                scale = lerp(0.6f, 1.0f, k);
                alpha = lerp(0f, 1.0f, k);
            } else if (u <= 1210f) {
                tx = cardRowXPx[i];
                ty = 0f;
                rot = 0f;
                scale = 1.0f;
                alpha = 1.0f;
            } else if (u <= 1716f) {
                float k = easeInOut.getInterpolation(progress(u, 1210f, 506f));
                tx = lerp(cardRowXPx[i], 0f, k);
                ty = 0f;
                rot = 0f;
                scale = lerp(1.0f, 0.7f, k);
                alpha = 1.0f;
            } else if (u < 2200f) {
                float k = easeInOut.getInterpolation(progress(u, 1716f, 484f));
                tx = 0f;
                ty = 0f;
                rot = 0f;
                scale = lerp(0.7f, 0.4f, k);
                alpha = lerp(1.0f, 0f, k);
            } else {
                tx = 0f;
                ty = 0f;
                rot = 0f;
                scale = 0.4f;
                alpha = 0f;
            }

            NeuLayout card = cards[i];
            card.setTranslationX(tx);
            card.setTranslationY(ty);
            card.setRotation(rot);
            card.setScaleX(scale);
            card.setScaleY(scale);
            card.setAlpha(alpha);
        }

        // 2. Logo (1.584 -> 1.936 -> 2.200 ms, interpolator ease)
        float logoScale;
        float logoAlpha;
        float logoShadow;
        if (t <= 1584f) {
            logoScale = 0.3f;
            logoAlpha = 0f;
            logoShadow = 0f;
        } else {
            logoShadow = ease.getInterpolation(progress(t, 1584f, 616f));
            if (t <= 1936f) {
                float k = ease.getInterpolation(progress(t, 1584f, 352f));
                logoScale = lerp(0.3f, 1.08f, k);
                logoAlpha = lerp(0f, 1.0f, k);
            } else if (t < 2200f) {
                float k = ease.getInterpolation(progress(t, 1936f, 264f));
                logoScale = lerp(1.08f, 1.0f, k);
                logoAlpha = 1.0f;
            } else {
                logoScale = 1.0f;
                logoAlpha = 1.0f;
            }
        }
        logoWrapper.setScaleX(logoScale);
        logoWrapper.setScaleY(logoScale);
        logoWrapper.setAlpha(logoAlpha);
        logoBox.setShadowProgress(logoShadow);

        // 3. Kilau di Logo (2.400 -> 3.400 ms, 1.000 ms ease-in-out)
        if (t > 2400f && t < 3400f) {
            float shimmerK = easeInOut.getInterpolation(progress(t, 2400f, 1000f));
            logoShimmer.setShimmerState(true, shimmerK);
        } else {
            logoShimmer.setShimmerState(false, 0f);
        }

        // 4. Huruf Judul "WAHANA POS" (1.900 ms + 60 ms * i, durasi 500 ms ease-out)
        titleView.updateTime(t, easeOut);

        // 5. Teks Loading "Menyiapkan outlet…" (2.400 ms, durasi 500 ms ease-out)
        float loadK = easeOut.getInterpolation(progress(t, 2400f, 500f));
        loadingTextView.setAlpha(loadK);
        loadingTextView.setTranslationY((1f - loadK) * riseOffsetPx);

        // 6. Tagline "PT Wahana Putra Yudha" (2.500 ms, durasi 600 ms ease-out)
        float tagK = easeOut.getInterpolation(progress(t, 2500f, 600f));
        taglineView.setAlpha(tagK);
        taglineView.setTranslationY((1f - tagK) * riseOffsetPx);
    }

    private static float progress(float t, float start, float duration) {
        if (duration <= 0f) return t >= start ? 1f : 0f;
        float p = (t - start) / duration;
        return p < 0f ? 0f : (p > 1f ? 1f : p);
    }

    private static float lerp(float a, float b, float k) {
        return a + (b - a) * k;
    }

    private float dp(float value) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                getResources().getDisplayMetrics()
        );
    }

    /**
     * View khusus untuk menggambar judul "WAHANA POS" per huruf tanpa alokasi objek di onDraw,
     * sambil tetap dibacakan sebagai satu teks utuh oleh layanan aksesibilitas.
     */
    public static class StaggerTitleView extends View {
        private static final float START_BASE_MS = 1900f;
        private static final float STEP_PER_CHAR_MS = 60f;
        private static final float CHAR_DURATION_MS = 500f;

        private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private String titleText = "";
        private int baseColor;
        private float[] charX = new float[0];
        private float[] charAlpha = new float[0];
        private float[] charOffsetY = new float[0];
        private float baselineY = 0f;
        private float risePx = 0f;
        private int measuredTextW = 0;
        private int measuredTextH = 0;

        public StaggerTitleView(Context context) {
            this(context, null);
        }

        public StaggerTitleView(Context context, AttributeSet attrs) {
            this(context, attrs, 0);
        }

        public StaggerTitleView(Context context, AttributeSet attrs, int defStyleAttr) {
            super(context, attrs, defStyleAttr);
            baseColor = context.getColor(R.color.ink);
            float sp26 = TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_SP,
                    26f,
                    context.getResources().getDisplayMetrics()
            );
            textPaint.setTextSize(sp26);
            textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            textPaint.setLetterSpacing(0.08f);
            textPaint.setColor(baseColor);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        }

        public void setText(String text, float riseOffsetPx) {
            this.titleText = text != null ? text : "";
            this.risePx = riseOffsetPx;
            int len = this.titleText.length();
            charX = new float[len];
            charAlpha = new float[len];
            charOffsetY = new float[len];

            for (int i = 0; i < len; i++) {
                charX[i] = textPaint.measureText(this.titleText, 0, i);
                charAlpha[i] = 0f;
                charOffsetY[i] = riseOffsetPx;
            }
            float totalW = len > 0 ? textPaint.measureText(this.titleText, 0, len) : 0f;
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            baselineY = -fm.top;
            measuredTextW = Math.max(1, (int) Math.ceil(totalW));
            measuredTextH = Math.max(1, (int) Math.ceil(fm.bottom - fm.top));

            setContentDescription(this.titleText);
            requestLayout();
            invalidate();
        }

        public void updateTime(float t, TimeInterpolator easeOut) {
            int len = titleText.length();
            for (int i = 0; i < len; i++) {
                float start = START_BASE_MS + STEP_PER_CHAR_MS * i;
                float k = easeOut.getInterpolation(progress(t, start, CHAR_DURATION_MS));
                charAlpha[i] = k;
                charOffsetY[i] = (1f - k) * risePx;
            }
            invalidate();
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            setMeasuredDimension(
                    resolveSize(measuredTextW, widthMeasureSpec),
                    resolveSize(measuredTextH, heightMeasureSpec)
            );
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int len = titleText.length();
            if (len == 0) return;

            float startX = (getWidth() - measuredTextW) * 0.5f;
            int r = Color.red(baseColor);
            int g = Color.green(baseColor);
            int b = Color.blue(baseColor);

            for (int i = 0; i < len; i++) {
                float a = charAlpha[i];
                if (a <= 0.004f) continue;
                char ch = titleText.charAt(i);
                if (ch == ' ') continue;

                textPaint.setColor(Color.argb(Math.round(a * 255f), r, g, b));
                canvas.drawText(titleText, i, i + 1, startX + charX[i], baselineY + charOffsetY[i], textPaint);
            }
        }
    }

    /**
     * Overlay kilau putih pada logo (pita 40% lebar logo, miring 100°, transparan -> putih 0.85 -> transparan),
     * bergerak dari x = -60% ke +130% lebar logo tanpa alokasi objek di onDraw.
     */
    public static class LogoShimmerView extends View {
        private final Paint shimmerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clipPath = new Path();
        private final RectF boundsRect = new RectF();
        private final Matrix shaderMatrix = new Matrix();

        private LinearGradient shimmerShader;
        private float cornerRadiusPx;
        private boolean active = false;
        private float progressK = 0f;

        public LogoShimmerView(Context context) {
            this(context, null);
        }

        public LogoShimmerView(Context context, AttributeSet attrs) {
            this(context, attrs, 0);
        }

        public LogoShimmerView(Context context, AttributeSet attrs, int defStyleAttr) {
            super(context, attrs, defStyleAttr);
            cornerRadiusPx = TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP,
                    40f,
                    context.getResources().getDisplayMetrics()
            );
            shimmerPaint.setStyle(Paint.Style.FILL);
        }

        public void setShimmerState(boolean isActive, float k) {
            if (this.active == isActive && (!isActive || Math.abs(this.progressK - k) < 0.0005f)) {
                return;
            }
            this.active = isActive;
            this.progressK = k;
            invalidate();
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            if (w <= 0 || h <= 0) return;

            boundsRect.set(0f, 0f, w, h);
            clipPath.reset();
            clipPath.addRoundRect(boundsRect, cornerRadiusPx, cornerRadiusPx, Path.Direction.CW);

            // Pita selebar 40% logo, gradien miring 100° (CSS 100deg: vektor arah cos(10°), sin(10°))
            float bandW = 0.40f * w;
            double rad = Math.toRadians(10.0);
            float endX = bandW * (float) Math.cos(rad);
            float endY = bandW * (float) Math.sin(rad);

            shimmerShader = new LinearGradient(
                    0f, 0f, endX, endY,
                    new int[]{0x00FFFFFF, 0x99FFFFFF, 0x00FFFFFF},
                    new float[]{0f, 0.5f, 1f},
                    Shader.TileMode.CLAMP
            );
            shimmerPaint.setShader(shimmerShader);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (!active || shimmerShader == null) return;
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            // Bergerak dari x = -60% ke +130% lebar logo
            float tx = (-0.60f + 1.90f * progressK) * w;
            shaderMatrix.reset();
            shaderMatrix.setTranslate(tx, 0f);
            shimmerShader.setLocalMatrix(shaderMatrix);

            canvas.save();
            canvas.clipPath(clipPath);
            canvas.drawRect(boundsRect, shimmerPaint);
            canvas.restore();
        }
    }
}
