package com.verity.infinitecraft.offline;

import org.json.JSONException;
import org.json.JSONObject;

public class CraftNode {
    public long id;
    public String itemName;
    public float x;
    public float y;

    public CraftNode(long id, String itemName, float x, float y) {
        this.id = id;
        this.itemName = itemName;
        this.x = clamp(x);
        this.y = clamp(y);
    }

    public JSONObject toJson() throws JSONException {
        JSONObject out = new JSONObject();
        out.put("id", id);
        out.put("item", itemName);
        out.put("x", x);
        out.put("y", y);
        return out;
    }

    public static CraftNode fromJson(JSONObject in) {
        return new CraftNode(in.optLong("id", System.nanoTime()),
                in.optString("item", "Неизвестное"),
                (float) in.optDouble("x", 0.5),
                (float) in.optDouble("y", 0.5));
    }

    private static float clamp(float value) {
        return Math.max(0.06f, Math.min(0.94f, value));
    }
}
