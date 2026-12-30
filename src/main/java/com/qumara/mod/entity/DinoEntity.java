package com.qumara.mod.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Dino de la segunda fase. Solo los jugadores pueden hacerle dano. */
public class DinoEntity extends Monster implements Animated {
    public static final int NORMAL = 0, INTRO = 1, BITE = 2, TAIL = 3;
    public static final int RISE = 40, ROAR_AT = 80, WALK_AT = 130, INTRO_END = 170;
    private static final EntityDataAccessor<Integer> STATE =
            SynchedEntityData.defineId(DinoEntity.class, EntityDataSerializers.INT);
    public int stateTicks;
    private int cooldown = 20;
    private int difficulty = 1;

    public DinoEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 140.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
                .add(Attributes.STEP_HEIGHT, 1.2)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, NORMAL);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STATE.equals(key) && level().isClientSide) stateTicks = 0;
    }

    public int state() { return entityData.get(STATE); }

    private void setState(int state) {
        entityData.set(STATE, state);
        stateTicks = 0;
    }

    /** Sale de la tierra mirando hacia donde mira Qumara. */
    public void emerge(float yaw, int level) {
        difficulty = level;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        setState(INTRO);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        stateTicks++;
        if (level().isClientSide || !isAlive()) return;
        if (state() == INTRO) {
            if (stateTicks == RISE) playSound(SoundEvents.ROOTED_DIRT_BREAK, 4f, 0.5f);
            if (stateTicks == ROAR_AT + 8) {
                playSound(SoundEvents.RAVAGER_ROAR, 6f, 0.8f);
                playSound(SoundEvents.ENDER_DRAGON_GROWL, 3f, 1.4f);
            }
            if (stateTicks == WALK_AT) {
                Vec3 to = position().add(Vec3.directionFromRotation(0, getYRot()).scale(8));
                getNavigation().moveTo(to.x, to.y, to.z, 0.8);
            }
            if (stateTicks >= INTRO_END) setState(NORMAL);
            return;
        }
        Player target = null;
        for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(64),
                q -> q.isAlive() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(q))) {
            if (target == null || distanceToSqr(p) < distanceToSqr(target)) target = p;
        }
        setTarget(target);
        if (cooldown > 0) cooldown--;
        if (state() == NORMAL) {
            if (target == null) return;
            getLookControl().setLookAt(target, 30f, 30f);
            if (distanceTo(target) > 5.0f) {
                if (tickCount % 10 == 0) getNavigation().moveTo(target, 1.0);
            } else {
                getNavigation().stop();
                face(target);
                if (cooldown == 0) {
                    boolean tail = random.nextInt(3) == 0;
                    setState(tail ? TAIL : BITE);
                    playSound(tail ? SoundEvents.PLAYER_ATTACK_SWEEP : SoundEvents.RAVAGER_ATTACK, 2f, 0.7f);
                }
            }
        } else {
            getNavigation().stop();
            if (state() == BITE && stateTicks == 10) hit(5.5, dmg(8f, 12f, 15f), 1.4, true);
            if (state() == TAIL && stateTicks == 16) hit(6.5, dmg(6f, 10f, 13f), 2.6, false);
            if (stateTicks >= (state() == BITE ? 20 : 28)) {
                cooldown = difficulty == 2 ? 15 : 30;
                setState(NORMAL);
            }
        }
    }

    private float dmg(float easy, float normal, float hard) {
        return difficulty == 0 ? easy : difficulty == 2 ? hard : normal;
    }

    private void face(Player p) {
        float yaw = (float) (Math.atan2(p.getZ() - getZ(), p.getX() - getX()) * 180.0 / Math.PI) - 90f;
        setYRot(yaw);
        setYBodyRot(yaw);
    }

    /** Mordida (solo delante) o coletazo (alrededor), siempre empujando. */
    private void hit(double range, float damage, double push, boolean frontOnly) {
        Vec3 front = Vec3.directionFromRotation(0, getYRot());
        for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(range))) {
            double dx = p.getX() - getX(), dz = p.getZ() - getZ();
            if (dx * dx + dz * dz > range * range) continue;
            if (frontOnly && front.x * dx + front.z * dz < 0) continue;
            if (p.hurt(damageSources().mobAttack(this), damage)) {
                p.knockback(push, -dx, -dz);
                p.setDeltaMovement(p.getDeltaMovement().add(0, 0.35, 0));
                p.hurtMarked = true;
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypes.GENERIC_KILL)) return super.hurt(source, amount);
        if (state() == INTRO || !(source.getEntity() instanceof Player)) return false;
        return super.hurt(source, amount);
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) { return false; }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    public String animName() {
        return switch (state()) {
            case INTRO -> stateTicks >= ROAR_AT && stateTicks < WALK_AT ? "rugido" : stateTicks >= WALK_AT ? "caminar" : "reposo";
            case BITE -> "mordida";
            case TAIL -> "coletazo";
            default -> walkAnimation.speed() > 0.1f ? "caminar" : "reposo";
        };
    }

    @Override
    public float animSeconds(float partialTick) {
        if (state() == INTRO && stateTicks >= ROAR_AT && stateTicks < WALK_AT) {
            return (stateTicks - ROAR_AT + partialTick) / 20f;
        }
        if (state() == BITE || state() == TAIL) return (stateTicks + partialTick) / 20f;
        return (tickCount + partialTick) / 20f;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Difficulty", difficulty);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Difficulty")) difficulty = tag.getInt("Difficulty");
    }
}
