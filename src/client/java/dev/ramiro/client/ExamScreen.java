package dev.ramiro.client;

import dev.ramiro.Payloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class ExamScreen extends Screen {
    private static final String[] LEVELS = {"easy", "medium", "hard", "extreme"};
    private static final int[] COLORS = {0xFF6BE38B, 0xFFFFD75E, 0xFFFF9A3D, 0xFFFF4D5E};

    public ExamScreen() {
        super(Component.translatable("screen.ramiro.exam"));
    }

    @Override
    protected void init() {
        EditBox input = new EditBox(font, width / 2 - 90, height / 2 + 4, 110, 20, Component.translatable("screen.ramiro.answer"));
        input.setMaxLength(12);
        addRenderableWidget(input);
        setInitialFocus(input);
        addRenderableWidget(Button.builder(Component.translatable("screen.ramiro.submit"), button -> {
            if (!input.getValue().isBlank()) ClientPlayNetworking.send(new Payloads.Answer(input.getValue()));
        }).bounds(width / 2 + 26, height / 2 + 4, 64, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        int level = Math.max(0, Math.min(3, ClientState.difficulty));
        int l = width / 2 - 150, t = height / 2 - 60;
        g.fill(l, t, l + 300, t + 112, 0xE60C0C18);
        g.fill(l, t, l + 300, t + 3, COLORS[level]);
        g.centeredText(font, title, width / 2, t + 9, 0xFFFFFFFF);
        g.centeredText(font, Component.translatable("screen.ramiro.level_" + LEVELS[level]), width / 2, t + 22, COLORS[level]);
        g.centeredText(font, ClientState.question, width / 2, t + 42, 0xFFFFFFFF);
        g.centeredText(font, Component.translatable("screen.ramiro.penalty"), width / 2, t + 96, 0xFFA0A0BB);
        super.extractRenderState(g);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
