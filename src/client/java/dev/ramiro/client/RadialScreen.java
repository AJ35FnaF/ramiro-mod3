package dev.ramiro.client;

import dev.ramiro.Ability;
import dev.ramiro.AbilityBooks;
import dev.ramiro.Payloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Animated circular menu made of buttons: mode choice, ability wheel, body part and size. */
public class RadialScreen extends Screen {
    private final Component[] labels;
    private final int kind;
    private final long opened = System.currentTimeMillis();

    private RadialScreen(String title, int kind, Component... labels) {
        super(Component.translatable(title));
        this.kind = kind;
        this.labels = labels;
    }

    static RadialScreen mode() {
        return new RadialScreen("screen.ramiro.mode", Payloads.MODE,
                Component.translatable("screen.ramiro.books"), Component.translatable("screen.ramiro.menu"));
    }

    static RadialScreen wheel() {
        Component[] names = new Component[Ability.values().length];
        for (Ability a : Ability.values()) names[a.ordinal()] = Component.translatable(a.key());
        return new RadialScreen("screen.ramiro.title", Payloads.PICK, names);
    }

    static RadialScreen limbs() {
        Component[] parts = new Component[5];
        for (int i = 0; i < 5; i++) parts[i] = Component.translatable("screen.ramiro.part" + i);
        return new RadialScreen("screen.ramiro.limbs", Payloads.PART, parts);
    }

    static RadialScreen sizes() {
        return new RadialScreen("screen.ramiro.size", Payloads.SIZE, Component.literal("x0.25"),
                Component.literal("x0.5"), Component.literal("x1"), Component.literal("x2"), Component.literal("x4"));
    }

    private int[] spot(int i) {
        double angle = -Math.PI / 2 + Math.PI * 2 * i / labels.length;
        int radiusX = kind == Payloads.PICK ? Math.min(180, width / 2 - 46) : 95;
        int radiusY = kind == Payloads.PICK ? Math.min(100, height / 2 - 22) : 70;
        return new int[]{width / 2 + (int) (Math.cos(angle) * radiusX), height / 2 + (int) (Math.sin(angle) * radiusY)};
    }

    @Override
    protected void init() {
        for (int i = 0; i < labels.length; i++) {
            int index = i;
            int[] at = spot(i);
            int w = kind == Payloads.PICK ? 68 : 84;
            addRenderableWidget(Button.builder(labels[i], button -> {
                ClientPlayNetworking.send(new Payloads.Msg(kind, index, 0));
                if (kind != Payloads.PICK) onClose(); // the wheel stays open to combine up to three
            }).bounds(at[0] - w / 2 + 8, at[1] - 10, w, 20).build());
        }
        if (kind == Payloads.PICK) {
            addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                    .bounds(width / 2 - 30, height / 2 + 14, 60, 20).build());
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        float grow = Math.min(1.0F, (System.currentTimeMillis() - opened) / 220.0F);
        float time = (System.currentTimeMillis() - opened) / 1000.0F;
        g.fill(0, 0, width, height, Overlay.argb(0.35F * grow, 0x05030F));
        for (int i = 0; i < 48; i++) { // rotating rune ring
            double a = time * 0.8 + i * Math.PI / 24;
            int x = width / 2 + (int) (Math.cos(a) * 48 * grow), y = height / 2 + (int) (Math.sin(a) * 48 * grow);
            g.fill(x - 1, y - 1, x + 1, y + 1, Overlay.argb(grow, i % 4 == 0 ? 0xFFD75E : 0x9D8CFF));
        }
        g.centeredText(font, title, width / 2, height / 2 - 10, 0xFFFFD75E);
        if (kind == Payloads.PICK) {
            for (Ability a : Ability.values()) {
                int[] at = spot(a.ordinal());
                boolean on = (ClientState.passives & 1 << a.ordinal()) != 0;
                if (on) g.fill(at[0] - 45, at[1] - 13, at[0] + 45, at[1] + 13,
                        Overlay.argb(0.55F + (float) Math.sin(time * 6) * 0.2F, 0xFFD75E));
                g.item(AbilityBooks.stack(a), at[0] - 43, at[1] - 8);
            }
        }
        super.extractRenderState(g);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
