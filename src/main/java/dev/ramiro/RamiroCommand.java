package dev.ramiro;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;

public final class RamiroCommand {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("ramiro")
                // 26.4 rejects lambda predicates here: it must be a vanilla permission check
                .requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> apply(ctx, true))
                        .then(Commands.literal("clear").executes(ctx -> apply(ctx, false)))));
    }

    private static int apply(CommandContext<CommandSourceStack> ctx, boolean grant) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        MinecraftServer server = ctx.getSource().getServer();
        RoleState.get(server).set(target.getUUID(), grant);
        if (!grant) {
            Morph.revert(target);
            Possess.stop(target);
            Flight.stop(target);
            Abilities.forget(target.getUUID());
        }
        Stats.apply(target, grant);
        AbilityBooks.reconcile(target, grant);

        var roles = RamiroMod.rolePayload(server);
        PlayerLookup.all(server).forEach(p -> ServerPlayNetworking.send(p, roles));
        ctx.getSource().sendSuccess(() -> Component.translatable(
                grant ? "command.ramiro.granted" : "command.ramiro.cleared", target.getName()), true);
        return 1;
    }
}
