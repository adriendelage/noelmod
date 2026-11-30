package fr.mr1dridri.noel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

/** Petites fonctions partagées : emplacements au sol, journal de blocs posés, joueur le plus proche. */
public final class Outils {
    private Outils() {}

    /** Position au sol (au-dessus d'un bloc solide hors liquide) à une distance aléatoire [min, max] d'un centre, chunk déjà chargé. */
    public static BlockPos solAutour(ServerLevel level, BlockPos centre, int min, int max, RandomSource rnd) {
        for (int essai = 0; essai < 20; essai++) {
            double a = rnd.nextDouble() * Math.PI * 2;
            double d = min + rnd.nextDouble() * (max - min);
            int x = centre.getX() + (int) Math.round(Math.cos(a) * d);
            int z = centre.getZ() + (int) Math.round(Math.sin(a) * d);
            if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos p = new BlockPos(x, y, z);
            BlockState sol = level.getBlockState(p.below());
            if (sol.isAir() || !sol.getFluidState().isEmpty() || sol.canBeReplaced()) continue;
            if (!level.getBlockState(p).getFluidState().isEmpty()) continue;
            if (Math.abs(y - centre.getY()) > 12) continue;
            return p;
        }
        return null;
    }

    public static ServerPlayer plusProche(ServerLevel level, Entity e, double rayon, boolean ignorerCreatif) {
        ServerPlayer best = null;
        double d2 = rayon * rayon;
        for (ServerPlayer p : level.players()) {
            if (ignorerCreatif && (p.isCreative() || p.isSpectator())) continue;
            double d = p.distanceToSqr(e);
            if (d < d2) {
                d2 = d;
                best = p;
            }
        }
        return best;
    }

    public static void viderObjectifs(Mob m, boolean goals, boolean cibles) {
        var acc = (fr.mr1dridri.noel.mixin.MobAccessor) m;
        if (goals) acc.noelmod$getGoalSelector().removeAllGoals(g -> true);
        if (cibles) acc.noelmod$getTargetSelector().removeAllGoals(g -> true);
    }

    public static String direction(int dx, int dz) {
        double a = Math.toDegrees(Math.atan2(dx, -dz)); // 0 = nord
        if (a < 0) a += 360;
        String[] noms = {"Nord", "Nord-Est", "Est", "Sud-Est", "Sud", "Sud-Ouest", "Ouest", "Nord-Ouest"};
        return noms[(int) Math.round(a / 45.0) % 8];
    }

    // ------------------------------------------------------------------ journal de blocs

    public static void journaliser(Path fichier, BlockPos p, Block b) {
        try {
            Files.createDirectories(fichier.getParent());
            Files.writeString(fichier, p.getX() + " " + p.getY() + " " + p.getZ() + " " + BuiltInRegistries.BLOCK.getKey(b) + "\n",
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            NoelMod.LOGGER.error("[NoelMod] journal {} non écrit", fichier, e);
        }
    }

    /** Pose un bloc dans l'air et le note dans le journal. */
    public static boolean poser(ServerLevel level, Path journal, BlockPos p, BlockState st) {
        BlockState actuel = level.getBlockState(p);
        if (!actuel.isAir() && !(actuel.canBeReplaced() && actuel.getFluidState().isEmpty())) return false;
        level.setBlock(p, st, Block.UPDATE_CLIENTS);
        journaliser(journal, p, st.getBlock());
        return true;
    }

    /** Retire les blocs listés dans le journal s'ils sont toujours là, puis supprime le journal. */
    public static int retirerJournal(ServerLevel level, Path fichier) {
        if (!Files.exists(fichier)) return 0;
        int n = 0;
        try {
            List<String> lignes = new java.util.ArrayList<>(Files.readAllLines(fichier, StandardCharsets.UTF_8));
            java.util.Collections.reverse(lignes);
            for (String l : lignes) {
                String[] t = l.trim().split(" ");
                if (t.length != 4) continue;
                BlockPos p = new BlockPos(Integer.parseInt(t[0]), Integer.parseInt(t[1]), Integer.parseInt(t[2]));
                Block b = BuiltInRegistries.BLOCK.getValue(Identifier.parse(t[3]));
                if (level.getBlockState(p).is(b)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
                    n++;
                }
            }
            Files.delete(fichier);
        } catch (IOException e) {
            NoelMod.LOGGER.error("[NoelMod] retrait du journal {} impossible", fichier, e);
        }
        return n;
    }

    public static Direction horizontal(RandomSource rnd) {
        return Direction.Plane.HORIZONTAL.getRandomDirection(rnd);
    }
}
