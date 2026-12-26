package com.storm.atvupdater;

import android.util.Log;

import java.lang.reflect.Method;

/**
 * Shared reflection wrapper for vendor.amlogic.hardware.systemcontrol@1.0::ISystemControl HIDL calls.
 * Caches the HIDL binder with automatic single-retry invalidation on remote failure.
 */
public final class SystemControlHal {
    private static final String TAG = "SystemControlHal";
    public static final String IFACE = "vendor.amlogic.hardware.systemcontrol@1.0::ISystemControl";
    private static final int TX_SET_PROPERTY = 17;
    private static final int TX_HAS_AICOLOR = 239; // 0xef
    private static final int TX_SET_AICOLOR = 240; // 0xf0
    private static final int TX_GET_AICOLOR = 241; // 0xf1

    private static final Object BINDER_LOCK = new Object();
    private static volatile Object cachedBinder;

    private SystemControlHal() {
    }

    public static String getSysProp(String key, String defVal) {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            Method m = sp.getMethod("get", String.class, String.class);
            Object v = m.invoke(null, key, defVal);
            return v != null ? String.valueOf(v) : defVal;
        } catch (Throwable t) {
            Log.w(TAG, "getSysProp failed for " + key + ": " + t.getMessage());
            return defVal;
        }
    }

    public static boolean setProperty(String key, String val) {
        for (int attempt = 0; attempt < 2; attempt++) {
            Object req = null;
            Object rep = null;
            try {
                Object binder = getBinder(attempt > 0);
                if (binder == null) return false;
                Class<?> hp = Class.forName("android.os.HwParcel");
                req = hp.getDeclaredConstructor().newInstance();
                rep = hp.getDeclaredConstructor().newInstance();
                hp.getMethod("writeInterfaceToken", String.class).invoke(req, IFACE);
                Method writeStr = hp.getMethod("writeString", String.class);
                writeStr.invoke(req, key);
                writeStr.invoke(req, val);
                transact(binder, TX_SET_PROPERTY, hp, req, rep);
                return true;
            } catch (Throwable t) {
                invalidateBinder();
                if (attempt == 1) {
                    Log.w(TAG, "setProperty failed for " + key + ": " + t.getMessage());
                }
            } finally {
                releaseParcel(req);
                releaseParcel(rep);
            }
        }
        return false;
    }

    public static boolean hasAiColorFunc() {
        for (int attempt = 0; attempt < 2; attempt++) {
            Object req = null;
            Object rep = null;
            try {
                Object binder = getBinder(attempt > 0);
                if (binder == null) return false;
                Class<?> hp = Class.forName("android.os.HwParcel");
                req = hp.getDeclaredConstructor().newInstance();
                rep = hp.getDeclaredConstructor().newInstance();
                hp.getMethod("writeInterfaceToken", String.class).invoke(req, IFACE);
                transact(binder, TX_HAS_AICOLOR, hp, req, rep);
                Object rc = hp.getMethod("readInt32").invoke(rep);
                return (rc instanceof Integer) && ((Integer) rc) == 0;
            } catch (Throwable t) {
                invalidateBinder();
                if (attempt == 1) {
                    Log.w(TAG, "hasAiColorFunc failed: " + t.getMessage());
                }
            } finally {
                releaseParcel(req);
                releaseParcel(rep);
            }
        }
        return false;
    }

    public static int getAiColor() {
        for (int attempt = 0; attempt < 2; attempt++) {
            Object req = null;
            Object rep = null;
            try {
                Object binder = getBinder(attempt > 0);
                if (binder == null) return -1;
                Class<?> hp = Class.forName("android.os.HwParcel");
                req = hp.getDeclaredConstructor().newInstance();
                rep = hp.getDeclaredConstructor().newInstance();
                hp.getMethod("writeInterfaceToken", String.class).invoke(req, IFACE);
                transact(binder, TX_GET_AICOLOR, hp, req, rep);
                Object val = hp.getMethod("readInt32").invoke(rep);
                return (val instanceof Integer) ? (Integer) val : -1;
            } catch (Throwable t) {
                invalidateBinder();
                if (attempt == 1) {
                    Log.w(TAG, "getAiColor failed: " + t.getMessage());
                }
            } finally {
                releaseParcel(req);
                releaseParcel(rep);
            }
        }
        return -1;
    }

    public static boolean setAiColor(int mode) {
        for (int attempt = 0; attempt < 2; attempt++) {
            Object req = null;
            Object rep = null;
            try {
                Object binder = getBinder(attempt > 0);
                if (binder == null) return false;
                Class<?> hp = Class.forName("android.os.HwParcel");
                req = hp.getDeclaredConstructor().newInstance();
                rep = hp.getDeclaredConstructor().newInstance();
                hp.getMethod("writeInterfaceToken", String.class).invoke(req, IFACE);
                Method writeInt = hp.getMethod("writeInt32", int.class);
                writeInt.invoke(req, mode);
                writeInt.invoke(req, 1); // isSave = 1
                transact(binder, TX_SET_AICOLOR, hp, req, rep);
                Object rc = hp.getMethod("readInt32").invoke(rep);
                return (rc instanceof Integer) && ((Integer) rc) >= 0;
            } catch (Throwable t) {
                invalidateBinder();
                if (attempt == 1) {
                    Log.w(TAG, "setAiColor(" + mode + ") failed: " + t.getMessage());
                }
            } finally {
                releaseParcel(req);
                releaseParcel(rep);
            }
        }
        return false;
    }

    private static Object getBinder(boolean forceRefresh) throws Exception {
        Object cur = cachedBinder;
        if (!forceRefresh && cur != null) return cur;
        synchronized (BINDER_LOCK) {
            if (!forceRefresh && cachedBinder != null) return cachedBinder;
            Class<?> hb = Class.forName("android.os.HwBinder");
            Method getSvc = hb.getMethod("getService", String.class, String.class);
            cachedBinder = getSvc.invoke(null, IFACE, "default");
            return cachedBinder;
        }
    }

    private static void invalidateBinder() {
        synchronized (BINDER_LOCK) {
            cachedBinder = null;
        }
    }

    private static void transact(Object binder, int code, Class<?> hp, Object req, Object rep) throws Exception {
        Class<?> ihb = Class.forName("android.os.IHwBinder");
        ihb.getMethod("transact", int.class, hp, hp, int.class)
                .invoke(binder, code, req, rep, 0);
        hp.getMethod("verifySuccess").invoke(rep);
    }

    private static void releaseParcel(Object parcel) {
        if (parcel == null) return;
        try {
            parcel.getClass().getMethod("release").invoke(parcel);
        } catch (Throwable ignored) {
        }
    }
}
