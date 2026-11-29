package com.hffmnnj.babylock;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** Transparent activity launched from the notification's Unlock action. */
public class UnlockActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent stop = new Intent(this, TouchBlockerService.class);
        stop.setAction(TouchBlockerService.ACTION_STOP);
        startService(stop);
        finish();
    }
}
