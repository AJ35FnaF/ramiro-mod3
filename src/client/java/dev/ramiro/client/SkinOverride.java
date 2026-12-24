package dev.ramiro.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.ramiro.RamiroMod;
import net.minecraft.client.Minecraft;
import net.minecraft.core.ClientAsset;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.UUID;

public final class SkinOverride {
    private static final Logger LOGGER = LoggerFactory.getLogger("ramiro");
    private static final ClientAsset.ResourceTexture BODY = new ClientAsset.ResourceTexture(
            RamiroMod.id("entity/ramiro_skin"), RamiroMod.id("textures/entity/ramiro_skin.png"));
    private static boolean available, warned;
    private static PlayerModelType model = PlayerModelType.WIDE;

    public static PlayerSkin apply(UUID id, PlayerSkin original) {
        // without the file, keep the normal skin instead of the purple and black placeholder
        UUID other = ClientState.SKINS.get(id);
        var connection = Minecraft.getInstance().getConnection();
        if (other != null && connection != null) {
            var info = connection.getPlayerInfo(other);
            if (info != null) return info.getSkin();
        }
        if (!available || !ClientState.RAMIROS.contains(id)) return original;
        return new PlayerSkin(BODY, original.cape(), original.elytra(), model, original.secure());
    }

    /** Slim skins leave pixel (54,20) transparent. */
    static void refreshModel(Minecraft mc) {
        var resource = mc.getResourceManager().getResource(RamiroMod.id("textures/entity/ramiro_skin.png"));
        if (resource.isEmpty()) {
            available = false;
            if (!warned) LOGGER.warn("Missing assets/ramiro/textures/entity/ramiro_skin.png in the mod jar and resource packs");
            warned = true;
            return;
        }
        try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
            boolean slim = image.getWidth() == 64 && image.getHeight() == 64 && (image.getPixel(54, 20) >>> 24) == 0;
            model = slim ? PlayerModelType.SLIM : PlayerModelType.WIDE;
            available = true;
        } catch (Exception e) {
            available = false;
            LOGGER.warn("Could not read the Ramiro skin", e);
        }
    }
}
