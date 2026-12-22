package com.crawlermod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashMap;
import java.util.Map;

public class CrawlerEntity extends Monster implements GeoEntity {
    // AI states
    public static final int PATROL = 0, NOTICE = 1, WATCH = 2, ROAR = 3, CHASE = 4, DASH = 5, ATTACK = 6,
            SEARCH = 7, CLIMB_UP = 8, HANG = 9, DROP = 10;
    public static final float HEIGHT = 1.7F;

    private static final EntityDataAccessor<Integer> STATE =
            SynchedEntityData.defineId(CrawlerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> CLIMBING =
            SynchedEntityData.defineId(CrawlerEntity.class, EntityDataSerializers.BYTE);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Map<String, Integer> nextSound = new HashMap<>();
    private int state = PATROL, stateTicks, limit, dashCooldown, attackCooldown, lostTicks, fidgetTimer = 100;
    private boolean hit, ascending;
    private Vec3 lastSeen, hangPoint, ambushFloor;

    public CrawlerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setMaxUpStep(1.0F);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40).add(Attributes.ATTACK_DAMAGE, 6)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STATE, PATROL);
        entityData.define(CLIMBING, (byte) 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level);
    }

    public int getStateId() {
        return entityData.get(STATE);
    }

    private boolean isClimbingFlag() {
        return entityData.get(CLIMBING) != 0;
    }

    @Override
    public boolean onClimbable() {
        return isClimbingFlag();
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    // ---------- sound helper: cooldown per sound, small random volume and pitch ----------
    private void say(String name, float volume, float pitch, int gapTicks) {
        if (tickCount < nextSound.getOrDefault(name, 0)) return;
        nextSound.put(name, tickCount + gapTicks);
        playSound(CrawlerMod.sound(name), volume * (0.9F + random.nextFloat() * 0.2F),
                pitch * (0.92F + random.nextFloat() * 0.16F));
    }

    private void enter(int s) {
        state = s;
        stateTicks = 0;
        hit = false;
        entityData.set(STATE, s);
        setNoGravity(s == HANG);
        switch (s) {
            case NOTICE:
                getNavigation().stop();
                limit = 18;
                say("detect", 1.6F, 1.0F, 20);
                break;
            case WATCH:
                getNavigation().stop();
                limit = 60 + random.nextInt(80);
                break;
            case ROAR:
                getNavigation().stop();
                limit = 30;
                say("roar", 2.0F, 1.0F, 10);
                break;
            case DASH:
                limit = 14;
                dashCooldown = 90;
                break;
            case ATTACK:
                getNavigation().stop();
                limit = 22;
                triggerAnim("action", "attack");
                say("attack", 1.6F, 1.0F, 10);
                break;
            case SEARCH:
                limit = 240;
                break;
            case CLIMB_UP:
                ascending = false;
                break;
            default:
                break;
        }
    }

    private Player nearestTarget() {
        return level().getNearestPlayer(getX(), getY(), getZ(), 48, EntitySelector.NO_CREATIVE_OR_SPECTATOR);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        boolean climbing = (state == CLIMB_UP && ascending)
                || (horizontalCollision && state != HANG && state != DASH && state != DROP);
        entityData.set(CLIMBING, (byte) (climbing ? 1 : 0));
        if (climbing) say("wall", 1.0F, 1.0F, 8);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        stateTicks++;
        if (dashCooldown > 0) dashCooldown--;
        if (attackCooldown > 0) attackCooldown--;
        Player p = nearestTarget();
        boolean sees = p != null && distanceTo(p) < 32 && hasLineOfSight(p);
        if (sees) {
            lastSeen = p.position();
            lostTicks = 0;
        } else {
            lostTicks++;
        }
        double dist = p == null ? 999 : distanceTo(p);
        boolean still = getDeltaMovement().horizontalDistanceSqr() < 1.0E-4;

        switch (state) {
            case PATROL:
                if (sees) {
                    enter(NOTICE);
                    break;
                }
                if (getNavigation().isDone() && random.nextInt(60) == 0) {
                    Vec3 v = darkSpot();
                    if (v != null) getNavigation().moveTo(v.x, v.y, v.z, 0.75);
                }
                if (still) say("breath", 1.0F, 1.0F, 90);
                fidget();
                break;
            case NOTICE:
                getNavigation().stop();
                if (p != null) getLookControl().setLookAt(p, 40, 40);
                if (stateTicks >= limit) enter(sees ? WATCH : SEARCH);
                break;
            case WATCH:
                getNavigation().stop();
                if (p != null) getLookControl().setLookAt(p, 20, 20);
                say("breath", 0.7F, 0.9F, 80);
                if (p != null && dist < 7) {
                    enter(ROAR);
                } else if (!sees && lostTicks > 40) {
                    enter(SEARCH);
                } else if (stateTicks >= limit) {
                    if (!(p != null && random.nextFloat() < 0.4F && startAmbush(p))) enter(ROAR);
                }
                break;
            case ROAR:
                getNavigation().stop();
                if (p != null) getLookControl().setLookAt(p, 40, 40);
                if (stateTicks >= limit) enter(CHASE);
                break;
            case CHASE:
                if (p == null || lostTicks > 80) {
                    say("lost", 1.5F, 1.0F, 40);
                    enter(SEARCH);
                    break;
                }
                getLookControl().setLookAt(p, 40, 40);
                if (tickCount % 4 == 0) getNavigation().moveTo(p, 1.55);
                say("chase", 1.2F, 1.0F, 26);
                if (random.nextInt(140) == 0) say("growl", 1.3F, 1.0F, 60);
                if (sees && dist > 3.5 && dist < 11 && dashCooldown == 0 && random.nextInt(20) == 0) {
                    enter(DASH);
                } else if (dist < 2.4 && attackCooldown == 0) {
                    enter(ATTACK);
                }
                break;
            case DASH:
                if (stateTicks == 1) {
                    Vec3 d = p != null ? p.position().subtract(position()).multiply(1, 0, 1) : getLookAngle();
                    d = d.normalize();
                    setDeltaMovement(d.x * 1.15, 0.28, d.z * 1.15);
                    hasImpulse = true;
                    getNavigation().stop();
                    say("dash", 1.4F, 1.0F, 10);
                }
                if (p != null && !hit && distanceTo(p) < 2.1) {
                    hit = true;
                    strike(p);
                }
                if (stateTicks >= limit || (stateTicks > 4 && onGround())) {
                    say("dash_land", 1.2F, 1.0F, 10);
                    enter(CHASE);
                }
                break;
            case ATTACK:
                getNavigation().stop();
                if (p != null) getLookControl().setLookAt(p, 60, 60);
                if (stateTicks == 6) say("swipe", 1.3F, 1.0F, 5);
                if (stateTicks == 8 && p != null && dist < 3.2) strike(p);
                if (stateTicks >= limit) {
                    attackCooldown = 24;
                    enter(CHASE);
                }
                break;
            case SEARCH:
                if (sees) {
                    enter(NOTICE);
                    break;
                }
                say("search", 1.0F, 1.0F, 70);
                if (getNavigation().isDone()) {
                    if (lastSeen != null && position().distanceToSqr(lastSeen) > 6) {
                        getNavigation().moveTo(lastSeen.x, lastSeen.y, lastSeen.z, 1.1);
                    } else {
                        lastSeen = null;
                        if (random.nextInt(50) == 0) {
                            Vec3 v = darkSpot();
                            if (v != null) getNavigation().moveTo(v.x, v.y, v.z, 0.8);
                        }
                        fidget();
                    }
                }
                if (stateTicks >= limit) enter(PATROL);
                break;
            case CLIMB_UP:
                tickClimbUp();
                break;
            case HANG:
                setNoGravity(true);
                setDeltaMovement(Vec3.ZERO);
                getNavigation().stop();
                say("breath", 0.8F, 0.85F, 90);
                if (p != null && Math.hypot(p.getX() - getX(), p.getZ() - getZ()) < 3.2 && p.getY() < getY()) {
                    Vec3 d = p.position().subtract(position());
                    enter(DROP);
                    setDeltaMovement(d.x * 0.12, -0.35, d.z * 0.12);
                    say("detect", 1.6F, 0.9F, 10);
                } else if (stateTicks > 900 || (p == null && stateTicks > 300)
                        || level().noCollision(this, getBoundingBox().move(0, 0.25, 0))) {
                    enter(PATROL);
                }
                break;
            case DROP:
                if (p != null && !hit && distanceTo(p) < 2.3) {
                    hit = true;
                    strike(p);
                }
                if ((stateTicks > 5 && onGround()) || stateTicks > 80) {
                    say("dash_land", 1.3F, 0.9F, 10);
                    enter(CHASE);
                }
                break;
            default:
                enter(PATROL);
        }
    }

    private void strike(Player p) {
        if (doHurtTarget(p)) say("hit", 1.5F, 1.0F, 5);
    }

    private void tickClimbUp() {
        if (hangPoint == null || ambushFloor == null) {
            enter(PATROL);
            return;
        }
        double dx = hangPoint.x - getX(), dz = hangPoint.z - getZ();
        if (!ascending) {
            if (Math.hypot(dx, dz) > 0.8) {
                if (tickCount % 10 == 0) getNavigation().moveTo(ambushFloor.x, ambushFloor.y, ambushFloor.z, 1.2);
                if (stateTicks > 400) enter(PATROL);
            } else {
                ascending = true;
                getNavigation().stop();
                setNoGravity(true);
            }
            return;
        }
        setDeltaMovement(dx * 0.15, 0.2, dz * 0.15);
        if (getY() >= hangPoint.y - 0.03 || (verticalCollision && getY() > hangPoint.y - 0.6)) {
            setPos(hangPoint.x, hangPoint.y, hangPoint.z);
            setDeltaMovement(Vec3.ZERO);
            enter(HANG);
        }
    }

    // Looks for a ceiling spot near the player with a floor to start climbing from
    private boolean startAmbush(Player p) {
        BlockPos base = p.blockPosition();
        for (int i = 0; i < 16; i++) {
            int x = base.getX() + random.nextInt(11) - 5, z = base.getZ() + random.nextInt(11) - 5;
            if (Math.abs(x - base.getX()) < 2 && Math.abs(z - base.getZ()) < 2) continue;
            for (int y = base.getY() + 2; y <= base.getY() + 9; y++) {
                BlockPos c = new BlockPos(x, y, z);
                if (level().getBlockState(c).getCollisionShape(level(), c).isEmpty()) continue;
                Vec3 hang = new Vec3(x + 0.5, y - HEIGHT - 0.02, z + 0.5);
                if (!level().noCollision(this, getDimensions(Pose.STANDING).makeBoundingBox(hang))) break;
                for (int fy = y - 1; fy > y - 12; fy--) {
                    BlockPos f = new BlockPos(x, fy, z);
                    if (!level().getBlockState(f).getCollisionShape(level(), f).isEmpty()) {
                        hangPoint = hang;
                        ambushFloor = new Vec3(x + 0.5, fy + 1, z + 0.5);
                        enter(CLIMB_UP);
                        return true;
                    }
                }
                break;
            }
        }
        return false;
    }

    private Vec3 darkSpot() {
        Vec3 any = null;
        for (int i = 0; i < 6; i++) {
            Vec3 v = DefaultRandomPos.getPos(this, 12, 5);
            if (v == null) continue;
            any = v;
            if (level().getMaxLocalRawBrightness(BlockPos.containing(v)) <= 7) return v;
        }
        return any;
    }

    // Standing still: the head jerks around, the body twitches, it sniffs and scrapes the floor
    private void fidget() {
        if (!getNavigation().isDone() || --fidgetTimer > 0) return;
        fidgetTimer = 70 + random.nextInt(110);
        String[] all = {"idle_look", "idle_twitch", "idle_sniff", "idle_scrape"};
        String a = all[random.nextInt(all.length)];
        triggerAnim("action", a);
        if (a.equals("idle_scrape")) say("wall", 0.7F, 1.2F, 40);
        else if (a.equals("idle_twitch")) say("growl", 0.6F, 1.3F, 40);
        else say("breath", 0.9F, 1.1F, 40);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean ok = super.hurt(source, amount);
        if (ok && !level().isClientSide && isAlive()) {
            triggerAnim("action", "hurt");
            if (source.getEntity() instanceof Player pl && !pl.isCreative() && state != CHASE && state != DASH
                    && state != ATTACK && state != DROP) {
                lastSeen = pl.position();
                enter(CHASE);
            }
        }
        return ok;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        if (isClimbingFlag()) return;
        boolean fast = getStateId() == CHASE || getStateId() == DASH;
        say("crawl", fast ? 1.3F : 0.8F, fast ? 1.15F : 0.9F, 3);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return CrawlerMod.sound("hurt");
    }

    @Override
    protected SoundEvent getDeathSound() {
        return CrawlerMod.sound("hurt");
    }

    // ---------- animations ----------
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 6, st -> {
            int s = getStateId();
            boolean climbing = isClimbingFlag();
            double speed = Math.hypot(getX() - xo, getZ() - zo);
            String a;
            switch (s) {
                case HANG: a = "hang"; break;
                case DROP: a = "drop"; break;
                case DASH: a = "dash"; break;
                case ROAR: a = "roar"; break;
                case WATCH: a = "watch"; break;
                case NOTICE: a = "notice"; break;
                case CHASE: a = climbing ? "climb" : speed > 0.03 ? "run" : "idle"; break;
                case SEARCH: a = climbing ? "climb" : speed > 0.01 ? "walk" : "search"; break;
                default: a = climbing ? "climb" : speed > 0.01 ? "walk" : "idle"; break;
            }
            return st.setAndContinue(RawAnimation.begin().thenLoop(a));
        }));
        AnimationController<CrawlerEntity> action = new AnimationController<>(this, "action", 3, st -> PlayState.STOP);
        for (String name : new String[]{"attack", "hurt", "idle_look", "idle_twitch", "idle_sniff", "idle_scrape"}) {
            action.triggerableAnim(name, RawAnimation.begin().thenPlay(name));
        }
        controllers.add(action);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
