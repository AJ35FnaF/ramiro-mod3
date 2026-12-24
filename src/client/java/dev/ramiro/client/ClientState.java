package dev.ramiro.client;

import dev.ramiro.Ability;
import dev.ramiro.AbilityBook;
import dev.ramiro.Payloads;
import dev.ramiro.RamiroMod;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public final class ClientState {
    public static final class Effect {
        public final int mode, duration;
        public int age;
        Effect(int mode, int duration) { this.mode = mode; this.duration = duration; }
    }

    public static final Set<UUID> RAMIROS = new HashSet<>();
    public static final Map<Integer, Effect> EFFECTS = new HashMap<>();
    static final Map<UUID, UUID> SKINS = new HashMap<>();
    private static final Map<Integer, Integer> LIMBS = new HashMap<>();
    static boolean menuMode, possessed;
    static int passives, first = -1, second = -1, puppet = -1, camera = -1;
    private static int possessKeys;
    private static float possessYaw, possessPitch;
    static int flash, haze, lock, correct, wrong, ticks, difficulty;
    static boolean flight;
    static String question = "";
    private static final int[] CAST_DELAY = new int[2];
    private static final Random RANDOM = new Random();

    static void roles(List<UUID> players) {
        RAMIROS.clear();
        RAMIROS.addAll(players);
        SkinOverride.refreshModel(Minecraft.getInstance());
    }

    public static boolean isLocked() {
        return lock > 0;
    }

    static void effect(int kind, int value) {
        switch (kind) {
            case Payloads.FLASH -> flash = value;
            case Payloads.HAZE -> haze = value;
            case Payloads.LOCK -> {
                lock = value;
                if (value > 0) Minecraft.getInstance().gui.setScreen(null);
            }
            case Payloads.CORRECT -> correct = value;
            case Payloads.WRONG -> wrong = value;
            case Payloads.FLIGHT -> flight = value != 0;
            default -> { }
        }
    }

    static void message(int kind, int a, int b) {
        Minecraft mc = Minecraft.getInstance();
        switch (kind) {
            case Payloads.LOADOUT -> {
                passives = a;
                first = (b & 255) - 1;
                second = (b >> 8) - 1;
            }
            case Payloads.MODE -> menuMode = a == 1;
            case Payloads.LIMBS -> { if (b == 0) LIMBS.remove(a); else LIMBS.put(a, b); }
            case Payloads.PUPPET -> puppet = a;
            case Payloads.PART -> mc.gui.setScreen(RadialScreen.limbs());
            case Payloads.SIZE -> mc.gui.setScreen(RadialScreen.sizes());
            case Payloads.CAMERA -> {
                if (a < 0) {
                    possessed = b == 1;
                    possessKeys = 0;
                    if (possessed && mc.player != null) {
                        possessYaw = mc.player.getYRot();
                        possessPitch = mc.player.getXRot();
                        mc.gui.setScreen(null);
                    } else {
                        KeyMapping.releaseAll();
                    }
                } else {
                    camera = b == 1 ? a : -1;
                    if (camera < 0 && mc.player != null) mc.setCameraEntity(mc.player);
                }
            }
            default -> { }
        }
    }

    static void input(int keys, float yaw, float pitch) {
        possessKeys = keys;
        possessYaw = yaw;
        possessPitch = pitch;
    }

    static int missing(int id) {
        Minecraft mc = Minecraft.getInstance();
        if (id == puppet && mc.options.getCameraType().isFirstPerson()) return -1; // do not block your own view
        return LIMBS.getOrDefault(id, 0);
    }

    /** Before the movement code reads the keys. */
    static void startTick(Minecraft mc) {
        if (lock > 0 || possessed) KeyMapping.releaseAll();
        if (mc.player == null || mc.level == null) return;
        if (possessed) {
            KeyMapping[] keys = movement(mc);
            for (int i = 0; i < 6; i++) keys[i].setDown((possessKeys >> i & 1) != 0 && i != 5);
            mc.player.setYRot(possessYaw);
            mc.player.setXRot(possessPitch);
        }
        if (camera >= 0) {
            Entity victim = mc.level.getEntity(camera);
            if (victim != null) mc.setCameraEntity(victim);
            KeyMapping[] keys = movement(mc);
            int bits = 0;
            for (int i = 0; i < 6; i++) if (keys[i].isDown()) bits |= 1 << i;
            if (mc.options.keyAttack.isDown()) bits |= 64;
            if (mc.options.keyUse.isDown()) bits |= 128;
            ClientPlayNetworking.send(new Payloads.Input(bits, mc.player.getYRot(), mc.player.getXRot()));
            if ((bits & 32) != 0) ClientPlayNetworking.send(new Payloads.Msg(Payloads.EXIT, 0, 0));
        }
    }

    private static KeyMapping[] movement(Minecraft mc) {
        var o = mc.options;
        return new KeyMapping[]{o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keyShift};
    }

    public static boolean inputBlocked() {
        return lock > 0 || possessed || camera >= 0;
    }

    public static boolean holdingBook(Minecraft mc) {
        return mc.player != null && mc.player.getMainHandItem().getItem() instanceof AbilityBook;
    }

    static void question(int newDifficulty, String text) {
        difficulty = newDifficulty;
        question = text;
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof ExamScreen) mc.gui.setScreen(text.isEmpty() ? null : new ExamScreen());
    }

    static void dismantle(int id, int mode, int duration) {
        if (duration <= 0) EFFECTS.remove(id);
        else EFFECTS.put(id, new Effect(mode, duration));
    }

    static boolean localIsRamiro(Minecraft mc) {
        return mc.player != null && RAMIROS.contains(mc.player.getUUID());
    }

    static void tick(Minecraft mc) {
        ticks++;
        for (int i = 0; i < 2; i++) if (CAST_DELAY[i] > 0) CAST_DELAY[i]--;
        if (flash > 0) flash--;
        if (haze > 0) haze--;
        if (lock > 0) lock--;
        if (correct > 0) correct--;
        if (wrong > 0) wrong--;
        if (mc.level == null || mc.player == null) return;
        if (ticks % 40 == 0) SkinOverride.refreshModel(mc);
        if (!question.isEmpty() && mc.gui.screen() == null) mc.gui.setScreen(new ExamScreen());
        missile(mc);
        if (ticks % 3 == 0) auras(mc);

        EFFECTS.entrySet().removeIf(entry -> {
            Effect effect = entry.getValue();
            effect.age++;
            Entity entity = mc.level.getEntity(entry.getKey());
            boolean survived = entity instanceof LivingEntity living && living.isAlive()
                    && effect.age > effect.duration + 5;
            return entity == null || survived || effect.age > effect.duration + 60;
        });
    }

    /** Client-authoritative boost: hold the sprint key while flying. */
    private static void missile(Minecraft mc) {
        if (!flight || !localIsRamiro(mc) || !mc.player.getAbilities().flying
                || mc.gui.screen() != null || !mc.options.keySprint.isDown()) return;
        Vec3 look = mc.player.getLookAngle();
        mc.player.setDeltaMovement(look.scale(1.8));
        for (int i = 0; i < 3; i++) {
            mc.level.addParticle(ParticleTypes.CLOUD,
                    mc.player.getX() - look.x * (2 + i), mc.player.getY() + 0.6 - look.y * (2 + i),
                    mc.player.getZ() - look.z * (2 + i), 0, 0, 0);
        }
    }

    private static void auras(Minecraft mc) {
        for (UUID id : RAMIROS) {
            Player p = mc.level.getPlayerByUUID(id);
            if (p == null || !p.isAlive() || p.isInvisible()) continue;
            double angle = ticks * 0.17 + RANDOM.nextDouble() * 6.28;
            // wider and lower around yourself, so it does not cover the view
            boolean self = p == mc.player;
            double radius = self ? 1.8 : 1.0, height = RANDOM.nextDouble() * (self ? 1.0 : 2.1);
            mc.level.addParticle(RamiroMod.MATH.get(RANDOM.nextInt(RamiroMod.MATH.size())),
                    p.getX() + Math.cos(angle) * radius, p.getY() + height, p.getZ() + Math.sin(angle) * radius,
                    -Math.sin(angle) * 0.03, 0.02, Math.cos(angle) * 0.03);
        }
    }

    private static boolean usable(Minecraft mc) {
        if (mc.hitResult == null || mc.hitResult.getType() != HitResult.Type.BLOCK) return false;
        BlockPos pos = ((BlockHitResult) mc.hitResult).getBlockPos();
        var state = mc.level.getBlockState(pos);
        String name = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return state.hasBlockEntity() || name.endsWith("door") || name.endsWith("button")
                || name.equals("lever") || name.endsWith("gate") || name.endsWith("table");
    }

    /** Books: left = main hand, right = off hand or main. Menu: empty hand, right = first pick, left = second. */
    public static boolean tryCast(Minecraft mc, boolean leftClick) {
        if (!localIsRamiro(mc) || mc.level == null || inputBlocked()) return false;
        boolean sneak = mc.player.isShiftKeyDown();
        boolean second;
        if (menuMode) {
            if (!mc.player.getMainHandItem().isEmpty()) return false;
            if (leftClick ? ClientState.second < 0 : first < 0) return false;
            second = leftClick;
        } else {
            boolean mainBook = holdingBook(mc);
            boolean offBook = mc.player.getOffhandItem().getItem() instanceof AbilityBook;
            if (leftClick) {
                if (!mainBook) return false;
                second = false;
            } else if (offBook && (mainBook || mc.player.getMainHandItem().isEmpty() || sneak)) second = true;
            else if (mainBook) second = false;
            else return false;
        }
        if (!leftClick && !sneak && usable(mc)) return false;
        int hand = second ? 1 : 0;
        if (CAST_DELAY[hand] == 0) {
            CAST_DELAY[hand] = 5;
            ClientPlayNetworking.send(new Payloads.Cast(second));
        }
        return true;
    }

    static void reset() {
        RAMIROS.clear();
        EFFECTS.clear();
        SKINS.clear();
        LIMBS.clear();
        menuMode = possessed = false;
        passives = 0;
        first = second = puppet = camera = -1;
        flash = haze = lock = correct = wrong = 0;
        flight = false;
        question = "";
    }
}
