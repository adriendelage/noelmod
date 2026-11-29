package fr.mr1dridri.noel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Traîneaux du Père Noël éparpillés dans le monde : environ 1 chunk sur {@code traineauxRarete}
 * (tirage déterministe par chunk), y compris dans les zones déjà explorées. Chaque traîneau
 * contient un coffre de cadeaux. Tous les blocs posés sont notés pour pouvoir les retirer.
 */
public final class Traineaux {
    private Traineaux() {}

    private static Path dossier;
    /** chunks candidats déjà traités (traîneau posé ou emplacement impossible) */
    private static final Set<Long> faits = new HashSet<>();
    private static boolean desactive = false;

    public static void auDemarrage(MinecraftServer s) {
        faits.clear();
        dossier = s.getWorldPath(LevelResource.ROOT).resolve("noelmod_traineaux");
        try {
            Files.createDirectories(dossier);
            desactive = Files.exists(dossier.resolve("_desactive"));
            Path f = dossier.resolve("_faits.txt");
            if (Files.exists(f)) {
                for (String l : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                    String[] t = l.trim().split(" ");
                    if (t.length == 2) faits.add(ChunkPos.pack(Integer.parseInt(t[0]), Integer.parseInt(t[1])));
                }
            }
        } catch (IOException e) {
            NoelMod.LOGGER.error("[NoelMod] dossier des traîneaux inaccessible", e);
        }
    }

    public static boolean desactive() {
        return desactive;
    }

    public static int nombre() {
        try (Stream<Path> fichiers = Files.list(dossier)) {
            return (int) fichiers.filter(p -> !p.getFileName().toString().startsWith("_")).count();
        } catch (IOException e) {
            return 0;
        }
    }

    // ------------------------------------------------------------------ apparition

    private static boolean candidat(long graine, int cx, int cz) {
        int rarete = Math.max(1, NoelMod.config.traineauxRarete);
        return RandomSource.create(graine ^ (cx * 341873128712L) ^ (cz * 132897987541L) ^ 0x5EED_0F_C0FFEEL).nextInt(rarete) == 0;
    }

    public static void tick(MinecraftServer s) {
        if (desactive || !NoelMod.config.traineaux || !NoelMod.saisonActive()) return;
        if (NoelMod.tick() % 40 != 7) return;
        ServerLevel ow = s.overworld();
        List<ServerPlayer> joueurs = ow.players();
        if (joueurs.isEmpty()) return;
        long graine = ow.getSeed();
        for (ServerPlayer p : joueurs) {
            int pcx = p.getBlockX() >> 4, pcz = p.getBlockZ() >> 4;
            for (int dx = -8; dx <= 8; dx++) {
                for (int dz = -8; dz <= 8; dz++) {
                    int cx = pcx + dx, cz = pcz + dz;
                    long cle = ChunkPos.pack(cx, cz);
                    if (faits.contains(cle) || !candidat(graine, cx, cz)) continue;
                    if (!loinDesJoueurs(joueurs, cx, cz)) continue; // pas sous les yeux d'un joueur
                    if (!voisinsCharges(ow, cx, cz)) continue;
                    faits.add(cle);
                    enregistrerFait(cx, cz);
                    BlockPos pos = trouverEmplacement(ow, cx, cz);
                    if (pos != null) {
                        Direction d = Direction.Plane.HORIZONTAL.getRandomDirection(RandomSource.create(cle));
                        construire(ow, recentrer(pos, d), d, cx + "_" + cz);
                        annoncer(ow, pos);
                    }
                }
            }
        }
    }

    private static boolean loinDesJoueurs(List<ServerPlayer> joueurs, int cx, int cz) {
        for (ServerPlayer p : joueurs) {
            if (Math.abs((p.getBlockX() >> 4) - cx) < 3 && Math.abs((p.getBlockZ() >> 4) - cz) < 3) return false;
        }
        return true;
    }

    private static boolean voisinsCharges(ServerLevel level, int cx, int cz) {
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                if (level.getChunkSource().getChunkNow(cx + dx, cz + dz) == null) return false;
        return true;
    }

