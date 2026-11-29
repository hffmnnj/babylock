package com.hffmnnj.babylock;

import android.app.admin.DeviceAdminReceiver;

/**
 * Device admin receiver used only for optional device-owner (kiosk) setup.
 * The app never asks for these rights through a UI; ownership is granted by an
 * explicit `adb shell dpm set-device-owner` command described in the README.
 */
public class DeviceAdmin extends DeviceAdminReceiver {
}
