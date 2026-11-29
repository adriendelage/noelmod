package fr.mr1dridri.noel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Décore les villages (existants ou nouveaux) quand un joueur s'en approche :
 * grand sapin illuminé près de la cloche, cadeaux, lanternes aux portes, neige au sol.
 * Chaque bloc posé est noté (uniquement posé dans l'air) pour pouvoir tout retirer proprement.
 */
public final class Villages {
    private Villages() {}

    private record Pose(String village, BlockPos pos, BlockState state) {}
    private record Retrait(BlockPos pos, Block attendu) {}

    private static final ArrayDeque<Pose> aPoser = new ArrayDeque<>();
    private static final ArrayDeque<Retrait> aRetirer = new ArrayDeque<>();
    /** village -> lignes "x y z bloc" des blocs réellement posés (pas encore écrites sur disque) */
    private static final Map<String, List<String>> journal = new LinkedHashMap<>();
    private static final Map<String, Integer> restants = new LinkedHashMap<>();
    private static final Set<String> decores = new HashSet<>();
    private static Path dossier;
    private static boolean desactive = false;

    private static final int POSES_PAR_TICK = 300;
    private static final int RETRAITS_PAR_TICK = 300;

    // ------------------------------------------------------------------ cycle de vie

    public static void auDemarrage(MinecraftServer s) {
        aPoser.clear();
        aRetirer.clear();
        journal.clear();
        restants.clear();
        decores.clear();
        dossier = s.getWorldPath(LevelResource.ROOT).resolve("noelmod_villages");
        try {
            Files.createDirectories(dossier);
            desactive = Files.exists(dossier.resolve("_desactive"));
            Path enCours = dossier.resolve("_retrait_en_cours.dat");
            if (Files.exists(enCours)) {
                lireRetraits(enCours);
                Files.delete(enCours);
                NoelMod.LOGGER.info("[NoelMod] reprise du retrait des décorations ({} blocs)", aRetirer.size());
            }
            try (Stream<Path> fichiers = Files.list(dossier)) {
                fichiers.map(p -> p.getFileName().toString())
                        .filter(n -> n.endsWith(".txt"))
                        .forEach(n -> decores.add(n.substring(0, n.length() - 4)));
            }
        } catch (IOException e) {
            NoelMod.LOGGER.error("[NoelMod] dossier villages inaccessible", e);
        }
    }

    public static void aLArret() {
        // Les décorations en cours sont enregistrées telles quelles.
        for (String v : new ArrayList<>(journal.keySet())) ecrireJournal(v);
        aPoser.clear();
        // Un retrait inachevé reprendra au prochain démarrage.
        if (dossier != null) {
            try {
                Path f = dossier.resolve("_retrait_en_cours.dat");
                if (aRetirer.isEmpty()) {
                    Files.deleteIfExists(f);
                } else {
                    List<String> l = new ArrayList<>();
                    for (Retrait r : aRetirer) l.add(ligne(r.pos(), r.attendu()));
                    Files.write(f, l, StandardCharsets.UTF_8);
                }
            } catch (IOException e) {
                NoelMod.LOGGER.error("[NoelMod] sauvegarde du retrait en cours impossible", e);
            }
        }
        aRetirer.clear();
    }

    private static String ligne(BlockPos p, Block b) {
        return p.getX() + " " + p.getY() + " " + p.getZ() + " " + BuiltInRegistries.BLOCK.getKey(b);
    }

    private static void lireRetraits(Path f) throws IOException {
        for (String ligne : Files.readAllLines(f, StandardCharsets.UTF_8)) {
            String[] t = ligne.trim().split(" ");
            if (t.length != 4) continue;
            Block b = BuiltInRegistries.BLOCK.getValue(Identifier.parse(t[3]));
            aRetirer.add(new Retrait(new BlockPos(Integer.parseInt(t[0]), Integer.parseInt(t[1]), Integer.parseInt(t[2])), b));
        }
    }

    public static int nombreDecores() {
        return decores.size();
    }

    public static boolean retraitEnCours() {
        return !aRetirer.isEmpty();
    }

    // ------------------------------------------------------------------ tick

    public static void tick(MinecraftServer s) {
        ServerLevel ow = s.overworld();

        // 1) Retraits en attente (prioritaires).
        for (int i = 0; i < RETRAITS_PAR_TICK && !aRetirer.isEmpty(); i++) {
            Retrait r = aRetirer.poll();
            if (ow.getBlockState(r.pos()).is(r.attendu())) {
                ow.setBlock(r.pos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }

        // 2) Poses en attente.
        for (int i = 0; i < POSES_PAR_TICK && !aPoser.isEmpty(); i++) {
            Pose p = aPoser.poll();
            if (ow.hasChunkAt(p.pos())) {
                BlockState actuel = ow.getBlockState(p.pos());
                if (actuel.isAir() || (actuel.canBeReplaced() && actuel.getFluidState().isEmpty())) {
                    ow.setBlock(p.pos(), p.state(), Block.UPDATE_CLIENTS);
                    journal.computeIfAbsent(p.village(), k -> new ArrayList<>()).add(ligne(p.pos(), p.state().getBlock()));
                }
            }
            else if (System.getProperty("noelmod.debug") != null) NoelMod.LOGGER.info("DEBUG chunk non chargé {}", p.pos());
            int reste = restants.merge(p.village(), -1, Integer::sum);
            if (reste <= 0) {
                restants.remove(p.village());
                ecrireJournal(p.village());
            }
        }

        // 3) Recherche de nouveaux villages autour des joueurs (toutes les 5 s).
        if (desactive || !NoelMod.config.villagesDecores || !NoelMod.saisonActive()) return;
        if (NoelMod.tick() % 100 != 0 || !aRetirer.isEmpty()) return;
        for (ServerPlayer p : ow.players()) {
            chercherAutour(ow, p.blockPosition(), 6);
        }
    }

    /** Cherche les départs de villages dans les chunks chargés autour d'une position. Renvoie le nombre de villages planifiés. */
    public static int chercherAutour(ServerLevel level, BlockPos centre, int rayonChunks) {
        var registre = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        int cx = centre.getX() >> 4, cz = centre.getZ() >> 4;
        int n = 0;
        for (int dx = -rayonChunks; dx <= rayonChunks; dx++) {
            for (int dz = -rayonChunks; dz <= rayonChunks; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
                if (chunk == null) continue;
                for (Map.Entry<Structure, StructureStart> e : chunk.getAllStarts().entrySet()) {
                    StructureStart start = e.getValue();
                    if (start == null || !start.isValid()) continue;
                    if (!registre.wrapAsHolder(e.getKey()).is(StructureTags.VILLAGE)) continue;
                    String cle = start.getChunkPos().x() + "_" + start.getChunkPos().z();
                    if (decores.contains(cle) || restants.containsKey(cle)) continue;
                    BoundingBox bb = start.getBoundingBox();
                    if (!level.hasChunksAt(bb.minX(), bb.minZ(), bb.maxX(), bb.maxZ())) continue; // on attend que tout soit chargé
                    planifier(level, cle, start);
                    n++;
                }
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ planification

    private static void planifier(ServerLevel level, String cle, StructureStart start) {
        RandomSource rnd = RandomSource.create(cle.hashCode());
        List<Pose> plan = new ArrayList<>();
        Set<BlockPos> reserves = new HashSet<>();
        BoundingBox bb = start.getBoundingBox();
        List<StructurePiece> pieces = start.getPieces();

        // Cloche du village (dans la place centrale = 1re pièce), sinon centre du village.
        BlockPos cloche = null;
        if (!pieces.isEmpty()) cloche = trouver(level, pieces.get(0).getBoundingBox(), Blocks.BELL);
        if (cloche == null) {
            BlockPos c = bb.getCenter();
            cloche = new BlockPos(c.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ()), c.getZ());
        }

        if (NoelMod.config.villagesSapin) {
            BlockPos sol = emplacementSapin(level, cloche, rnd);
            if (System.getProperty("noelmod.debug") != null) NoelMod.LOGGER.info("DEBUG cloche {} sapin {}", cloche, sol);
            if (sol != null) sapin(level, cle, sol, rnd, plan, reserves);
        }

        if (NoelMod.config.villagesLanternes) {
            BlockState lanterne = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
            for (StructurePiece piece : pieces) {
                BoundingBox pb = piece.getBoundingBox();
                if (pb.getXSpan() * pb.getZSpan() > 40 * 40) continue;
                BlockPos.betweenClosedStream(pb.minX(), pb.minY(), pb.minZ(), pb.maxX(), pb.maxY(), pb.maxZ()).forEach(pos -> {
                    BlockState st = level.getBlockState(pos);
                    if (!(st.getBlock() instanceof DoorBlock) || st.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER) return;
                    Direction f = st.getValue(DoorBlock.FACING);
                    BlockState posee = Blocks.LANTERN.defaultBlockState();
                    for (Direction d : new Direction[]{f, f.getOpposite()}) {
                        BlockPos devant = pos.relative(d);
                        // côté extérieur = colonne à ciel ouvert
                        if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, devant.getX(), devant.getZ()) > devant.getY() + 4) continue;
                        // une lanterne suspendue au-dessus de la porte si possible...
                        BlockPos haut = pos.above(2).relative(d).immutable();
                        if (!reserves.contains(haut) && level.getBlockState(haut).isAir()
                                && level.getBlockState(haut.above()).isFaceSturdy(level, haut.above(), Direction.DOWN)) {
                            ajouter(plan, reserves, cle, haut, lanterne);
                        }
                        // ... et deux lanternes posées au sol de part et d'autre de l'entrée
                        for (Direction cote : new Direction[]{d.getClockWise(), d.getCounterClockWise()}) {
                            BlockPos l = devant.relative(cote).immutable();
                            if (!reserves.contains(l) && level.getBlockState(l).isAir() && solide(level.getBlockState(l.below()))) {
                                ajouter(plan, reserves, cle, l, posee);
                            }
                        }
                    }
                });
            }
        }

        if (NoelMod.config.villagesGuirlandes) guirlandes(level, cle, pieces, rnd, plan, reserves);
        if (NoelMod.config.villagesLampadaires) lampadaires(level, cle, bb, plan, reserves);

        if (NoelMod.config.villagesNeige) {
            // Neige uniquement autour des pièces du village (maisons, rues, place), pas sur tout le rectangle.
            BlockState neige = Blocks.SNOW.defaultBlockState();
            Set<Long> colonnes = new HashSet<>();
            for (StructurePiece piece : pieces) {
                BoundingBox pb = piece.getBoundingBox();
                for (int x = pb.minX() - 3; x <= pb.maxX() + 3; x++)
                    for (int z = pb.minZ() - 3; z <= pb.maxZ() + 3; z++)
                        colonnes.add(BlockPos.asLong(x, 0, z));
            }
            for (long col : colonnes) {
                int x = BlockPos.getX(col), z = BlockPos.getZ(col);
                {
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                    BlockPos pos = new BlockPos(x, y, z);
                    if (reserves.contains(pos) || !level.getBlockState(pos).isAir()) continue;
                    if (neige.canSurvive(level, pos)) ajouter(plan, reserves, cle, pos, neige);
                }
            }
        }

        decores.add(cle);
        if (plan.isEmpty()) {
            ecrireJournal(cle);
            return;
        }
        restants.put(cle, plan.size());
        aPoser.addAll(plan);
        Fx.broadcast(NoelMod.server, "§a🎄 Un village s'habille pour Noël près de §f" + cloche.getX() + " " + cloche.getZ() + "§a !");
        NoelMod.LOGGER.info("[NoelMod] village {} : {} blocs de décoration planifiés", cle, plan.size());
    }

    private static boolean air(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).isAir();
    }

    /**
     * Lumières sous les débords de toit (lanternes et lanternes d'âme en alternance)
     * et guirlandes (chaîne + tubes lumineux) tendues entre deux maisons au-dessus des rues.
     */
    private static void guirlandes(ServerLevel level, String cle, List<StructurePiece> pieces, RandomSource rnd,
                                   List<Pose> plan, Set<BlockPos> reserves) {
        BlockState lanterne = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState ame = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        int lumieres = 0, fils = 0;
        for (StructurePiece piece : pieces) {
            BoundingBox pb = piece.getBoundingBox();
            if (pb.getXSpan() * pb.getZSpan() > 40 * 40 || pb.getYSpan() < 4) continue; // rues et grandes pièces
            for (int x = pb.minX() - 1; x <= pb.maxX() + 1; x++) {
                for (int z = pb.minZ() - 1; z <= pb.maxZ() + 1; z++) {
                    for (int y = pb.minY() + 3; y <= pb.maxY() + 1; y++) {
                        BlockPos p = new BlockPos(x, y, z);
                        if (reserves.contains(p) || !air(level, p)) continue;
                        BlockPos dessus = p.above();
                        if (!level.getBlockState(dessus).isFaceSturdy(level, dessus, Direction.DOWN)) continue;
                        if (!air(level, p.below()) || !air(level, p.below(2))) continue;
                        Direction ouvert = null;
                        for (Direction d : Direction.Plane.HORIZONTAL) {
                            BlockPos q = p.relative(d);
                            if (air(level, q) && level.getHeight(Heightmap.Types.MOTION_BLOCKING, q.getX(), q.getZ()) <= q.getY()) {
                                ouvert = d;
                                break;
                            }
                        }
                        if (ouvert == null) continue; // plafond intérieur, pas un débord de toit
                        if (((x + z) & 1) == 0 && lumieres < 120) {
                            ajouter(plan, reserves, cle, p, (((x + z) >> 1) & 1) == 0 ? lanterne : ame);
                            lumieres++;
                        }
                        if (fils < 12 && rnd.nextFloat() < 0.12f && fil(level, cle, p, ouvert, plan, reserves)) fils++;
                    }
                }
            }
        }
    }

    /** Tend une guirlande depuis un débord de toit jusqu'au mur d'en face (4 à 12 blocs). */
    private static boolean fil(ServerLevel level, String cle, BlockPos depart, Direction d, List<Pose> plan, Set<BlockPos> reserves) {
        List<BlockPos> chemin = new ArrayList<>();
        for (int k = 1; k <= 13; k++) {
            BlockPos s = depart.relative(d, k);
            if (air(level, s)) {
                if (reserves.contains(s) || !air(level, s.below()) || !air(level, s.below(2))) return false;
                chemin.add(s);
                continue;
            }
            BlockState fin = level.getBlockState(s);
            if (chemin.size() < 4 || !solide(fin)) return false;
            BlockState chaine = Blocks.IRON_CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, d.getAxis());
            BlockState tube = Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, d);
            for (int i = 0; i < chemin.size(); i++) {
                ajouter(plan, reserves, cle, chemin.get(i), (i % 3 == 1) ? tube : chaine);
            }
            return true;
        }
        return false;
    }

    /** Lampadaires (2 barrières d'épicéa + lanterne) au bord des chemins, espacés d'au moins 10 blocs. */
    private static void lampadaires(ServerLevel level, String cle, BoundingBox bb, List<Pose> plan, Set<BlockPos> reserves) {
        BlockState barriere = Blocks.SPRUCE_FENCE.defaultBlockState();
        BlockState lanterne = Blocks.LANTERN.defaultBlockState();
        List<BlockPos> lampes = new ArrayList<>();
        for (int x = bb.minX(); x <= bb.maxX() && lampes.size() < 30; x++) {
            for (int z = bb.minZ(); z <= bb.maxZ() && lampes.size() < 30; z++) {
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                BlockPos c = new BlockPos(x, y, z);
                BlockState sol = level.getBlockState(c.below());
                if (!solide(sol) || sol.is(Blocks.DIRT_PATH)) continue;
                boolean bordDeChemin = false;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    if (level.getBlockState(c.below().relative(d)).is(Blocks.DIRT_PATH)) {
                        bordDeChemin = true;
                        break;
                    }
                }
                if (!bordDeChemin) continue;
                if (!air(level, c) || !air(level, c.above()) || !air(level, c.above(2)) || !air(level, c.above(3))) continue;
                if (reserves.contains(c) || reserves.contains(c.above()) || reserves.contains(c.above(2))) continue;
                boolean tropPres = false;
                for (BlockPos l : lampes) {
                    if (l.distSqr(c) < 10 * 10) {
                        tropPres = true;
                        break;
                    }
                }
                if (tropPres) continue;
                lampes.add(c);
                ajouter(plan, reserves, cle, c, barriere);
                ajouter(plan, reserves, cle, c.above(), barriere);
                ajouter(plan, reserves, cle, c.above(2), lanterne);
            }
        }
    }

    private static void ajouter(List<Pose> plan, Set<BlockPos> reserves, String cle, BlockPos pos, BlockState st) {
        BlockPos p = pos.immutable();
        if (reserves.add(p)) plan.add(new Pose(cle, p, st));
    }

    private static BlockPos trouver(ServerLevel level, BoundingBox b, Block bloc) {
        for (BlockPos p : BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ())) {
            if (level.getBlockState(p).is(bloc)) return p.immutable();
        }
        return null;
    }

    /** Un sol plat 5×5 avec 11 blocs d'air au-dessus, à 4-10 blocs de la cloche. */
    private static BlockPos emplacementSapin(ServerLevel level, BlockPos cloche, RandomSource rnd) {
        BlockPos meilleur = null;
        for (int r = 4; r <= 16 && meilleur == null; r++) {
            int depart = rnd.nextInt(8);
            for (int k = 0; k < 16 && meilleur == null; k++) {
                double a = (depart + k) * Math.PI / 8;
                int x = cloche.getX() + (int) Math.round(Math.cos(a) * r);
                int z = cloche.getZ() + (int) Math.round(Math.sin(a) * r);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (Math.abs(y - cloche.getY()) > 4) continue;
                if (zoneLibre(level, x, y, z)) meilleur = new BlockPos(x, y, z);
            }
        }
        return meilleur;
    }

    private static boolean solide(BlockState st) {
        return !st.isAir() && !st.canBeReplaced() && st.getFluidState().isEmpty();
    }

    private static boolean libre(BlockState st) {
        return st.isAir() || (st.canBeReplaced() && st.getFluidState().isEmpty());
    }

    /** Sol solide sous le tronc, terrain à peu près plat en 3×3, et assez d'air pour le sapin (5×5 sur 10 de haut). */
    private static boolean zoneLibre(ServerLevel level, int x, int y, int z) {
        if (!solide(level.getBlockState(new BlockPos(x, y - 1, z)))) return false;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean sol = solide(level.getBlockState(new BlockPos(x + dx, y - 1, z + dz)))
                        || solide(level.getBlockState(new BlockPos(x + dx, y - 2, z + dz)));
                if (!sol || !libre(level.getBlockState(new BlockPos(x + dx, y, z + dz)))) return false;
            }
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = 1; dy <= 10; dy++) {
                    if (!libre(level.getBlockState(new BlockPos(x + dx, y + dy, z + dz)))) return false;
                }
            }
        }
        return true;
    }

    private static void sapin(ServerLevel level, String cle, BlockPos sol, RandomSource rnd, List<Pose> plan, Set<BlockPos> reserves) {
        BlockState tronc = Blocks.SPRUCE_LOG.defaultBlockState();
        BlockState feuille = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        BlockState[] boules = {
                Blocks.WOOL.red().defaultBlockState(), Blocks.WOOL.yellow().defaultBlockState(),
                Blocks.WOOL.lightBlue().defaultBlockState(), Blocks.SHROOMLIGHT.defaultBlockState(),
                Blocks.GLOWSTONE.defaultBlockState()};
        int x = sol.getX(), y = sol.getY(), z = sol.getZ();

        for (int h = 0; h <= 7; h++) ajouter(plan, reserves, cle, new BlockPos(x, y + h, z), tronc);
        // Étages du sapin : {hauteur, rayon}
        int[][] etages = {{2, 2}, {3, 1}, {4, 2}, {5, 1}, {6, 1}, {7, 1}, {8, 0}};
        for (int[] e : etages) {
            int h = e[0], r = e[1];
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (r == 2 && Math.abs(dx) == 2 && Math.abs(dz) == 2) continue; // coins arrondis
                    if (r == 1 && h >= 6 && dx != 0 && dz != 0) continue;           // haut en croix
                    if (dx == 0 && dz == 0 && h <= 7) continue;                       // tronc
                    boolean bord = Math.abs(dx) == r || Math.abs(dz) == r;
                    BlockState st = (bord && rnd.nextFloat() < 0.22f) ? boules[rnd.nextInt(boules.length)] : feuille;
                    ajouter(plan, reserves, cle, new BlockPos(x + dx, y + h, z + dz), st);
                }
            }
        }
        // Étoile au sommet
        ajouter(plan, reserves, cle, new BlockPos(x, y + 9, z), Blocks.GLOWSTONE.defaultBlockState());
        ajouter(plan, reserves, cle, new BlockPos(x, y + 10, z), Blocks.END_ROD.defaultBlockState());
        // Lanternes suspendues sous le premier étage
        BlockState lanterne = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        for (int[] d : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
            ajouter(plan, reserves, cle, new BlockPos(x + d[0], y + 1, z + d[1]), lanterne);
        }
        // Cadeaux au pied du sapin : bloc de laine + bougie allumée dessus
        BlockState[] paquets = {Blocks.WOOL.red().defaultBlockState(), Blocks.WOOL.lime().defaultBlockState(),
                Blocks.WOOL.lightBlue().defaultBlockState(), Blocks.WOOL.white().defaultBlockState()};
        Block[] bougies = {Blocks.DYED_CANDLE.white(), Blocks.DYED_CANDLE.red(), Blocks.DYED_CANDLE.yellow(), Blocks.DYED_CANDLE.green()};
        int[][] places = {{1, 1}, {-1, -1}, {1, -1}, {-1, 1}};
        for (int i = 0; i < places.length; i++) {
            BlockPos p = new BlockPos(x + places[i][0], y, z + places[i][1]);
            if (!solide(level.getBlockState(p.below()))) continue; // pas de cadeau dans le vide
            ajouter(plan, reserves, cle, p, paquets[i]);
            ajouter(plan, reserves, cle, p.above(), bougies[i].defaultBlockState().setValue(CandleBlock.LIT, true));
        }
    }

    // ------------------------------------------------------------------ retrait

    /** Programme le retrait de toutes les décorations et désactive la décoration automatique. */
    public static int toutRetirer() {
        aPoser.clear();
        for (String v : new ArrayList<>(journal.keySet())) ecrireJournal(v);
        restants.clear();
        int n = 0;
        try (Stream<Path> fichiers = Files.list(dossier)) {
            for (Path f : fichiers.filter(p -> p.toString().endsWith(".txt")).toList()) {
                int avant = aRetirer.size();
                lireRetraits(f);
                n += aRetirer.size() - avant;
                Files.delete(f);
            }
            Files.writeString(dossier.resolve("_desactive"), "Décoration automatique désactivée par /noel villages retirer");
        } catch (IOException e) {
            NoelMod.LOGGER.error("[NoelMod] retrait des décorations impossible", e);
        }
        decores.clear();
        desactive = true;
        return n;
    }

    public static void reactiver() {
        desactive = false;
        try {
            Files.deleteIfExists(dossier.resolve("_desactive"));
        } catch (IOException ignored) {
        }
    }

    public static boolean desactive() {
        return desactive;
    }

    private static void ecrireJournal(String village) {
        List<String> lignes = journal.remove(village);
        if (dossier == null) return;
        try {
            Path f = dossier.resolve(village + ".txt");
            List<String> tout = new ArrayList<>();
            if (Files.exists(f)) tout.addAll(Files.readAllLines(f, StandardCharsets.UTF_8));
            if (lignes != null) tout.addAll(lignes);
            Files.write(f, tout, StandardCharsets.UTF_8);
            NoelMod.LOGGER.info("[NoelMod] village {} : {} blocs de décoration enregistrés", village, tout.size());
        } catch (IOException e) {
            NoelMod.LOGGER.error("[NoelMod] journal du village {} non écrit", village, e);
        }
    }
}
