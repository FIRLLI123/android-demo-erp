package com.example.demoerp;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import com.example.demoerp.widget.DotsLoadingView;
import com.example.demoerp.widget.NeuLayout;
import com.example.demoerp.widget.WindowHelper;

/**
 * Layar Login:
 * - Input ID kasir & PIN 6 digit (inset)
 * - Toggle lihat/sembunyikan PIN tanpa menggeser kursor
 * - Validasi inline tanpa membuat layout melompat
 * - Loading tiga titik putih di tombol Masuk selama 1.800 ms sebelum membuka Dashboard
 */
public class LoginActivity extends Activity {

    public static final String EXTRA_USER_ID = "extra_user_id";
    private static final long LOGIN_LOADING_MS = 1800L;

    private final Handler handler = new Handler(Looper.getMainLooper());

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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        View root = findViewById(R.id.loginRoot);
        WindowHelper.setupSystemBarsAndInsets(this, root);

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

        TextWatcher clearErrorWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!textLoginError.getText().toString().isEmpty()) {
                    textLoginError.setText("");
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        };

        inputUserId.addTextChangedListener(clearErrorWatcher);
        inputPin.addTextChangedListener(clearErrorWatcher);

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
    }

    private void attemptLogin() {
        if (isSubmitting) return;

        String userId = inputUserId.getText().toString().trim();
        String pin = inputPin.getText().toString();

        if (userId.isEmpty()) {
            textLoginError.setText(R.string.error_user);
            inputUserId.requestFocus();
            return;
        }

        if (!isSixDigits(pin)) {
            textLoginError.setText(R.string.error_pin);
            inputPin.requestFocus();
            return;
        }

        textLoginError.setText("");
        isSubmitting = true;
        hideKeyboard();

        // Nonaktifkan input dan tombol, tampilkan titik loading putih
        inputUserId.setEnabled(false);
        inputPin.setEnabled(false);
        btnTogglePin.setEnabled(false);
        btnLogin.setEnabled(false);
        btnLogin.setClickable(false);

        textBtnLogin.setVisibility(View.GONE);
        dotsBtnLogin.setVisibility(View.VISIBLE);

        // TODO: Ganti simulasi loading ini dengan request autentikasi ke REST API server WAHANA POS
        final String finalUserId = userId;
        submitRunnable = () -> {
            if (isFinishing() || isDestroyed()) return;
            Intent intent = new Intent(LoginActivity.this, DashboardActivity.class);
            intent.putExtra(EXTRA_USER_ID, finalUserId);
            startActivity(intent);
            finish();
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        };
        handler.postDelayed(submitRunnable, LOGIN_LOADING_MS);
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
        if (dotsBtnLogin != null) {
            dotsBtnLogin.stopAnimation();
        }
        super.onDestroy();
    }
}
