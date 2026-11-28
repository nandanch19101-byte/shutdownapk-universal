package com.tvshutdown.app;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.widget.Toast;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Zero-UI shutdown activity for Android TV.
 *
 * Opens → immediately triggers system shutdown → closes itself.
 * No layout, no views, no user interaction — acts like a shortcut.
 *
 * Shutdown strategy (tries in order):
 *   1. Root shell: "reboot -p"                       (rooted TVs)
 *   2. Root shell: "svc power shutdown"               (alt root command)
 *   3. Non-root:   "reboot -p"                        (some manufacturer ROMs)
 *   4. AccessibilityService → system power dialog     (non-root, universal)
 *   5. If accessibility not enabled: open Settings so user can enable it once.
 */
public class ShutdownActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // No setContentView — zero UI

        // --- Stage 1: Try direct shutdown (root / non-root) ---
        if (tryRootShutdown("reboot -p")) {
            finishAndRemoveTask();
            return;
        }
        if (tryRootShutdown("svc power shutdown")) {
            finishAndRemoveTask();
            return;
        }
        if (tryNonRootShutdown()) {
            finishAndRemoveTask();
            return;
        }

        // --- Stage 2: Open the system power dialog via AccessibilityService ---
        ShutdownAccessibilityService service = ShutdownAccessibilityService.getInstance();
        if (service != null) {
            // Service is running — trigger the power menu
            if (service.showPowerDialog()) {
                finishAndRemoveTask();
                return;
            }
        }

        // --- Stage 3: Accessibility service not enabled — guide the user ---
        if (!isAccessibilityServiceEnabled()) {
            Toast.makeText(this,
                "Enable \"TV Shutdown\" in Accessibility settings (one-time setup)",
                Toast.LENGTH_LONG).show();
            openAccessibilitySettings();
        } else {
            // Enabled but service instance not ready (rare race condition)
            Toast.makeText(this,
                "Opening power menu… please try again",
                Toast.LENGTH_SHORT).show();
        }

        finishAndRemoveTask();
    }

    // ─── Root shutdown ──────────────────────────────────────────────

    private boolean tryRootShutdown(String command) {
        Process process = null;
        try {
            process = Runtime.getRuntime().exec("su");
            DataOutputStream os = new DataOutputStream(process.getOutputStream());
            os.writeBytes(command + "\n");
            os.writeBytes("exit\n");
            os.flush();
            process.waitFor();
            return process.exitValue() == 0;
        } catch (IOException | InterruptedException e) {
            return false;
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }

    private boolean tryNonRootShutdown() {
        Process process = null;
        try {
            process = Runtime.getRuntime().exec(new String[]{"/system/bin/reboot", "-p"});
            process.waitFor();
            return process.exitValue() == 0;
        } catch (IOException | InterruptedException e) {
            return false;
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }

    // ─── Accessibility helpers ──────────────────────────────────────

    /**
     * Check if our accessibility service is currently enabled.
     */
    private boolean isAccessibilityServiceEnabled() {
        ComponentName expected = new ComponentName(this, ShutdownAccessibilityService.class);
        String enabledServices = Settings.Secure.getString(
            getContentResolver(),
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        );
        if (TextUtils.isEmpty(enabledServices)) {
            return false;
        }
        // The setting is a colon-separated list of ComponentName flat strings
        String[] services = enabledServices.split(":");
        for (String s : services) {
            ComponentName cn = ComponentName.unflattenFromString(s);
            if (cn != null && cn.equals(expected)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Open the system Accessibility settings so the user can enable our service.
     */
    private void openAccessibilitySettings() {
        Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
        } catch (Exception e) {
            // Some TVs block direct navigation — try generic Settings
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception ignored) {
            }
        }
    }
}
