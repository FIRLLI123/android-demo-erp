package com.example.demoerp;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.Layout;
import android.text.TextWatcher;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import com.example.demoerp.widget.DotsLoadingView;
import com.example.demoerp.widget.LoginBackgroundView;
import com.example.demoerp.widget.NeuLayout;
import com.example.demoerp.widget.SlimeView;
import com.example.demoerp.widget.WindowHelper;

/**
 * Layar Login:
 * - Background garis kontur mengalir & maskot slime maroon interaktif
 * - Mata slime selalu melirik titik sentuh/kursor aktif maupun posisi kursor teks
 * - Reaksi fokus ID kasir, fokus PIN + intip PIN, error getar, dan confetti sukses
 */
public class LoginActivity extends Activity {

    public static final String EXTRA_USER_ID = "extra_user_id";
    private static final String DEMO_PIN = "123456";
    private static final long LOGIN_LOADING_MS = 1000L;
    private static final long SUCCESS_CELEBRATION_MS = 1300L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final int[] tempLoc = new int[2];

    private LoginBackgroundView loginBackground;
    private View loginFormContent;
    private SlimeView slimeView;
    private NeuLayout boxUserId;
    private NeuLayout boxPin;
    private EditText inputUserId;
    private EditText inputPin;
    private ImageButton btnTogglePin;
    private TextView textLoginError;
    private NeuLayout btnLogin;
    private TextView textBtnLogin;
    private DotsLoadingView dotsBtnLogin;

