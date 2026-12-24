package dev.ramiro;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

import java.util.*;

/** Books or radial menu. Radial: up to 3 = jump, flight and one more, or two strikes. */
public final class Loadout {
    private static final Set<UUID> MENU = new HashSet<>();
    private static final Map<UUID, List<Ability>> PICKS = new HashMap<>();

    public static boolean menuMode(UUID id) { return MENU.contains(id); }

    static List<Ability> picks(UUID id) { return PICKS.computeIfAbsent(id, k -> new ArrayList<>()); }

    static void mode(ServerPlayer p, boolean menu) {
        if (menu) MENU.add(p.getUUID()); else MENU.remove(p.getUUID());
        Flight.stop(p);
        AbilityBooks.reconcile(p, true);
        apply(p);
    }

    static void toggle(ServerPlayer p, Ability a) {
        List<Ability> list = picks(p.getUUID());
        if (!list.remove(a)) {
            if (!a.passive()) {
                boolean withPassive = list.stream().anyMatch(Ability::passive);
                List<Ability> active = list.stream().filter(x -> !x.passive()).toList();
                // a second active is only kept when both are strikes and no passive is equipped
                if (!active.isEmpty() && (withPassive || !a.strike || !active.get(0).strike || active.size() > 1))
                    list.remove(active.get(active.size() - 1));
            } else {
                List<Ability> active = list.stream().filter(x -> !x.passive()).toList();
                if (active.size() > 1) list.remove(active.get(1));
            }
            list.add(a);
        }
        if (a == Ability.FLIGHT && !list.contains(a)) Flight.stop(p);
        apply(p);
    }

    static void apply(ServerPlayer p) {
        List<Ability> list = picks(p.getUUID());
        if (menuMode(p.getUUID()) && list.contains(Ability.FLIGHT)) Flight.enable(p);
        int mask = 0, first = -1, second = -1;
        for (Ability a : list) {
            mask |= 1 << a.ordinal();
            if (a.passive()) continue;
            if (first < 0) first = a.ordinal(); else second = a.ordinal();
        }
        ServerPlayNetworking.send(p, new Payloads.Msg(Payloads.LOADOUT, mask, (first + 1) | (second + 1) << 8));
        ServerPlayNetworking.send(p, new Payloads.Msg(Payloads.MODE, menuMode(p.getUUID()) ? 1 : 0, 0));
    }

    static Ability active(UUID id, boolean secondary) {
        List<Ability> active = picks(id).stream().filter(x -> !x.passive()).toList();
        if (active.isEmpty()) return null;
        return secondary && active.size() > 1 ? active.get(1) : active.get(0);
    }

    static void reset() {
        MENU.clear();
        PICKS.clear();
    }
}
