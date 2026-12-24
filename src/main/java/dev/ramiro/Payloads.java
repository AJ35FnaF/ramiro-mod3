package dev.ramiro;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;
import java.util.UUID;

public final class Payloads {
    public static final int FLASH = 0, HAZE = 1, LOCK = 2, CORRECT = 3, WRONG = 4, FLIGHT = 5;
    // Msg kinds
    public static final int LOADOUT = 1, MODE = 2, PART = 3, SIZE = 4, LIMBS = 5, CAMERA = 6, PUPPET = 7, EXIT = 8, PICK = 9;

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(RamiroMod.id(name));
    }

    public record RoleSync(List<UUID> players) implements CustomPacketPayload {
        public static final Type<RoleSync> TYPE = Payloads.type("roles");
        static final StreamCodec<RegistryFriendlyByteBuf, RoleSync> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list()), RoleSync::players, RoleSync::new);
        public Type<RoleSync> type() { return TYPE; }
    }

    /** Screen effect or client state change; value is usually a duration in ticks. */
    public record Effect(int kind, int value) implements CustomPacketPayload {
        public static final Type<Effect> TYPE = Payloads.type("effect");
        static final StreamCodec<RegistryFriendlyByteBuf, Effect> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Effect::kind, ByteBufCodecs.VAR_INT, Effect::value, Effect::new);
        public Type<Effect> type() { return TYPE; }
    }

    /** Small generic message, used in both directions. */
    public record Msg(int kind, int a, int b) implements CustomPacketPayload {
        public static final Type<Msg> TYPE = Payloads.type("msg");
        static final StreamCodec<RegistryFriendlyByteBuf, Msg> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Msg::kind, ByteBufCodecs.VAR_INT, Msg::a, ByteBufCodecs.VAR_INT, Msg::b, Msg::new);
        public Type<Msg> type() { return TYPE; }
    }

    /** Controller keys, forwarded to the possessed player. */
    public record Input(int keys, float yaw, float pitch) implements CustomPacketPayload {
        public static final Type<Input> TYPE = Payloads.type("input");
        static final StreamCodec<RegistryFriendlyByteBuf, Input> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Input::keys, ByteBufCodecs.FLOAT, Input::yaw, ByteBufCodecs.FLOAT, Input::pitch, Input::new);
        public Type<Input> type() { return TYPE; }
    }

    /** A morphed Ramiro wears another player's skin; same id twice = revert. */
    public record SkinOf(UUID who, UUID skin) implements CustomPacketPayload {
        public static final Type<SkinOf> TYPE = Payloads.type("skin_of");
        static final StreamCodec<RegistryFriendlyByteBuf, SkinOf> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, SkinOf::who, UUIDUtil.STREAM_CODEC, SkinOf::skin, SkinOf::new);
        public Type<SkinOf> type() { return TYPE; }
    }

    /** mode 1 = ash, 2 = mathematical; duration 0 = stop. */
    public record Dismantle(int entityId, int mode, int duration) implements CustomPacketPayload {
        public static final Type<Dismantle> TYPE = Payloads.type("dismantle");
        static final StreamCodec<RegistryFriendlyByteBuf, Dismantle> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Dismantle::entityId, ByteBufCodecs.VAR_INT, Dismantle::mode,
                ByteBufCodecs.VAR_INT, Dismantle::duration, Dismantle::new);
        public Type<Dismantle> type() { return TYPE; }
    }

    /** Empty question closes the exam. The answer never leaves the server. */
    public record Question(int difficulty, String text) implements CustomPacketPayload {
        public static final Type<Question> TYPE = Payloads.type("question");
        static final StreamCodec<RegistryFriendlyByteBuf, Question> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Question::difficulty, ByteBufCodecs.STRING_UTF8, Question::text, Question::new);
        public Type<Question> type() { return TYPE; }
    }

    public record Answer(String text) implements CustomPacketPayload {
        public static final Type<Answer> TYPE = Payloads.type("answer");
        static final StreamCodec<RegistryFriendlyByteBuf, Answer> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Answer::text, Answer::new);
        public Type<Answer> type() { return TYPE; }
    }

    public record Cast(boolean offhand) implements CustomPacketPayload {
        public static final Type<Cast> TYPE = Payloads.type("cast");
        static final StreamCodec<RegistryFriendlyByteBuf, Cast> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Cast::offhand, Cast::new);
        public Type<Cast> type() { return TYPE; }
    }

    static void register() {
        var s2c = PayloadTypeRegistry.clientboundPlay();
        s2c.register(RoleSync.TYPE, RoleSync.CODEC);
        s2c.register(Effect.TYPE, Effect.CODEC);
        s2c.register(Msg.TYPE, Msg.CODEC);
        s2c.register(Input.TYPE, Input.CODEC);
        s2c.register(SkinOf.TYPE, SkinOf.CODEC);
        s2c.register(Dismantle.TYPE, Dismantle.CODEC);
        s2c.register(Question.TYPE, Question.CODEC);
        var c2s = PayloadTypeRegistry.serverboundPlay();
        c2s.register(Answer.TYPE, Answer.CODEC);
        c2s.register(Msg.TYPE, Msg.CODEC);
        c2s.register(Input.TYPE, Input.CODEC);
        c2s.register(Cast.TYPE, Cast.CODEC);
    }
}