    private boolean pinVisible = false;
    private boolean isSubmitting = false;
    private Runnable submitRunnable;
    private Runnable navigateRunnable;
    private ObjectAnimator activeShakeAnimator;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        View root = findViewById(R.id.loginRoot);
        WindowHelper.setupSystemBarsAndInsets(this, root);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);

        loginBackground = findViewById(R.id.loginBackground);
        loginFormContent = findViewById(R.id.loginFormContent);
        slimeView = findViewById(R.id.slimeView);
        boxUserId = findViewById(R.id.boxUserId);
        boxPin = findViewById(R.id.boxPin);
        inputUserId = findViewById(R.id.inputUserId);
        inputPin = findViewById(R.id.inputPin);
        btnTogglePin = findViewById(R.id.btnTogglePin);
        textLoginError = findViewById(R.id.textLoginError);
        btnLogin = findViewById(R.id.btnLogin);
        textBtnLogin = findViewById(R.id.textBtnLogin);
        dotsBtnLogin = findViewById(R.id.dotsBtnLogin);

        // Pastikan typeface PIN tetap sans-serif meskipun mode password
        inputPin.setTypeface(Typeface.DEFAULT);
        inputPin.setTransformationMethod(PasswordTransformationMethod.getInstance());

        setupFocusAndTypingInteractions();

        btnTogglePin.setOnClickListener(v -> togglePinVisibility());

        inputPin.setOnEditorActionListener((v, actionId, event) -> {
            boolean isDone = actionId == EditorInfo.IME_ACTION_DONE
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN);
            if (isDone) {
                attemptLogin();
                return true;
            }
            return false;
        });

        btnLogin.setOnClickListener(v -> attemptLogin());
    }

    private void setupFocusAndTypingInteractions() {
        View.OnClickListener clearFocusListener = v -> {
            if (isSubmitting) return;
            if (inputUserId.hasFocus() || inputPin.hasFocus()) {
                loginFormContent.requestFocus();
                hideKeyboard();
                syncSlimeToFocus();
            }
        };
        loginFormContent.setOnClickListener(clearFocusListener);
        slimeView.setOnClickListener(clearFocusListener);

        View.OnFocusChangeListener focusListener = (v, hasFocus) -> {
            if (isSubmitting) return;
            syncSlimeToFocus();
            if (hasFocus && v == inputUserId) {
                inputUserId.post(() -> lookAtInputCursor(inputUserId));
            } else if (hasFocus && v == inputPin && pinVisible) {
                inputPin.post(() -> lookAtInputCursor(inputPin));
            }
        };
        inputUserId.setOnFocusChangeListener(focusListener);
        inputPin.setOnFocusChangeListener(focusListener);

        inputUserId.setOnClickListener(v -> {
            if (!isSubmitting) {
                inputUserId.post(() -> lookAtInputCursor(inputUserId));
            }
        });

        inputUserId.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                clearInlineError();
                if (isSubmitting) return;
                if (inputUserId.hasFocus()) {
                    slimeView.setBaseMode(SlimeView.MODE_USER);
                    if (slimeView.getMode() != SlimeView.MODE_USER) {
                        slimeView.setMode(SlimeView.MODE_USER);
                    }
                    slimeView.markTyping();
                    inputUserId.post(() -> lookAtInputCursor(inputUserId));
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        inputPin.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                clearInlineError();
                if (isSubmitting) return;
                if (inputPin.hasFocus()) {
                    slimeView.setBaseMode(SlimeView.MODE_PASS);
                    if (slimeView.getMode() != SlimeView.MODE_PASS) {
                        slimeView.setMode(SlimeView.MODE_PASS);
                    }
                    if (pinVisible) {
                        inputPin.post(() -> lookAtInputCursor(inputPin));
                    }
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void clearInlineError() {
        if (!textLoginError.getText().toString().isEmpty()) {
            textLoginError.setText("");
        }
    }

    private void syncSlimeToFocus() {
        if (inputUserId.hasFocus()) {
            slimeView.setBaseMode(SlimeView.MODE_USER);
            slimeView.setMode(SlimeView.MODE_USER);
        } else if (inputPin.hasFocus()) {
            slimeView.setBaseMode(SlimeView.MODE_PASS);
            slimeView.setMode(SlimeView.MODE_PASS);
            slimeView.setPeek(pinVisible);
        } else {
            slimeView.setBaseMode(SlimeView.MODE_IDLE);
            slimeView.setMode(SlimeView.MODE_IDLE);
        }
    }

    private void lookAtInputCursor(EditText editText) {
        if (editText == null || slimeView == null || !editText.isAttachedToWindow()) return;
        editText.getLocationOnScreen(tempLoc);
        Layout layout = editText.getLayout();
        float caretX;
        float caretY;
        if (layout != null) {
            int sel = Math.max(0, Math.min(editText.getSelectionEnd(), editText.getText().length()));
            int line = layout.getLineForOffset(sel);
            float horiz = layout.getPrimaryHorizontal(sel);
            caretX = tempLoc[0] + editText.getTotalPaddingLeft() + horiz - editText.getScrollX();
            caretY = tempLoc[1] + editText.getTotalPaddingTop()
                    + (layout.getLineTop(line) + layout.getLineBottom(line)) * 0.5f - editText.getScrollY();
        } else {
            caretX = tempLoc[0] + editText.getWidth() * 0.25f;
            caretY = tempLoc[1] + editText.getHeight() * 0.5f;
        }
        slimeView.lookAtScreen(caretX, caretY);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (slimeView != null && !isSubmitting) {
            int action = ev.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN
                    || action == MotionEvent.ACTION_MOVE
                    || action == MotionEvent.ACTION_POINTER_DOWN) {
                slimeView.lookAtScreen(ev.getRawX(), ev.getRawY());
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent ev) {
        if (slimeView != null && !isSubmitting) {
            int action = ev.getActionMasked();
            if (action == MotionEvent.ACTION_HOVER_MOVE
                    || action == MotionEvent.ACTION_HOVER_ENTER) {
                slimeView.lookAtScreen(ev.getRawX(), ev.getRawY());
            }
        }
        return super.dispatchGenericMotionEvent(ev);
    }

    private void togglePinVisibility() {
        if (isSubmitting) return;
        int cursor = Math.max(0, inputPin.getSelectionEnd());
        pinVisible = !pinVisible;
        if (pinVisible) {
            inputPin.setTransformationMethod(HideReturnsTransformationMethod.getInstance());
            btnTogglePin.setImageResource(R.drawable.ic_eye_off);
        } else {
            inputPin.setTransformationMethod(PasswordTransformationMethod.getInstance());
            btnTogglePin.setImageResource(R.drawable.ic_eye);
        }
        inputPin.setTypeface(Typeface.DEFAULT);
        inputPin.setSelection(Math.min(cursor, inputPin.getText().length()));
        slimeView.setPeek(pinVisible);
        if (pinVisible && inputPin.hasFocus()) {
            inputPin.post(() -> lookAtInputCursor(inputPin));
        }
    }

    private void attemptLogin() {
        if (isSubmitting) return;

        String userId = inputUserId.getText().toString().trim();
        String pin = inputPin.getText().toString();

        if (userId.isEmpty()) {
            triggerError(R.string.error_user, boxUserId, inputUserId);
            return;
        }

        if (!isSixDigits(pin)) {
            triggerError(R.string.error_pin, boxPin, inputPin);
            return;
        }

        textLoginError.setText("");
        isSubmitting = true;
        hideKeyboard();

        setFormEnabled(false);
        textBtnLogin.setVisibility(View.GONE);
        dotsBtnLogin.setVisibility(View.VISIBLE);

        // TODO: Ganti simulasi loading ini dengan request autentikasi ke REST API server WAHANA POS
        final String finalUserId = userId;
        final String finalPin = pin;
        submitRunnable = () -> {
            if (isFinishing() || isDestroyed()) return;
            if (!DEMO_PIN.equals(finalPin)) {
                isSubmitting = false;
                setFormEnabled(true);
                dotsBtnLogin.stopAnimation();
                dotsBtnLogin.setVisibility(View.GONE);
                textBtnLogin.setVisibility(View.VISIBLE);
                triggerError(R.string.error_pin_wrong, boxPin, inputPin);
                return;
            }

            dotsBtnLogin.stopAnimation();
            dotsBtnLogin.setVisibility(View.GONE);
            textBtnLogin.setVisibility(View.VISIBLE);

            slimeView.setMode(SlimeView.MODE_SUCCESS);
            loginBackground.pulse();

            long delayMs = ValueAnimator.areAnimatorsEnabled() ? SUCCESS_CELEBRATION_MS : 200L;
            navigateRunnable = () -> {
                if (isFinishing() || isDestroyed()) return;
                Intent intent = new Intent(LoginActivity.this, DashboardActivity.class);
                intent.putExtra(EXTRA_USER_ID, finalUserId);
                startActivity(intent);
                finish();
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            };
            handler.postDelayed(navigateRunnable, delayMs);
        };
        handler.postDelayed(submitRunnable, LOGIN_LOADING_MS);
    }

    private void setFormEnabled(boolean enabled) {
        inputUserId.setEnabled(enabled);
        inputPin.setEnabled(enabled);
        btnTogglePin.setEnabled(enabled);
        btnLogin.setEnabled(enabled);
        btnLogin.setClickable(enabled);
    }

    private void triggerError(int errorResId, View boxToShake, EditText fieldToFocus) {
        textLoginError.setText(errorResId);
        fieldToFocus.requestFocus();
        syncSlimeToFocus();
        slimeView.setMode(SlimeView.MODE_ERROR);
        loginBackground.pulse();
        shakeView(boxToShake);
    }

    private void shakeView(View target) {
        if (target == null || !ValueAnimator.areAnimatorsEnabled()) return;
        if (activeShakeAnimator != null) {
            activeShakeAnimator.cancel();
            target.setTranslationX(0f);
        }
        float d = getResources().getDisplayMetrics().density;
        activeShakeAnimator = ObjectAnimator.ofFloat(
                target, View.TRANSLATION_X,
                0f, -12f * d, 12f * d, -9f * d, 9f * d, -4f * d, 4f * d, 0f
        );
        activeShakeAnimator.setDuration(420L);
        activeShakeAnimator.start();
    }

    private boolean isSixDigits(String s) {
        if (s == null || s.length() != 6) return false;
        for (int i = 0; i < 6; i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
            }
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        submitRunnable = null;
        navigateRunnable = null;
        if (activeShakeAnimator != null) {
            activeShakeAnimator.cancel();
            activeShakeAnimator = null;
        }
        if (dotsBtnLogin != null) {
            dotsBtnLogin.stopAnimation();
        }
        super.onDestroy();
    }
}
