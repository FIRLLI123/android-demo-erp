package com.example.demoerp;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.ViewPropertyAnimator;
import android.view.animation.Animation;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.PathInterpolator;
import android.view.animation.TranslateAnimation;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ViewFlipper;

import com.example.demoerp.widget.AnimatedBarView;
import com.example.demoerp.widget.GlassTabBar;
import com.example.demoerp.widget.SalesChartView;
import com.example.demoerp.widget.SkeletonView;
import com.example.demoerp.widget.TargetRingView;
import com.example.demoerp.widget.WindowHelper;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Dashboard utama WAHANA POS:
 * - Kartu informasi Sales (ID Sales, Nama, Cluster - hardcode contoh rapi)
 * - Kartu Penjualan dengan count-up & grafik 7 hari
 * - Target Hari Ini (Cincin Target tanpa bar per produk)
 * - Stok Barang, Banner otomatis, dan 5 Menu (Order, Stok Sales, PNL, History, Outlet)
 */
public class DashboardActivity extends Activity {

    private static final String STATE_ACTIVE_TAB = "state_active_tab";
    private static final String STATE_SKELETON_DONE = "state_skeleton_done";

    private static final long SKELETON_DURATION_MS = 1800L;
    private static final long TAB_TRANSITION_MS = 280L;
    private static final long STATS_BAR_DURATION_MS = 1000L;
    private static final int BANNER_FLIP_INTERVAL_MS = 3500;
    private static final long BANNER_SLIDE_DURATION_MS = 600L;

    // Data Sales Hardcode (Sementara Fase Desain)
    private static final String HARDCODED_SALES_ID = "SLS-001";
    private static final String HARDCODED_SALES_NAME = "Rian Hidayat";
    private static final String HARDCODED_SALES_CLUSTER = "Bogor";

    // Data contoh Penjualan & Target (49 pcs = Rp 1.250.000 dari target Rp 1.500.000 -> 83%)
    private static final int TODAY_PCS_SOLD = 49;
    private static final long TODAY_OMZET = 1_250_000L;
    private static final long TARGET_OMZET = 1_500_000L;
    private static final float[] WEEKLY_OMZET = {
            780_000f, 945_000f, 1_200_000f, 1_500_000f, 1_320_000f, 900_000f, 1_250_000f
    };

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final NumberFormat rupiahFormat = NumberFormat.getInstance(new Locale("id", "ID"));

    private ScrollView scrollView;
    private SkeletonView skeletonView;
    private GlassTabBar glassTabBar;
    private View[] tabContainers;

    private TextView textPcsSold;
    private TextView textTodayOmzet;
    private SalesChartView salesChartView;
    private TargetRingView targetRingView;
    private ViewFlipper bannerFlipper;
    private final List<AnimatedBarView> statsChartBars = new ArrayList<>();

    private ValueAnimator salesCounterAnimator;
    private ViewPropertyAnimator activeTabAnimator;
    private Toast activeToast;

    private int activeTab = 0;
    private boolean skeletonDone = false;
    private boolean isResumedState = false;

    private final Runnable finishSkeletonRunnable = () -> {
        if (isFinishing() || isDestroyed()) return;
        skeletonDone = true;
        if (skeletonView != null) {
            skeletonView.stopAnimation();
            skeletonView.setVisibility(View.GONE);
        }
        showTabContent(activeTab, true);
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        View root = findViewById(R.id.dashboardRoot);
        WindowHelper.setupSystemBarsAndInsets(this, root);

        scrollView = findViewById(R.id.dashboardScroll);
        skeletonView = findViewById(R.id.skeletonView);
        glassTabBar = findViewById(R.id.glassTabBar);
        salesChartView = findViewById(R.id.salesChartView);
        targetRingView = findViewById(R.id.targetRingView);
        bannerFlipper = findViewById(R.id.bannerFlipper);

        tabContainers = new View[]{
                findViewById(R.id.tabHome),
                findViewById(R.id.tabStats),
                findViewById(R.id.tabNotif),
                findViewById(R.id.tabProfile)
        };

        if (savedInstanceState != null) {
            activeTab = savedInstanceState.getInt(STATE_ACTIVE_TAB, 0);
            skeletonDone = true;
        }

        bindSalesIdentityInfo();
        bindSalesAndTargetSummary();
        setupBannerFlipper();
        setupMenuClicks();
        populateDailyOmzetChart();

        View btnLogout = findViewById(R.id.btnLogout);
        btnLogout.setOnClickListener(v -> {
            Intent intent = new Intent(DashboardActivity.this, LoginActivity.class);
            startActivity(intent);
            finish();
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        });

        glassTabBar.setSelectedTabImmediate(activeTab);
        glassTabBar.setOnTabSelectedListener(index -> {
            activeTab = index;
            if (skeletonDone) {
                showTabContent(index, true);
            }
        });

        if (skeletonDone) {
            skeletonView.stopAnimation();
            skeletonView.setVisibility(View.GONE);
            showTabContent(activeTab, false);
        } else {
            skeletonView.setVisibility(View.VISIBLE);
            for (View tab : tabContainers) {
                tab.setVisibility(View.GONE);
            }
            handler.postDelayed(finishSkeletonRunnable, SKELETON_DURATION_MS);
        }
    }

