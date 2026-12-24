package dev.ramiro.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.ramiro.Payloads;
import dev.ramiro.RamiroMod;
import dev.ramiro.Roles;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.particle.EndRodParticle;

public class RamiroClient implements ClientModInitializer {
    private static KeyMapping register(String name, String keyName) {
        InputConstants.Key key = InputConstants.getKey(keyName);
        return KeyMappingHelper.registerKeyMapping(
                new KeyMapping(name, key.getType(), key.getValue(), KeyMapping.Category.MISC));
    }

    @Override
    public void onInitializeClient() {
        KeyMapping[] menuKeys = {
                register("key.ramiro.menu", "key.keyboard.equal"),
                register("key.ramiro.menu_numpad", "key.keyboard.keypad.add"),
                register("key.ramiro.menu_es", "key.keyboard.right.bracket")
        };
        Roles.clientCheck = ClientState.RAMIROS::contains;
        RamiroMod.MATH.forEach(type ->
                ParticleProviderRegistry.getInstance().register(type, EndRodParticle.Provider::new));

        ClientPlayNetworking.registerGlobalReceiver(Payloads.RoleSync.TYPE, (p, ctx) -> ClientState.roles(p.players()));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Effect.TYPE, (p, ctx) -> ClientState.effect(p.kind(), p.value()));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Msg.TYPE, (p, ctx) -> ClientState.message(p.kind(), p.a(), p.b()));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Input.TYPE, (p, ctx) -> ClientState.input(p.keys(), p.yaw(), p.pitch()));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.SkinOf.TYPE, (p, ctx) -> {
            if (p.who().equals(p.skin())) ClientState.SKINS.remove(p.who()); else ClientState.SKINS.put(p.who(), p.skin());
        });
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Question.TYPE, (p, ctx) -> ClientState.question(p.difficulty(), p.text()));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Dismantle.TYPE,
                (p, ctx) -> ClientState.dismantle(p.entityId(), p.mode(), p.duration()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientState.reset());

        KeyMapping wheel = register("key.ramiro.wheel", "key.keyboard.r");
        ClientTickEvents.START_CLIENT_TICK.register(ClientState::startTick);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            for (KeyMapping key : menuKeys) {
                while (key.consumeClick()) {
                    if (ClientState.localIsRamiro(mc)) mc.gui.setScreen(RadialScreen.mode());
                }
            }
            while (wheel.consumeClick()) {
                if (ClientState.localIsRamiro(mc) && ClientState.menuMode) mc.gui.setScreen(RadialScreen.wheel());
            }
            ClientState.tick(mc);
        });
        // 26.4: HudElement receives only the graphics extractor
        HudElementRegistry.addLast(RamiroMod.id("overlay"), graphics -> Overlay.draw(graphics));
    }
}
