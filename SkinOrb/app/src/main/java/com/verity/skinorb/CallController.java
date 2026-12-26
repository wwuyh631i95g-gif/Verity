package com.verity.skinorb;

import android.telecom.Call;

public final class CallController {
    private static volatile SkinOrbInCallService service;
    private static volatile Call currentCall;
    private static volatile CallActivity activity;

    private CallController() { }

    static void attach(SkinOrbInCallService owner, Call call) {
        service = owner;
        currentCall = call;
        notifyActivity();
    }

    static void clear(Call call) {
        if (currentCall == call) {
            currentCall = null;
            service = null;
            notifyActivity();
        }
    }

    static Call getCall() {
        return currentCall;
    }

    static SkinOrbInCallService getService() {
        return service;
    }

    static void setActivity(CallActivity screen) {
        activity = screen;
        notifyActivity();
    }

    static void clearActivity(CallActivity screen) {
        if (activity == screen) activity = null;
    }

    static void notifyActivity() {
        CallActivity screen = activity;
        if (screen != null) {
            screen.runOnUiThread(screen::refreshFromCall);
        }
    }
}
