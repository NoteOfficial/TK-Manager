package com.example.core;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;

/**
 * Handles Android PackageInstaller session commit callbacks and user confirmation prompts.
 */
public final class InstallResultReceiver extends BroadcastReceiver {

    public static final String ACTION_INSTALL_RESULT = "com.tkofficialdev.apksplitdev.INSTALL_RESULT";

    public interface StatusCallback {
        void onInstallStatus(boolean success, String message);
    }

    private static volatile StatusCallback listener;

    public static void setStatusCallback(StatusCallback cb) {
        listener = cb;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        String msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);

        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirmIntent = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ? intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class)
                    : intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirmIntent != null) {
                confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(confirmIntent);
            }
            if (listener != null) {
                listener.onInstallStatus(true, "Awaiting system installer confirmation...");
            }
        } else if (status == PackageInstaller.STATUS_SUCCESS) {
            if (listener != null) {
                listener.onInstallStatus(true, "Package installed successfully");
            }
        } else {
            String err = (msg != null && !msg.isEmpty()) ? msg : ("Install status code " + status);
            if (listener != null) {
                listener.onInstallStatus(false, "Install failed: " + err);
            }
        }
    }
}