    private static void annoncer(ServerLevel level, BlockPos pos) {
        for (ServerPlayer p : level.players()) {
            if (p.blockPosition().distSqr(pos) < 200 * 200) {
                Fx.actionBar(p, "§f🛷 Des grelots résonnent au loin... §cun traîneau du Père Noël §fs'est posé dans les environs !");
                Fx.sonJoueur(p, SoundEvents.NOTE_BLOCK_BELL.value(), 0.6f, 1.6f);
            }
        }
        NoelMod.LOGGER.info("[NoelMod] traîneau posé en {} {} {}", pos.getX(), pos.getY(), pos.getZ());
    }

    /** Cherche un sol à peu près plat (±1 bloc) à ciel ouvert dans le chunk ; renvoie la position au niveau le plus haut. */
    private static BlockPos trouverEmplacement(ServerLevel level, int cx, int cz) {
        RandomSource rnd = RandomSource.create(ChunkPos.pack(cx, cz) * 31L);
        for (int essai = 0; essai < 12; essai++) {
            int x = (cx << 4) + 2 + rnd.nextInt(10);
            int z = (cz << 4) + 2 + rnd.nextInt(10);
            int y = hauteurSiPlat(level, x, z);
            if (y != Integer.MIN_VALUE) return new BlockPos(x, y, z);
        }
        return null;
    }

