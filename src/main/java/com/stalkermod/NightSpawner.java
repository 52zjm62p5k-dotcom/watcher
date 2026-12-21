package com.stalkermod;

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
        if (level.getGameTime() % 1200 != 0 || !level.isNight() || level.random.nextInt(5) != 0) return;
        if (level.players().isEmpty() || !level.getEntities(StalkerMod.STALKER.get(), s -> true).isEmpty()) return;
        ServerPlayer p = level.players().get(level.random.nextInt(level.players().size()));
        if (p.isCreative() || p.isSpectator()) return;
        for (int i = 0; i < 12; i++) {
            double a = level.random.nextDouble() * Math.PI * 2;
            int x = (int) Math.floor(p.getX() + Math.cos(a) * 30);
            int z = (int) Math.floor(p.getZ() + Math.sin(a) * 30);
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (!level.getFluidState(pos.below()).isEmpty()) continue;
            if (!level.noCollision(StalkerMod.STALKER.get().getAABB(x + 0.5, pos.getY(), z + 0.5))) continue;
            StalkerMod.STALKER.get().spawn(level, pos, MobSpawnType.EVENT);
            return;
        }
    }
}
