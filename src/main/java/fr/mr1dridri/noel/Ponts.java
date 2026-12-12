package fr.mr1dridri.noel;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Pont japonais en arc (taiko-bashi) : 21 blocs de long, 5 de large.
 * Passerelle en sapin qui monte par demi-blocs (aucun saut), bordures et garde-corps vermillon,
 * piliers sous l'arc, un torii à chaque extrémité. Retirable : les blocs d'origine sont restaurés.
 */
public final class Ponts {
    private Ponts() {}

    static final class Pont {
        int id;
        int[] origine;
        String avant;
    }

    private static final int LONG = 21;
    private static final int HAUT = 4; // hauteur du sommet de l'arc (en blocs)
    private static List<Pont> ponts;
    private static final Gson GSON = new Gson();

    private static Path fichier(MinecraftServer s) { return s.getWorldPath(LevelResource.ROOT).resolve("noelmod_ponts.json"); }

    private static Path journal(MinecraftServer s, int id) { return s.getWorldPath(LevelResource.ROOT).resolve("noelmod_pont_" + id + ".txt"); }

    private static void charger(MinecraftServer s) {
        if (ponts != null) return;
        ponts = new ArrayList<>();
        try {
            if (Files.exists(fichier(s))) {
                List<Pont> l = GSON.fromJson(Files.readString(fichier(s), StandardCharsets.UTF_8), new TypeToken<List<Pont>>() {}.getType());
                if (l != null) ponts.addAll(l);
            }
        } catch (Exception e) {
            NoelMod.LOGGER.error("[NoelMod] ponts illisibles", e);
        }
    }

    private static void sauver(MinecraftServer s) {
        try { Files.writeString(fichier(s), GSON.toJson(ponts), StandardCharsets.UTF_8); }
        catch (Exception e) { NoelMod.LOGGER.error("[NoelMod] ponts non sauvés", e); }
    }

    public static void aLArret(MinecraftServer s) { ponts = null; }

    /** Hauteur de la passerelle en demi-blocs à la position z (0 aux extrémités, 2×HAUT au milieu). */
    private static int demi(int z) {
        return (int) Math.round(2 * HAUT * Math.sin(Math.PI * z / (LONG - 1)));
    }

    public static String construire(ServerLevel level, BlockPos pied, Direction av) {
        MinecraftServer s = level.getServer();
        charger(s);
        BlockPos depart = pied.relative(av, 2);
        level.getChunkAt(depart);
        int base = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, depart.getX(), depart.getZ()) - 1;
        Direction dr = av.getClockWise();
        BlockPos o = depart.atY(base);
        for (Pont p : ponts)
            if (Math.hypot(p.origine[0] - o.getX(), p.origine[2] - o.getZ()) < 8) return "Un pont existe déjà ici.";

        Map<Long, BlockState> plan = new LinkedHashMap<>();
        java.util.function.BiConsumer<int[], BlockState> set = (c, st) ->
                plan.put(o.relative(dr, c[0]).relative(av, c[2]).atY(base + c[1]).asLong(), st);

