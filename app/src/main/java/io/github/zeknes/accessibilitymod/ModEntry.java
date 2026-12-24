package io.github.zeknes.accessibilitymod;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public final class ModEntry implements IXposedHookLoadPackage {
    private static final String TAG = "AccessibilityMod";

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"android".equals(lpparam.packageName)) {
            return;
        }

        try {
            RestrictedSettingsHooks.install(lpparam.classLoader);
        } catch (Throwable throwable) {
            XposedBridge.log(TAG + ": restricted settings hook failed");
            XposedBridge.log(throwable);
        }

        try {
            AccessibilityHooks.install(lpparam.classLoader);
        } catch (Throwable throwable) {
            XposedBridge.log(TAG + ": accessibility force-stop hook failed");
            XposedBridge.log(throwable);
        }

        try {
            ColorOsHooks.install(lpparam.classLoader);
        } catch (Throwable throwable) {
            XposedBridge.log(TAG + ": ColorOS boot cleanup hook failed");
            XposedBridge.log(throwable);
        }
    }
}
