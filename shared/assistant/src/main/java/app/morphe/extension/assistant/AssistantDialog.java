/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04
 */

package app.morphe.extension.assistant;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.os.Bundle;

import androidx.annotation.Nullable;

import app.reseam.runtime.ui.BrandDialog;

/** Dismisses model dialogs with their activity, including pending confirmation. */
final class AssistantDialog implements Application.ActivityLifecycleCallbacks {
    private final Activity owner;
    @Nullable
    private Dialog dialog;

    private AssistantDialog(Activity owner) {
        this.owner = owner;
    }

    /** Shows the dialog the builder describes and keeps it from outliving its activity. */
    static Dialog show(Activity owner, BrandDialog.Builder builder, @Nullable Runnable onDismiss) {
        Application application = owner.getApplication();
        AssistantDialog lifecycle = new AssistantDialog(owner);
        builder.onDismiss(() -> {
            application.unregisterActivityLifecycleCallbacks(lifecycle);
            if (onDismiss != null) {
                onDismiss.run();
            }
        });
        lifecycle.dialog = builder.show();
        application.registerActivityLifecycleCallbacks(lifecycle);
        return lifecycle.dialog;
    }

    @Override
    public void onActivityDestroyed(Activity activity) {
        if (activity == owner && dialog != null) {
            dialog.dismiss();
        }
    }

    @Override
    public void onActivityCreated(Activity activity, @Nullable Bundle state) {
    }

    @Override
    public void onActivityStarted(Activity activity) {
    }

    @Override
    public void onActivityResumed(Activity activity) {
    }

    @Override
    public void onActivityPaused(Activity activity) {
    }

    @Override
    public void onActivityStopped(Activity activity) {
    }

    @Override
    public void onActivitySaveInstanceState(Activity activity, Bundle state) {
    }
}
