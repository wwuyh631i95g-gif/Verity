package com.verity.infinitecraft;

import android.graphics.Color;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;

public class CraftItem {
    public String name;
    public String description;
    public int color;
    public final ArrayList<String> glyphFrames = new ArrayList<>();
    public final ArrayList<JSONArray> vectorFrames = new ArrayList<>();

    private static final int[] PALETTE = new int[] {
        Color.rgb(88, 185, 218), Color.rgb(255, 142, 90), Color.rgb(133, 190, 133),
        Color.rgb(177, 150, 231), Color.rgb(236, 193, 104), Color.rgb(101, 178, 166),
        Color.rgb(225, 125, 162), Color.rgb(137, 161, 206)
    };

    public CraftItem(String name, String description) {
        this.name = name == null || name.trim().isEmpty() ? "Неизвестное" : name.trim();
        this.description = description == null ? "" : description;
        this.color = PALETTE[Math.abs(this.name.hashCode()) % PALETTE.length];
        for (String frame : defaultGlyphFrames(this.name)) glyphFrames.add(frame);
    }

    public JSONObject toJson() throws JSONException {
        JSONObject out = new JSONObject();
        out.put("name", name);
        out.put("description", description);
        out.put("color", color);
        JSONArray glyph = new JSONArray();
        for (String frame : glyphFrames) glyph.put(frame);
        out.put("glyphFrames", glyph);
        JSONArray vectors = new JSONArray();
        for (JSONArray frame : vectorFrames) vectors.put(frame);
        out.put("vectorFrames", vectors);
        return out;
    }

    public static CraftItem fromJson(JSONObject in) throws JSONException {
        CraftItem item = new CraftItem(in.optString("name", "Неизвестное"),
                in.optString("description", ""));
        item.color = in.optInt("color", item.color);
        item.glyphFrames.clear();
        JSONArray glyph = in.optJSONArray("glyphFrames");
        if (glyph != null) {
            for (int i = 0; i < glyph.length() && i < 6; i++) {
                String frame = glyph.optString(i, "");
                if (!frame.isEmpty()) item.glyphFrames.add(frame);
            }
        }
        if (item.glyphFrames.isEmpty()) {
            for (String frame : defaultGlyphFrames(item.name)) item.glyphFrames.add(frame);
        }
        item.vectorFrames.clear();
        JSONArray vectors = in.optJSONArray("vectorFrames");
        if (vectors != null) {
            for (int i = 0; i < vectors.length() && i < 6; i++) {
                JSONArray frame = vectors.optJSONArray(i);
                if (frame != null) item.vectorFrames.add(frame);
            }
        }
        return item;
    }

    public static String[] defaultGlyphFrames(String name) {
        String n = name == null ? "" : name.toLowerCase();
        if (n.contains("вода") || n.contains("океан") || n.contains("море")) return new String[] {
            "   ~~~~~   \n ~~~~~~~~~ \n~~~~~~~~~~~\n  ~~~~~~~  ",
            " ~~~~~~~~~ \n~~~~~~~~~~~\n   ~~~~~   \n~~~~~~~~~~~"
        };
        if (n.contains("огонь") || n.contains("плам")) return new String[] {
            "    .    \n   /\\\\   \n  / **\\\\  \n / ****\\\\ \n/********\\\\",
            "    *    \n   /**\\\\  \n  / ***\\\\ \n / *****\\\\\n/********\\\\"
        };
        if (n.contains("земля") || n.contains("почва")) return new String[] {
            "  .  .  .  \n-------------\n#############\n#############",
            " .   .   .   \n-------------\n#############\n#############"
        };
        if (n.contains("воздух") || n.contains("ветер")) return new String[] {
            "  ~~~~~~~~  \n~~~~   ~~~~~\n  ~~~~~~    \n~~~~~~~     ",
            " ~~~~~~~~   \n  ~~~~~  ~~~\n~~~~~~~     \n   ~~~~~~~~ "
        };
        if (n.contains("пар")) return new String[] {
            "   ( )   \n  (   )  \n (     ) \n~~~~~~~~~",
            "  (   )  \n ( ) ( ) \n   (   ) \n~~~~~~~~~"
        };
        if (n.contains("гряз")) return new String[] {
            " . . . . . \n  ######## \n############\n  # ## #   ",
            " . . . . . \n ######### \n############\n   ## # #  "
        };
        if (n.contains("лава")) return new String[] {
            "  .  *  .  \n /^^^^^^^\\\\ \n/#########\\\\\n  *  ##  * ",
            " *  .  *   \n /^^^^^^^\\\\ \n/#########\\\\\n ##  * ##  "
        };
        if (n.contains("вулкан")) return new String[] {
            "    ( )    \n   (   )   \n  /^^^^^\\\\  \n /#######\\\\ \n/#########\\\\",
            "   (   )   \n    ( )    \n  /^^^^^\\\\  \n /#######\\\\ \n/#########\\\\"
        };
        if (n.contains("рыб")) return new String[] {
            "   >((((:>   \n <((((:       \n   >((((:>   ",
            "    >((((:>  \n <((((:        \n    >((((:>  "
        };
        if (n.contains("водопад")) return new String[] {
            "||  ~~~~~  ||\n||  ~~~~~  ||\n||  ~~~~~  ||\n||_________||",
            "|| ~~~~~~~ ||\n|| ~~~~~~~ ||\n|| ~~~~~~~ ||\n||_________||"
        };
        if (n.contains("облак") || n.contains("туман")) return new String[] {
            "   .--.     \n .(    ).   \n(___.__)__) ",
            "     .--.   \n  .(    ).  \n (___.,__)  "
        };
        if (n.contains("дерев")) return new String[] {
            "    &&&    \n  &&&&&&&  \n &&&&&&&&& \n    |||    \n    |||    ",
            "   &&&&    \n &&&&&&&&  \n&&&&&&&&&& \n    |||    \n    |||    "
        };
        if (n.contains("кам") || n.contains("скал")) return new String[] {
            "    ____   \n  _(    )_ \n /        \\\n/__________\\",
            "     ___   \n  __(   )__\n /        \\\n/__________\\"
        };
        return new String[] {
            "    .---.    \n  .'     '.  \n /  .---.  \\\n|  (     )  |\n \\  '---'  /\n  '._____.  ",
            "   .----.    \n .'      '.  \n/   .--.   \\\n|  (    )  |\n\\   '--'   /\n '.______.' "
        };
    }
}