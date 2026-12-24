package dev.ramiro;

import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Saved with the world, so it survives death, dimension changes, restarts and reconnects. */
public class RoleState extends SavedData {
    private static final Codec<RoleState> CODEC = UUIDUtil.STRING_CODEC.listOf()
            .fieldOf("players").codec().xmap(RoleState::new, RoleState::all);
    private static final SavedDataType<RoleState> TYPE =
            new SavedDataType<>(RamiroMod.id("roles"), RoleState::new, CODEC, null);

    private final Set<UUID> players = new HashSet<>();

    private RoleState() {}

    private RoleState(List<UUID> saved) {
        players.addAll(saved);
    }

    public static RoleState get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public List<UUID> all() {
        return List.copyOf(players);
    }

    public boolean has(UUID id) {
        return players.contains(id);
    }

    public void set(UUID id, boolean value) {
        if (value ? players.add(id) : players.remove(id)) setDirty();
    }
}
