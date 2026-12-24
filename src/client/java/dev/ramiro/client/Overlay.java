package dev.ramiro.client;

import dev.ramiro.Ability;
import dev.ramiro.AbilityBook;
import dev.ramiro.AbilityBooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class Overlay {
    private static final String[] GLYPHS = {"\u03c0", "\u03c6", "\u03a3", "\u221a", "\u222b", "\u221e",
            "\u2260", "\u0394", "\u03b8", "e^x", "x\u00b2", "log", "1.618", "\u2248"};

    static int argb(float alpha, int rgb) {
        return (Math.round(Math.max(0, Math.min(1, alpha)) * 255) << 24) | rgb;
    }

    static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        float time = ClientState.ticks + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        int w = g.guiWidth(), h = g.guiHeight();

        if (ClientState.haze > 0) haze(g, mc, time, w, h);
        if (ClientState.correct > 0) edges(g, w, h, 0x55FF88, ClientState.correct / 30.0F);
        if (ClientState.wrong > 0) edges(g, w, h, 0xFF4455, ClientState.wrong / 20.0F);
        if (ClientState.lock > 0 || ClientState.possessed) edges(g, w, h, 0x9B6BFF, 0.6F);
        if (ClientState.camera >= 0) {
            edges(g, w, h, 0xC27BFF, 0.5F + (float) Math.sin(time * 0.15) * 0.2F);
            g.centeredText(mc.font, Component.translatable("hud.ramiro.possessing"), w / 2, 12, 0xFFE3C8FF);
        }
        if (ClientState.localIsRamiro(mc)) {
            if (ClientState.menuMode) {
                int y = h - 24;
                for (Ability a : Ability.values()) {
                    if ((ClientState.passives & 1 << a.ordinal()) == 0) continue;
                    String hand = a.passive() ? "*" : a.ordinal() == ClientState.second ? "L" : "R";
                    chip(g, mc, a, hand, y, time);
                    y -= 22;
                }
            } else {
                book(g, mc, mc.player.getMainHandItem(), "L", h - 46, time);
                book(g, mc, mc.player.getOffhandItem(), "R", h - 24, time);
            }
        }
        if (ClientState.flash > 0) {
            float alpha = Math.min(1.0F, ClientState.flash / 30.0F);
            if (mc.options.hideLightningFlash().get()) alpha *= 0.35F;
            g.fill(0, 0, w, h, argb(alpha, 0xFFFFFF));
        }
    }

    /** Simulated clouded vision: milky veil, drifting soft blobs and floating formulas. */
    private static void haze(GuiGraphicsExtractor g, Minecraft mc, float time, int w, int h) {
        float fade = Math.min(1.0F, ClientState.haze / 40.0F);
        g.fill(0, 0, w, h, argb(0.30F * fade, 0xDCE6F5));
        for (int i = 0; i < 14; i++) {
            int x = (int) ((i * 0.137F % 1.0F) * w + Math.sin(time * 0.04 + i) * 30);
            int y = (int) ((i * 0.311F % 1.0F) * h + Math.cos(time * 0.05 + i * 2) * 22);
            for (int r = 34; r >= 10; r -= 8) g.fill(x - r, y - r / 2, x + r, y + r / 2, argb(0.07F * fade, 0xF2F6FF));
        }
        for (int i = 0; i < 24; i++) {
            int x = (int) ((i * 0.618F % 1.0F) * w + Math.sin(time * 0.06 + i) * 14);
            int y = h - (int) ((time * (0.6F + i % 4 * 0.35F) + i * 37) % (h + 20));
            g.text(mc.font, Component.literal(GLYPHS[i % GLYPHS.length]), x, y,
                    argb(Math.max(0.1F, 0.9F * fade), i % 3 == 0 ? 0xFFD75E : 0x6A5AE0));
        }
    }

    private static void edges(GuiGraphicsExtractor g, int w, int h, int rgb, float strength) {
        for (int i = 0; i < 8; i++) {
            int t = i * 4;
            int color = argb(strength * (1 - i / 8.0F) * 0.5F, rgb);
            g.fill(t, t, w - t, t + 4, color);
            g.fill(t, h - t - 4, w - t, h - t, color);
            g.fill(t, t + 4, t + 4, h - t - 4, color);
            g.fill(w - t - 4, t + 4, w - t, h - t - 4, color);
        }
    }

    private static void book(GuiGraphicsExtractor g, Minecraft mc, ItemStack stack, String hand, int y, float time) {
        if (stack.getItem() instanceof AbilityBook book) chip(g, mc, book.ability, hand, y, time);
    }

    private static void chip(GuiGraphicsExtractor g, Minecraft mc, Ability ability, String hand, int y, float time) {
        g.fill(6, y, 156, y + 20, 0xB0101020);
        g.fill(6, y, 8, y + 20, 0xFFFFD75E);
        int sweep = (int) (time * 3 % 220);
        if (sweep < 140) g.fill(8 + sweep, y + 19, 16 + sweep, y + 20, 0xFF9D8CFF);
        g.item(AbilityBooks.stack(ability), 11, y + 2);
        g.text(mc.font, Component.literal(hand + "  ").append(Component.translatable(ability.key())), 31, y + 6, 0xFFFFFFFF);
    }
}
