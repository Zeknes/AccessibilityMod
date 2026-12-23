package io.github.zeknes.accessibilitymod;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

final class RestrictedSettingsHooks {
    private static final String ECM_STUB = "com.android.ecm.EnhancedConfirmationService$Stub";
    private static final String ACCESSIBILITY_SETTING = "android:bind_accessibility_service";

    private RestrictedSettingsHooks() {
    }

    static void install(ClassLoader classLoader) {
        XposedHelpers.findAndHookMethod(
                ECM_STUB,
                classLoader,
                "isRestricted",
                String.class,
                String.class,
                int.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (ACCESSIBILITY_SETTING.equals(param.args[1])) {
                            param.setResult(false);
                        }
                    }
                }
        );
        XposedBridge.log("AccessibilityMod: accessibility restricted settings disabled");
    }
}
