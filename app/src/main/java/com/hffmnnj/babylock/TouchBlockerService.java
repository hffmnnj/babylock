package com.hffmnnj.babylock;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.util.DisplayMetrics;
import android.os.Handler;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

/**
 * Blocks touch input across the phone with a transparent overlay.
 * The parent gets a grace period to switch to the app the child will use;
 * after it expires the overlay consumes every touch until the parent taps
 * Unlock in the persistent notification.
 */
public class TouchBlockerService extends Service {
    static final String EXTRA_DELAY_MS = "babylock.delay_ms";
    static final String ACTION_STOP = "babylock.action.STOP";
    private static final int NOTIFICATION_ID = 71;
    private static final String CHANNEL_ID = "babylock_touch_blocker";

    private final Handler handler = new Handler();
    private WindowManager windowManager;
    private View overlay;
    private boolean overlayAdded;

    private final Runnable showOverlay = new Runnable() {
        @Override
        public void run() {
            if (!Settings.canDrawOverlays(TouchBlockerService.this)) {
                stopSelf();
                return;
            }
            if (overlayAdded) {
                return;
            }
            overlay = new View(TouchBlockerService.this);
            overlay.setBackgroundColor(Color.TRANSPARENT);
            overlay.setClickable(true);
            overlay.setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    return true;
                }
            });
            int type = Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
            int statusBar = 0;
            int resourceId = getResources().getIdentifier("status_bar_height", "dimen", "android");
            if (resourceId > 0) {
                statusBar = getResources().getDimensionPixelSize(resourceId);
            }
            DisplayMetrics metrics = new DisplayMetrics();
            windowManager.getDefaultDisplay().getMetrics(metrics);
            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    metrics.heightPixels - statusBar,
                    type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT);
            params.gravity = Gravity.TOP | Gravity.START;
            params.y = statusBar;
            try {
                windowManager.addView(overlay, params);
                overlayAdded = true;
            } catch (IllegalStateException | SecurityException e) {
                stopSelf();
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopBlocking();
            return START_NOT_STICKY;
        }
        startForegroundNotification();
        long delay = intent == null ? 0L : intent.getLongExtra(EXTRA_DELAY_MS, 0L);
        handler.removeCallbacks(showOverlay);
        if (delay > 0L) {
            handler.postDelayed(showOverlay, delay);
        } else {
            showOverlay.run();
        }
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(showOverlay);
        removeOverlay();
        super.onDestroy();
    }

    private void startForegroundNotification() {
        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (manager != null && Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Touch blocker", NotificationManager.IMPORTANCE_LOW);
            manager.createNotificationChannel(channel);
        }
        int flags = Build.VERSION.SDK_INT >= 31
                ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                : PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent unlock = PendingIntent.getActivity(
                this, 1, new Intent(this, UnlockActivity.class), flags);
        Notification notification = new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_lock)
                .setContentTitle(getString(R.string.blocker_notification_title))
                .setContentText(getString(R.string.blocker_notification_text))
                .addAction(android.R.drawable.ic_menu_close_clear_cancel,
                        getString(R.string.unlock_action), unlock)
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification,
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private void removeOverlay() {
        if (overlayAdded && overlay != null) {
            try {
                windowManager.removeView(overlay);
            } catch (IllegalArgumentException e) {
                // Already removed by the system.
            }
            overlayAdded = false;
            overlay = null;
        }
    }

    private void stopBlocking() {
        handler.removeCallbacks(showOverlay);
        removeOverlay();
        stopForeground(Service.STOP_FOREGROUND_REMOVE);
        stopSelf();
    }
}