        BlockState planche = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState dalle = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState rouge = Blocks.CONCRETE.red().defaultBlockState();
        BlockState bordure = Blocks.MANGROVE_PLANKS.defaultBlockState();
        BlockState rambarde = Blocks.MANGROVE_FENCE.defaultBlockState();
        BlockState pilier = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        for (int z = 0; z < LONG; z++) {
            int h = demi(z);
            int plein = h / 2;              // nombre de blocs pleins au-dessus du sol
            boolean demiBloc = h % 2 == 1;
            int sol = plein + (demiBloc ? 1 : 0); // y du bloc le plus haut de la passerelle
            // dégagement au-dessus
            for (int x = -2; x <= 2; x++)
                for (int y = sol + 1; y <= sol + 6; y++) set.accept(new int[]{x, y, z}, air);
            // passerelle (3 de large)
            for (int x = -1; x <= 1; x++) {
                if (plein >= 1 || !demiBloc) set.accept(new int[]{x, plein, z}, planche);
                if (demiBloc) set.accept(new int[]{x, plein + 1, z}, dalle);
                if (plein >= 1) set.accept(new int[]{x, plein - 1, z}, rouge); // sous-face de l'arc
            }
            // bordures vermillon + garde-corps
            for (int x : new int[]{-2, 2}) {
                for (int y = Math.max(0, plein - 1); y <= sol; y++) set.accept(new int[]{x, y, z}, y == sol ? bordure : rouge);
                boolean poteau = z % 5 == 0;
                set.accept(new int[]{x, sol + 1, z}, poteau ? rouge : rambarde);
                if (poteau && z != 0 && z != LONG - 1) set.accept(new int[]{x, sol + 2, z}, Blocks.LANTERN.defaultBlockState());
            }
        }
        // piliers sous l'arc, jusqu'au sol ou à l'eau (max 16 blocs)
        for (int z : new int[]{5, 10, 15}) {
            int sol = demi(z) / 2 + (demi(z) % 2);
            for (int x : new int[]{-2, 2}) {
                for (int y = Math.max(0, demi(z) / 2 - 2); y >= -16; y--) {
                    BlockPos q = o.relative(dr, x).relative(av, z).atY(base + y);
                    BlockState ici = level.getBlockState(q);
                    if (y < 0 && !ici.isAir() && ici.getFluidState().isEmpty() && !ici.canBeReplaced()) break;
                    if (!plan.containsKey(q.asLong())) set.accept(new int[]{x, y, z}, pilier);
                }
            }
        }
        // torii aux deux extrémités (5 de large)
        for (int z : new int[]{0, LONG - 1}) {
            for (int x : new int[]{-2, 2}) for (int y = 1; y <= 4; y++) set.accept(new int[]{x, y, z}, rouge);
            for (int x = -2; x <= 2; x++) {
                set.accept(new int[]{x, 4, z}, rouge);
                set.accept(new int[]{x, 5, z}, x == -2 || x == 2
                        ? Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, x < 0 ? dr : dr.getOpposite()).setValue(StairBlock.HALF, Half.TOP)
                        : Blocks.BLACKSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
            }
            for (int x = -1; x <= 1; x++) for (int y = 1; y <= 3; y++) set.accept(new int[]{x, y, z}, air);
            set.accept(new int[]{0, 3, z}, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            set.accept(new int[]{0, 4, z}, Blocks.GOLD_BLOCK.defaultBlockState()); // plaque du torii
        }

        // pose avec journal des blocs d'origine (restaurés au retrait)
        int id = ponts.stream().mapToInt(p -> p.id).max().orElse(0) + 1;
        List<String> jrn = new ArrayList<>();
        for (var e : plan.entrySet()) {
            BlockPos q = BlockPos.of(e.getKey());
            BlockState avant = level.getBlockState(q);
            if (avant == e.getValue()) continue;
            if (level.getBlockEntity(q) != null) continue; // on ne touche pas aux coffres & co
            jrn.add(q.getX() + " " + q.getY() + " " + q.getZ() + " " + Block.getId(avant));
            level.setBlock(q, e.getValue(), Block.UPDATE_CLIENTS);
        }
        try { Files.write(journal(s, id), jrn, StandardCharsets.UTF_8); }
        catch (Exception ex) { NoelMod.LOGGER.error("[NoelMod] journal du pont non écrit", ex); }

        Pont p = new Pont();
        p.id = id;
        p.origine = new int[]{o.getX(), o.getY(), o.getZ()};
        p.avant = av.getName();
        ponts.add(p);
        sauver(s);
        return null;
    }

    public static String retirer(ServerLevel level, BlockPos pres) {
        MinecraftServer s = level.getServer();
        charger(s);
        Pont cible = null;
        double best = 40;
        for (Pont p : ponts) {
            Direction av = Direction.byName(p.avant);
            // distance au milieu du pont
            BlockPos mil = new BlockPos(p.origine[0], p.origine[1], p.origine[2]).relative(av == null ? Direction.NORTH : av, LONG / 2);
            double d = Math.hypot(mil.getX() - pres.getX(), mil.getZ() - pres.getZ());
            if (d < best) { best = d; cible = p; }
        }
        if (cible == null) return "Aucun pont à moins de 40 blocs.";
        try {
            List<String> l = new ArrayList<>(Files.readAllLines(journal(s, cible.id), StandardCharsets.UTF_8));
            Collections.reverse(l);
            for (String li : l) {
                String[] t = li.split(" ");
                level.setBlock(new BlockPos(Integer.parseInt(t[0]), Integer.parseInt(t[1]), Integer.parseInt(t[2])),
                        Block.stateById(Integer.parseInt(t[3])), Block.UPDATE_CLIENTS);
            }
            Files.deleteIfExists(journal(s, cible.id));
        } catch (Exception e) {
            return "Journal du pont introuvable.";
        }
        ponts.remove(cible);
        sauver(s);
        return null;
    }

    public static List<String> liste(MinecraftServer s) {
        charger(s);
        List<String> r = new ArrayList<>();
        for (Pont p : ponts) r.add("#" + p.id + " : " + p.origine[0] + " " + p.origine[1] + " " + p.origine[2]);
        return r;
    }
}
