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
 *   /lunex clear | /lunex list          (marks)
 *   /lunex friend NICK                  (add / remove a friend, friend's Target ESP is green)
 *   /lunex friends | /lunex friends clear
 */
public class LunexCommands {

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            var markNode = ClientCommandManager.literal("mark")
                    .then(ClientCommandManager.argument("x", IntegerArgumentType.integer())
                            .then(ClientCommandManager.argument("y", IntegerArgumentType.integer())
                                    .then(ClientCommandManager.argument("z", IntegerArgumentType.integer())
                                            .executes(ctx -> mark(ctx, null))
                                            .then(ClientCommandManager.argument("name", StringArgumentType.word())
                                                    .executes(ctx -> mark(ctx, StringArgumentType.getString(ctx, "name")))))));

            var clearNode = ClientCommandManager.literal("clear")
                    .executes(ctx -> {
                        LunexWaypoints.clear();
                        ctx.getSource().sendFeedback(Text.literal("Все метки удалены"));
                        return 1;
                    });

            var listNode = ClientCommandManager.literal("list")
                    .executes(ctx -> {
                        if (LunexWaypoints.LIST.isEmpty()) {
                            ctx.getSource().sendFeedback(Text.literal("Меток нет"));
                        }
                        for (LunexWaypoints.Waypoint w : LunexWaypoints.LIST) {
                            ctx.getSource().sendFeedback(Text.literal(w.name + ": " + w.x + " " + w.y + " " + w.z));
                        }
                        return 1;
                    });

            var friendNode = ClientCommandManager.literal("friend")
                    .then(ClientCommandManager.argument("nick", StringArgumentType.word())
                            .executes(ctx -> friend(ctx)));

            var friendsNode = ClientCommandManager.literal("friends")
                    .executes(ctx -> {
                        if (LunexFriends.count() == 0) {
                            ctx.getSource().sendFeedback(Text.literal("Друзей нет. Добавить: /lunex friend ник"));
                        } else {
                            ctx.getSource().sendFeedback(Text.literal("Друзья: " + String.join(", ", LunexFriends.list())));
                        }
                        return 1;
                    })
                    .then(ClientCommandManager.literal("clear")
                            .executes(ctx -> {
                                LunexFriends.clear();
                                ctx.getSource().sendFeedback(Text.literal("Список друзей очищен"));
                                return 1;
                            }));

            dispatcher.register(ClientCommandManager.literal("lunex")
                    .then(markNode)
                    .then(clearNode)
                    .then(listNode)
                    .then(friendNode)
                    .then(friendsNode));
        });
    }

    private static int mark(CommandContext<FabricClientCommandSource> ctx, String name) {
        int x = IntegerArgumentType.getInteger(ctx, "x");
        int y = IntegerArgumentType.getInteger(ctx, "y");
        int z = IntegerArgumentType.getInteger(ctx, "z");
        LunexWaypoints.Waypoint w = LunexWaypoints.add(name, x, y, z);
        ctx.getSource().sendFeedback(Text.literal("Метка «" + w.name + "»: " + x + " " + y + " " + z));
        return 1;
    }

    private static int friend(CommandContext<FabricClientCommandSource> ctx) {
        String nick = StringArgumentType.getString(ctx, "nick");
        boolean now = LunexFriends.toggle(nick);
        ctx.getSource().sendFeedback(Text.literal(now
                ? "Друг добавлен: " + nick + " (его Target ESP будет зелёным)"
                : "Друг удалён: " + nick));
        return 1;
    }
}