    /**
     * Tampilkan informasi Sales (ID Sales, Nama, Cluster) secara ringkas di Kartu Grafik & Profil.
     */
    private void bindSalesIdentityInfo() {
        TextView textGreeting = findViewById(R.id.textGreeting);
        TextView textSalesId = findViewById(R.id.textSalesId);
        TextView textSalesName = findViewById(R.id.textSalesName);
        TextView textSalesCluster = findViewById(R.id.textSalesCluster);
        TextView textProfileName = findViewById(R.id.textProfileName);
        TextView textProfileSub = findViewById(R.id.textProfileSub);

        textGreeting.setText(R.string.app_name);
        textSalesId.setText(HARDCODED_SALES_ID);
        textSalesName.setText(HARDCODED_SALES_NAME);
        textSalesCluster.setText("Cluster " + HARDCODED_SALES_CLUSTER);

        textProfileName.setText(HARDCODED_SALES_NAME);
        textProfileSub.setText(HARDCODED_SALES_ID + " • Cluster " + HARDCODED_SALES_CLUSTER);
    }

    /**
     * Hitung total pcs terjual, omzet hari ini, dan persen target omzet.
     */
    private void bindSalesAndTargetSummary() {
        textPcsSold = findViewById(R.id.textPcsSold);
        textTodayOmzet = findViewById(R.id.textTodayOmzet);
        TextView textTargetStatus = findViewById(R.id.textTargetStatus);
        TextView textTargetFrom = findViewById(R.id.textTargetFrom);

        textPcsSold.setText(getString(R.string.pcs_sold, TODAY_PCS_SOLD));
        textTodayOmzet.setText(formatRupiah(TODAY_OMZET));
        salesChartView.setValues(WEEKLY_OMZET);

        int omzetPercent = TARGET_OMZET <= 0L
                ? 0
                : Math.min(100, Math.round((TODAY_OMZET * 100f) / TARGET_OMZET));
        targetRingView.setTargetPercent(omzetPercent);

        if (TODAY_OMZET >= TARGET_OMZET) {
            textTargetStatus.setText(R.string.target_reached);
        } else {
            long shortfall = TARGET_OMZET - TODAY_OMZET;
            textTargetStatus.setText(getString(R.string.target_shortfall, formatRupiah(shortfall)));
        }
        textTargetFrom.setText(getString(R.string.target_from, formatRupiah(TARGET_OMZET)));
    }

