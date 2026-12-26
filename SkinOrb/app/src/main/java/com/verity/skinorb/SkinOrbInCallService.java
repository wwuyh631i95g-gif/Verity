package com.verity.skinorb;

import android.content.Intent;
import android.telecom.Call;
import android.telecom.InCallService;
import android.util.Log;

public class SkinOrbInCallService extends InCallService {
    private static final String TAG = "SkinOrbCall";
    private Call attachedCall;

    private final Call.Callback callback = new Call.Callback() {
        @Override
        public void onStateChanged(Call call, int state) {
            CallController.notifyActivity();
        }

        @Override
        public void onDetailsChanged(Call call, Call.Details details) {
            CallController.notifyActivity();
        }
    };

    @Override
    public void onCallAdded(Call call) {
        super.onCallAdded(call);
        if (attachedCall != null) {
            try { attachedCall.unregisterCallback(callback); } catch (RuntimeException ignored) { }
        }
        attachedCall = call;
        CallController.attach(this, call);
        call.registerCallback(callback);

        Intent intent = new Intent(this, CallActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        try {
            startActivity(intent);
        } catch (RuntimeException error) {
            Log.e(TAG, "Unable to open the call screen", error);
        }
    }

    @Override
    public void onCallRemoved(Call call) {
        try { call.unregisterCallback(callback); } catch (RuntimeException ignored) { }
        if (attachedCall == call) attachedCall = null;
        CallController.clear(call);
        super.onCallRemoved(call);
    }
}
