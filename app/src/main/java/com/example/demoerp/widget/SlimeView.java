package com.example.demoerp.widget;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;

import java.util.Random;

/**
 * Maskot slime maroon (Jelly Bulat) untuk layar Login.
 * Satu custom View: semua Paint/Path/Shader dibuat sekali, tidak ada alokasi di onDraw,
 * animasi berhenti saat layar tidak terlihat, dan statis bila animasi sistem dimatikan.
 * Mata selalu melirik titik sentuh/kursor terakhir lewat {@link #lookAtScreen(float, float)}.
 */
public class SlimeView extends View {

    public static final int MODE_IDLE = 0;
    public static final int MODE_USER = 1;
    public static final int MODE_PASS = 2;
    public static final int MODE_ERROR = 3;
    public static final int MODE_SUCCESS = 4;

    // Geometri (dp, titik asal = tengah dasar slime)
    private static final float A = 60f;
    private static final float B = 80f;
    private static final float FB = 0.30f;
    private static final float H = B * (1f + FB);
    private static final float EYE_X = A * 0.36f;
    private static final float EYE_Y = -H * 0.54f;
    private static final float EYE_R = 9.5f;
    private static final float MOUTH_Y = -H * 0.36f;
    private static final float VIEW_H_DP = 184f;
    private static final float BOTTOM_PAD_DP = 16f;
    private static final int N = 84;
    private static final float TAU = (float) (Math.PI * 2.0);

    private static final int[] BASE = {0xFFE8556B, 0xFFB72C47, 0xFF7C1630};
    private static final int[] ERR = {0xFF8F3F52, 0xFF6B2437, 0xFF481424};
    private static final int[] OK = {0xFFF46C80, 0xFFD8283F, 0xFF9E1F3A};
    private static final int DARK = 0xFF2B0E18;
    private static final int[] CONFETTI = {0xFFA0243C, 0xFFEE3124, 0xFFFF8FA3, 0xFF7A1730, 0xFFD62B38, 0xFFFFC2CC};
    private static final float[] STOPS = {0f, 0.45f, 1f};

    private static final int MAXP = 64;
    private static final int P_RECT = 0;
    private static final int P_STAR = 1;

    // Paint & objek yang dipakai ulang
    private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path bodyPath = new Path();
    private final Path tmpPath = new Path();
    private final Path armPath = new Path();
    private final Path starPath = new Path();
    private final RectF rect = new RectF();
    private final float[] pts = new float[N * 2];
    private final int[] loc = new int[2];
    private final Random rnd = new Random();

    private Shader shaderBase;
    private Shader shaderErr;
    private Shader shaderOk;

    // Partikel (pool tetap)
    private final float[] px = new float[MAXP];
    private final float[] py = new float[MAXP];
    private final float[] pvx = new float[MAXP];
    private final float[] pvy = new float[MAXP];
    private final float[] prot = new float[MAXP];
    private final float[] pvr = new float[MAXP];
    private final float[] psz = new float[MAXP];
    private final float[] plife = new float[MAXP];
    private final float[] pmax = new float[MAXP];
    private final float[] pgrav = new float[MAXP];
    private final int[] pcol = new int[MAXP];
    private final int[] ptype = new int[MAXP];

    // State animasi
    private int mode = MODE_IDLE;
    private int baseMode = MODE_IDLE;
    private double modeStartS = 0.0;
    private float st = 0f, sv = 0f;
    private float lx = 0f, ly = 0f;
    private float arms = 0f, peekV = 0f, userPeek = 0f;
    private float moodErr = 0f, moodOk = 0f;
    private float shakeX = 0f, tilt = 0f, jumpY = 0f, jst = 0f;
    private double nextBlinkS = 0.0, blinkStartS = -100.0;
    private double lastTypeS = -100.0;
    private boolean peek = false;
    private boolean hasTarget = false;
    private float targetX = 0f, targetY = 0f;

