package io.github.zeknes.accessibilitymod;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.HandlerThread;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class AccessibilityHooks {
    private static final String TAG = "AccessibilityMod";
    private static final String MANAGER = "com.android.server.accessibility.AccessibilityManagerService";
    private static final String USER_STATE = "com.android.server.accessibility.AccessibilityUserState";
    private static final String EXTRA_KEPT = "kept";

    private static final Set<ComponentName> WAITING =
            Collections.synchronizedSet(new HashSet<>());

    private static Object managerService;
    private static BroadcastReceiver restartReceiver;
    private static HandlerThread worker;

    private AccessibilityHooks() {
    }

    static void install(ClassLoader classLoader) {
        Class<?> manager = XposedHelpers.findClass(MANAGER, classLoader);
        Class<?> userState = XposedHelpers.findClass(USER_STATE, classLoader);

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
                        componentSet(state, "mCrashedServices").addAll(kept);
                        WAITING.addAll(kept);
                        registerRestartReceiver(param.thisObject);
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

    private static synchronized void registerRestartReceiver(Object manager) {
        managerService = manager;
        if (restartReceiver != null) {
            return;
        }

        Context context = (Context) XposedHelpers.getObjectField(manager, "mContext");
        worker = new HandlerThread("AccessibilityMod");
        worker.start();
        restartReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context ignored, Intent intent) {
                String packageName = intent.getData() != null
                        ? intent.getData().getSchemeSpecificPart()
                        : intent.getStringExtra(Intent.EXTRA_PACKAGE_NAME);
                if (packageName == null) {
                    return;
                }
                resumePackage(packageName);
            }
        };
        context.registerReceiver(
                restartReceiver,
                new IntentFilter(Intent.ACTION_PACKAGE_UNSTOPPED),
                null,
                new Handler(worker.getLooper()),
                Context.RECEIVER_NOT_EXPORTED
        );
    }

    private static void resumePackage(String packageName) {
        List<ComponentName> resumed = new ArrayList<>();
        synchronized (WAITING) {
            for (ComponentName component : WAITING) {
                if (packageName.equals(component.getPackageName())) {
                    resumed.add(component);
                }
            }
            WAITING.removeAll(resumed);
        }
        if (resumed.isEmpty()) {
            return;
        }

        Object manager = managerService;
        if (manager == null) {
            return;
        }
        Object lock = XposedHelpers.callMethod(manager, "getLock");
        synchronized (lock) {
            Object state = XposedHelpers.callMethod(manager, "getCurrentUserState");
            componentSet(state, "mCrashedServices").removeAll(resumed);
            XposedHelpers.callMethod(manager, "onUserStateChangedLocked", state);
        }
        XposedBridge.log(TAG + ": resumed " + resumed);
    }
}
