package com.qumara.mod.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** La caña llega a 200 bloques: si apuntas a un gancho, el anzuelo va directo. */
@Mixin(FishingHook.class)
public class CanaMixin {
    @ModifyConstant(method = "shouldStopFishing", constant = @Constant(doubleValue = 1024.0))
    private double qumara$lejos(double original) {
        return 48400.0; // 220 bloques
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void qumara$apuntar(CallbackInfo info) {
        FishingHook hook = (FishingHook) (Object) this;
        if (hook.level().isClientSide || hook.tickCount > 1) return;
        Player player = hook.getPlayerOwner();
        if (player == null) return;
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        for (double d = 3; d <= 200; d += 0.5) {
            Vec3 point = eye.add(look.scale(d));
            BlockPos center = BlockPos.containing(point);
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
                if (BuiltInRegistries.BLOCK.getKey(hook.level().getBlockState(pos).getBlock()).getNamespace().equals("gancho_liana")) {
                    hook.setPos(pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5);
                    hook.setDeltaMovement(Vec3.ZERO);
                    return;
                }
            }
            if (!hook.level().getBlockState(center).getCollisionShape(hook.level(), center).isEmpty()) return;
        }
    }
}
