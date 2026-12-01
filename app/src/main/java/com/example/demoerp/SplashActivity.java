package com.example.demoerp;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewPropertyAnimator;
import android.view.animation.DecelerateInterpolator;

import com.example.demoerp.widget.DotsLoadingView;
import com.example.demoerp.widget.NeuLayout;
import com.example.demoerp.widget.WindowHelper;

/**
 * Splash Screen:
 * - Kotak logo timbul (0 -> bayangan penuh 8dp/blur 18, 1.100 ms ease-out)
 * - Judul & tagline fade + naik 20 dp (tunda 500 ms, durasi 600 ms)
 * - Pindah otomatis ke Login setelah 2.000 ms (berhenti saat ke background, mulai lagi saat kembali)
 */
public class SplashActivity extends Activity {

    private static final long SPLASH_DURATION_MS = 2000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private NeuLayout logoBox;
    private View titleGroup;
    private DotsLoadingView dotsView;

    private ValueAnimator shadowAnimator;
    private ViewPropertyAnimator titleAnimator;
    private boolean navigated = false;

    private final Runnable navigateRunnable = () -> {
        if (isFinishing() || isDestroyed() || navigated) return;
        navigated = true;
        Intent intent = new Intent(SplashActivity.this, LoginActivity.class);
        startActivity(intent);
        finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        View root = findViewById(R.id.splashRoot);
        WindowHelper.setupSystemBarsAndInsets(this, root);

        logoBox = findViewById(R.id.splashLogoBox);
        titleGroup = findViewById(R.id.splashTitleGroup);
        dotsView = findViewById(R.id.splashDots);

        startEntranceAnimations();
    }

    private void startEntranceAnimations() {
        logoBox.setShadowProgress(0f);
        shadowAnimator = ValueAnimator.ofFloat(0f, 1f);
        shadowAnimator.setDuration(1100L);
        shadowAnimator.setInterpolator(new DecelerateInterpolator());
        shadowAnimator.addUpdateListener(anim -> {
            if (logoBox != null) {
                logoBox.setShadowProgress((float) anim.getAnimatedValue());
            }
        });
        shadowAnimator.start();

        float startOffsetPx = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                20f,
                getResources().getDisplayMetrics()
        );
        titleGroup.setAlpha(0f);
        titleGroup.setTranslationY(startOffsetPx);
        titleAnimator = titleGroup.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(500L)
                .setDuration(600L)
                .setInterpolator(new DecelerateInterpolator());
        titleAnimator.start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!navigated) {
            handler.removeCallbacks(navigateRunnable);
            handler.postDelayed(navigateRunnable, SPLASH_DURATION_MS);
        }
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(navigateRunnable);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (shadowAnimator != null) {
            shadowAnimator.cancel();
            shadowAnimator = null;
        }
        if (titleAnimator != null) {
            titleAnimator.cancel();
            titleAnimator = null;
        }
        if (dotsView != null) {
            dotsView.stopAnimation();
        }
        super.onDestroy();
    }
}