    private void setupBannerFlipper() {
        final float radiusPx = dp(18f);
        bannerFlipper.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radiusPx);
            }
        });
        bannerFlipper.setClipToOutline(true);
        bannerFlipper.setFlipInterval(BANNER_FLIP_INTERVAL_MS);

        PathInterpolator easeInterpolator = new PathInterpolator(0.25f, 0.1f, 0.25f, 1f);

        TranslateAnimation inFromRight = new TranslateAnimation(
                Animation.RELATIVE_TO_PARENT, 1f,
                Animation.RELATIVE_TO_PARENT, 0f,
                Animation.RELATIVE_TO_PARENT, 0f,
                Animation.RELATIVE_TO_PARENT, 0f
        );
        inFromRight.setDuration(BANNER_SLIDE_DURATION_MS);
        inFromRight.setInterpolator(easeInterpolator);

        TranslateAnimation outToLeft = new TranslateAnimation(
                Animation.RELATIVE_TO_PARENT, 0f,
                Animation.RELATIVE_TO_PARENT, -1f,
                Animation.RELATIVE_TO_PARENT, 0f,
                Animation.RELATIVE_TO_PARENT, 0f
        );
        outToLeft.setDuration(BANNER_SLIDE_DURATION_MS);
        outToLeft.setInterpolator(easeInterpolator);

        bannerFlipper.setInAnimation(inFromRight);
        bannerFlipper.setOutAnimation(outToLeft);
    }

    /**
     * Pasang listener untuk 5 menu utama: Order, Stok Sales, PNL, History, Outlet.
     */
    private void setupMenuClicks() {
        int[] menuIds = {
                R.id.menuOrder,
                R.id.menuStokSales,
                R.id.menuPnl,
                R.id.menuHistory,
                R.id.menuOutlet
        };
        String[] menuNames = {
                "Order",
                "Stok Sales",
                "PNL",
                "History",
                "Outlet"
        };

        for (int i = 0; i < menuIds.length; i++) {
            View item = findViewById(menuIds[i]);
            final String name = menuNames[i];
            item.setContentDescription(name);
            item.setOnClickListener(v -> {
                if (activeToast != null) {
                    activeToast.cancel();
                }
                activeToast = Toast.makeText(
                        DashboardActivity.this,
                        getString(R.string.coming_soon, name),
                        Toast.LENGTH_SHORT
                );
                activeToast.show();
            });
        }
    }

    private void populateDailyOmzetChart() {
        LinearLayout container = findViewById(R.id.chartContainer);
        container.removeAllViews();
        statsChartBars.clear();

        String[] days = {"Rab", "Kam", "Jum", "Sab", "Min", "Sen", "Sel"};
        int[] percents = {52, 63, 80, 100, 88, 60, 83};
        String[] values = {"780 rb", "945 rb", "1,2 jt", "1,5 jt", "1,32 jt", "900 rb", "1,25 jt"};

        int colorInk = getColor(R.color.ink);
        int colorSecondary = getColor(R.color.text_secondary);
        Typeface mediumTypeface = Typeface.create("sans-serif-medium", Typeface.NORMAL);

        int padVertical = dpInt(7f);
        int dayWidth = dpInt(34f);
        int barHeight = dpInt(9f);
        int valWidth = dpInt(54f);
        int gapH = dpInt(8f);

        for (int i = 0; i < days.length; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, padVertical, 0, padVertical);

            TextView tvDay = new TextView(this);
            tvDay.setLayoutParams(new LinearLayout.LayoutParams(dayWidth, LinearLayout.LayoutParams.WRAP_CONTENT));
            tvDay.setText(days[i]);
            tvDay.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            tvDay.setTextColor(colorSecondary);

            AnimatedBarView barView = new AnimatedBarView(this);
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(0, barHeight, 1f);
            barLp.setMarginStart(gapH);
            barLp.setMarginEnd(gapH);
            barView.setLayoutParams(barLp);
            barView.setTargetPercent(percents[i]);

            TextView tvVal = new TextView(this);
            tvVal.setLayoutParams(new LinearLayout.LayoutParams(valWidth, LinearLayout.LayoutParams.WRAP_CONTENT));
            tvVal.setGravity(Gravity.END);
            tvVal.setText(values[i]);
            tvVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            tvVal.setTypeface(mediumTypeface);
            tvVal.setTextColor(colorInk);

            row.addView(tvDay);
            row.addView(barView);
            row.addView(tvVal);

            container.addView(row);
            statsChartBars.add(barView);
        }
    }

    private void showTabContent(int tabIndex, boolean animate) {
        if (activeTabAnimator != null) {
            activeTabAnimator.cancel();
            activeTabAnimator = null;
        }
        if (salesCounterAnimator != null) {
            salesCounterAnimator.cancel();
            salesCounterAnimator = null;
        }

        scrollView.scrollTo(0, 0);

        for (int i = 0; i < tabContainers.length; i++) {
            View v = tabContainers[i];
            if (i == tabIndex) {
                v.setVisibility(View.VISIBLE);
                if (animate && ValueAnimator.areAnimatorsEnabled()) {
                    float offsetPx = dp(20f);
                    v.setAlpha(0f);
                    v.setTranslationY(offsetPx);
                    activeTabAnimator = v.animate()
                            .alpha(1f)
                            .translationY(0f)
                            .setDuration(TAB_TRANSITION_MS)
                            .setInterpolator(new PathInterpolator(0.16f, 1f, 0.3f, 1f));
                    activeTabAnimator.start();
                } else {
                    v.setAlpha(1f);
                    v.setTranslationY(0f);
                }
            } else {
                v.setVisibility(View.GONE);
            }
        }

        updateRepeatingHomeAnimations();

        if (tabIndex == 0) {
            playHomeChartsMotion();
        } else if (tabIndex == 1) {
            playStatsChartMotion();
        }
    }

    private void playHomeChartsMotion() {
        playSalesCounterMotion();
        if (salesChartView != null) {
            salesChartView.playMotion();
        }
        if (targetRingView != null) {
            targetRingView.playMotion();
        }
    }

    private void playSalesCounterMotion() {
        if (salesCounterAnimator != null) {
            salesCounterAnimator.cancel();
            salesCounterAnimator = null;
        }
        if (textTodayOmzet == null || textPcsSold == null) return;

        if (!ValueAnimator.areAnimatorsEnabled()) {
            textTodayOmzet.setText(formatRupiah(TODAY_OMZET));
            textPcsSold.setText(getString(R.string.pcs_sold, TODAY_PCS_SOLD));
            return;
        }

        textTodayOmzet.setText(formatRupiah(0L));
        textPcsSold.setText(getString(R.string.pcs_sold, 0));

        final int[] lastPcs = {-1};
        salesCounterAnimator = ValueAnimator.ofFloat(0f, 1f);
        salesCounterAnimator.setDuration(1600L);
        salesCounterAnimator.setInterpolator(new DecelerateInterpolator());
        salesCounterAnimator.addUpdateListener(anim -> {
            float f = (float) anim.getAnimatedValue();
            long curOmzet = Math.round(TODAY_OMZET * f);
            int curPcs = Math.round(TODAY_PCS_SOLD * f);

            textTodayOmzet.setText("Rp " + rupiahFormat.format(curOmzet));
            if (curPcs != lastPcs[0]) {
                lastPcs[0] = curPcs;
                textPcsSold.setText(getString(R.string.pcs_sold, curPcs));
            }
        });
        salesCounterAnimator.start();
    }

    private void playStatsChartMotion() {
        for (int i = 0; i < statsChartBars.size(); i++) {
            statsChartBars.get(i).playMotion(STATS_BAR_DURATION_MS, i * 45L);
        }
    }

    private void updateRepeatingHomeAnimations() {
        boolean homeVisibleAndActive = isResumedState
                && skeletonDone
                && activeTab == 0
                && ValueAnimator.areAnimatorsEnabled();

        if (salesChartView != null) {
            salesChartView.setHostActive(homeVisibleAndActive);
        }
        if (bannerFlipper != null) {
            if (homeVisibleAndActive) {
                if (!bannerFlipper.isFlipping()) {
                    bannerFlipper.startFlipping();
                }
            } else {
                if (bannerFlipper.isFlipping()) {
                    bannerFlipper.stopFlipping();
                }
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        isResumedState = true;
        updateRepeatingHomeAnimations();
    }

    @Override
    protected void onPause() {
        isResumedState = false;
        updateRepeatingHomeAnimations();
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_ACTIVE_TAB, activeTab);
        outState.putBoolean(STATE_SKELETON_DONE, true);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (activeTabAnimator != null) {
            activeTabAnimator.cancel();
            activeTabAnimator = null;
        }
        if (salesCounterAnimator != null) {
            salesCounterAnimator.cancel();
            salesCounterAnimator = null;
        }
        if (skeletonView != null) {
            skeletonView.stopAnimation();
        }
        if (salesChartView != null) {
            salesChartView.stopAllAnimations();
        }
        if (targetRingView != null) {
            targetRingView.stopAnimation();
        }
        for (AnimatedBarView bar : statsChartBars) {
            bar.stopAnimation();
        }
        if (bannerFlipper != null && bannerFlipper.isFlipping()) {
            bannerFlipper.stopFlipping();
        }
        if (glassTabBar != null) {
            glassTabBar.stopSpringLoop();
        }
        if (activeToast != null) {
            activeToast.cancel();
            activeToast = null;
        }
        super.onDestroy();
    }

    private String formatRupiah(long amount) {
        return "Rp " + rupiahFormat.format(amount);
    }

    private float dp(float value) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                getResources().getDisplayMetrics()
        );
    }

    private int dpInt(float value) {
        return Math.round(dp(value));
    }
}
