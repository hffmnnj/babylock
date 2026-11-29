package com.hffmnnj.babylock;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.security.MessageDigest;
import java.security.SecureRandom;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Stores a salted PBKDF2 hash of the parent PIN in app-private storage. */
final class PinStore {
    private static final String PREFS = "babylock";
    private static final String SALT = "salt";
    private static final String HASH = "hash";
    private static final String LENGTH = "len";
    private static final String FAILURES = "fails";
    private static final String COOLDOWN = "cooldown";
    private static final String TOUCH_LOCK = "touch_lock";
    private static final int ITERATIONS = 120_000;
    private static final int SALT_BYTES = 16;
    private static final int MAX_FAILURES = 5;
    private static final long COOLDOWN_MS = 30_000L;

    private final SharedPreferences prefs;

    PinStore(Context context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    boolean hasPin() {
        return prefs.getString(HASH, null) != null;
    }

    boolean isTouchLockEnabled() {
        return prefs.getBoolean(TOUCH_LOCK, true);
    }

    void setTouchLockEnabled(boolean enabled) {
        prefs.edit().putBoolean(TOUCH_LOCK, enabled).apply();
    }

    int getPinLength() {
        return prefs.getInt(LENGTH, 4);
    }

    void setPin(String pin) {
        byte[] salt = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(salt);
        prefs.edit()
                .putString(SALT, encode(salt))
                .putString(HASH, encode(derive(pin, salt)))
                .putInt(LENGTH, pin.length())
                .putInt(FAILURES, 0)
                .putLong(COOLDOWN, 0L)
                .apply();
    }

    boolean checkPin(String pin) {
        String saltValue = prefs.getString(SALT, null);
        String hashValue = prefs.getString(HASH, null);
        if (saltValue == null || hashValue == null) {
            return false;
        }
        byte[] expected = Base64.decode(hashValue, Base64.DEFAULT);
        byte[] actual = derive(pin, Base64.decode(saltValue, Base64.DEFAULT));
        return MessageDigest.isEqual(expected, actual);
    }

    void recordFailure() {
        int failures = prefs.getInt(FAILURES, 0) + 1;
        long until = failures >= MAX_FAILURES
                ? System.currentTimeMillis() + COOLDOWN_MS
                : 0L;
        prefs.edit().putInt(FAILURES, failures).putLong(COOLDOWN, until).apply();
    }

    void resetFailures() {
        prefs.edit().putInt(FAILURES, 0).putLong(COOLDOWN, 0L).apply();
    }

    /** Milliseconds left in a cooldown, resetting the counter once it expires. */
    long cooldownRemaining() {
        long until = prefs.getLong(COOLDOWN, 0L);
        long now = System.currentTimeMillis();
        if (until <= now) {
            if (prefs.getInt(FAILURES, 0) > 0) {
                resetFailures();
            }
            return 0L;
        }
        return until - now;
    }

    private static byte[] derive(String pin, byte[] salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, 256);
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1");
            return factory.generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException("Could not derive PIN hash", e);
        }
    }

    private static String encode(byte[] value) {
        return Base64.encodeToString(value, Base64.DEFAULT);
    }
}
