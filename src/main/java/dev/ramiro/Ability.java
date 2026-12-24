package dev.ramiro;

/** reach 0 = no target needed. strike = may share the loadout with a second strike. */
public enum Ability {
    DISINTEGRATION(32, true), SONIC_WHISTLE(0, false), MATH_ELIMINATION(32, true), SONIC_PUNCH(8, true),
    SEISMIC_JUMP(0, false), FLIGHT(0, false), MATH_EXAM(8, true), LIMB(10, true),
    TELEKINESIS(32, false), SIZE(32, false), POSSESS(16, false), MORPH(32, false);

    public final double reach;
    public final boolean strike;

    Ability(double reach, boolean strike) {
        this.reach = reach;
        this.strike = strike;
    }

    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    public String key() { return "item.ramiro.book_" + id(); }
    public boolean passive() { return this == SEISMIC_JUMP || this == FLIGHT; }

    public static Ability byIndex(int i) {
        return i >= 0 && i < values().length ? values()[i] : null;
    }
}
