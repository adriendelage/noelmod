package fr.mr1dridri.noel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

/** Tempête de neige : flocons en rafales, vent, neige qui s'accumule (retirable), XP pour les courageux restés dehors. */
public final class Tempete {
    private Tempete() {}

    private static boolean active;
    private static long fin;
    private static final Set<Long> posees = new HashSet<>();

    public static boolean active() {
        return active;
    }

    public static Path journal() {
        return NoelMod.server.getWorldPath(LevelResource.ROOT).resolve("noelmod_neige_tempete.txt");
    }

    public static void tick(MinecraftServer s) {
        long t = NoelMod.tick();
        if (!active) {
            if (NoelMod.config.tempete && NoelMod.saisonActive() && t % 6000 == 3000
                    && !s.getPlayerList().getPlayers().isEmpty() && s.overworld().getRandom().nextDouble() < NoelMod.config.tempeteChance) {
                demarrer(s, NoelMod.config.tempeteDureeMinutes);
            }
            return;
        }
        if (t >= fin) {
            arreter(s);
            return;
        }
        RandomSource rnd = s.overworld().getRandom();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            ServerLevel lvl = p.level();
            if (lvl.dimension() != Level.OVERWORLD || !dehors(lvl, p)) continue;
            if (t % 2 == 0) {
                lvl.sendParticles(p, ParticleTypes.SNOWFLAKE, true, false, p.getX(), p.getY() + 4, p.getZ(), 45, 10, 4, 10, 0.25);
                lvl.sendParticles(p, ParticleTypes.WHITE_ASH, true, false, p.getX(), p.getY() + 2, p.getZ(), 30, 8, 3, 8, 0.1);
            }
            if (t % 60 == 0) Fx.sonJoueur(p, SoundEvents.ELYTRA_FLYING, 0.25f, 0.5f);
            if (t % 10 == 0) accumuler(lvl, p.blockPosition(), rnd);
            if (t % 600 == 0) {
                p.giveExperiencePoints(3);
                Fx.actionBar(p, "§b❄ Courage dans la tempête : §e+3 XP");
            }
        }
    }

    private static boolean dehors(ServerLevel lvl, ServerPlayer p) {
        return lvl.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getBlockX(), p.getBlockZ()) <= p.getY() + 1;
    }

    private static void accumuler(ServerLevel lvl, BlockPos centre, RandomSource rnd) {
        for (int i = 0; i < 5; i++) {
            int x = centre.getX() + rnd.nextInt(33) - 16, z = centre.getZ() + rnd.nextInt(33) - 16;
            if (lvl.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) continue;
            int y = lvl.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            BlockPos p = new BlockPos(x, y, z);
            BlockState st = lvl.getBlockState(p);
            BlockState dessous = lvl.getBlockState(p.below());
            if (dessous.is(Blocks.SNOW) && posees.contains(p.below().asLong())) {
                int couches = dessous.getValue(SnowLayerBlock.LAYERS);
                if (couches < 3) lvl.setBlock(p.below(), dessous.setValue(SnowLayerBlock.LAYERS, couches + 1), 2);
                continue;
            }
            BlockState neige = Blocks.SNOW.defaultBlockState();
            if (st.isAir() && neige.canSurvive(lvl, p) && Outils.poser(lvl, journal(), p, neige)) posees.add(p.asLong());
        }
    }

    public static void demarrer(MinecraftServer s, int minutes) {
        active = true;
        fin = NoelMod.tick() + minutes * 1200L;
        Fx.broadcast(s, "§b§l🌨 Une tempête de neige se lève ! §r§7(" + minutes + " min) Restez dehors pour gagner de l'XP... si vous l'osez !");
        for (ServerPlayer p : s.getPlayerList().getPlayers()) Fx.sonJoueur(p, SoundEvents.ELYTRA_FLYING, 0.6f, 0.4f);
    }

    public static void arreter(MinecraftServer s) {
        if (!active) return;
        active = false;
        Fx.broadcast(s, "§b🌤 La tempête se calme... §7(la neige tombée peut être retirée avec /noel neige retirer)");
    }

    public static int retirerNeige(ServerLevel lvl) {
        posees.clear();
        return Outils.retirerJournal(lvl, journal());
    }
}