    private long lastNs = 0L;
    private boolean animating = false;
    private boolean animEnabled = true;

    public SlimeView(Context context) {
        this(context, null);
    }

    public SlimeView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SlimeView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);

        shaderBase = new LinearGradient(0f, -H, 0f, 0f, BASE, STOPS, Shader.TileMode.CLAMP);
        shaderErr = new LinearGradient(0f, -H, 0f, 0f, ERR, STOPS, Shader.TileMode.CLAMP);
        shaderOk = new LinearGradient(0f, -H, 0f, 0f, OK, STOPS, Shader.TileMode.CLAMP);
        shadePaint.setShader(new LinearGradient(0f, -H * 0.4f, 0f, 0f, 0x00460514, 0x4D460514, Shader.TileMode.CLAMP));
        lightPaint.setShader(new RadialGradient(-A * 0.3f, -H * 0.78f, A, 0x38FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));

        outlinePaint.setStyle(Paint.Style.STROKE);
        outlinePaint.setStrokeWidth(1.4f);
        outlinePaint.setColor(0x61460616);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        fillPaint.setStyle(Paint.Style.FILL);
        shadowPaint.setStyle(Paint.Style.FILL);
        modeStartS = System.nanoTime() / 1e9;
        nextBlinkS = modeStartS + 2.5;
    }

    // ===================== API publik =====================

    public int getMode() {
        return mode;
    }

    public void setMode(int m) {
        if (mode == m) return;
        setModeInternal(m);
        invalidate();
    }

    /** Mode dasar (sesuai fokus input) yang dipulihkan setelah animasi error selesai. */
    public void setBaseMode(int m) {
        baseMode = m;
    }

    public void setPeek(boolean p) {
        peek = p;
        invalidate();
    }

    public void markTyping() {
        lastTypeS = System.nanoTime() / 1e9;
    }

    public void poke() {
        sv -= 3f;
        invalidate();
    }

    /** Mata melirik titik layar (koordinat raw layar): sentuhan, kursor, atau posisi kursor teks. */
    public void lookAtScreen(float screenX, float screenY) {
        hasTarget = true;
        targetX = screenX;
        targetY = screenY;
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            poke();
        }
        return false; // tidak menahan event agar scroll tetap normal
    }

    // ===================== lifecycle =====================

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
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(
                resolveSize(Math.round(dp(240f)), widthMeasureSpec),
                resolveSize(Math.round(dp(VIEW_H_DP)), heightMeasureSpec));
    }

    // ===================== logika =====================

    private void setModeInternal(int m) {
        mode = m;
        modeStartS = System.nanoTime() / 1e9;
        if (m == MODE_USER) sv += 3.2f;
        else if (m == MODE_PASS) sv -= 2.6f;
        else if (m == MODE_ERROR) sv -= 5f;
        else if (m == MODE_SUCCESS && animEnabled) burst();
    }

    private void spawn(int type, float x, float y, float vx, float vy, float grav, float size, int color, float life, float vr) {
        for (int i = 0; i < MAXP; i++) {
            if (plife[i] <= 0f) {
                ptype[i] = type;
                px[i] = x;
                py[i] = y;
                pvx[i] = vx;
                pvy[i] = vy;
                pgrav[i] = grav;
                psz[i] = size;
                pcol[i] = color;
                plife[i] = life;
                pmax[i] = life;
                prot[i] = rnd.nextFloat() * TAU;
                pvr[i] = vr;
                return;
            }
        }
    }

    private void burst() {
        float d = getResources().getDisplayMetrics().density;
        float ox = getWidth() / d / 2f;
        float oy = getHeight() / d - BOTTOM_PAD_DP - H * 0.7f;
        for (int i = 0; i < 46; i++) {
            float a = (float) (-Math.PI / 2 + (rnd.nextFloat() - 0.5f) * 2.3f);
            float sp = 110f + rnd.nextFloat() * 190f;
            spawn(P_RECT, ox, oy, (float) Math.cos(a) * sp, (float) Math.sin(a) * sp, 360f,
                    2.5f + rnd.nextFloat() * 2.5f, CONFETTI[i % CONFETTI.length], 2.2f, (rnd.nextFloat() - 0.5f) * 16f);
        }
        for (int i = 0; i < 8; i++) {
            float a = rnd.nextFloat() * TAU;
            float sp = 60f + rnd.nextFloat() * 120f;
            spawn(P_STAR, ox, oy, (float) Math.cos(a) * sp, (float) Math.sin(a) * sp - 60f, 160f,
                    3f + rnd.nextFloat() * 3.5f, rnd.nextBoolean() ? 0xFFEE3124 : 0xFFFF8FA3, 1.4f, (rnd.nextFloat() - 0.5f) * 10f);
        }
    }

    private static float clamp(float v, float a, float b) {
        return Math.max(a, Math.min(b, v));
    }

    private static float smooth(float k) {
        return k * k * (3f - 2f * k);
    }

    private static int mix(int a, int b, float k) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return 0xFF000000 | (Math.round(ar + (br - ar) * k) << 16) | (Math.round(ag + (bg - ag) * k) << 8) | Math.round(ab + (bb - ab) * k);
    }

    private int bodyColor(int i) {
        return mix(mix(BASE[i], ERR[i], moodErr), OK[i], moodOk);
    }

    private void update(double nowS, float dt) {
        float modeT = (float) (nowS - modeStartS);
        if (mode == MODE_ERROR && modeT > 2.4f) {
            setModeInternal(baseMode);
            modeT = 0f;
        }
        float d = getResources().getDisplayMetrics().density;

        // Target lirikan: titik sentuh/kursor terakhir
        float tx = 0f, ty = 0f;
        boolean useTarget = hasTarget && (mode == MODE_IDLE || mode == MODE_USER || (mode == MODE_PASS && peekV > 0.1f));
        if (useTarget) {
            getLocationOnScreen(loc);
            float eyeSx = loc[0] + getWidth() / 2f;
            float eyeSy = loc[1] + getHeight() - dp(BOTTOM_PAD_DP) + EYE_Y * d;
            tx = clamp((targetX - eyeSx) / (100f * d), -1f, 1f);
            ty = clamp((targetY - eyeSy) / (120f * d), -1f, 1f);
        } else if (mode == MODE_USER) {
            ty = 0.6f;
        } else if (mode == MODE_PASS) {
            ty = 0.3f;
        } else if (mode == MODE_SUCCESS) {
            ty = -0.2f;
        }

        if (!animEnabled) {
            lx = tx;
            ly = ty;
            arms = mode == MODE_PASS ? 1f : 0f;
            peekV = (peek && mode == MODE_PASS) ? 1f : 0f;
            userPeek = mode == MODE_USER ? 0.5f : 0f;
            moodErr = mode == MODE_ERROR ? 1f : 0f;
            moodOk = mode == MODE_SUCCESS ? 1f : 0f;
            st = 0f;
            sv = 0f;
            shakeX = 0f;
            tilt = 0f;
            jumpY = 0f;
            jst = 0f;
            return;
        }

        float kl = 1f - (float) Math.exp(-dt * 9f);
        lx += (tx - lx) * kl;
        ly += (ty - ly) * kl;

        float armT = mode == MODE_PASS ? 1f : 0f;
        arms += (armT - arms) * (1f - (float) Math.exp(-dt * (armT > arms ? 13f : 8f)));
        peekV += (((peek && mode == MODE_PASS) ? 1f : 0f) - peekV) * (1f - (float) Math.exp(-dt * 10f));
        boolean typingUser = mode == MODE_USER && (nowS - lastTypeS < 0.85);
        float userPeekT = mode == MODE_USER ? (typingUser ? 1f : 0.45f) : 0f;
        userPeek += (userPeekT - userPeek) * (1f - (float) Math.exp(-dt * (typingUser ? 9f : 5f)));
        moodErr += ((mode == MODE_ERROR ? 1f : 0f) - moodErr) * (1f - (float) Math.exp(-dt * 5f));
        moodOk += ((mode == MODE_SUCCESS ? 1f : 0f) - moodOk) * (1f - (float) Math.exp(-dt * 6f));

        float acc = -180f * st - 14f * sv;
        sv += acc * dt;
        st += sv * dt;

        if (mode == MODE_ERROR) {
            float dec = (float) Math.exp(-modeT * 2.4f);
            shakeX = (float) Math.sin(modeT * 34f) * dec * 13f;
            tilt = (float) Math.sin(modeT * 34f) * dec * 0.09f;
        } else {
            float k = Math.max(0f, 1f - dt * 10f);
            shakeX *= k;
            float tiltTarget = userPeek > 0.01f
                    ? userPeek * (float) Math.tanh(lx * 2.5 - 0.5) * 0.16f
                    : 0f;
            tilt += (tiltTarget - tilt) * (1f - (float) Math.exp(-dt * 7f));
        }

        jumpY = 0f;
        jst = 0f;
        if (mode == MODE_SUCCESS && modeT < 3.1f) {
            float per = 0.62f;
            float p = (modeT % per) / per;
            float hj = 36f * (float) Math.exp(-modeT * 0.42f);
            jumpY = (float) Math.sin(Math.PI * p) * hj;
            jst = 0.12f * (float) Math.cos(Math.PI * p) - 0.2f * (float) Math.exp(-p * per / 0.07f);
        }

        if (nowS > nextBlinkS) {
            blinkStartS = nowS;
            nextBlinkS = nowS + 2.6 + rnd.nextFloat() * 2.6;
        }

        // partikel
        for (int i = 0; i < MAXP; i++) {
            if (plife[i] <= 0f) continue;
            plife[i] -= dt;
            px[i] += pvx[i] * dt;
            py[i] += pvy[i] * dt;
            pvy[i] += pgrav[i] * dt;
            prot[i] += pvr[i] * dt;
            pvx[i] *= (1f - dt * 0.4f);
        }
    }

    // ===================== gambar =====================

    @Override
    protected void onDraw(Canvas canvas) {
        long nowNs = System.nanoTime();
        float dt = lastNs == 0L ? 0.016f : Math.min((nowNs - lastNs) / 1_000_000_000f, 0.05f);
        lastNs = nowNs;
        double nowS = nowNs / 1e9;

        update(nowS, dt);
        render(canvas, nowS);

        if (animating) postInvalidateOnAnimation();
    }

    private void buildBody(float wob, float t) {
        for (int i = 0; i < N; i++) {
            float th = i * TAU / N;
            float s = (float) Math.sin(th);
            float c = (float) Math.cos(th);
            float x = A * c;
            float y;
            if (s >= 0f) {
                y = B * s;
                x *= 1f - 0.06f * s * s;
            } else {
                y = B * s * FB;
                x *= 1f + 0.10f * (-s);
                y += wob * (float) Math.sin(c * 6f + t * 2.4f) * (-s) * 1.6f;
                x += wob * 0.6f * (float) Math.sin(s * 5f + t * 2f);
            }
            pts[i * 2] = x;
            pts[i * 2 + 1] = -(y + FB * B);
        }
        bodyPath.reset();
        bodyPath.moveTo((pts[0] + pts[(N - 1) * 2]) / 2f, (pts[1] + pts[(N - 1) * 2 + 1]) / 2f);
        for (int i = 0; i < N; i++) {
            int j = (i + 1) % N;
            bodyPath.quadTo(pts[i * 2], pts[i * 2 + 1], (pts[i * 2] + pts[j * 2]) / 2f, (pts[i * 2 + 1] + pts[j * 2 + 1]) / 2f);
        }
        bodyPath.close();
    }

    private void drawEye(Canvas c, float x, float y, int kind, float open, int side) {
        float r = EYE_R;
        if (kind == 1) { // happy ^
            strokePaint.setColor(DARK);
            strokePaint.setStrokeWidth(3f);
            rect.set(x - r * 0.85f, y + r * 0.45f - r * 0.85f, x + r * 0.85f, y + r * 0.45f + r * 0.85f);
            c.drawArc(rect, 198f, 144f, false, strokePaint);
            return;
        }
        if (kind == 2) { // > <
            strokePaint.setColor(DARK);
            strokePaint.setStrokeWidth(3f);
            float dd = side < 0 ? 1f : -1f;
            tmpPath.reset();
            tmpPath.moveTo(x - dd * r * 0.8f, y - r * 0.8f);
            tmpPath.lineTo(x + dd * r * 0.7f, y);
            tmpPath.lineTo(x - dd * r * 0.8f, y + r * 0.8f);
            c.drawPath(tmpPath, strokePaint);
            return;
        }
        float ex = x + lx * 4.0f;
        float ey = y + ly * 3.2f;
        fillPaint.setColor(DARK);
        rect.set(ex - r, ey - Math.max(0.6f, r * 1.12f * open), ex + r, ey + Math.max(0.6f, r * 1.12f * open));
        c.drawOval(rect, fillPaint);
        if (open > 0.35f) {
            fillPaint.setColor(0xF2FFFFFF);
            c.drawCircle(ex - r * 0.32f, ey - r * 0.38f, r * 0.34f, fillPaint);
            c.drawCircle(ex + r * 0.32f, ey + r * 0.28f, r * 0.16f, fillPaint);
        }
    }

    private void drawMouth(Canvas c, float t, boolean talking) {
        float my = MOUTH_Y;
        strokePaint.setColor(DARK);
        strokePaint.setStrokeWidth(2.4f);
        fillPaint.setColor(DARK);
        if (mode == MODE_SUCCESS) {
            tmpPath.reset();
            rect.set(-10f, my - 14f, 10f, my + 6f);
            tmpPath.arcTo(rect, 0f, 180f);
            tmpPath.close();
            c.drawPath(tmpPath, fillPaint);
            c.save();
            c.clipPath(tmpPath);
            fillPaint.setColor(0xFFFF7C93);
            rect.set(-6f, my + 1f, 6f, my + 11f);
            c.drawOval(rect, fillPaint);
            c.restore();
        } else if (mode == MODE_ERROR) {
            tmpPath.reset();
            tmpPath.moveTo(-8f, my + 2f);
            tmpPath.quadTo(-4f, my - 5f, 0f, my + 1f);
            tmpPath.quadTo(4f, my + 7f, 8f, my);
            c.drawPath(tmpPath, strokePaint);
        } else if (mode == MODE_USER) {
            float ry = 3f + (talking ? 1.6f * (float) Math.sin(t * 16f) : 0.4f);
            rect.set(-3.4f, my - ry, 3.4f, my + ry);
            c.drawOval(rect, fillPaint);
        } else {
            rect.set(-6f, my - 8.5f, 6f, my + 3.5f);
            c.drawArc(rect, 27f, 126f, false, strokePaint);
        }
    }

    private void render(Canvas canvas, double nowS) {
        float t = (float) (nowS % 10000.0);
        float d = getResources().getDisplayMetrics().density;
        float cx = getWidth() / 2f;
        float baseY = getHeight() - dp(BOTTOM_PAD_DP);

        float breath = animEnabled ? 0.022f * (float) Math.sin(t * 2.3f) : 0f;
        float stt = st + jst + breath + userPeek * 0.035f;
        float sx = 1f - stt * 0.6f;
        float sy = 1f + stt;
        float leanX = mode == MODE_ERROR ? 0f : tilt * 14f;

        // bayangan lantai
        float sa = 0.24f * (1f - clamp(jumpY / 60f, 0f, 0.8f));
        shadowPaint.setColor((Math.round(sa * 255f) << 24) | 0x005A0F23);
        float srx = A * 0.92f * (1f - jumpY / 130f) * d;
        float sry = 6.5f * (1f - jumpY / 150f) * d;
        float shCx = cx + (shakeX * 0.6f + leanX * 0.5f) * d;
        rect.set(shCx - srx, baseY + 3f * d - sry, shCx + srx, baseY + 3f * d + sry);
        canvas.drawOval(rect, shadowPaint);

        canvas.save();
        canvas.translate(cx + (shakeX + leanX) * d, baseY - jumpY * d);
        canvas.rotate((float) Math.toDegrees(tilt));
        canvas.scale(d * sx, d * sy);

        // badan
        buildBody(1.2f + moodOk * 1.4f + Math.abs(sv) * 0.25f, t);
        bodyPaint.setShader(shaderBase);
        bodyPaint.setAlpha(255);
        canvas.drawPath(bodyPath, bodyPaint);
        if (moodErr > 0.01f) {
            bodyPaint.setShader(shaderErr);
            bodyPaint.setAlpha(Math.round(moodErr * 255f));
            canvas.drawPath(bodyPath, bodyPaint);
        }
        if (moodOk > 0.01f) {
            bodyPaint.setShader(shaderOk);
            bodyPaint.setAlpha(Math.round(moodOk * 255f));
            canvas.drawPath(bodyPath, bodyPaint);
        }
        canvas.drawPath(bodyPath, shadePaint);
        canvas.drawPath(bodyPath, lightPaint);
        canvas.drawPath(bodyPath, outlinePaint);

        // kilau
        canvas.save();
        canvas.translate(-A * 0.42f, -H * 0.80f);
        canvas.rotate(-31.5f);
        fillPaint.setColor(0x75FFFFFF);
        rect.set(-A * 0.2f, -H * 0.085f, A * 0.2f, H * 0.085f);
        canvas.drawOval(rect, fillPaint);
        canvas.restore();
        fillPaint.setColor(0xB3FFFFFF);
        canvas.drawCircle(-A * 0.16f, -H * 0.90f, 2.8f, fillPaint);

        // pipi merona
        fillPaint.setColor((Math.round((0.42f + 0.28f * moodOk) * 255f) << 24) | 0x00FF8CA5);
        for (int s = -1; s <= 1; s += 2) {
            float bxp = s * (EYE_X + EYE_R * 1.55f);
            float byp = EYE_Y + EYE_R * 1.55f;
            rect.set(bxp - EYE_R, byp - EYE_R * 0.55f, bxp + EYE_R, byp + EYE_R * 0.55f);
            canvas.drawOval(rect, fillPaint);
        }

        // mata & mulut
        float open = 1f;
        if (animEnabled) {
            float bt = (float) (nowS - blinkStartS);
            if (bt < 0.16f) open = 1f - (float) Math.sin(bt / 0.16f * Math.PI);
        }
        int kind = mode == MODE_SUCCESS ? 1 : (mode == MODE_ERROR ? 2 : 0);
        drawEye(canvas, -EYE_X, EYE_Y, kind, open, -1);
        drawEye(canvas, EYE_X, EYE_Y, kind, open, 1);
        drawMouth(canvas, t, nowS - lastTypeS < 0.3);

        // tangan
        float e = smooth(clamp(arms, 0f, 1f));
        float hr = EYE_R * 1.75f;
        int armCol = bodyColor(1);
        int handHi = bodyColor(0);
        for (int s = -1; s <= 1; s += 2) {
            float shx = s * A * 0.78f;
            float shy = -H * 0.30f;
            float rx = s * A * 1.0f + (float) Math.sin(t * 2f + s) * 1.2f;
            float ry = -H * 0.17f + (float) Math.sin(t * 2.4f + s) * 1.6f;
            float cx2 = s * EYE_X + s * 1.5f;
            float cy2 = EYE_Y + 1f;
            float hx = rx + (cx2 - rx) * e;
            float hy = ry + (cy2 - ry) * e;
            if (userPeek > 0.01f && s * tilt > 0f) {
                hy -= Math.abs(tilt) * 28f * userPeek;
                hx -= s * Math.abs(tilt) * 14f * userPeek;
            }
            if (s < 0) {
                hx -= peekV * hr * 1.6f;
                hy += peekV * hr * 0.6f;
            }
            float rad = hr * 0.72f + (hr - hr * 0.72f) * e;
            strokePaint.setColor(armCol);
            strokePaint.setStrokeWidth(rad * 1.05f);
            armPath.reset();
            armPath.moveTo(shx, shy);
            armPath.quadTo((shx + hx) / 2f + s * 6f * e, (shy + hy) / 2f + 4f, hx, hy);
            canvas.drawPath(armPath, strokePaint);
            fillPaint.setColor(armCol);
            canvas.drawCircle(hx, hy, rad, fillPaint);
            fillPaint.setColor(handHi);
            fillPaint.setAlpha(150);
            canvas.drawCircle(hx - rad * 0.25f, hy - rad * 0.3f, rad * 0.62f, fillPaint);
            fillPaint.setAlpha(255);
            strokePaint.setColor(0x61460616);
            strokePaint.setStrokeWidth(1.3f);
            canvas.drawCircle(hx, hy, rad, strokePaint);
            fillPaint.setColor(0x66FFFFFF);
            canvas.save();
            canvas.translate(hx - rad * 0.3f, hy - rad * 0.4f);
            canvas.rotate(-28f);
            rect.set(-rad * 0.28f, -rad * 0.17f, rad * 0.28f, rad * 0.17f);
            canvas.drawOval(rect, fillPaint);
            canvas.restore();
        }

        // keringat saat salah
        if (moodErr > 0.15f) {
            float dy = (t * 26f) % 34f;
            float sxp = A * 0.66f;
            float syp = -H * 0.78f + dy;
            fillPaint.setColor((Math.round(moodErr * 255f) << 24) | 0x00BFD2F2);
            tmpPath.reset();
            tmpPath.moveTo(sxp, syp - 9f);
            tmpPath.quadTo(sxp + 7f, syp + 1f, sxp, syp + 5f);
            tmpPath.quadTo(sxp - 7f, syp + 1f, sxp, syp - 9f);
            canvas.drawPath(tmpPath, fillPaint);
        }
        canvas.restore();

        // partikel confetti & bintang
        canvas.save();
        canvas.scale(d, d);
        for (int i = 0; i < MAXP; i++) {
            if (plife[i] <= 0f) continue;
            float a = Math.min(1f, plife[i] / pmax[i] * 3f);
            fillPaint.setColor(pcol[i]);
            fillPaint.setAlpha(Math.round(a * 255f));
            canvas.save();
            canvas.translate(px[i], py[i]);
            canvas.rotate((float) Math.toDegrees(prot[i]));
            float s = psz[i];
            if (ptype[i] == P_RECT) {
                canvas.drawRect(-s, -s * 0.5f, s, s * 0.5f, fillPaint);
            } else {
                starPath.reset();
                starPath.moveTo(0f, -s * 1.6f);
                starPath.quadTo(0f, 0f, s * 1.6f, 0f);
                starPath.quadTo(0f, 0f, 0f, s * 1.6f);
                starPath.quadTo(0f, 0f, -s * 1.6f, 0f);
                starPath.quadTo(0f, 0f, 0f, -s * 1.6f);
                canvas.drawPath(starPath, fillPaint);
            }
            canvas.restore();
        }
        fillPaint.setAlpha(255);
        canvas.restore();
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
}
