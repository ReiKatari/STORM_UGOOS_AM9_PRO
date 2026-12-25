package com.storm.atvupdater;

import java.lang.reflect.Method;

/**
 * Shared reflection wrapper for vendor.amlogic.hardware.systemcontrol@1.0::ISystemControl HIDL calls.
 */
public final class SystemControlHal {
    public static final String IFACE = "vendor.amlogic.hardware.systemcontrol@1.0::ISystemControl";
    private static final int TX_SET_PROPERTY = 17;
    private static final int TX_HAS_AICOLOR = 239; // 0xef
    private static final int TX_SET_AICOLOR = 240; // 0xf0
    private static final int TX_GET_AICOLOR = 241; // 0xf1

    private SystemControlHal() {
    }

    public static String getSysProp(String key, String defVal) {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            Method m = sp.getMethod("get", String.class, String.class);
            Object v = m.invoke(null, key, defVal);
            return v != null ? String.valueOf(v) : defVal;
        } catch (Throwable ignored) {
            return defVal;
        }
    }

    public static boolean setProperty(String key, String val) {
        Object req = null;
        Object rep = null;
        try {
            Object binder = getBinder();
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
        } catch (Throwable ignored) {
            return false;
        } finally {
            releaseParcel(req);
            releaseParcel(rep);
        }
    }

    public static boolean hasAiColorFunc() {
        Object req = null;
        Object rep = null;
        try {
            Object binder = getBinder();
            if (binder == null) return false;
            Class<?> hp = Class.forName("android.os.HwParcel");
            req = hp.getDeclaredConstructor().newInstance();
            rep = hp.getDeclaredConstructor().newInstance();
            hp.getMethod("writeInterfaceToken", String.class).invoke(req, IFACE);
            transact(binder, TX_HAS_AICOLOR, hp, req, rep);
            Object rc = hp.getMethod("readInt32").invoke(rep);
            return (rc instanceof Integer) && ((Integer) rc) == 0;
        } catch (Throwable ignored) {
            return false;
        } finally {
            releaseParcel(req);
            releaseParcel(rep);
        }
    }

    public static int getAiColor() {
        Object req = null;
        Object rep = null;
        try {
            Object binder = getBinder();
            if (binder == null) return -1;
            Class<?> hp = Class.forName("android.os.HwParcel");
            req = hp.getDeclaredConstructor().newInstance();
            rep = hp.getDeclaredConstructor().newInstance();
            hp.getMethod("writeInterfaceToken", String.class).invoke(req, IFACE);
            transact(binder, TX_GET_AICOLOR, hp, req, rep);
            Object val = hp.getMethod("readInt32").invoke(rep);
            return (val instanceof Integer) ? (Integer) val : -1;
        } catch (Throwable ignored) {
            return -1;
        } finally {
            releaseParcel(req);
            releaseParcel(rep);
        }
    }

    public static boolean setAiColor(int mode) {
        Object req = null;
        Object rep = null;
        try {
            Object binder = getBinder();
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
        } catch (Throwable ignored) {
            return false;
        } finally {
            releaseParcel(req);
            releaseParcel(rep);
        }
    }

    private static Object getBinder() throws Exception {
        Class<?> hb = Class.forName("android.os.HwBinder");
        Method getSvc = hb.getMethod("getService", String.class, String.class);
        return getSvc.invoke(null, IFACE, "default");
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
