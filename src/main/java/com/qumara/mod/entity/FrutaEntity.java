package com.qumara.mod.entity;

import com.qumara.mod.Humo;
import com.qumara.mod.Qumara;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Fruta blanca: no es un item. Se recoge, se lleva sobre la cabeza y se lanza. */
public class FrutaEntity extends Entity implements Animated {
    private static final int FUSE_HAND = 800, FUSE_GROUND = 400;
    private static final EntityDataAccessor<Integer> OWNER =
            SynchedEntityData.defineId(FrutaEntity.class, EntityDataSerializers.INT);
    private int fuse = FUSE_GROUND;
    private boolean flying;

    public FrutaEntity(EntityType<? extends FrutaEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(OWNER, -1);
    }

    public int owner() { return entityData.get(OWNER); }

    public static FrutaEntity carriedBy(Level level, Player player) {
        for (FrutaEntity f : level.getEntitiesOfClass(FrutaEntity.class, player.getBoundingBox().inflate(8))) {
            if (f.owner() == player.getId() && !f.isRemoved()) return f;
        }
        return null;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (owner() != -1 || flying) return InteractionResult.PASS;
        if (!level().isClientSide) {
            if (carriedBy(level(), player) != null) return InteractionResult.FAIL; // solo una a la vez
            entityData.set(OWNER, player.getId());
            fuse = FUSE_HAND;
            setCustomNameVisible(false);
            playSound(SoundEvents.ITEM_PICKUP, 1f, 0.8f);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    public void launch(Player player) {
        if (owner() != player.getId()) return;
        entityData.set(OWNER, -1);
        flying = true;
        setPos(player.getX(), player.getEyeY(), player.getZ());
        setDeltaMovement(player.getLookAngle().scale(1.4).add(0, 0.15, 0));
        hasImpulse = true;
        playSound(SoundEvents.SNOWBALL_THROW, 1f, 0.6f);
    }

    @Override
    public void tick() {
        super.tick();
        if (owner() != -1) {
            Entity holder = level().getEntity(owner());
            if (holder instanceof Player p && p.isAlive()) {
                setPos(p.getX(), p.getY() + p.getBbHeight() + 0.15, p.getZ());
                setDeltaMovement(Vec3.ZERO);
                if (level() instanceof ServerLevel server && !p.isCreative()) {
                    if (--fuse <= 0) explode(server);
                    else if (fuse % 10 == 0) p.displayClientMessage(Component.translatable("qumara.cuenta", (fuse + 19) / 20), true);
                }
            } else if (!level().isClientSide) {
                entityData.set(OWNER, -1);
                fuse = FUSE_GROUND;
            }
            return;
        }
        if (level().isClientSide) return;
        ServerLevel server = (ServerLevel) level();
        Vec3 v = getDeltaMovement().add(0, -0.05, 0);
        if (flying) {
            AABB path = getBoundingBox().expandTowards(v).inflate(0.3);
            for (PimpolloEntity big : server.getEntitiesOfClass(PimpolloEntity.class, path)) {
                big.receive();
                discard();
                return;
            }
        }
        setDeltaMovement(v);
        move(MoverType.SELF, v);
        if (onGround() || (flying && horizontalCollision)) {
            if (flying) {
                // Fallo: se queda, resbala un poco y la cuenta vuelve a empezar
                flying = false;
                fuse = FUSE_GROUND;
                setDeltaMovement(v.x * 0.45, 0, v.z * 0.45);
            } else {
                setDeltaMovement(getDeltaMovement().multiply(0.8, 0, 0.8));
            }
        }
        hasImpulse = true;
        if (--fuse <= 0) {
            explode(server);
        } else if (!flying && fuse % 20 == 0) {
            setCustomName(Component.literal(String.valueOf(fuse / 20)));
            setCustomNameVisible(fuse <= 200);
        }
    }

    private void explode(ServerLevel level) {
        Humo.nube(level, getX(), getY() + 0.5, getZ(), 40, 1.2);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), getSoundSource(), 2f, 1.1f);
        for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(3.5))) {
            p.hurt(damageSources().explosion(this, null), 8f);
        }
        discard();
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        if (owner() == -1) super.lerpTo(x, y, z, yRot, xRot, steps);
    }

    @Override
    public boolean isPickable() { return owner() == -1; }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public boolean skipAttackInteraction(Entity attacker) { return true; }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) { fuse = Math.max(20, tag.getInt("Fuse")); }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) { tag.putInt("Fuse", fuse); }
}
