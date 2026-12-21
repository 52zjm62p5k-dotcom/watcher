package com.watchermod;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Set;

public class WatcherEntity extends Monster implements GeoEntity {
    private static final float WIDTH = 0.9F, TALL = 3.8F, LOW = 0.9F, MID = 1.9F;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int fidgetTimer = 60, fidgetStep, stalkTicks, seenTicks, vanishTicks, attackCooldown;

    public WatcherEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setMaxUpStep(1.0F);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 80).add(Attributes.ATTACK_DAMAGE, 8)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.FOLLOW_RANGE, 96);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    // ---------- 1-block crawling ----------
    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.scalable(WIDTH, pose == Pose.SWIMMING ? LOW : pose == Pose.CROUCHING ? MID : TALL);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
        return pose == Pose.SWIMMING ? 0.6F : pose == Pose.CROUCHING ? 1.3F : 3.4F;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override
            protected Path createPath(Set<BlockPos> targets, int offset, boolean up, int accuracy, float range) {
                // Build the path as if crawling, so 1-block gaps count as passable
                Pose old = getPose();
                setPose(Pose.SWIMMING);
                refreshDimensions();
                Path path = super.createPath(targets, offset, up, accuracy, range);
                setPose(old);
                refreshDimensions();
                return path;
            }
        };
    }

    private boolean fitsAt(Vec3 at, float height) {
        double r = WIDTH / 2;
        return level().noCollision(this, new AABB(at.x - r, at.y + 0.01, at.z - r, at.x + r, at.y + height, at.z + r));
    }

    // Tallest pose that fits both here and at the next path point
    private void updatePose() {
        Path path = getNavigation().getPath();
        Vec3 next = null;
        if (path != null && !path.isDone()) {
            Vec3 n = path.getNextEntityPos(this);
            if (position().distanceToSqr(n) < 4) next = new Vec3(n.x, Math.max(n.y, getY()), n.z);
        }
        Pose wanted = Pose.SWIMMING;
        if (fitsAt(position(), TALL) && (next == null || fitsAt(next, TALL))) wanted = Pose.STANDING;
        else if (fitsAt(position(), MID) && (next == null || fitsAt(next, MID))) wanted = Pose.CROUCHING;
        if (getPose() != wanted) {
            boolean emerging = wanted == Pose.STANDING && tickCount > 20;
            setPose(wanted);
            refreshDimensions();
            if (emerging) {
                triggerAnim("action", "emerge");
                playSound(WatcherMod.RATTLE.get(), 1.2F, 0.8F);
            }
        }
    }

    // Keep the wide pose in the middle of a narrow passage so the legs stay out of the walls
    private void centerInPassage() {
        float yaw = yBodyRot * ((float) Math.PI / 180F);
        Vec3 side = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
        double plus = freeDistance(side), minus = freeDistance(side.scale(-1));
        if (plus < 1.5 && minus < 1.5 && Math.abs(plus - minus) > 0.1) {
            move(MoverType.SELF, side.scale(Math.max(-0.08, Math.min(0.08, (plus - minus) / 2))));
        }
    }

    private double freeDistance(Vec3 dir) {
        double d = 0;
        while (d < 1.6 && fitsAt(position().add(dir.scale(d + 0.1)), MID)) d += 0.1;
        return d;
    }

    // Standing still: teeth chatter, head shake, looking around, in turn
    private void fidget() {
        if (vanishTicks > 0 || getPose() != Pose.STANDING || !getNavigation().isDone() || attackCooldown > 0) return;
        if (--fidgetTimer > 0) return;
        fidgetTimer = 70 + random.nextInt(60);
        int kind = fidgetStep++ % 3;
        triggerAnim("action", kind == 0 ? "chatter" : kind == 1 ? "shake" : "look_around");
        playSound(kind == 0 ? WatcherMod.CHATTER.get() : kind == 1 ? WatcherMod.RATTLE.get() : WatcherMod.CREAK.get(), 1.0F, 1.0F);
    }

    // ---------- AI ----------
    private boolean isSeenBy(Player p) {
        Vec3 to = position().add(0, getBbHeight() * 0.8, 0).subtract(p.getEyePosition()).normalize();
        return p.getViewVector(1).dot(to) > 0.85 && p.hasLineOfSight(this);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount == 1) {
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(WatcherMod.HEALTH.get());
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(WatcherMod.DAMAGE.get());
            setHealth(getMaxHealth());
        }
        updatePose();
        if (getPose() == Pose.CROUCHING) centerInPassage();
        fidget();
        if (vanishTicks > 0) {
            getNavigation().stop();
            if (--vanishTicks == 0) discard();
            return;
        }
        Player p = level().getNearestPlayer(this, 96);
        if (p == null || p.isCreative() || p.isSpectator()) {
            getNavigation().stop();
            return;
        }
        getLookControl().setLookAt(p, 30, 30);
        double dist = distanceTo(p);
        boolean hunting = stalkTicks > WatcherMod.STALK_SECONDS.get() * 20 || dist < WatcherMod.AGGRO_RANGE.get() || getLastHurtByMob() == p;

        if (!hunting) {
            stalkTicks++;
            if (isSeenBy(p)) {
                // Caught staring: freeze, tilt the head, then disappear
                getNavigation().stop();
                if (++seenTicks == 10) {
                    triggerAnim("action", "head_tilt");
                    playSound(WatcherMod.WATCH.get(), 1.5F, 1);
                }
                if (seenTicks > 160) vanish();
            } else {
                seenTicks = 0;
                if (dist > 26 && tickCount % 20 == 0) getNavigation().moveTo(p, 0.6);
                else if (dist <= 26) getNavigation().stop();
                if (random.nextInt(400) == 0) playSound(WatcherMod.CREAK.get(), 0.7F, 0.8F + random.nextFloat() * 0.3F);
            }
        } else {
            if (tickCount % 10 == 0) getNavigation().moveTo(p, getPose() == Pose.SWIMMING ? 1.0 : 1.35);
            if (attackCooldown > 0) attackCooldown--;
            double dx = p.getX() - getX(), dz = p.getZ() - getZ();
            if (attackCooldown == 0 && dx * dx + dz * dz < 5 && Math.abs(p.getY() - getY()) < 3 && hasLineOfSight(p)) {
                attackCooldown = 30;
                triggerAnim("action", "attack");
                playSound(WatcherMod.ATTACK.get(), 1.2F, 1);
                doHurtTarget(p);
                if (!p.isAlive()) vanish();
            }
        }
        if (tickCount % 120 == 0) playSound(WatcherMod.BREATH.get(), 0.6F, 0.9F);
        if (level().getDayTime() % 24000 < 100 && !hunting) vanish(); // leaves at dawn
    }

    private void vanish() {
        if (vanishTicks > 0) return;
        vanishTicks = 20;
        triggerAnim("action", "vanish");
        playSound(WatcherMod.VANISH.get(), 1.5F, 1);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive()) triggerAnim("action", "hurt");
        return hit;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(WatcherMod.STEP.get(), 0.8F, 0.9F + random.nextFloat() * 0.2F);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return WatcherMod.CREAK.get();
    }

    // ---------- Animations ----------
    private static RawAnimation loop(String name) {
        return RawAnimation.begin().thenLoop(name);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 5, state -> {
            if (getPose() == Pose.SWIMMING) return state.setAndContinue(loop("crawl"));
            if (getPose() == Pose.CROUCHING) return state.setAndContinue(loop("squeeze"));
            double speed = Math.hypot(getX() - xo, getZ() - zo);
            if (speed > 0.18) return state.setAndContinue(loop("run"));
            if (speed > 0.09) return state.setAndContinue(loop("walk"));
            if (speed > 0.01) return state.setAndContinue(loop("slow_walk"));
            Player p = level().getNearestPlayer(this, 80);
            return state.setAndContinue(loop(p != null ? "watch" : "idle"));
        }));
        AnimationController<WatcherEntity> action = new AnimationController<>(this, "action", 2,
                state -> software.bernie.geckolib.core.object.PlayState.STOP);
        for (String name : new String[]{"head_tilt", "attack", "hurt", "emerge", "shake", "look_around", "chatter"}) {
            action.triggerableAnim(name, RawAnimation.begin().thenPlay(name));
        }
        action.triggerableAnim("vanish", RawAnimation.begin().thenPlayAndHold("vanish"));
        controllers.add(action);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
