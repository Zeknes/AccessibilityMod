package io.github.zeknes.accessibilitymod;

import android.content.ComponentName;
import android.os.SystemClock;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class AccessibilityHooks {
    private static final String TAG = "AccessibilityMod";
    private static final String MANAGER = "com.android.server.accessibility.AccessibilityManagerService";
    private static final String USER_STATE = "com.android.server.accessibility.AccessibilityUserState";
    private static final String CONNECTION = "com.android.server.accessibility.AccessibilityServiceConnection";
    private static final String EXTRA_KEPT = "kept";
    private static final long RECENT_MS = 10_000L;

    private static final Map<ComponentName, Long> RECENT = new HashMap<>();

    private AccessibilityHooks() {
    }

    static void install(ClassLoader classLoader) {
        Class<?> manager = XposedHelpers.findClass(MANAGER, classLoader);
        Class<?> userState = XposedHelpers.findClass(USER_STATE, classLoader);
        Class<?> connection = XposedHelpers.findClass(CONNECTION, classLoader);

        XposedHelpers.findAndHookMethod(
                manager,
                "onPackagesForceStoppedLocked",
                String[].class,
                userState,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        String[] packages = (String[]) param.args[0];
                        Object state = param.args[1];
                        Set<ComponentName> enabled = enabledServices(state);
                        Set<String> stopped = new HashSet<>(Arrays.asList(packages));

                        List<ComponentName> kept = new ArrayList<>();
                        Set<String> keptPackages = new HashSet<>();
                        for (ComponentName component : enabled) {
                            if (stopped.contains(component.getPackageName())) {
                                kept.add(component);
                                keptPackages.add(component.getPackageName());
                            }
                        }
                        if (kept.isEmpty()) {
                            return;
                        }

                        List<String> remaining = new ArrayList<>();
                        for (String packageName : packages) {
                            if (!keptPackages.contains(packageName)) {
                                remaining.add(packageName);
                            }
                        }
                        param.args[0] = remaining.toArray(new String[0]);

                        componentSet(state, "mBindingServices").removeAll(kept);
                        componentSet(state, "mCrashedServices").removeAll(kept);
                        markRecent(kept);
                        param.setObjectExtra(EXTRA_KEPT, kept);

                        if (remaining.isEmpty()) {
                            param.setResult(true);
                        }
                        XposedBridge.log(TAG + ": kept " + kept);
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (!param.hasThrowable() && param.getObjectExtra(EXTRA_KEPT) != null) {
                            param.setResult(true);
                        }
                    }
                }
        );

        XposedHelpers.findAndHookMethod(
                connection,
                "binderDied",
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            ComponentName component = (ComponentName) XposedHelpers.getObjectField(
                                    param.thisObject, "mComponentName");
                            if (component == null || !recentlyKept(component)) {
                                return;
                            }

                            Object manager = XposedHelpers.getObjectField(
                                    param.thisObject, "mSystemSupport");
                            Object lock = XposedHelpers.callMethod(manager, "getLock");
                            synchronized (lock) {
                                Object state = XposedHelpers.callMethod(manager, "getCurrentUserState");
                                Set<ComponentName> crashed = componentSet(state, "mCrashedServices");
                                if (enabledServices(state).contains(component)
                                        && crashed.remove(component)) {
                                    XposedHelpers.callMethod(
                                            manager, "onUserStateChangedLocked", state);
                                    XposedBridge.log(TAG + ": reconnected " + component);
                                }
                            }
                        } catch (Throwable throwable) {
                            XposedBridge.log(TAG + ": reconnect failed");
                            XposedBridge.log(throwable);
                        }
                    }
                }
        );
        XposedBridge.log(TAG + ": force-stop permission retention enabled");
    }

    @SuppressWarnings("unchecked")
    private static Set<ComponentName> enabledServices(Object state) {
        return (Set<ComponentName>) XposedHelpers.getObjectField(state, "mEnabledServices");
    }

    @SuppressWarnings("unchecked")
    private static Set<ComponentName> componentSet(Object state, String fieldName) {
        return (Set<ComponentName>) XposedHelpers.getObjectField(state, fieldName);
    }

    private static void markRecent(List<ComponentName> components) {
        long now = SystemClock.uptimeMillis();
        synchronized (RECENT) {
            for (ComponentName component : components) {
                RECENT.put(component, now);
            }
        }
    }

    private static boolean recentlyKept(ComponentName component) {
        synchronized (RECENT) {
            Long keptAt = RECENT.get(component);
            return keptAt != null && keptAt > SystemClock.uptimeMillis() - RECENT_MS;
        }
    }
}
