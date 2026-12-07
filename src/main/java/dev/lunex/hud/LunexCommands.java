package dev.lunex.hud;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.text.Text;

/**
 * Chat commands (client side only):
 *   /lunex mark X Y Z [name]
 *   /lunex clear
 *   /lunex list
 */
public class LunexCommands {

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("lunex")
                        .then(ClientCommandManager.literal("mark")
                                .then(ClientCommandManager.argument("x", IntegerArgumentType.integer())
                                        .then(ClientCommandManager.argument("y", IntegerArgumentType.integer())
                                                .then(ClientCommandManager.argument("z", IntegerArgumentType.integer())
                                                        .executes(ctx -> mark(ctx, null))
                                                        .then(ClientCommandManager.argument("name", StringArgumentType.word())
                                                                .executes(ctx -> mark(ctx, StringArgumentType.getString(ctx, "name"))))))))
                        .then(ClientCommandManager.literal("clear")
                                .executes(ctx -> {
                                    LunexWaypoints.clear();
                                    ctx.getSource().sendFeedback(Text.literal("Все метки удалены"));
                                    return 1;
                                }))
                        .then(ClientCommandManager.literal("list")
                                .executes(ctx -> {
                                    if (LunexWaypoints.LIST.isEmpty()) {
                                        ctx.getSource().sendFeedback(Text.literal("Меток нет"));
                                    }
                                    for (LunexWaypoints.Waypoint w : LunexWaypoints.LIST) {
                                        ctx.getSource().sendFeedback(Text.literal(w.name + ": " + w.x + " " + w.y + " " + w.z));
                                    }
                                    return 1;
                                }))));
    }

    private static int mark(CommandContext<FabricClientCommandSource> ctx, String name) {
        int x = IntegerArgumentType.getInteger(ctx, "x");
        int y = IntegerArgumentType.getInteger(ctx, "y");
        int z = IntegerArgumentType.getInteger(ctx, "z");
        LunexWaypoints.Waypoint w = LunexWaypoints.add(name, x, y, z);
        ctx.getSource().sendFeedback(Text.literal("Метка «" + w.name + "»: " + x + " " + y + " " + z));
        return 1;
    }
}
