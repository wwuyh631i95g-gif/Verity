package com.verity.infinitecraft.offline;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class CraftItem {
    public final String name;
    public final String description;
    public final int color;
    public final String kind;

    public CraftItem(String name, String description) {
        this.name = name == null || name.trim().isEmpty() ? "Неизвестное" : name.trim();
        this.description = description == null ? "" : description;
        this.kind = RecipeEngine.kindFor(this.name);
        this.color = colorFor(this.name, this.kind);
    }

    private static int colorFor(String name, String kind) {
        int[] palette = {
            0xff52b8d5, 0xffff9855, 0xff80bd81, 0xffb49be8,
            0xffe6bd68, 0xff64b4a9, 0xffdf83a5, 0xff90a7cf
        };
        return palette[Math.floorMod((name + kind).hashCode(), palette.length)];
    }

    public JSONObject toJson() throws JSONException {
        JSONObject out = new JSONObject();
        out.put("name", name);
        out.put("description", description);
        out.put("color", color);
        return out;
    }

    public static CraftItem fromJson(JSONObject json) {
        return new CraftItem(json.optString("name", "Неизвестное"),
                json.optString("description", ""));
    }
}
