package com.watchermod;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class NightSpawner {
    @SubscribeEvent
    public void onTick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel level)) return;
        if (level.dimension() != Level.OVERWORLD || level.getDifficulty() == Difficulty.PEACEFUL) return;
        if (level.getGameTime() % WatcherMod.SPAWN_INTERVAL.get() != 0 || !level.isNight()) return;
        if (!level.getEntities(WatcherMod.WATCHER.get(), w -> true).isEmpty()) return;
        if (level.players().isEmpty() || level.random.nextDouble() > WatcherMod.SPAWN_CHANCE.get()) return;

        ServerPlayer p = level.players().get(level.random.nextInt(level.players().size()));
        if (p.isCreative() || p.isSpectator()) return;
        for (int i = 0; i < 10; i++) {
            double angle = Math.toRadians(p.getYRot() + 180 + level.random.nextInt(121) - 60);
            double dist = 24 + level.random.nextInt(16);
            int x = (int) Math.floor(p.getX() - Math.sin(angle) * dist);
            int z = (int) Math.floor(p.getZ() + Math.cos(angle) * dist);
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (!level.getFluidState(pos.below()).isEmpty()) continue;
            if (!level.noCollision(WatcherMod.WATCHER.get().getAABB(x + 0.5, pos.getY(), z + 0.5))) continue;
            WatcherMod.WATCHER.get().spawn(level, pos, MobSpawnType.EVENT);
            return;
        }
    }
}
