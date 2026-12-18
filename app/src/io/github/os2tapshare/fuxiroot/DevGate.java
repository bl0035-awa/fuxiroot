package io.github.os2tapshare.fuxiroot;

public final class DevGate {

    private static final boolean LOADED;

    static {
        boolean ok = false;
        try {
            System.loadLibrary("fuxiroot_gate");
            ok = true;
        } catch (Throwable ignored) {
        }
        LOADED = ok;
    }

    private DevGate() {}

    public static boolean available() {
        return LOADED;
    }

    public static boolean verifyAnswer(String answer) {
        if (!LOADED) return false;
        try {
            return nativeVerifyAnswer(answer);
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean startStage(int stage) {
        if (!LOADED) return false;
        try {
            return nativeStartStage(stage);
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean confirmStage(int stage) {
        if (!LOADED) return false;
        try {
            return nativeConfirmStage(stage);
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isUnlocked() {
        if (!LOADED) return false;
        try {
            return nativeIsUnlocked();
        } catch (Throwable t) {
            return false;
        }
    }

    public static void reset() {
        if (!LOADED) return;
        try {
            nativeReset();
        } catch (Throwable ignored) {
        }
    }

    private static native boolean nativeVerifyAnswer(String answer);
    private static native boolean nativeStartStage(int stage);
    private static native boolean nativeConfirmStage(int stage);
    private static native boolean nativeIsUnlocked();
    private static native void nativeReset();
}
