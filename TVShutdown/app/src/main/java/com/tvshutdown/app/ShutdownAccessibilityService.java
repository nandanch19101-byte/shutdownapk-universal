package com.tvshutdown.app;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.os.Build;
import android.view.accessibility.AccessibilityEvent;

/**
 * Accessibility service that opens the system power dialog.
 *
 * Uses GLOBAL_ACTION_POWER_DIALOG (API 21+) to show the same
 * power menu you get when you long-press the physical power button.
 *
 * The user must enable this service once in:
 *   Settings → Accessibility → TV Shutdown
 * After that, the ShutdownActivity can trigger it instantly.
 */
public class ShutdownAccessibilityService extends AccessibilityService {

    private static ShutdownAccessibilityService instance;

    public static ShutdownAccessibilityService getInstance() {
        return instance;
    }

    @Override
    public void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        instance = null;
    }

    /**
     * Opens the system power dialog (Shut down / Restart / etc.).
     * Returns true if the action was dispatched successfully.
     */
    public boolean showPowerDialog() {
        return performGlobalAction(GLOBAL_ACTION_POWER_DIALOG);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Not needed — we only use global actions
    }

    @Override
    public void onInterrupt() {
        // Required override — nothing to do
    }
}
