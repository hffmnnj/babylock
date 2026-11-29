package com.hffmnnj.babylock;

import android.app.Activity;
import android.app.KeyguardManager;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * The only activity in the app. It has three screens: first-run PIN setup,
 * parent controls, and a full-screen kiosk lock that the parent unlocks.
 */
public class MainActivity extends Activity {
    private enum Screen { SETUP, PARENT, LOCKED }

    private static final int MIN_PIN_LENGTH = 4;
    private static final int MAX_PIN_LENGTH = 8;
    private static final int REVEAL_PRESSES = 5;
    private static final long REVEAL_WINDOW_MS = 3_000L;
    private static final long REVEAL_VISIBLE_MS = 20_000L;

    private PinStore pinStore;
    private DevicePolicyManager devicePolicyManager;
    private ComponentName admin;

    private View setupView;
    private View parentView;
    private View lockView;
    private TextView setupTitle;
    private EditText pinInput;
    private EditText pinConfirm;
    private TextView setupMessage;
    private TextView statusText;
    private CheckBox touchLockToggle;
    private TextView touchLockHint;
    private TextView lockMessage;
    private TextView cooldownText;
    private LinearLayout pinDots;
    private LinearLayout keypad;

    private Screen screen = Screen.SETUP;
    private boolean changingPin;
    private boolean touchLockEnabled = true;
    private boolean keypadRevealed;
    private int volumePresses;
    private long firstVolumePressAt;
    private long lastVolumeDownAt;
    private int pinLength;
    private final StringBuilder entered = new StringBuilder();
    private final Handler handler = new Handler();
    private final Runnable cooldownTick = new Runnable() {
        @Override
        public void run() {
            if (screen != Screen.LOCKED) {
                return;
            }
            updateCooldownText();
            handler.postDelayed(this, 500L);
        }
    };
    private final Runnable hideKeypad = new Runnable() {
        @Override
        public void run() {
            if (screen == Screen.LOCKED && touchLockEnabled && keypadRevealed
                    && entered.length() == 0) {
                keypadRevealed = false;
                applyLockUi();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pinStore = new PinStore(this);
        devicePolicyManager = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
        admin = new ComponentName(this, DeviceAdmin.class);

        setContentView(R.layout.main);
        setupView = findViewById(R.id.setupView);
        parentView = findViewById(R.id.parentView);
        lockView = findViewById(R.id.lockView);
        setupTitle = findViewById(R.id.setupTitle);
        pinInput = findViewById(R.id.pinInput);
        pinConfirm = findViewById(R.id.pinConfirm);
        setupMessage = findViewById(R.id.setupMessage);
        statusText = findViewById(R.id.statusText);
        touchLockToggle = findViewById(R.id.touchLockToggle);
        touchLockHint = findViewById(R.id.touchLockHint);
        lockMessage = findViewById(R.id.lockMessage);
        cooldownText = findViewById(R.id.cooldownText);
        pinDots = findViewById(R.id.pinDots);
        keypad = findViewById(R.id.keypad);

        findViewById(R.id.setupButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                savePin();
            }
        });
        findViewById(R.id.lockButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showScreen(Screen.LOCKED);
            }
        });
        findViewById(R.id.changePinButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                changingPin = true;
                showScreen(Screen.SETUP);
            }
        });
        findViewById(R.id.lockOtherButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startOtherAppLock();
            }
        });
        findViewById(R.id.releaseOwnerButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                releaseDeviceOwnership();
            }
        });

        touchLockToggle.setChecked(pinStore.isTouchLockEnabled());
        updateTouchLockHint();
        touchLockToggle.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton button, boolean checked) {
                pinStore.setTouchLockEnabled(checked);
                updateTouchLockHint();
            }
        });

        buildKeypad();
        showScreen(pinStore.hasPin() ? Screen.PARENT : Screen.SETUP);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == 42 && results.length > 0
                && results[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            startOtherAppLock();
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(cooldownTick);
        handler.removeCallbacks(hideKeypad);
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (screen == Screen.LOCKED) {
            return;
        }
        super.onBackPressed();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (screen == Screen.LOCKED && touchLockEnabled && !keypadRevealed) {
            return true;
        }
        return super.dispatchTouchEvent(event);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (screen == Screen.PARENT) {
            if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
                lastVolumeDownAt = SystemClock.elapsedRealtime();
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                long now = SystemClock.elapsedRealtime();
                if (lastVolumeDownAt > 0L && now - lastVolumeDownAt <= 1_000L) {
                    lastVolumeDownAt = 0L;
                    startOtherAppLock();
                }
                return true;
            }
        }
        if (screen == Screen.LOCKED && touchLockEnabled && !keypadRevealed) {
            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                long now = SystemClock.elapsedRealtime();
                if (volumePresses == 0 || now - firstVolumePressAt > REVEAL_WINDOW_MS) {
                    volumePresses = 1;
                    firstVolumePressAt = now;
                } else {
                    volumePresses++;
                }
                if (volumePresses >= REVEAL_PRESSES) {
                    volumePresses = 0;
                    revealKeypad();
                }
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_BACK) {
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    private void showScreen(Screen next) {
        if (next != Screen.SETUP) {
            hideKeyboard();
        }
        screen = next;
        setupView.setVisibility(next == Screen.SETUP ? View.VISIBLE : View.GONE);
        parentView.setVisibility(next == Screen.PARENT ? View.VISIBLE : View.GONE);
        lockView.setVisibility(next == Screen.LOCKED ? View.VISIBLE : View.GONE);

        if (next == Screen.SETUP) {
            setupTitle.setText(changingPin ? R.string.change_pin_title : R.string.setup_title);
            pinInput.setText("");
            pinConfirm.setText("");
            setupMessage.setText("");
            applyTheme(false);
        } else if (next == Screen.PARENT) {
            changingPin = false;
            touchLockToggle.setChecked(pinStore.isTouchLockEnabled());
            updateTouchLockHint();
            updateStatus();
            applyTheme(false);
        } else {
            entered.setLength(0);
            touchLockEnabled = pinStore.isTouchLockEnabled();
            keypadRevealed = !touchLockEnabled;
            volumePresses = 0;
            handler.removeCallbacks(hideKeypad);
            pinLength = pinStore.getPinLength();
            buildDots();
            lockMessage.setText(R.string.locked_message);
            updateCooldownText();
            applyLockUi();
            applyTheme(true);
            enterKiosk();
            handler.removeCallbacks(cooldownTick);
            handler.post(cooldownTick);
        }
    }

    private void applyLockUi() {
        int visibility = keypadRevealed ? View.VISIBLE : View.GONE;
        lockMessage.setVisibility(visibility);
        pinDots.setVisibility(visibility);
        cooldownText.setVisibility(visibility);
        keypad.setVisibility(visibility);
    }

    private void revealKeypad() {
        keypadRevealed = true;
        entered.setLength(0);
        renderDots();
        applyLockUi();
        vibrate();
        scheduleKeypadHide();
    }

    private void scheduleKeypadHide() {
        handler.removeCallbacks(hideKeypad);
        handler.postDelayed(hideKeypad, REVEAL_VISIBLE_MS);
    }

    private void updateTouchLockHint() {
        touchLockHint.setVisibility(touchLockToggle.isChecked() ? View.VISIBLE : View.GONE);
    }

    private void buildKeypad() {
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "del", "0", "blank"};
        int keySize = Math.round(getResources().getDimension(R.dimen.key_size));
        keypad.removeAllViews();
        for (int row = 0; row < 4; row++) {
            LinearLayout rowView = new LinearLayout(this);
            rowView.setOrientation(LinearLayout.HORIZONTAL);
            rowView.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, keySize));
            for (int col = 0; col < 3; col++) {
                String key = keys[row * 3 + col];
                View cell;
                if ("blank".equals(key)) {
                    cell = new View(this);
                } else {
                    Button button = new Button(this);
                    button.setText("del".equals(key) ? getString(R.string.delete) : key);
                    button.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                            getResources().getDimension(R.dimen.text_key));
                    button.setTextColor(getResources().getColor(R.color.lock_text));
                    button.setBackgroundResource(R.drawable.bg_key);
                    button.setAllCaps(false);
                    final String value = key;
                    button.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            onKey(value);
                        }
                    });
                    cell = button;
                }
                cell.setLayoutParams(new LinearLayout.LayoutParams(0, keySize, 1f));
                rowView.addView(cell);
            }
            keypad.addView(rowView);
        }
    }

    private void buildDots() {
        pinDots.removeAllViews();
        int dot = Math.round(getResources().getDimension(R.dimen.dot_size));
        int gap = Math.round(getResources().getDimension(R.dimen.dot_gap));
        for (int i = 0; i < pinLength; i++) {
            View dotView = new View(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dot, dot);
            params.setMargins(gap, 0, gap, 0);
            dotView.setLayoutParams(params);
            dotView.setBackgroundResource(R.drawable.bg_dot_empty);
            pinDots.addView(dotView);
        }
        renderDots();
    }

    private void renderDots() {
        for (int i = 0; i < pinDots.getChildCount(); i++) {
            pinDots.getChildAt(i).setBackgroundResource(
                    i < entered.length() ? R.drawable.bg_dot_filled : R.drawable.bg_dot_empty);
        }
    }

    private void onKey(String key) {
        if (touchLockEnabled && keypadRevealed) {
            scheduleKeypadHide();
        }
        if ("del".equals(key)) {
            if (entered.length() > 0) {
                entered.deleteCharAt(entered.length() - 1);
                renderDots();
            }
            return;
        }
        if (pinStore.cooldownRemaining() > 0) {
            updateCooldownText();
            return;
        }
        lockMessage.setText(R.string.locked_message);
        if (entered.length() >= pinLength) {
            return;
        }
        entered.append(key);
        renderDots();
        if (entered.length() == pinLength) {
            verifyPin(entered.toString());
        }
    }

    private void verifyPin(String candidate) {
        if (pinStore.checkPin(candidate)) {
            pinStore.resetFailures();
            exitKiosk();
            return;
        }
        pinStore.recordFailure();
        entered.setLength(0);
        renderDots();
        lockMessage.setText(R.string.wrong_pin);
        vibrate();
        updateCooldownText();
    }

    private void updateCooldownText() {
        long remaining = pinStore.cooldownRemaining();
        if (remaining > 0) {
            cooldownText.setText(getString(R.string.try_again, (remaining + 999) / 1000));
        } else {
            cooldownText.setText("");
        }
    }

    private void savePin() {
        String first = pinInput.getText().toString().trim();
        String second = pinConfirm.getText().toString().trim();
        int length = first.length();
        if (length < MIN_PIN_LENGTH || length > MAX_PIN_LENGTH || !first.equals(second)
                || !first.matches("\\d+")) {
            setupMessage.setText(R.string.setup_error);
            return;
        }
        pinStore.setPin(first);
        Toast.makeText(this, R.string.pin_saved, Toast.LENGTH_SHORT).show();
        showScreen(Screen.PARENT);
    }

    private void updateStatus() {
        StringBuilder text = new StringBuilder();
        boolean isOwner = devicePolicyManager != null
                && devicePolicyManager.isDeviceOwnerApp(getPackageName());
        findViewById(R.id.releaseOwnerButton).setVisibility(isOwner ? View.VISIBLE : View.GONE);
        if (isOwner) {
            text.append(getString(R.string.status_device_owner));
        } else if (isScreenPinningEnabled()) {
            text.append(getString(R.string.status_pinning_on));
        } else {
            text.append(getString(R.string.status_pinning_off));
        }
        text.append('\n').append(getString(R.string.status_pin_length, pinStore.getPinLength()));
        statusText.setText(text.toString());
    }

    private void releaseDeviceOwnership() {
        if (devicePolicyManager == null || Build.VERSION.SDK_INT < 23) {
            return;
        }
        try {
            devicePolicyManager.clearDeviceOwnerApp(getPackageName());
            updateStatus();
            Toast.makeText(this, R.string.ownership_removed, Toast.LENGTH_SHORT).show();
        } catch (SecurityException e) {
            Toast.makeText(this, R.string.ownership_remove_failed, Toast.LENGTH_LONG).show();
        }
    }

    private void startOtherAppLock() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 42);
            return;
        }
        if (!Settings.canDrawOverlays(this)) {
            Intent settings = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(settings);
            Toast.makeText(this, R.string.overlay_permission_needed, Toast.LENGTH_LONG).show();
            return;
        }
        Intent service = new Intent(this, TouchBlockerService.class);
        service.putExtra(TouchBlockerService.EXTRA_DELAY_MS, 5_000L);
        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(service);
        } else {
            startService(service);
        }
        moveTaskToBack(true);
    }

    private boolean isScreenPinningEnabled() {
        return Settings.Secure.getInt(getContentResolver(), "lock_to_app_enabled", 0) == 1;
    }

    private void enterKiosk() {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
            KeyguardManager keyguard = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
            if (keyguard != null) {
                keyguard.requestDismissKeyguard(this, null);
            }
        }
        try {
            startLockTask();
        } catch (IllegalStateException | SecurityException e) {
            Toast.makeText(this, R.string.lock_task_failed, Toast.LENGTH_LONG).show();
        }
    }

    private void exitKiosk() {
        handler.removeCallbacks(cooldownTick);
        handler.removeCallbacks(hideKeypad);
        volumePresses = 0;
        try {
            stopLockTask();
        } catch (IllegalStateException | SecurityException e) {
            // Nothing to stop if kiosk mode never started.
        }
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(false);
            setTurnScreenOn(false);
        }
        showScreen(Screen.PARENT);
    }

    @SuppressWarnings("deprecation")
    private void applyTheme(boolean locked) {
        int ground = getResources().getColor(locked ? R.color.lock_bg : R.color.paper);
        getWindow().setBackgroundDrawable(new ColorDrawable(ground));
        if (Build.VERSION.SDK_INT >= 21) {
            getWindow().setStatusBarColor(ground);
            getWindow().setNavigationBarColor(ground);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            int appearance = locked ? 0 : WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS;
            getWindow().getInsetsController().setSystemBarsAppearance(
                    appearance, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
        } else if (Build.VERSION.SDK_INT >= 23) {
            View decor = getWindow().getDecorView();
            int flags = decor.getSystemUiVisibility();
            if (locked) {
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            } else {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            }
            decor.setSystemUiVisibility(flags);
        }
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null && focus != null) {
            imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
            focus.clearFocus();
        }
    }

    private void vibrate() {
        Vibrator vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        if (vibrator == null || !vibrator.hasVibrator()) {
            return;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            vibrator.vibrate(VibrationEffect.createOneShot(120, VibrationEffect.DEFAULT_AMPLITUDE));
        } else {
            vibrator.vibrate(120L);
        }
    }
}
