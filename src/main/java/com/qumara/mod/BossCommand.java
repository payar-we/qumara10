package com.qumara.mod;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.qumara.mod.entity.QumaraEntity;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** /boss qumara facil|normal|dificil */
public class BossCommand {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var boss = Commands.literal("boss").requires(source -> source.hasPermission(2));
        for (String name : new String[] {"cumara", "qumara"}) {
            boss.then(Commands.literal(name)
                    .then(Commands.literal("facil").executes(c -> summon(c.getSource(), 0)))
                    .then(Commands.literal("normal").executes(c -> summon(c.getSource(), 1)))
                    .then(Commands.literal("dificil").executes(c -> summon(c.getSource(), 2))));
        }
        dispatcher.register(boss);
    }

    private static int summon(CommandSourceStack source, int difficulty) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = player.serverLevel();
        QumaraEntity boss = Qumara.BOSS.create(level);
        if (boss == null) return 0;
        Vec3 ahead = Vec3.directionFromRotation(0, player.getYRot());
        double x = player.getX() + ahead.x * 35;
        double z = player.getZ() + ahead.z * 35;
        double y = player.getY();
        for (int dy = 12; dy >= -12; dy--) {
            BlockPos pos = BlockPos.containing(x, player.getY() + dy, z);
            if (level.getBlockState(pos).isAir() && !level.getBlockState(pos.below()).isAir()) {
                y = pos.getY();
                break;
            }
        }
        float yaw = player.getYRot() + 180;
        boss.moveTo(x, y, z, yaw, 0);
        boss.setYBodyRot(yaw);
        boss.setYHeadRot(yaw);
        boss.setDifficulty(difficulty);
        level.addFreshEntity(boss);
        source.sendSuccess(() -> Component.literal("Qumara invocada en modo " + new String[] {"facil", "normal", "dificil"}[difficulty]), true);
        return 1;
    }
}
