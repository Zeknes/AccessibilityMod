package io.github.zeknes.accessibilitymod;

import android.content.Context;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.util.Set;

final class ColorOsHooks {
    private static final String TAG = "AccessibilityMod";
    private static final String RISK_CONTROLLER = "com.android.server.oplus.OplusRiskAccessibilityController";

    private ColorOsHooks() {
    }

    /**
     * ColorOS checks enabled services once after every boot and disables those whose app was
     * sideloaded or installed through adb.
     */
    static void install(ClassLoader classLoader) {
        Class<?> controller = XposedHelpers.findClassIfExists(RISK_CONTROLLER, classLoader);
        if (controller == null) {
            return;
        }

        XposedHelpers.findAndHookMethod(
                controller,
                "disableRiskAccessibilityForUser",
                Context.class,
                Set.class,
                int.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        param.setResult(null);
                        XposedBridge.log(TAG + ": skipped ColorOS boot cleanup for user " + param.args[2]);
                    }
                }
        );
        XposedBridge.log(TAG + ": ColorOS boot cleanup disabled");
    }
}