    /** Hauteur de pose si le carré 8×8 autour est plat à 1 bloc près et sur un sol solide, sinon MIN_VALUE. */
    private static int hauteurSiPlat(ServerLevel level, int x, int z) {
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (int dx = -2; dx <= 6; dx++) {
            for (int dz = -2; dz <= 6; dz++) {
                int cx = x + dx, cz = z + dz;
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, cx, cz);
                // on regarde sous la neige / l'herbe
                while (h > level.getMinY() && level.getBlockState(new BlockPos(cx, h - 1, cz)).canBeReplaced()
                        && level.getBlockState(new BlockPos(cx, h - 1, cz)).getFluidState().isEmpty()) h--;
                min = Math.min(min, h);
                max = Math.max(max, h);
                if (max - min > 1) { debug("pente", cx, h, cz); return Integer.MIN_VALUE; }
                BlockState sol = level.getBlockState(new BlockPos(cx, h - 1, cz));
                if (sol.isAir() || sol.canBeReplaced() || !sol.getFluidState().isEmpty() || sol.is(Blocks.DIRT_PATH)) { debug("sol " + sol, cx, h, cz); return Integer.MIN_VALUE; }
                if (sol.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock) return Integer.MIN_VALUE;
            }
        }
        return max;
    }

    // ------------------------------------------------------------------ construction

    /** Construit le traîneau ; {@code avant} = direction vers laquelle il pointe. */
    public static void construire(ServerLevel level, BlockPos o, Direction avant, String nom) {
        List<String> journal = new ArrayList<>();
        Direction gauche = avant.getCounterClockWise();
        BlockState rouge = Blocks.CONCRETE.red().defaultBlockState();
        BlockState jaune = Blocks.CONCRETE.yellow().defaultBlockState();
        BlockState plancher = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState patinLong = Blocks.DARK_OAK_FENCE.defaultBlockState()
                .setValue(prop(avant), true).setValue(prop(avant.getOpposite()), true);
        BlockState poteau = Blocks.DARK_OAK_FENCE.defaultBlockState();

        // Coordonnées locales : lx = vers l'avant (0..5), lz = largeur (0..2), ly = hauteur
        java.util.function.BiConsumer<int[], BlockState> pose = (c, st) -> {
            BlockPos p = o.relative(avant, c[0]).relative(gauche, c[2] - 1).above(c[1]);
            if (!level.getBlockState(p).isAir() && !level.getBlockState(p).canBeReplaced()) return;
            level.setBlock(p, st, Block.UPDATE_CLIENTS);
            journal.add(p.getX() + " " + p.getY() + " " + p.getZ() + " " + BuiltInRegistries.BLOCK.getKey(st.getBlock()));
        };

        // Congère sous le traîneau là où le sol est 1 bloc plus bas
        for (int lx = -1; lx <= 6; lx++) {
            for (int lz = -1; lz <= 3; lz++) {
                BlockPos p = o.relative(avant, lx).relative(gauche, lz - 1).below();
                if (level.getBlockState(p).isAir() || level.getBlockState(p).canBeReplaced()) {
                    level.setBlock(p, Blocks.SNOW_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                    journal.add(p.getX() + " " + p.getY() + " " + p.getZ() + " minecraft:snow_block");
                }
            }
        }
        // Patins
        for (int lx = 0; lx <= 5; lx++) {
            BlockState st = lx == 0 ? poteau.setValue(prop(avant), true) : lx == 5 ? poteau.setValue(prop(avant.getOpposite()), true) : patinLong;
            pose.accept(new int[]{lx, 0, 0}, st);
            pose.accept(new int[]{lx, 0, 2}, st);
        }
        pose.accept(new int[]{5, 1, 0}, poteau); // patins recourbés à l'avant
        pose.accept(new int[]{5, 1, 2}, poteau);
        // Caisse
        for (int lx = 0; lx <= 4; lx++) {
            pose.accept(new int[]{lx, 1, 0}, rouge);
            pose.accept(new int[]{lx, 1, 1}, plancher);
            pose.accept(new int[]{lx, 1, 2}, rouge);
        }
        for (int lz = 0; lz <= 2; lz++) {
            pose.accept(new int[]{0, 2, lz}, rouge);           // dossier
            pose.accept(new int[]{0, 3, lz}, lz == 1 ? jaune : rouge);
            pose.accept(new int[]{4, 2, lz}, rouge);           // avant
        }
        for (int lx = 1; lx <= 3; lx++) {
            pose.accept(new int[]{lx, 2, 0}, lx == 2 ? jaune : rouge);
            pose.accept(new int[]{lx, 2, 2}, lx == 2 ? jaune : rouge);
        }
        pose.accept(new int[]{1, 2, 1}, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, avant)); // banquette
        // Sac de cadeaux + bougie
        pose.accept(new int[]{2, 2, 1}, Blocks.WOOL.lime().defaultBlockState());
        pose.accept(new int[]{2, 3, 1}, Blocks.DYED_CANDLE.red().defaultBlockState().setValue(CandleBlock.LIT, true));
        // Coffre de cadeaux
        int[] coffre = {3, 2, 1};
        pose.accept(coffre, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, avant.getOpposite()));
        pose.accept(new int[]{4, 3, 1}, Blocks.LANTERN.defaultBlockState()); // lanterne à l'avant

        // Cadeaux tombés au sol autour du traîneau
        RandomSource rnd = RandomSource.create(o.asLong());
        BlockState[] paquets = {Blocks.WOOL.red().defaultBlockState(), Blocks.WOOL.lightBlue().defaultBlockState(), Blocks.WOOL.white().defaultBlockState()};
        int[][] chutes = {{-1, 0, -1}, {2, 0, 4}, {6, 0, 3}, {-1, 0, 3}};
        for (int i = 0; i < 3; i++) {
            int[] c = chutes[rnd.nextInt(chutes.length)];
            BlockPos p = o.relative(avant, c[0]).relative(gauche, c[2] - 1);
            BlockState sol = level.getBlockState(p.below());
            if (sol.isAir() || sol.canBeReplaced()) continue;
            pose.accept(c, paquets[i]);
        }

        // Remplissage du coffre
        BlockPos pc = o.relative(avant, coffre[0]).relative(gauche, coffre[2] - 1).above(coffre[1]);
        if (level.getBlockEntity(pc) instanceof ChestBlockEntity be) {
            List<ItemStack> butin = new ArrayList<>();
            int nbCadeaux = 2 + rnd.nextInt(2);
            for (int i = 0; i < nbCadeaux; i++) butin.add(Cadeaux.creer(Cadeaux.Type.PERE_NOEL, 0));
            butin.addAll(Cadeaux.tirage(rnd, 3));
            if (rnd.nextFloat() < 0.3f) butin.addAll(Cadeaux.tirageRare(rnd));
            butin.add(Cadeaux.fusees(4));
            List<Integer> cases = new ArrayList<>();
            for (int i = 0; i < be.getContainerSize(); i++) cases.add(i);
            java.util.Collections.shuffle(cases, new java.util.Random(rnd.nextLong()));
            for (int i = 0; i < butin.size() && i < cases.size(); i++) be.setItem(cases.get(i), butin.get(i));
        }

        try {
            Files.write(dossier.resolve(nom + ".txt"), journal, StandardCharsets.UTF_8);
        } catch (IOException e) {
            NoelMod.LOGGER.error("[NoelMod] journal du traîneau {} non écrit", nom, e);
        }
    }

    private static void debug(String why, int x, int y, int z) {
        if (System.getProperty("noelmod.debug") != null) NoelMod.LOGGER.info("DEBUG traineau refus {} @ {} {} {}", why, x, y, z);
    }

    /** Le carré testé va de -2 à +6 autour du point : on place l'arrière du traîneau pour qu'il y tienne quelle que soit sa direction. */
    private static BlockPos recentrer(BlockPos p, Direction avant) {
        // centre du carré = p + (2, 2) ; le traîneau fait 6 de long (0..5) et 3 de large (-1..1)
        BlockPos centre = p.offset(2, 0, 2);
        return centre.relative(avant.getOpposite(), 3);
    }

    private static net.minecraft.world.level.block.state.properties.BooleanProperty prop(Direction d) {
        return switch (d) {
            case NORTH -> CrossCollisionBlock.NORTH;
            case SOUTH -> CrossCollisionBlock.SOUTH;
            case EAST -> CrossCollisionBlock.EAST;
            default -> CrossCollisionBlock.WEST;
        };
    }

    /** Pose un traîneau à côté d'une position (commande admin). */
    public static boolean forcer(ServerLevel level, BlockPos pres, Direction avant) {
        for (int r = 4; r <= 40; r += 2) {
            for (int k = 0; k < 16; k++) {
                double a = k * Math.PI / 8;
                int x = pres.getX() + (int) Math.round(Math.cos(a) * r) - 2;
                int z = pres.getZ() + (int) Math.round(Math.sin(a) * r) - 2;
                if (!level.hasChunksAt(x - 4, z - 4, x + 10, z + 10)) continue;
                int y = hauteurSiPlat(level, x, z);
                if (y != Integer.MIN_VALUE) {
                    BlockPos o = recentrer(new BlockPos(x, y, z), avant);
                    construire(level, o, avant, "force_" + o.getX() + "_" + o.getZ());
                    annoncer(level, o);
                    return true;
                }
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ retrait

    /** Retire tous les traîneaux (le contenu restant des coffres disparaît) et coupe l'apparition auto. */
    public static int toutRetirer(ServerLevel level) {
        int n = 0;
        try (Stream<Path> fichiers = Files.list(dossier)) {
            for (Path f : fichiers.filter(p -> !p.getFileName().toString().startsWith("_")).toList()) {
                List<String> lignes = new ArrayList<>(Files.readAllLines(f, StandardCharsets.UTF_8));
                java.util.Collections.reverse(lignes); // du haut vers le bas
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
                Files.delete(f);
            }
            Files.writeString(dossier.resolve("_desactive"), "Apparition des traîneaux désactivée par /noel traineaux retirer");
        } catch (IOException e) {
            NoelMod.LOGGER.error("[NoelMod] retrait des traîneaux impossible", e);
        }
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

    private static void enregistrerFait(int cx, int cz) {
        try {
            Files.writeString(dossier.resolve("_faits.txt"), cx + " " + cz + "\n", StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (IOException e) {
            NoelMod.LOGGER.error("[NoelMod] _faits.txt non écrit", e);
        }
    }
}
