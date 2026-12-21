package com.stalkermod;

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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Set;

public class StalkerEntity extends Monster implements GeoEntity {
    private static final float TALL = 3.1F, LOW = 0.9F;
    private static final double CHASE_DISTANCE = 10, LOSE_DISTANCE = 40;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int attackCooldown, hitDelay, trapTimer = 200, placing, traps, peekTimer = 40, moveCooldown;

    public StalkerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setMaxUpStep(1.0F);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 60).add(Attributes.ATTACK_DAMAGE, 8)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.FOLLOW_RANGE, 64);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    // ---------- low passages ----------
    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.scalable(0.6F, pose == Pose.SWIMMING ? LOW : TALL);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
        return pose == Pose.SWIMMING ? 0.6F : 2.8F;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override
            protected Path createPath(Set<BlockPos> targets, int offset, boolean up, int accuracy, float range) {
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

    private boolean fits(Vec3 at) {
        return level().noCollision(this, new AABB(at.x - 0.3, at.y + 0.01, at.z - 0.3, at.x + 0.3, at.y + TALL, at.z + 0.3));
    }

    private void updatePose() {
        boolean tall = fits(position());
        Path path = getNavigation().getPath();
        if (tall && path != null && !path.isDone()) {
            Vec3 next = path.getNextEntityPos(this);
            if (position().distanceToSqr(next) < 3) tall = fits(new Vec3(next.x, Math.max(next.y, getY()), next.z));
        }
        Pose wanted = tall ? Pose.STANDING : Pose.SWIMMING;
        if (getPose() != wanted) {
            setPose(wanted);
            refreshDimensions();
        }
    }

    // ---------- behaviour ----------
    private boolean canSee(Player p, Vec3 point) {
        return level().clip(new ClipContext(p.getEyePosition(), point, ClipContext.Block.VISUAL,
                ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    private boolean isLookedAt(Player p) {
        Vec3 head = position().add(0, getBbHeight() * 0.85, 0);
        return p.getViewVector(1).dot(head.subtract(p.getEyePosition()).normalize()) > 0.9 && canSee(p, head);
    }

    // A spot around the player where the stalker is hidden from their eyes
    private void hide(Player p) {
        Vec3 fallback = null;
        for (int i = 0; i < 24; i++) {
            double a = random.nextDouble() * Math.PI * 2, d = 14 + random.nextDouble() * 10;
            int x = (int) Math.floor(p.getX() + Math.cos(a) * d), z = (int) Math.floor(p.getZ() + Math.sin(a) * d);
            if (!level().hasChunk(x >> 4, z >> 4)) continue;
            int y = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(y - p.getY()) > 8) y = (int) p.getY();
            Vec3 spot = new Vec3(x + 0.5, y, z + 0.5);
            if (!canSee(p, spot.add(0, 1.5, 0))) {
                getNavigation().moveTo(spot.x, spot.y, spot.z, 0.9);
                return;
            }
            fallback = spot;
        }
        if (fallback != null) getNavigation().moveTo(fallback.x, fallback.y, fallback.z, 0.9);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        updatePose();
        if (attackCooldown > 0) attackCooldown--;
        if (moveCooldown > 0) moveCooldown--;
        Player p = level().getNearestPlayer(this, 64);
        if (p == null || p.isCreative() || p.isSpectator()) {
            setAggressive(false);
            getNavigation().stop();
            return;
        }
        double dist = distanceTo(p);
        if (!isAggressive() && ((dist < CHASE_DISTANCE && hasLineOfSight(p)) || getLastHurtByMob() == p)) {
            setAggressive(true);
            placing = 0;
            playSound(StalkerMod.BREATH.get(), 2.0F, 1.2F);
        }
        if (isAggressive()) chase(p, dist);
        else stalk(p, dist);
        if (tickCount % 100 == 0) playSound(StalkerMod.BREATH.get(), 0.6F, 0.9F);
    }

    private void chase(Player p, double dist) {
        if (dist > LOSE_DISTANCE) {
            setAggressive(false);
            setLastHurtByMob(null);
            return;
        }
        getLookControl().setLookAt(p, 30, 30);
        if (hitDelay > 0) {
            getNavigation().stop();
            // damage lands when the cleaver comes down
            if (--hitDelay == 0 && distanceTo(p) < 2.8 && hasLineOfSight(p)) doHurtTarget(p);
            return;
        }
        if (tickCount % 8 == 0) getNavigation().moveTo(p, getPose() == Pose.SWIMMING ? 0.9 : 1.35);
        if (dist < 2.4 && attackCooldown == 0) {
            attackCooldown = 25;
            hitDelay = 6;
            triggerAnim("action", "chop");
            playSound(StalkerMod.CHOP.get(), 1.2F, 1);
        }
    }

    private void stalk(Player p, double dist) {
        if (placing > 0) {
            getNavigation().stop();
            if (--placing == 12) placeTrap();
            return;
        }
        if (isLookedAt(p)) {
            if (moveCooldown == 0) {
                moveCooldown = 60;
                hide(p);
            }
            return;
        }
        if (--trapTimer <= 0 && onGround() && getPose() == Pose.STANDING && dist < 30) {
            trapTimer = 300 + random.nextInt(300);
            if (traps < 6) {
                placing = 46;
                triggerAnim("action", "trap");
                return;
            }
        }
        if (getNavigation().isDone()) {
            getLookControl().setLookAt(p, 20, 20);
            if ((dist > 26 || !hasLineOfSight(p)) && moveCooldown == 0 && random.nextInt(60) == 0) {
                moveCooldown = 60;
                if (dist > 26) getNavigation().moveTo(p, 0.7);
                else hide(p);
            } else if (--peekTimer <= 0) {
                peekTimer = 120 + random.nextInt(100);
                triggerAnim("action", "peek");
            }
        }
    }

    private void placeTrap() {
        BlockPos pos = blockPosition();
        BlockState trap = StalkerMod.TRAP.get().defaultBlockState();
        if (ForgeEventFactory.getMobGriefingEvent(level(), this) && level().getBlockState(pos).isAir()
                && trap.canSurvive(level(), pos)) {
            level().setBlock(pos, trap, 3);
            traps++;
            playSound(StalkerMod.SNAP.get(), 0.5F, 1.4F);
        }
        moveCooldown = 0;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive()) triggerAnim("action", "hurt");
        return hit;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(StalkerMod.STEP.get(), isAggressive() ? 1.0F : 0.25F, 1);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return StalkerMod.BREATH.get();
    }

    // ---------- animations ----------
    private static RawAnimation loop(String name) {
        return RawAnimation.begin().thenLoop(name);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 6, state -> {
            if (getPose() == Pose.SWIMMING) return state.setAndContinue(loop("crawl"));
            boolean moving = Math.hypot(getX() - xo, getZ() - zo) > 0.01;
            if (isAggressive()) return state.setAndContinue(loop("run"));
            if (!moving) return state.setAndContinue(loop("idle"));
            return state.setAndContinue(loop(Math.hypot(getX() - xo, getZ() - zo) > 0.14 ? "walk" : "sneak"));
        }));
        AnimationController<StalkerEntity> action = new AnimationController<>(this, "action", 3, state -> PlayState.STOP);
        for (String name : new String[]{"peek", "trap", "chop", "hurt"}) {
            action.triggerableAnim(name, RawAnimation.begin().thenPlay(name));
        }
        controllers.add(action);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
