package fr.mr1dridri.noel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Énorme palais de glace généré par le code : enceinte crénelée de 61×61, 4 tours d'angle à flèche,
 * porte monumentale flanquée de 2 tours, donjon avec salle du trône et lustres, grande tour centrale
 * de ~50 blocs, fontaine gelée, pics de glace et allée de glace bleue.
 * Matériaux qui ne fondent pas (glace compactée, glace bleue, neige) ; construction progressive
 * et journalisée (retirable avec /noel palais retirer).
 */
public final class Palais {
    private Palais() {}

    private static final int R = 30; // demi-côté de l'enceinte

    private static final BlockState GLACE = Blocks.PACKED_ICE.defaultBlockState();
    private static final BlockState BLEUE = Blocks.BLUE_ICE.defaultBlockState();
    private static final BlockState NEIGE = Blocks.SNOW_BLOCK.defaultBlockState();
    private static final BlockState LUMIERE = Blocks.SEA_LANTERN.defaultBlockState();
    private static final BlockState VITRE = Blocks.STAINED_GLASS.lightBlue().defaultBlockState();
    private static final BlockState VITRE_B = Blocks.STAINED_GLASS.white().defaultBlockState();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    // ------------------------------------------------------------------ chantier en cours
    private static ServerLevel niveau;
    private static List<Map.Entry<Long, BlockState>> aPoser;
    private static int index;
    private static int[] boite; // minX, minY, minZ, maxX, maxY, maxZ (dégagement)
    private static long curseurDegagement;
    private static final List<String> journal = new ArrayList<>();
    private static int dernierPourcent;
    private static List<String> aRetirer;
    private static double[] decoEtoile, decoTexte;
    private static int indexRetrait;

    public static boolean enCours() {
        return aPoser != null || aRetirer != null;
    }

    private static Path fichier(MinecraftServer s) {
        return s.getWorldPath(LevelResource.ROOT).resolve("noelmod_palais.txt");
    }

    // ------------------------------------------------------------------ plan

    private static final class Plan {
        final Map<Long, BlockState> blocs = new LinkedHashMap<>();
        final BlockPos centre;
        final Direction avant, droite;
        final int base;

        Plan(BlockPos centre, Direction avant, int base) {
            this.centre = centre;
            this.avant = avant;
            this.droite = avant.getClockWise();
            this.base = base;
        }

        BlockPos w(int x, int y, int z) {
            return centre.relative(droite, x).relative(avant, z).atY(base + y);
        }

        void set(int x, int y, int z, BlockState st) {
            blocs.put(w(x, y, z).asLong(), st);
        }

        /** Tour ronde creuse avec bandeaux, fenêtres, toit conique et flèche lumineuse. */
        void tour(int cx, int cz, int r, int y0, int h, int toit) {
            for (int y = y0; y < y0 + h; y++) {
                for (int dx = -r - 1; dx <= r + 1; dx++) {
                    for (int dz = -r - 1; dz <= r + 1; dz++) {
                        double d = Math.sqrt(dx * dx + dz * dz);
                        if (d > r + 0.5) continue;
                        if (d <= r - 0.5) { set(cx + dx, y, cz + dz, AIR); continue; }
                        boolean fenetre = (y - y0) % 6 == 4 && (Math.abs(dx) <= 1 || Math.abs(dz) <= 1) && y - y0 > 3;
                        boolean bandeau = (y - y0) % 6 == 0;
                        set(cx + dx, y, cz + dz, fenetre ? VITRE : bandeau ? BLEUE : GLACE);
                    }
                }
            }
            // créneaux au sommet
            int yt = y0 + h;
            for (int dx = -r - 1; dx <= r + 1; dx++)
                for (int dz = -r - 1; dz <= r + 1; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > r + 0.5 && d <= r + 1.5) set(cx + dx, yt - 1, cz + dz, BLEUE);
                    if (d > r + 0.5 && d <= r + 1.5 && ((dx + dz) & 1) == 0) set(cx + dx, yt, cz + dz, BLEUE);
                }
            // toit conique
            for (int k = 0; k < toit; k++) {
                double rc = (r + 0.5) * (1.0 - (double) k / toit);
                for (int dx = -r - 1; dx <= r + 1; dx++)
                    for (int dz = -r - 1; dz <= r + 1; dz++) {
                        double d = Math.sqrt(dx * dx + dz * dz);
                        if (d <= rc + 0.5 && d > rc - 1.2) set(cx + dx, yt + 1 + k, cz + dz, ((k / 2) & 1) == 0 ? BLEUE : VITRE);
                    }
            }
            set(cx, yt + 1 + toit, cz, LUMIERE);
            set(cx, yt + 2 + toit, cz, Blocks.END_ROD.defaultBlockState());
        }

