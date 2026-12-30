package com.qumara.mod.entity;

import com.qumara.mod.Qumara;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Bulba: abierta no suelta nada; cerrada suelta un Pimpollo Floral por golpe. Es inmortal. */
public class BulbaEntity extends Mob implements Animated {
    private static final EntityDataAccessor<Boolean> CLOSED =
            SynchedEntityData.defineId(BulbaEntity.class, EntityDataSerializers.BOOLEAN);
    private int changed = -100;
    private int lastHit = -100;

    public BulbaEntity(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CLOSED, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (CLOSED.equals(key)) changed = tickCount;
    }

    public void setClosed(boolean closed) { entityData.set(CLOSED, closed); }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypes.GENERIC_KILL)) return super.hurt(source, amount);
        if (level().isClientSide || !(source.getEntity() instanceof Player player) || tickCount - lastHit < 12) return false;
        lastHit = tickCount;
        level().broadcastDamageEvent(this, source);
        playSound(SoundEvents.SLIME_SQUISH, 1.5f, 0.7f);
        if (player.hasEffect(Qumara.INFECCION)) spawnAtLocation(Qumara.PASTILLA);
        if (entityData.get(CLOSED)) expel(player);
        else player.displayClientMessage(Component.translatable("qumara.sin"), true);
        return false;
    }

    /** Humo de polvora y la fruta blanca sale disparada hacia quien golpeo. */
    private void expel(Player player) {
        net.minecraft.server.level.ServerLevel level = (net.minecraft.server.level.ServerLevel) level();
        com.qumara.mod.Humo.nube(level, getX(), getY() + 2.5, getZ(), 45, 1.3);
        if (level.getEntitiesOfClass(FrutaEntity.class, getBoundingBox().inflate(10)).size() >= 6) return;
        FrutaEntity fruta = Qumara.FRUTA.create(level);
        if (fruta == null) return;
        net.minecraft.world.phys.Vec3 to = player.position().subtract(position()).multiply(1, 0, 1).normalize();
        fruta.setPos(getX() + to.x * 2, getY() + 3.0, getZ() + to.z * 2);
        fruta.setDeltaMovement(to.x * 0.3, 0.4, to.z * 0.3);
        level.addFreshEntity(fruta);
    }

    /** CLOSED = se puede cosechar (Qumara inconsciente): entonces se ve abierta. */
    @Override
    public String animName() { return entityData.get(CLOSED) ? "open" : "close"; }

    @Override
    public float animSeconds(float partialTick) { return (tickCount - changed + partialTick) / 20f; }

    @Override
    public boolean isPushable() { return false; }
}
