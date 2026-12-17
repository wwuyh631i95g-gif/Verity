package com.verity.colorshift;

import android.graphics.Bitmap;

final class ColorMapEngine {
    private ColorMapEngine() { }

    static Bitmap transform(Bitmap source, float sourceHue, float targetHue, float tolerance,
                            Bitmap texture, float textureStrength) {
        if (source == null) return null;
        final int width = source.getWidth();
        final int height = source.getHeight();
        final int[] pixels = new int[width * height];
        source.getPixels(pixels, 0, width, 0, 0, width, height);

        final int textureWidth = texture == null ? 0 : texture.getWidth();
        final int textureHeight = texture == null ? 0 : texture.getHeight();
        final int[] texturePixels;
        if (texture != null && textureWidth > 0 && textureHeight > 0) {
            texturePixels = new int[textureWidth * textureHeight];
            texture.getPixels(texturePixels, 0, textureWidth, 0, 0, textureWidth, textureHeight);
        } else {
            texturePixels = null;
        }

        final float safeTolerance = Math.max(0f, Math.min(180f, tolerance));
        final float strength = Math.max(0f, Math.min(1f, textureStrength));

        for (int y = 0; y < height; y++) {
            final int row = y * width;
            for (int x = 0; x < width; x++) {
                final int index = row + x;
                final int original = pixels[index];
                final int alpha = (original >>> 24) & 0xFF;
                if (alpha < 16) continue;

                final int red = (original >>> 16) & 0xFF;
                final int green = (original >>> 8) & 0xFF;
                final int blue = original & 0xFF;
                final int max = Math.max(red, Math.max(green, blue));
                final int min = Math.min(red, Math.min(green, blue));
                final int delta = max - min;
                if (max < 8 || delta < 8) continue;

                final float saturation = delta / (float) max;
                if (saturation < 0.16f) continue;

                final float hue = hueOf(red, green, blue, max, delta);
                float hueDistance = Math.abs(hue - sourceHue);
                hueDistance = Math.min(hueDistance, 360f - hueDistance);
                if (hueDistance > safeTolerance) continue;

                final float value = max / 255f;
                int mapped = fromHsv(alpha, targetHue, saturation, value);

                if (texturePixels != null && strength > 0f) {
                    final int textureColor = texturePixels[(y % textureHeight) * textureWidth + (x % textureWidth)];
                    final int textureAlpha = (textureColor >>> 24) & 0xFF;
                    final int mix = Math.round(textureAlpha * strength);
                    if (mix > 0) mapped = blend(mapped, textureColor, mix);
                }
                pixels[index] = mapped;
            }
        }

        Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        result.setPixels(pixels, 0, width, 0, 0, width, height);
        return result;
    }

    private static float hueOf(int red, int green, int blue, int max, int delta) {
        float hue;
        if (max == red) {
            hue = 60f * ((green - blue) / (float) delta);
        } else if (max == green) {
            hue = 60f * (2f + (blue - red) / (float) delta);
        } else {
            hue = 60f * (4f + (red - green) / (float) delta);
        }
        if (hue < 0f) hue += 360f;
        return hue;
    }

    private static int fromHsv(int alpha, float hue, float saturation, float value) {
        float h = hue % 360f;
        if (h < 0f) h += 360f;
        float chroma = value * saturation;
        float section = h / 60f;
        float x = chroma * (1f - Math.abs((section % 2f) - 1f));
        float r = 0f, g = 0f, b = 0f;

        if (section < 1f) { r = chroma; g = x; }
        else if (section < 2f) { r = x; g = chroma; }
        else if (section < 3f) { g = chroma; b = x; }
        else if (section < 4f) { g = x; b = chroma; }
        else if (section < 5f) { r = x; b = chroma; }
        else { r = chroma; b = x; }

        float match = value - chroma;
        int outR = clamp(Math.round((r + match) * 255f));
        int outG = clamp(Math.round((g + match) * 255f));
        int outB = clamp(Math.round((b + match) * 255f));
        return (alpha << 24) | (outR << 16) | (outG << 8) | outB;
    }

    private static int blend(int base, int over, int amount) {
        int a = (base >>> 24) & 0xFF;
        int br = (base >>> 16) & 0xFF;
        int bg = (base >>> 8) & 0xFF;
        int bb = base & 0xFF;
        int or = (over >>> 16) & 0xFF;
        int og = (over >>> 8) & 0xFF;
        int ob = over & 0xFF;
        int inv = 255 - amount;
        int r = (br * inv + or * amount) / 255;
        int g = (bg * inv + og * amount) / 255;
        int b = (bb * inv + ob * amount) / 255;
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }
}
