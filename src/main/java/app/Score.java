package app;

import static java.lang.Math.*;

// Alle Punkte in Hundertsteln. Die Reihenfolge der Rundungen entspricht tag.c.
record Score(int focus, int sleep, int sport, int clean, int routine, int recovery,
             Factor factor, int bonus, int penalty, int minutes) {
    int raw() { return focus + sleep + sport + clean + routine + recovery; }
    record Factor(int numerator, int denominator) {
        int apply(int points) { return (int)((long)points * numerator / denominator); }
        String display() {
            return new java.text.DecimalFormat("0.00##",
                java.text.DecimalFormatSymbols.getInstance(java.util.Locale.GERMANY))
                .format((double)numerator / denominator);
        }
    }
    int corrected() { return factor.apply(raw()); }
    boolean stable() { return clean > 0 && minutes >= 60 && corrected() >= 6000; }
    int extra() { return stable() ? min(bonus, 1000) : 0; }
    int total() { return max(0, corrected() + extra() - penalty); }

    static int multiplier(int m) {
        return m == 0 ? 60 : m <= 60 ? 70 : m <= 120 ? 80 : m <= 180 ? 90
                : m <= 240 ? 100 : m <= 300 ? 105 : 110;
    }

    private static int clockDiff(int a, int b) {
        int d = abs(a-b);
        return min(d, 1440-d);
    }

    private static int component(int diff, int tolerance) {
        return max(0, 1000 - (diff * 1000 + tolerance/2) / tolerance);
    }

    static int sleepPoints(int mode, int bed, int wake) {
        if (mode == 5) return wake <= 600 ? 1500 : 0;
        boolean early = mode == 3;
        int tolerance = mode == 2 || mode == 7 ? 240 : 180;
        int duration = floorMod(wake-bed, 1440);
        int quality = (2 * component(abs(duration - (early ? 360 : 465)), tolerance)
                + component(clockDiff(bed, early ? 1335 : 1395), tolerance)
                + component(clockDiff(wake, early ? 270 : 420), tolerance)) / 4;
        return ((mode == 1 ? 700 : 1500) * quality + 500) / 1000;
    }

    static Score calculate(int mode, int m, int units, int lectures, int active,
                           int bed, int wake, int level, boolean recent, boolean clean,
                           int habits, boolean nap, int bonus, int penalties) {
        int focus = switch (mode) {
            case 1 -> min(6000, (m*6000+180)/360);
            case 3 -> m >= 120 ? 3700 : m >= 90 ? 2700 : m >= 60 ? 1700 : units*400;
            case 4 -> m >= 120 ? 4200 : m >= 90 ? 3200 : m >= 60 ? 2200 : m >= 30 ? 1200 : 0;
            default -> (m*4200+180)/360 + (mode == 6 ? (lectures-active)*300 + active*700 : 0);
        };
        int sport = level == 0 ? 0 : mode == 1 ? 1200 : 1500;
        if (level == 1 && !recent && mode != 3 && mode != 5) sport /= 2;
        return new Score(focus, sleepPoints(mode, bed, wake), sport,
                clean ? (mode == 1 ? 1500 : 1800) : 0, habits*(mode == 1 ? 150 : 250),
                mode == 3 && nap ? 500 : 0, new Factor(mode == 3 || mode == 4 ? 100 : multiplier(m), 100),
                bonus, penalties*300, m);
    }
}
