package io.github.hadewin666.tiefenlicht;

/** Where the moon stands on its way around the earth, calculated on the phone. */
final class Moon {
    private static final long J2000 = 946_728_000_000L;

    private Moon() {}

    /** 0 = new moon, 90 = first quarter, 180 = full moon, 270 = last quarter. After Meeus, Astronomical Algorithms, chapter 48. */
    static double phase(long millis) {
        double d = (millis - J2000) / 86_400_000.0;
        double e = Math.toRadians(297.8502 + 12.19074912 * d);
        double sun = Math.toRadians(357.5291 + .98560028 * d), moon = Math.toRadians(134.9634 + 13.06499295 * d);
        double p = Math.toDegrees(e) + 6.289 * Math.sin(moon) - 2.100 * Math.sin(sun) + 1.274 * Math.sin(2 * e - moon)
                + .658 * Math.sin(2 * e) + .214 * Math.sin(2 * moon) + .110 * Math.sin(e);
        return (p % 360 + 360) % 360;
    }

    /** How much of the disc is lit, in percent. */
    static int lit(double phase) {
        return (int) Math.round(50 * (1 - Math.cos(Math.toRadians(phase))));
    }

    static String name(double phase) {
        double near = 12; // About a day before and after, as calendars and the eye see it.
        if (phase < near || phase > 360 - near) return "Neumond";
        if (Math.abs(phase - 90) < near) return "Halbmond, zunehmend";
        if (Math.abs(phase - 180) < near) return "Vollmond";
        if (Math.abs(phase - 270) < near) return "Halbmond, abnehmend";
        if (phase < 90) return "Zunehmende Sichel";
        if (phase < 180) return "Zunehmender Mond";
        return phase < 270 ? "Abnehmender Mond" : "Abnehmende Sichel";
    }
}
