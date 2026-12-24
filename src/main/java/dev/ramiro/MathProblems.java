package dev.ramiro;

import java.util.Random;

/** All answers are whole numbers. Difficulty 0..3 = easy, medium, hard, extreme. */
public final class MathProblems {
    public static final class Problem {
        public final String text;
        public final long answer;
        Problem(String text, long answer) { this.text = text; this.answer = answer; }
    }

    private static final int[] BASES = {2, 3, 5, 10};
    private static final String[] SUB = {"\u2082", "\u2083", "\u2085", "\u2081\u2080"};

    private static int range(Random r, int min, int max) {
        return min + r.nextInt(max - min + 1);
    }

    private static long pow(int base, int exp) {
        long v = 1;
        for (int i = 0; i < exp; i++) v *= base;
        return v;
    }

    private static Problem p(String text, long answer) {
        return new Problem(text, answer);
    }

    private static String signed(long v) {
        return v < 0 ? "\u2212 " + (-v) : "+ " + v;
    }

    public static Problem next(int difficulty, Random r) {
        int a = range(r, 2, 9), b = range(r, 2, 9), c = range(r, 2, 12);
        int i = r.nextInt(BASES.length), k = range(r, 2, BASES[i] == 2 ? 8 : 4);
        String log = "log" + SUB[i] + "(" + pow(BASES[i], k) + ")";
        switch (difficulty) {
            case 0: {
                int x = range(r, 10, 99), y = range(r, 10, 99);
                return r.nextBoolean() ? p(x + " + " + y, x + y)
                        : p(Math.max(x, y) + " \u2212 " + Math.min(x, y), Math.abs(x - y));
            }
            case 1: {
                int x = range(r, 6, 19), y = range(r, 3, 12);
                int[] percents = {10, 20, 25, 50, 75};
                int pct = percents[r.nextInt(percents.length)], n = 20 * range(r, 2, 30);
                switch (r.nextInt(3)) {
                    case 0: return p(x + " \u00d7 " + y, (long) x * y);
                    case 1: return p((x * y) + " \u00f7 " + y + " + " + c, x + c);
                    default: return p(pct + "% of " + n, (long) n * pct / 100);
                }
            }
            case 2:
                switch (r.nextInt(4)) {
                    case 0: return p(log + " + " + c, k + c);
                    case 1: return p("\u221a" + (c * c) + " + \u221b" + (a * a * a) + " \u00d7 " + b, c + (long) a * b);
                    case 2: {
                        int x = range(r, -12, 12);
                        return p("Solve: " + a + "x " + signed(c) + " = " + (a * x + c) + "   x = ?", x);
                    }
                    default: return p("Solve: " + a + "(x \u2212 " + b + ") = " + (a * c) + "   x = ?", b + c);
                }
            default:
                switch (r.nextInt(4)) {
                    case 0: {
                        int small = range(r, -9, 5), big = small + range(r, 1, 9);
                        return p("Larger root: x\u00b2 " + signed(-(small + big)) + "x "
                                + signed((long) small * big) + " = 0", big);
                    }
                    case 1: {
                        int x = range(r, 3, 15), y = range(r, 2, 12);
                        return p("x + y = " + (x + y) + ", x \u2212 y = " + (x - y) + ".  x\u00b7y = ?", (long) x * y);
                    }
                    case 2: return p(log + " \u00d7 log\u2082(" + pow(2, a) + ") \u2212 \u221a" + (c * c), (long) k * a - c);
                    default: {
                        int d = range(r, 4, 15);
                        return p("Solve: \u221a(x + " + c + ") + " + a + " = " + (d + a) + "   x = ?", (long) d * d - c);
                    }
                }
        }
    }
}
