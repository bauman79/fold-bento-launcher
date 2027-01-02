package com.personal.foldbento.scenery;

/** Light, sky and weather of a little place at one moment. Plain numbers, so it can be tested without a phone. */
public final class SceneryLook {
    public final float[] skyTop = new float[3], skyBottom = new float[3];
    /** Towards the sun or the moon. The camera looks from (1, 0, 1). */
    public final float[] light = new float[3], lightColor = new float[3];
    public final float[] above = new float[3], below = new float[3];
    /** 0 by day, 1 when windows and lamps are fully on. */
    public float night;
    public float snowCover, wet, rain, snowfall, cloud, fog, wind;
    public boolean storm;

    private static final float[]
        DAY_TOP = hex(0x5FA8E6), DAY_LOW = hex(0xD9ECF6), GOLD_TOP = hex(0x6C6BB5), GOLD_LOW = hex(0xFFAE85),
        NIGHT_TOP = hex(0x12163C), NIGHT_LOW = hex(0x43357F), GREY_TOP = hex(0x7E95AB), GREY_LOW = hex(0xCBD6DF),
        DARK_TOP = hex(0x171C38), DARK_LOW = hex(0x363A62);

    static float[] hex(int c) { return new float[]{(c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f}; }
    static float step(float a, float b, float x) { float t = Math.max(0, Math.min(1, (x - a) / (b - a))); return t * t * (3 - 2 * t); }
    static float mix(float a, float b, float t) { return a + (b - a) * t; }

    /**
     * @param hour     time there, 0..24
     * @param sunrise  hour of sunrise, sunset likewise
     * @param code     WMO weather code
     * @param windKmh  wind speed
     * @param snowCm   snow lying on the ground
     */
    public static SceneryLook of(float hour, float sunrise, float sunset, int code, float windKmh, float tempC, float snowCm) {
        SceneryLook k = new SceneryLook();
        if (!(sunset > sunrise + 1)) { sunrise = 6.5f; sunset = 18.5f; }
        float in = Math.min(hour - sunrise, sunset - hour);
        float day = step(-.8f, 1.3f, in), gold = (float) Math.exp(-Math.pow((in - .15f) / .85f, 2));

        boolean drizzle = code >= 51 && code <= 57, storm = code >= 95, snow = code >= 71 && code <= 77 || code == 85 || code == 86;
        boolean wetRain = drizzle || code >= 61 && code <= 67 || code >= 80 && code <= 82 || storm;
        int part = code % 10;
        k.storm = storm;
        k.rain = !wetRain ? 0 : drizzle ? .35f : storm || code == 65 || code == 82 ? 1 : code == 61 || code == 80 ? .55f : .8f;
        k.snowfall = !snow ? 0 : part == 1 || code == 85 ? .5f : part == 3 ? .8f : 1;
        k.fog = code == 45 || code == 48 ? 1 : k.snowfall * .25f + k.rain * .12f;
        k.cloud = wetRain || snow ? 1 : code == 3 ? .9f : code == 2 ? .5f : code == 1 ? .25f : k.fog >= 1 ? .8f : 0;
        k.wet = wetRain ? .5f + .5f * k.rain : 0;
        k.snowCover = Math.max(snow ? .45f + .4f * k.snowfall : 0, tempC > 6 ? 0 : Math.min(1, snowCm / 5));
        k.wind = Math.min(1, windKmh / 45);
        float dull = Math.max(0, (k.cloud - .3f) / .7f) * .9f;
        k.night = 1 - step(-.35f, .9f, in - dull * .35f);

        for (int i = 0; i < 3; i++) {
            float top = mix(mix(NIGHT_TOP[i], DAY_TOP[i], day), GOLD_TOP[i], gold * .85f), low = mix(mix(NIGHT_LOW[i], DAY_LOW[i], day), GOLD_LOW[i], gold * .9f);
            k.skyTop[i] = mix(top, mix(DARK_TOP[i], GREY_TOP[i], day), dull * (1 - gold * .45f));
            k.skyBottom[i] = mix(low, mix(DARK_LOW[i], GREY_LOW[i], day), dull * (1 - gold * .45f));
        }
        // The two lights hand over while both are dark, so shadows never jump.
        float sun = Math.max(0, day - .3f) / .7f, moon = Math.max(0, .3f - day) / .3f;
        float across, up;
        if (day > .3f) {
            double a = Math.PI * Math.max(0, Math.min(1, (hour - sunrise) / (sunset - sunrise)));
            across = (float) -Math.cos(a) * .95f; up = .42f + .6f * (float) Math.sin(a);
        } else { across = -.55f; up = .8f; }
        float front = .28f, h = .7071f;
        k.light[0] = (across + front) * h; k.light[1] = up; k.light[2] = (front - across) * h;
        float l = (float) Math.sqrt(k.light[0] * k.light[0] + up * up + k.light[2] * k.light[2]);
        for (int i = 0; i < 3; i++) k.light[i] /= l;
        float[] noon = {2.45f, 2.2f, 1.85f}, late = {3f, 1.45f, .7f}, moonlight = {.26f, .30f, .70f};
        float[] dayAbove = {.50f, .66f, .95f}, lateAbove = {.50f, .40f, .62f}, nightAbove = {.10f, .10f, .30f}, dayBelow = {.40f, .36f, .30f}, nightBelow = {.05f, .035f, .10f};
        for (int i = 0; i < 3; i++) {
            k.lightColor[i] = (mix(noon[i], late[i], gold) * sun * (1 - .8f * dull) + moonlight[i] * moon * (1 - .6f * dull));
            k.above[i] = mix(mix(nightAbove[i], dayAbove[i], day), lateAbove[i], gold * .7f) * (1 + .45f * dull * day);
            k.below[i] = mix(nightBelow[i], dayBelow[i], day) * (1 + .35f * dull * day);
        }
        return k;
    }

    /** Moves a part of the way (0..1) to [to], so a change of hour or weather flows instead of jumping. */
    public void towards(SceneryLook to, float part) {
        float[][] mine = {skyTop, skyBottom, light, lightColor, above, below}, its = {to.skyTop, to.skyBottom, to.light, to.lightColor, to.above, to.below};
        for (int i = 0; i < mine.length; i++) for (int j = 0; j < 3; j++) mine[i][j] = mix(mine[i][j], its[i][j], part);
        float l = (float) Math.sqrt(light[0] * light[0] + light[1] * light[1] + light[2] * light[2]);
        if (l > 1e-4f) for (int i = 0; i < 3; i++) light[i] /= l;
        night = mix(night, to.night, part); snowCover = mix(snowCover, to.snowCover, part); wet = mix(wet, to.wet, part);
        rain = mix(rain, to.rain, part); snowfall = mix(snowfall, to.snowfall, part); cloud = mix(cloud, to.cloud, part);
        fog = mix(fog, to.fog, part); wind = mix(wind, to.wind, part); storm = to.storm;
    }

    /** Whether moving on to [to] would not be seen any more. */
    public boolean near(SceneryLook to) {
        float d = Math.abs(night - to.night) + Math.abs(rain - to.rain) + Math.abs(snowfall - to.snowfall) + Math.abs(snowCover - to.snowCover) + Math.abs(cloud - to.cloud) + Math.abs(fog - to.fog);
        for (int i = 0; i < 3; i++) d += Math.abs(skyTop[i] - to.skyTop[i]) + Math.abs(light[i] - to.light[i]);
        return d < .012f;
    }

    private static boolean dark(float[] c) { return .299f * c[0] + .587f * c[1] + .114f * c[2] < .58f; }
    /** Dark letters by day, light ones at night: whichever can be read on the upper or the lower sky. */
    public boolean lightInk() { return dark(skyTop); }
    public boolean lightInkBelow() { return dark(skyBottom); }
}
