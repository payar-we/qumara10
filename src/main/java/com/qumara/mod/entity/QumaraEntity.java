package com.qumara.mod.entity;

import com.qumara.mod.Qumara;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public class QumaraEntity extends Monster implements Animated {
    public static final int INTRO = 0, IDLE = 1, SWEEP = 2, THROW = 3, SUMMON = 4, GRAB = 5, POUND = 6, SNEEZE = 7, ROAR = 8, CLOSE = 9, DINOS = 10;
    public static final int DINOS_TICKS = DinoEntity.INTRO_END;
    private int dinosAlive;
    public static final int CLOSE_HIT = 20;
    public static final float CLOSE_RADIUS = 18.0f;
    public static final int PRESSES = 30;
    public static final int INTRO_TICKS = 300;
    private static final int SNEEZE_BLOW = 50, SNEEZE_PULL = 75, POUND_HIT = 28;
    public static final int SWEEP_HIT = 40;
    public static final float SWEEP_RADIUS = 40.0f;

    private static final EntityDataAccessor<Integer> STATE =
            SynchedEntityData.defineId(QumaraEntity.class, EntityDataSerializers.INT);

    private static final EntityDataAccessor<Integer> HELD =
            SynchedEntityData.defineId(QumaraEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PRESS =
            SynchedEntityData.defineId(QumaraEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TIRED =
            SynchedEntityData.defineId(QumaraEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BUDS =
            SynchedEntityData.defineId(QumaraEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CRACKED =
            SynchedEntityData.defineId(QumaraEntity.class, EntityDataSerializers.INT);
    private int closeWait;
    private boolean roarPending;
    private boolean enraged;
    private int budsLeft;
    private int focus = -1;
    private int thrown;
    private int difficulty = 1; // 0 facil, 1 normal, 2 dificil
    private boolean sneezed;
    private int attacks;

    public int stateTicks;
    private int cooldown = 40;
    private int turn;
    private int phase;
    private boolean locked;
    private final List<Vec3> spawns = new ArrayList<>();
    private final ServerBossEvent bar = new ServerBossEvent(
            Component.translatable("entity.qumara.qumara"),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);

    public QumaraEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 200;
        setPersistenceRequired();
        bar.setVisible(false); // se usa la barra propia (BossHud)
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.FOLLOW_RANGE, 96.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, INTRO);
        builder.define(HELD, -1);
        builder.define(PRESS, 0);
        builder.define(TIRED, 0);
        builder.define(BUDS, 0);
        builder.define(CRACKED, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STATE.equals(key) && level().isClientSide) stateTicks = 0;
    }

    public int state() { return entityData.get(STATE); }

    private void setState(int state) {
        entityData.set(STATE, state);
        entityData.set(HELD, -1);
        entityData.set(PRESS, 0);
        stateTicks = 0;
    }

    /** Frutas amarillas que quedan (0 si no esta inconsciente) y cuantas estan casi rotas. */
    public int buds() { return entityData.get(BUDS); }
    public int cracked() { return entityData.get(CRACKED); }

    public void setDifficulty(int value) {
        difficulty = value;
    }

    private float dmg(float base) {
        return base * (difficulty == 0 ? 0.5f : difficulty == 2 ? 1.65f : 1.35f);
    }

    /** Zombies por invocacion. En la ultima fase salen menos. */
    private int zombieCount() {
        if (phase >= 3) return difficulty == 0 ? 1 : difficulty == 1 ? 3 : 4;
        return difficulty == 0 ? 2 : (difficulty == 1 ? 5 : 6) + Math.min(2, phase);
    }

    public int tired() { return entityData.get(TIRED); }

    public void free(Player player) {
        if (state() == GRAB && held() == player.getId()) rest();
    }

    public int held() { return entityData.get(HELD); }
    public int presses() { return entityData.get(PRESS); }

    public void press(Player player) {
        if (state() != GRAB || held() != player.getId()) return;
        entityData.set(PRESS, presses() + 1);
        if (presses() >= PRESSES) rest();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        stateTicks++;
        setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
        if (level().isClientSide || !isAlive()) return;
        ServerLevel level = (ServerLevel) level();
        bar.setProgress(getHealth() / getMaxHealth());

        List<Player> players = level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(96),
                p -> p.isAlive() && EntitySelector.NO_SPECTATORS.test(p));
        Player target = null;
        for (Player p : players) {
            if (target == null || distanceToSqr(p) < distanceToSqr(target)) target = p;
        }
        // Cambia de objetivo en cada ataque en vez de seguir siempre al mas cercano
        Player chosen = null;
        for (Player p : players) if (p.getId() == focus) chosen = p;
        if (chosen == null && !players.isEmpty()) {
            chosen = players.get(turn % players.size()); // va rotando entre todos
            focus = chosen.getId();
        }
        target = chosen;
        if (target != null && state() != SWEEP && state() != CLOSE) face(target);
        if (closeWait > 0) closeWait--;
        if (tickCount % 10 == 0) {
            dinosAlive = level.getEntitiesOfClass(DinoEntity.class, getBoundingBox().inflate(128), Entity::isAlive).size();
        }
        if (locked && tickCount % 5 == 0) {
            List<PimpolloEntity> buds = level.getEntitiesOfClass(PimpolloEntity.class, getBoundingBox().inflate(96));
            entityData.set(BUDS, budsLeft);
            entityData.set(CRACKED, (int) buds.stream().filter(PimpolloEntity::almostBroken).count());
        } else if (!locked && buds() != 0) {
            entityData.set(BUDS, 0);
        }

        switch (state()) {
            case INTRO -> {
                if (stateTicks == 110) {
                    playSound(SoundEvents.WARDEN_ROAR, 8.0f, 0.6f);
                    playSound(SoundEvents.ENDER_DRAGON_GROWL, 6.0f, 0.5f);
                    playSound(SoundEvents.RAVAGER_ROAR, 8.0f, 0.5f);
                }
                if (stateTicks % 10 == 0) {
                    level.sendParticles(ParticleTypes.CRIMSON_SPORE, getX(), getY() + 3, getZ(), 60, 3, 2, 3, 0);
                }
                if (stateTicks >= INTRO_TICKS) {
                    setState(IDLE);
                    spawnBulbs(level);
                    for (Player p : players) p.displayClientMessage(Component.translatable("qumara.aviso"), false);
                }
            }
            case IDLE -> {
                if (locked) entityData.set(TIRED, 2);
                else if (tired() > 0) entityData.set(TIRED, tired() - 1);
                if (roarPending && !locked && tired() == 0) {
                    roarPending = false;
                    setState(phase == 1 ? DINOS : ROAR); // los dinos salen en la segunda fase
                } else if (!locked && tired() == 0 && target != null && dinosAlive > 0) {
                    // Con los dinos vivos Qumara afloja
                    if (--cooldown <= 0) {
                        turn++;
                        thrown = 0;
                        setState(turn % 3 == 0 ? POUND : THROW);
                    }
                } else if (!locked && tired() == 0 && target != null) {
                    if (closeWait == 0 && someoneClose(players)) {
                        closeWait = phase >= 3 ? 70 : 110;
                        setState(CLOSE);
                        playSound(SoundEvents.RAVAGER_ROAR, 4.0f, 1.2f);
                    } else if (--cooldown <= 0) {
                        // Estornudo: una sola vez por fase, tras dos ataques
                        if (!sneezed && attacks >= 2) {
                            sneezed = true;
                            setState(SNEEZE);
                            playSound(SoundEvents.PANDA_PRE_SNEEZE, 8.0f, 0.5f);
                        } else chooseAttack(target);
                    }
                }
            }
            case ROAR -> {
                if (stateTicks == 5) {
                    playSound(SoundEvents.WARDEN_ROAR, 8.0f, 0.6f);
                    playSound(SoundEvents.ENDER_DRAGON_GROWL, 6.0f, 0.5f);
                }
                if (stateTicks >= 60) rest();
            }
            case DINOS -> {
                if (stateTicks == 1) {
                    spawnDinos(level);
                    for (Player p : players) p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, DINOS_TICKS + 20, 4, false, false));
                }
                if (stateTicks == 5) {
                    playSound(SoundEvents.WARDEN_ROAR, 8.0f, 0.6f);
                    playSound(SoundEvents.ENDER_DRAGON_GROWL, 6.0f, 0.5f);
                }
                if (stateTicks >= DINOS_TICKS) {
                    rest();
                    cooldown = 100;
                }
            }
            case CLOSE -> {
                if (stateTicks == CLOSE_HIT) closeSweep(level);
                if (stateTicks >= 40) rest();
            }
            case SWEEP -> {
                if (stateTicks == SWEEP_HIT) sweep(level);
                if (stateTicks >= 60) rest();
            }
            case THROW -> {
                if (dinosAlive > 0) {
                    if (stateTicks >= 14 && thrown < 4 && (stateTicks - 14) % 10 == 0 && target != null) {
                        throwBombs(level, target, 1, thrown++);
                    }
                    if (stateTicks >= 60) rest();
                } else if (phase >= 3) {
                    int bombs = difficulty == 2 ? 14 : difficulty == 1 ? 10 : 6;
                    if (stateTicks == 14 && target != null) throwBombs(level, target, bombs, 0);
                    if (stateTicks >= 30) rest();
                } else {
                    int count = (getHealth() < getMaxHealth() / 2 ? 14 : 10) + (difficulty == 0 ? 2 : difficulty == 1 ? 8 : 12);
                    if (stateTicks >= 14 && thrown < count && (stateTicks - 14) % 4 == 0 && target != null) {
                        throwBombs(level, target, 1, thrown++);
                    }
                    if (stateTicks >= 24 + count * 4) rest();
                }
            }
            case POUND -> {
                if (stateTicks == POUND_HIT) pound(level);
                if (stateTicks >= 100) rest();
            }
            case SNEEZE -> {
                if (stateTicks == SNEEZE_BLOW) blow(level);
                if (stateTicks >= SNEEZE_PULL && stateTicks <= SNEEZE_PULL + 12 && stateTicks % 4 == 3) pull(level);
                if (stateTicks >= 90) rest();
            }
            case GRAB -> {
                Player caught = null;
                for (Player p : players) if (p.getId() == held()) caught = p;
                if (caught == null) rest();
                else if (stateTicks >= 240) {
                    bite(caught);
                    rest();
                } else if (stateTicks % 10 == 1) {
                    // Evita que el servidor lo expulse por "volar" mientras lo sujeta
                    caught.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 15, 0, false, false));
                }
            }
            case SUMMON -> {
                if (stateTicks == 1) markSpawns(level, target);
                if (stateTicks == 40) summon(level);
                if (stateTicks >= 70) rest();
            }
            default -> setState(IDLE);
        }
        if (tickCount % 10 == 0) {
            for (BulbaEntity b : level.getEntitiesOfClass(BulbaEntity.class, getBoundingBox().inflate(96))) b.setClosed(locked);
        }
        if (locked && tickCount % 20 == 0) tickBud(level);
    }

    private void face(Player target) {
        float yaw = (float) (Math.atan2(target.getZ() - getZ(), target.getX() - getX()) * 180.0 / Math.PI) - 90.0f;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private void chooseAttack(Player target) {
        turn++;
        attacks++;
        thrown = 0;
        // Rueda de ataques: la ultima fase va mas loca
        int[] wheel = phase >= 3
                ? new int[] {THROW, SWEEP, THROW, POUND, SUMMON, GRAB}
                : new int[] {THROW, GRAB, POUND, SUMMON, THROW, SWEEP};
        int attack = wheel[turn % wheel.length];
        if (attack == SUMMON && difficulty == 0 && phase == 0) attack = THROW;
        if (attack == SWEEP && distanceTo(target) > SWEEP_RADIUS) attack = POUND;
        switch (attack) {
            case GRAB -> {
                setState(GRAB);
                entityData.set(HELD, target.getId());
                playSound(SoundEvents.RAVAGER_ROAR, 3.0f, 1.0f);
            }
            case SUMMON -> startSummon();
            case POUND -> startPound();
            default -> setState(attack);
        }
    }

    private boolean someoneClose(List<Player> players) {
        for (Player p : players) {
            double dx = p.getX() - getX(), dz = p.getZ() - getZ();
            if (!p.isCreative() && dx * dx + dz * dz < 14 * 14 && Math.abs(p.getY() - getY()) < 8) return true;
        }
        return false;
    }

    /** Barrido fuerte contra quien se pega demasiado. */
    private void closeSweep(ServerLevel level) {
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 5.0f, 0.4f);
        for (Player p : nearbyPlayers(level)) {
            double dx = p.getX() - getX(), dz = p.getZ() - getZ();
            if (dx * dx + dz * dz > CLOSE_RADIUS * CLOSE_RADIUS || Math.abs(p.getY() - getY()) > 8) continue;
            if (p.hurt(damageSources().mobAttack(this), dmg(30.0f))) {
                p.knockback(6.0, -dx, -dz);
                p.setDeltaMovement(p.getDeltaMovement().add(0, 1.0, 0));
                p.hurtMarked = true;
            }
        }
    }

    /** Los dinos aparecen delante de Qumara, mirando a los jugadores. */
    private void spawnDinos(ServerLevel level) {
        int count = difficulty == 2 ? 3 : 2;
        Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
        Vec3 right = Vec3.directionFromRotation(0, getYRot() + 90);
        for (int i = 0; i < count; i++) {
            DinoEntity dino = Qumara.DINO.create(level);
            if (dino == null) return;
            double side = (i - (count - 1) / 2.0) * 10;
            double x = getX() + ahead.x * 20 + right.x * side;
            double z = getZ() + ahead.z * 20 + right.z * side;
            dino.moveTo(x, groundY(level, x, z), z, getYRot(), 0);
            dino.emerge(getYRot(), difficulty);
            level.addFreshEntity(dino);
        }
        dinosAlive = count;
    }

    private void startSummon() {
        setState(SUMMON);
        playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 2.0f, 0.8f);
    }

    private void startPound() {
        setState(POUND);
    }

    /** Estornudo: empuja lejos y hace levitar. */
    private void blow(ServerLevel level) {
        playSound(SoundEvents.PANDA_SNEEZE, 10.0f, 0.4f);
        Vec3 front = Vec3.directionFromRotation(0, getYRot());
        level.sendParticles(ParticleTypes.SNEEZE, getX() + front.x * 8, getY() + 12, getZ() + front.z * 8, 400, 5, 3, 5, 0.6);
        level.sendParticles(ParticleTypes.CLOUD, getX() + front.x * 10, getY() + 6, getZ() + front.z * 10, 150, 5, 3, 5, 0.3);
        for (Player p : nearbyPlayers(level)) {
            if (p.getAbilities().flying || distanceTo(p) > 60) continue;
            Vec3 away = p.position().subtract(position()).multiply(1, 0, 1).normalize();
            p.setDeltaMovement(away.x * 2.2, 0.6, away.z * 2.2);
            p.hurtMarked = true;
            p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 25, 2));
        }
    }

    /** Despues del estornudo aspira: jala a los jugadores de vuelta, con caida lenta. */
    private void pull(ServerLevel level) {
        playSound(SoundEvents.BREEZE_INHALE, 10.0f, 0.5f);
        for (Player p : nearbyPlayers(level)) {
            if (p.getAbilities().flying || distanceTo(p) > 80) continue;
            Vec3 to = position().subtract(p.position()).multiply(1, 0, 1);
            double force = Math.min(2.2, to.length() * 0.09);
            to = to.normalize();
            p.removeEffect(MobEffects.LEVITATION);
            p.setDeltaMovement(to.x * force, 0.4, to.z * force);
            p.hurtMarked = true;
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100));
        }
    }

    /** Golpea el suelo: un corazon menos sin contar la armadura. */
    private void pound(ServerLevel level) {
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 6.0f, 0.5f);
        for (int i = 0; i < 48; i++) {
            double a = Math.PI * 2 * i / 48;
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX() + Math.cos(a) * 14, getY() + 0.5, getZ() + Math.sin(a) * 14, 1, 0, 0, 0, 0.02);
        }
        for (Player p : nearbyPlayers(level)) {
            if (p.isCreative() || distanceTo(p) > 60) continue;
            if (p.getHealth() > dmg(2f)) {
                p.setHealth(p.getHealth() - dmg(2f));
                level.broadcastDamageEvent(p, damageSources().magic());
            } else {
                p.hurt(damageSources().magic(), 40f);
            }
        }
    }

    /** Mordisco al acabar el agarre: rompe armadura, quita 2 corazones e infecta. */
    private void bite(Player p) {
        if (p.isCreative()) return;
        playSound(SoundEvents.PLAYER_BURP, 4.0f, 0.5f);
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            p.getItemBySlot(slot).hurtAndBreak((int) dmg(15), p, slot);
        }
        p.setHealth(Math.max(1f, p.getHealth() - dmg(2f)));
        level().broadcastDamageEvent(p, damageSources().mobAttack(this));
        p.addEffect(new MobEffectInstance(MobEffects.POISON, (int) dmg(60)));
    }

    private void rest() {
        // Al soltar a alguien cae despacio
        if (state() == GRAB && level() instanceof ServerLevel level && level.getEntity(held()) instanceof Player p) {
            p.removeEffect(MobEffects.LEVITATION);
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100));
        }
        setState(IDLE);
        focus = -1;
        cooldown = phase >= 3 ? 10 : getHealth() < getMaxHealth() / 2 ? 18 : 30;
        if (difficulty == 1) cooldown = cooldown * 6 / 10;
        if (difficulty == 2) cooldown = cooldown * 45 / 100;
        if (dinosAlive > 0) cooldown = 100;
    }

    private void sweep(ServerLevel level) {
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 3.0f, 0.6f);
        for (int i = 0; i < 24; i++) {
            double a = Math.PI * 2 * i / 24;
            level.sendParticles(ParticleTypes.SWEEP_ATTACK,
                    getX() + Math.cos(a) * 24, getY() + 1, getZ() + Math.sin(a) * 24, 1, 0, 0, 0, 0);
        }
        for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(SWEEP_RADIUS))) {
            double dx = p.getX() - getX();
            double dz = p.getZ() - getZ();
            if (dx * dx + dz * dz <= SWEEP_RADIUS * SWEEP_RADIUS && Math.abs(p.getY() - getY()) < 6) {
                if (p.hurt(damageSources().mobAttack(this), dmg(phase >= 3 ? 22.0f : 28.0f))) {
                    p.knockback(4.5, -dx, -dz);
                    p.setDeltaMovement(p.getDeltaMovement().add(0, 0.7, 0));
                    p.hurtMarked = true;
                }
            }
        }
    }

    private void throwBombs(ServerLevel level, Player target, int count, int first) {
        playSound(SoundEvents.WITCH_THROW, 3.0f, 0.6f);
        List<Player> players = nearbyPlayers(level);
        for (int i = 0; i < count; i++) {
            Player aim = players.isEmpty() ? target : players.get((first + i) % players.size());
            double spread = phase >= 3 ? (i < players.size() ? 0 : 7) : (first < players.size() ? 0 : 3);
            double tx = aim.getX() + random.nextGaussian() * spread;
            double tz = aim.getZ() + random.nextGaussian() * spread;
            double ty = groundY(level, tx, tz);
            BombaEntity bomb = new BombaEntity(Qumara.BOMBA, level);
            bomb.setPos(getX(), getY() + 18.0, getZ());
            bomb.setOwner(this);
            bomb.damage = dmg(phase >= 3 ? 14f : 18f);
            bomb.infected = random.nextBoolean();
            // Caida en 40 ticks contando el rozamiento (0.99) y la gravedad (0.05)
            double sum = (1 - Math.pow(0.99, 40)) / 0.01;
            bomb.setDeltaMovement((tx - bomb.getX()) / sum,
                    (ty - bomb.getY() + 0.05 * (40 - sum) * 100) / sum, (tz - bomb.getZ()) / sum);
            level.addFreshEntity(bomb);
            ZonaEntity.spawn(level, tx, ty, tz, 3.0f, 42);
        }
    }

    private List<Player> nearbyPlayers(ServerLevel level) {
        return level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(96),
                p -> p.isAlive() && EntitySelector.NO_SPECTATORS.test(p));
    }

    /** Puntos de salida de zombies alrededor del jugador: normal 5, facil 2. */
    private void markSpawns(ServerLevel level, Player target) {
        spawns.clear();
        if (target == null) return;
        int alive = level.getEntitiesOfClass(AzaleaEntity.class, getBoundingBox().inflate(96)).size();
        int count = zombieCount();
        int max = difficulty == 0 ? 3 : count;
        List<Player> players = nearbyPlayers(level);
        double start = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < count && alive + i < max; i++) {
            double a = start + Math.PI * 2 * i / count;
            Player near = players.isEmpty() ? target : players.get(i % players.size());
            double x = near.getX() + Math.cos(a) * 5;
            double z = near.getZ() + Math.sin(a) * 5;
            double y = groundY(level, x, z);
            spawns.add(new Vec3(x, y, z));
            ZonaEntity.spawn(level, x, y, z, 1.6f, 40);
        }
    }

    private void summon(ServerLevel level) {
        for (Vec3 p : spawns) {
            AzaleaEntity zombie = Qumara.AZALEA.create(level);
            if (zombie == null) return;
            zombie.moveTo(p.x, p.y - 2.0, p.z, random.nextFloat() * 360, 0);
            zombie.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(dmg(8f));
            zombie.rise();
            level.addFreshEntity(zombie);
        }
        spawns.clear();
    }

    /** Busca suelo cerca de la altura del boss (funciona tambien dentro de cuevas). */
    private double groundY(ServerLevel level, double x, double z) {
        for (int dy = 10; dy >= -12; dy--) {
            var pos = net.minecraft.core.BlockPos.containing(x, getY() + dy, z);
            if (level.getBlockState(pos).isAir() && !level.getBlockState(pos.below()).isAir()) return pos.getY();
        }
        return getY();
    }

    /** Mantiene en pie los Pimpollos Grandes que faltan (uno por jugador, maximo 4). */
    private void tickBud(ServerLevel level) {
        if (!level.getEntitiesOfClass(PimpolloEntity.class, getBoundingBox().inflate(96)).isEmpty()) return;
        int players = Math.max(1, nearbyPlayers(level).size());
        double start = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < budsLeft; i++) {
            PimpolloEntity fresh = Qumara.PIMPOLLO.create(level);
            if (fresh == null) return;
            double a = start + Math.PI * 2 * i / budsLeft;
            double x = getX() + Math.cos(a) * 45;
            double z = getZ() + Math.sin(a) * 45;
            fresh.moveTo(x, groundY(level, x, z), z, 0, 0);
            fresh.setBoss(getUUID(), players == 1 ? 3 : 2);
            level.addFreshEntity(fresh);
        }
    }

    public void budDestroyed() {
        if (locked && --budsLeft <= 0) {
            locked = false;
            phase++;
            sneezed = false;
            attacks = 0;
            enraged = true;
            entityData.set(TIRED, 160);
            entityData.set(BUDS, 0);
            roarPending = true;
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isDeadOrDying()) {
            if (source.getEntity() instanceof Player p && p.isShiftKeyDown()) discard();
            return false;
        }
        if (source.is(DamageTypes.IN_WALL)) return false;
        if (state() == INTRO && !source.is(DamageTypes.GENERIC_KILL)) return false;
        if (source.is(DamageTypes.GENERIC_KILL)) return super.hurt(source, amount);
        // No pierde vida mientras pelean los dinos
        if (state() == DINOS || dinosAlive > 0) return false;
        amount *= 0.22f; // el doble de aguante (tambien contra arcos)
        if (phase >= 3) return super.hurt(source, Math.min(amount, 10f));
        if (locked) return false;
        // La vida no baja del siguiente nudo hasta reventar el Pimpollo Grande
        float floor = getMaxHealth() * (3 - phase) / 4f;
        boolean done = super.hurt(source, Math.min(Math.min(amount, 10f), Math.max(0.1f, getHealth() - floor)));
        if (done && getHealth() <= floor + 0.5f) {
            setHealth(floor);
            locked = true;
            setState(IDLE);
            budsLeft = Math.max(1, Math.min(4, nearbyPlayers((ServerLevel) level()).size()));
            playSound(SoundEvents.RAVAGER_ROAR, 3.0f, 0.5f);
        }
        return done;
    }

    private void spawnBulbs(ServerLevel level) {
        if (!level.getEntitiesOfClass(BulbaEntity.class, getBoundingBox().inflate(96)).isEmpty()) return;
        for (int side = -1; side <= 1; side += 2) {
            BulbaEntity bulb = Qumara.BULBA.create(level);
            if (bulb == null) return;
            double x = getX() + side * 45;
            bulb.moveTo(x, groundY(level, x, getZ()), getZ(), 0, 0);
            level.addFreshEntity(bulb);
        }
    }

    @Override
    protected void tickDeath() {
        if (deathTime < 200) deathTime++; // el cuerpo no desaparece
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        bar.setProgress(0);
        if (level() instanceof ServerLevel level) {
            level.getEntitiesOfClass(PimpolloEntity.class, getBoundingBox().inflate(96)).forEach(Entity::discard);
            level.getEntitiesOfClass(BulbaEntity.class, getBoundingBox().inflate(96)).forEach(Entity::discard);
            level.getEntitiesOfClass(DinoEntity.class, getBoundingBox().inflate(128)).forEach(Entity::discard);
            level.getEntitiesOfClass(FrutaEntity.class, getBoundingBox().inflate(96)).forEach(Entity::discard);
        }
    }

    @Override
    public String animName() {
        if (isDeadOrDying()) return "muerte";
        return switch (state()) {
            case INTRO -> "cinematica_salida";
            case SWEEP -> stateTicks >= 25 && stateTicks < 55 ? "barrido" : "idle_original";
            case THROW -> stateTicks < 52 ? "mordisco" : "idle_original";
            case SUMMON -> "levantar_cabeza";
            case GRAB -> "agarrar_jugador";
            case POUND -> "golpe_suelo";
            case ROAR -> "levantar_cabeza";
            case DINOS -> stateTicks < 62 ? "cinematica_salida" : "idle_original";
            case CLOSE -> stateTicks >= 5 && stateTicks < 35 ? "barrido" : "idle_original";
            case SNEEZE -> "estornudo";
            default -> tired() > 0 ? "noqueado" : "idle_original";
        };
    }

    @Override
    public float animSeconds(float partialTick) {
        if (isDeadOrDying()) return (deathTime + partialTick) / 20f;
        int ticks = stateTicks;
        if (state() == DINOS && stateTicks < 62) ticks += 108; // el grito de la cinematica
        if (animName().equals("barrido")) ticks -= state() == CLOSE ? 5 : 25;
        return (ticks + partialTick) / 20f;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("IntroDone", state() != INTRO);
        tag.putInt("Buds", budsLeft);
        tag.putBoolean("Enraged", enraged);
        tag.putInt("Difficulty", difficulty);
        tag.putBoolean("Sneezed", sneezed);
        tag.putInt("Phase", phase);
        tag.putBoolean("Locked", locked);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.getBoolean("IntroDone")) entityData.set(STATE, IDLE);
        phase = tag.getInt("Phase");
        locked = tag.getBoolean("Locked");
        budsLeft = tag.getInt("Buds");
        enraged = tag.getBoolean("Enraged");
        if (tag.contains("Difficulty")) difficulty = tag.getInt("Difficulty");
        sneezed = tag.getBoolean("Sneezed");
    }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }
}