        void pic(int x, int z, int h) {
            for (int y = 0; y < h; y++) set(x, y, z, y > h - 3 ? BLEUE : GLACE);
            for (int y = 0; y < h / 2; y++) {
                set(x + 1, y, z, GLACE); set(x - 1, y, z, GLACE); set(x, y, z + 1, GLACE); set(x, y, z - 1, GLACE);
            }
            for (int y = 0; y < h / 4; y++) {
                set(x + 1, y, z + 1, GLACE); set(x - 1, y, z - 1, GLACE); set(x + 1, y, z - 1, GLACE); set(x - 1, y, z + 1, GLACE);
            }
        }
    }

    private static Plan concevoir(ServerLevel level, BlockPos centre, Direction avant) {
        int base = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, centre.getX(), centre.getZ());
        Plan p = new Plan(centre, avant, base);

        // Plateforme de neige + fondations en glace jusqu'au sol
        for (int x = -R - 2; x <= R + 2; x++)
            for (int z = -R - 2; z <= R + 2; z++) {
                p.set(x, -1, z, NEIGE);
                for (int y = -2; y >= -14; y--) {
                    BlockPos w = p.w(x, y, z);
                    BlockState st = level.getBlockState(w);
                    if (!st.isAir() && !st.canBeReplaced() && st.getFluidState().isEmpty()) break;
                    p.set(x, y, z, GLACE);
                }
            }

        // Enceinte : murs épais de 2, hauts de 10, créneaux, pilastres de glace bleue, lumières
        for (int x = -R; x <= R; x++)
            for (int z = -R; z <= R; z++) {
                int dBord = Math.min(R - Math.abs(x), R - Math.abs(z));
                if (dBord > 1) continue;
                boolean porte = z <= -R + 1 && Math.abs(x) <= 2;
                boolean pilastre = (Math.abs(x) % 6 == 0 && Math.abs(z) >= R - 1) || (Math.abs(z) % 6 == 0 && Math.abs(x) >= R - 1);
                for (int y = 0; y <= 9; y++) {
                    if (porte && y <= 6 && !(y == 6 && Math.abs(x) == 2)) continue;
                    BlockState st = pilastre ? BLEUE : GLACE;
                    if (dBord == 0 && y == 6 && (Math.abs(x) + Math.abs(z)) % 8 == 4) st = LUMIERE;
                    if (dBord == 0 && y == 3 && (Math.abs(x) + Math.abs(z)) % 8 == 0 && !pilastre) st = VITRE_B;
                    p.set(x, y, z, st);
                }
                if (dBord == 0 && ((x + z) & 1) == 0) p.set(x, 10, z, BLEUE);
            }

        // 4 tours d'angle et 2 tours de la porte
        for (int sx : new int[]{-1, 1})
            for (int sz : new int[]{-1, 1}) p.tour(sx * R, sz * R, 5, 0, 24, 12);
        p.tour(-6, -R, 3, 0, 16, 8);
        p.tour(6, -R, 3, 0, 16, 8);

        // Donjon (25 × 19, haut de 16)
        int a = 12, b = 9, kz = 4; // demi-largeur, demi-profondeur, décalage vers l'arrière
        for (int x = -a; x <= a; x++)
            for (int z = kz - b; z <= kz + b; z++) {
                boolean bord = Math.abs(x) == a || Math.abs(z - kz) == b;
                boolean coin = Math.abs(x) == a && Math.abs(z - kz) == b;
                for (int y = 0; y <= 15; y++) {
                    if (!bord) { p.set(x, y, z, AIR); continue; }
                    boolean entree = z == kz - b && Math.abs(x) <= 1 && y <= 4;
                    if (entree) { p.set(x, y, z, AIR); continue; }
                    boolean fenetre = !coin && ((y >= 3 && y <= 5) || (y >= 9 && y <= 11)) && ((Math.abs(x) % 4 == 2 && Math.abs(z - kz) == b) || ((z - kz) % 4 == 2 && Math.abs(x) == a));
                    p.set(x, y, z, coin || y == 0 || y == 7 || y == 15 ? BLEUE : fenetre ? VITRE : GLACE);
                }
                p.set(x, 16, z, GLACE); // toit
                if (bord && ((x + z) & 1) == 0) p.set(x, 17, z, BLEUE);
                if (!bord) p.set(x, 0, z, Blocks.CARPET.lightBlue().defaultBlockState()); // tapis de la salle du trône
            }
        // Arche d'entrée du donjon
        for (int x = -2; x <= 2; x++) p.set(x, 5, kz - b - 1, BLEUE);
        p.set(-2, 4, kz - b - 1, BLEUE); p.set(2, 4, kz - b - 1, BLEUE);
        // Colonnes, lustres et trône
        for (int z = kz - b + 3; z <= kz + b - 3; z += 4)
            for (int x : new int[]{-7, 7})
                for (int y = 0; y <= 15; y++) p.set(x, y, z, BLEUE);
        for (int[] l : new int[][]{{-4, kz - 4}, {4, kz - 4}, {-4, kz + 3}, {4, kz + 3}, {0, kz}}) {
            for (int y = 12; y <= 15; y++) p.set(l[0], y, l[1], Blocks.IRON_CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y));
            p.set(l[0], 11, l[1], LUMIERE);
        }
        for (int x = -2; x <= 2; x++)
            for (int z = kz + b - 3; z <= kz + b - 1; z++) p.set(x, 0, z, BLEUE); // estrade
        p.set(0, 1, kz + b - 2, Blocks.QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, avant)); // trône
        for (int y = 1; y <= 4; y++) p.set(0, y, kz + b - 1, BLEUE);
        p.set(-1, 1, kz + b - 2, BLEUE); p.set(1, 1, kz + b - 2, BLEUE);
        p.set(0, 5, kz + b - 1, LUMIERE);

        // Grande tour centrale sur le donjon
        p.tour(0, kz, 5, 17, 18, 14);

        // Allée de glace bleue (on y glisse !) bordée de lumières, fontaine gelée, pics de glace
        for (int z = -R; z <= kz - b - 1; z++) {
            for (int x = -1; x <= 1; x++) p.set(x, -1, z, BLEUE);
            if (z % 4 == 0) { p.set(-2, -1, z, LUMIERE); p.set(2, -1, z, LUMIERE); }
        }
        int fz = -18;
        for (int dx = -4; dx <= 4; dx++)
            for (int dz = -4; dz <= 4; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d <= 3.5 && d > 2.5) p.set(dx + 6, 0, fz + dz, GLACE);
                if (d <= 2.5) p.set(dx + 6, -1, fz + dz, BLEUE);
                if (d <= 3.5 && d > 2.5) p.set(dx - 6, 0, fz + dz, GLACE);
                if (d <= 2.5) p.set(dx - 6, -1, fz + dz, BLEUE);
            }
        for (int fx : new int[]{-6, 6}) {
            for (int y = 0; y <= 3; y++) p.set(fx, y, fz, GLACE);
            p.set(fx, 4, fz, LUMIERE);
            p.set(fx, 5, fz, Blocks.END_ROD.defaultBlockState());
        }
        int[][] pics = {{-20, -20, 9}, {20, -20, 8}, {-22, 0, 11}, {22, 2, 10}, {-18, 20, 8}, {18, 22, 9}, {-12, -8, 6}, {13, -9, 7}};
        for (int[] pc : pics) p.pic(pc[0], pc[1], pc[2]);
        return p;
    }

    // ------------------------------------------------------------------ construction progressive

    /** Lance la construction du palais devant une position, la porte tournée vers elle. */
    public static String construire(ServerLevel level, BlockPos pied, Direction d) {
        if (enCours()) return "Un chantier est déjà en cours.";
        if (Files.exists(fichier(level.getServer()))) return "Un palais existe déjà (/noel palais retirer d'abord).";
        BlockPos centre = pied.relative(d, R + 12);
        Plan p = concevoir(level, centre, d);
        BlockPos sommet = p.w(0, 17 + 18 + 14 + 4, 4), porte = p.w(0, 12, -R - 2);
        decoEtoile = new double[]{sommet.getX() + 0.5, sommet.getY() + 1.5, sommet.getZ() + 0.5};
        decoTexte = new double[]{porte.getX() + 0.5, porte.getY(), porte.getZ() + 0.5};
        aPoser = new ArrayList<>(p.blocs.entrySet());
        aPoser.sort(Comparator.comparingInt(e -> BlockPos.getY(e.getKey()))); // de bas en haut
        index = 0;
        niveau = level;
        journal.clear();
        dernierPourcent = -1;
        // boîte à dégager (arbres, relief) : toute l'emprise, du sol jusqu'à 60 blocs
        BlockPos c1 = p.w(-R - 2, 0, -R - 2), c2 = p.w(R + 2, 60, R + 2);
        boite = new int[]{Math.min(c1.getX(), c2.getX()), p.base, Math.min(c1.getZ(), c2.getZ()),
                Math.max(c1.getX(), c2.getX()), p.base + 60, Math.max(c1.getZ(), c2.getZ())};
        curseurDegagement = 0;
        Fx.broadcast(level.getServer(), "§b§l❄ Le palais de glace sort de terre ! §r§7(" + centre.getX() + " " + p.base + " " + centre.getZ()
                + ") Construction de " + aPoser.size() + " blocs...");
        return null;
    }

    public static void tick(MinecraftServer s) {
        if (aRetirer != null) {
            for (int n = 0; n < 1500 && indexRetrait < aRetirer.size(); n++, indexRetrait++) {
                String[] t = aRetirer.get(indexRetrait).split(" ");
                BlockPos pos = new BlockPos(Integer.parseInt(t[0]), Integer.parseInt(t[1]), Integer.parseInt(t[2]));
                Block b = BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse(t[3]));
                if (niveau.getBlockState(pos).is(b)) niveau.setBlock(pos, AIR, Block.UPDATE_CLIENTS);
            }
            if (indexRetrait >= aRetirer.size()) {
                aRetirer = null;
                try { Files.deleteIfExists(fichier(s)); } catch (Exception ignored) {}
                Fx.broadcast(s, "§b❄ Le palais de glace a fondu... §7(retrait terminé)");
            }
            return;
        }
        if (aPoser == null) return;

        // 1) Dégagement du terrain (arbres, collines) dans toute l'emprise
        if (boite != null) {
            int lx = boite[3] - boite[0] + 1, lz = boite[5] - boite[2] + 1, ly = boite[4] - boite[1] + 1;
            long total = (long) lx * lz * ly;
            int modifs = 0;
            for (int n = 0; n < 40000 && curseurDegagement < total && modifs < 1500; n++, curseurDegagement++) {
                long i = curseurDegagement;
                int y = boite[4] - (int) (i / ((long) lx * lz)); // de haut en bas (évite les blocs qui tombent)
                int r = (int) (i % ((long) lx * lz));
                BlockPos pos = new BlockPos(boite[0] + r % lx, y, boite[2] + r / lx);
                if (!niveau.getBlockState(pos).isAir()) {
                    niveau.setBlock(pos, AIR, Block.UPDATE_CLIENTS);
                    modifs++;
                }
            }
            if (curseurDegagement >= total) boite = null;
            return;
        }

        // 2) Pose des blocs
        for (int n = 0; n < 1200 && index < aPoser.size(); n++, index++) {
            var e = aPoser.get(index);
            BlockPos pos = BlockPos.of(e.getKey());
            BlockState st = e.getValue();
            niveau.setBlock(pos, st, Block.UPDATE_CLIENTS);
            if (!st.isAir()) journal.add(pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + BuiltInRegistries.BLOCK.getKey(st.getBlock()));
        }
        int pourcent = index * 100 / aPoser.size();
        if (pourcent / 25 != dernierPourcent / 25 && pourcent < 100) {
            dernierPourcent = pourcent;
            Fx.broadcast(s, "§b❄ Palais de glace : §e" + pourcent + " %");
        }
        if (index >= aPoser.size()) {
            ecrireJournal(s);
            aPoser = null;
            Fx.broadcast(s, "§b§l❄ Le palais de glace est terminé ! §r§7(" + journal.size() + " blocs) Allez le visiter !");
            if (decoEtoile != null) {
                Deco.etoile(s, decoEtoile[0], decoEtoile[1], decoEtoile[2], 3f, "noelmod_deco_palais");
                Deco.texte(s, decoTexte[0], decoTexte[1], decoTexte[2],
                        "[{text:\"❄ Palais des Glaces ❄\",color:\"aqua\",bold:true},{text:\"\\nDemeure de la Reine des Neiges\",color:\"white\",bold:false}]",
                        3f, "noelmod_deco_palais");
            }
            journal.clear();
        }
    }

    private static void ecrireJournal(MinecraftServer s) {
        try {
            Files.write(fichier(s), journal, StandardCharsets.UTF_8);
        } catch (Exception e) {
            NoelMod.LOGGER.error("[NoelMod] journal du palais non écrit", e);
        }
    }

    /** Arrêt du serveur pendant la construction : on garde ce qui est déjà posé dans le journal. */
    public static void aLArret(MinecraftServer s) {
        if (aPoser != null && !journal.isEmpty()) ecrireJournal(s);
        aPoser = null;
        aRetirer = null;
    }

    public static String retirer(ServerLevel level) {
        if (enCours()) return "Un chantier est déjà en cours.";
        Path f = fichier(level.getServer());
        if (!Files.exists(f)) return "Aucun palais à retirer.";
        try {
            aRetirer = new ArrayList<>(Files.readAllLines(f, StandardCharsets.UTF_8));
            Deco.retirer(level.getServer(), "noelmod_deco_palais");
            java.util.Collections.reverse(aRetirer); // du haut vers le bas
            indexRetrait = 0;
            niveau = level;
        } catch (Exception e) {
            return "Journal du palais illisible.";
        }
        return null;
    }
}
