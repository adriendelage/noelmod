package fr.mr1dridri.noel;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Maison de Noël avec, en dessous, une salle des coffres à tri automatique.
 * <ul>
 *   <li>Chaque coffre porte un cadre : l'objet dans le cadre décide de ce qu'il reçoit
 *       (objet identique d'abord, puis même famille : bûches, laines, outils, nourriture…).</li>
 *   <li>Les coffres sans cadre servent de trop-plein (« Divers »).</li>
 *   <li>On dépose dans un coffre de dépôt (en haut ou en bas, ou par la trémie) : tout part trier tout seul.
 *       Maj + clic droit main vide sur un dépôt = ranger tout son inventaire (hors barre rapide).</li>
 *   <li>Pour reconfigurer : changer l'objet d'un cadre, ajouter un coffre avec un cadre… c'est relu toutes les 5 s.</li>
 * </ul>
 */
public final class Maisons {
    private Maisons() {}

    // ------------------------------------------------------------------ données persistées

    static final class Maison {
        int id;
        int[] origine;          // x y z du pied de la porte (sol de la maison)
        String avant;           // direction de la façade vers l'intérieur
        List<int[]> depots = new ArrayList<>();
        int[] boite;            // salle des coffres (intérieur) : minX minY minZ maxX maxY maxZ
        transient List<BlockPos> coffres = List.of();
        transient Map<BlockPos, ItemStack> cadres = Map.of();
        transient long relu = -1000;
        transient boolean sansTextes;
    }

    private static List<Maison> maisons;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path fichier(MinecraftServer s) {
        return s.getWorldPath(LevelResource.ROOT).resolve("noelmod_maisons.json");
    }

    private static Path journal(MinecraftServer s, int id) {
        return s.getWorldPath(LevelResource.ROOT).resolve("noelmod_maison_" + id + ".txt");
    }

    private static void charger(MinecraftServer s) {
        if (maisons != null) return;
        maisons = new ArrayList<>();
        try {
            Path f = fichier(s);
            if (Files.exists(f)) {
                List<Maison> l = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), new TypeToken<List<Maison>>() {}.getType());
                if (l != null) maisons.addAll(l);
            }
        } catch (Exception e) {
            NoelMod.LOGGER.error("[NoelMod] maisons illisibles", e);
        }
    }

    private static void sauver(MinecraftServer s) {
        try {
            Files.writeString(fichier(s), GSON.toJson(maisons), StandardCharsets.UTF_8);
        } catch (Exception e) {
            NoelMod.LOGGER.error("[NoelMod] maisons non sauvées", e);
        }
    }

    public static void aLArret(MinecraftServer s) {
        maisons = null;
    }

    // ------------------------------------------------------------------ plan

    private static final class Plan {
        final Map<Long, BlockState> blocs = new LinkedHashMap<>();
        final BlockPos o;
        final Direction av, dr;
        final int base;

        Plan(BlockPos o, Direction av) {
            this.o = o;
            this.av = av;
            this.dr = av.getClockWise();
            this.base = o.getY();
        }

        BlockPos w(int x, int y, int z) {
            return o.relative(dr, x).relative(av, z).atY(base + y);
        }

        void set(int x, int y, int z, BlockState st) { blocs.put(w(x, y, z).asLong(), st); }

        void set(int x, int y, int z, Block b) { set(x, y, z, b.defaultBlockState()); }

        void boite(int x1, int y1, int z1, int x2, int y2, int z2, BlockState st) {
            for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
                for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                    for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) set(x, y, z, st);
        }

        void boite(int x1, int y1, int z1, int x2, int y2, int z2, Block b) { boite(x1, y1, z1, x2, y2, z2, b.defaultBlockState()); }

        /** Direction locale → monde : +x droite, -x gauche, +z avant (vers le fond), -z arrière (vers la porte). */
        Direction d(int dx, int dz) {
            if (dx > 0) return dr;
            if (dx < 0) return dr.getOpposite();
            return dz > 0 ? av : av.getOpposite();
        }
    }

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    /** Objets pré-réglés dans les cadres, rangés par thème (le reste des coffres = trop-plein). */
    private static final Item[] PRESETS = {
            // pierres & terre
            Items.COBBLESTONE, Items.COBBLED_DEEPSLATE, Items.STONE, Items.DEEPSLATE, Items.GRANITE, Items.DIORITE,
            Items.ANDESITE, Items.TUFF, Items.DIRT, Items.GRAVEL, Items.SAND, Items.NETHERRACK, Items.CALCITE,
            // bois
            Items.OAK_LOG, Items.OAK_PLANKS, Items.STICK, Items.OAK_SAPLING, Items.OAK_LEAVES,
            // minerais
            Items.COAL, Items.RAW_IRON, Items.IRON_INGOT, Items.RAW_GOLD, Items.GOLD_INGOT, Items.RAW_COPPER, Items.COPPER_INGOT,
            Items.REDSTONE, Items.LAPIS_LAZULI, Items.DIAMOND, Items.EMERALD, Items.AMETHYST_SHARD, Items.QUARTZ, Items.FLINT,
            // agriculture
            Items.WHEAT, Items.WHEAT_SEEDS, Items.CARROT, Items.POTATO, Items.BEETROOT, Items.SUGAR_CANE, Items.PUMPKIN,
            Items.MELON_SLICE, Items.EGG, Items.LEATHER, Items.FEATHER,
            // butin de monstres
            Items.ROTTEN_FLESH, Items.BONE, Items.STRING, Items.GUNPOWDER, Items.SPIDER_EYE, Items.ARROW, Items.ENDER_PEARL, Items.SLIME_BALL,
            // familles
            Items.COOKED_BEEF, Items.IRON_PICKAXE, Items.IRON_SWORD, Items.IRON_CHESTPLATE, Items.WOOL.white(), Items.TORCH, Items.SNOWBALL,
    };

    private static Plan concevoir(BlockPos o, Direction av, int id, List<int[]> frames, List<int[]> depots, List<int[]> textes) {
        Plan p = new Plan(o, av);
        BlockState sapin = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState pierre = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState deep = Blocks.DEEPSLATE_BRICKS.defaultBlockState();

        // 1) Dégagement de l'emprise au-dessus du sol + sol neigeux autour
        p.boite(-8, 1, -4, 8, 13, 12, AIR);
        p.boite(-8, 0, -4, 8, 0, 12, Blocks.GRASS_BLOCK);
        p.boite(-8, 1, -4, 8, 1, 12, Blocks.SNOW);
        p.boite(0, 0, -4, 0, 0, -1, Blocks.DIRT_PATH);
        p.boite(0, 1, -4, 0, 1, -1, AIR);

        // 2) Salle des coffres : coque, sol, plafond lumineux
        p.boite(-8, -6, -2, 8, -1, 11, deep);
        p.boite(-7, -5, -1, 7, -2, 10, AIR);
        p.boite(-7, -6, -1, 7, -6, 10, Blocks.POLISHED_DEEPSLATE);
        for (int x = -7; x <= 7; x++)
            for (int z = -1; z <= 10; z++) {
                p.set(x, -1, z, (Math.floorMod(x, 4) == 2 && Math.floorMod(z, 4) == 1) ? Blocks.OCHRE_FROGLIGHT.defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState());
                if ((x + z) % 2 == 0) p.set(x, -6, z, Blocks.POLISHED_DEEPSLATE);
                else p.set(x, -6, z, Blocks.DEEPSLATE_TILES);
            }
        // tapis rouge central
        for (int z = 3; z <= 8; z++) p.set(0, -5, z, Blocks.CARPET.red());

        // 3) Coffres : mur du fond, murs gauche et droit (avec cadres), avant droit (trop-plein sans cadre)
        int preset = 0;
        for (int y = -5; y <= -4; y++) {
            for (int x = -6; x <= 6; x++) preset = coffre(p, x, y, 10, 0, -1, frames, preset);
            for (int z = 1; z <= 8; z++) preset = coffre(p, -7, y, z, 1, 0, frames, preset);
            for (int z = 1; z <= 8; z++) preset = coffre(p, 7, y, z, -1, 0, frames, preset);
            for (int x = 3; x <= 6; x++) coffre(p, x, y, -1, 0, 1, null, 0);
        }
        // lanternes au-dessus des rangées
        for (int x = -6; x <= 6; x += 3) p.set(x, -3, 10, Blocks.LANTERN.defaultBlockState());
        textes.add(new int[]{5, -2, 0, 1}); // « Divers / trop-plein »

        // 4) Dépôt du bas : coffre + trémie au centre
        p.set(0, -5, 6, chest(p.d(0, -1)));
        p.set(0, -4, 6, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        depots.add(new int[]{0, -5, 6});
        textes.add(new int[]{0, -3, 6, 0});

        // 5) Escalier (x -4 → 1, z 1..2) : monte vers la gauche
        Direction monte = p.d(-1, 0);
        for (int i = 0; i <= 5; i++) {
            int x = 1 - i, y = -5 + i;
            for (int z = 1; z <= 2; z++) {
                p.set(x, y, z, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, monte));
                for (int yy = -5; yy < y; yy++) p.set(x, yy, z, pierre);
                for (int yy = y + 1; yy <= y + 3 && yy <= 3; yy++) p.set(x, yy, z, AIR);
            }
        }
        textes.add(new int[]{2, -2, 2, 2}); // « Salle des coffres »

        // 6) Maison : fondation, murs, poutres, fenêtres, porte
        p.boite(-5, 0, 0, 5, 0, 8, pierre);
        p.boite(-4, 0, 1, 4, 0, 7, sapin);
        for (int z = 1; z <= 2; z++) for (int x = -3; x <= 0; x++) p.set(x, 0, z, AIR); // trémie de l'escalier
        p.set(-4, 0, 1, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, monte));
        p.set(-4, 0, 2, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, monte));
        for (int y = 1; y <= 4; y++)
            for (int x = -5; x <= 5; x++)
                for (int z = 0; z <= 8; z++) {
                    boolean bord = x == -5 || x == 5 || z == 0 || z == 8;
                    if (!bord) { p.set(x, y, z, AIR); continue; }
                    boolean coin = (x == -5 || x == 5) && (z == 0 || z == 8);
                    p.set(x, y, z, coin ? Blocks.SPRUCE_LOG.defaultBlockState() : y == 1 ? pierre : y == 4 ? Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState()
                            .setValue(RotatedPillarBlock.AXIS, (z == 0 || z == 8) ? p.dr.getAxis() : p.av.getAxis()) : sapin);
                }
        for (int y = 2; y <= 3; y++) {
            for (int x : new int[]{-3, 3}) { p.set(x, y, 0, Blocks.GLASS); p.set(x, y, 8, Blocks.GLASS); }
            for (int z : new int[]{3, 5}) { p.set(-5, y, z, Blocks.GLASS); p.set(5, y, z, Blocks.GLASS); }
        }
        Direction entree = p.d(0, 1);
        p.set(0, 1, 0, Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, entree).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        p.set(0, 2, 0, Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, entree).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        // garde-corps de l'escalier
        for (int x = -3; x <= 0; x++) p.set(x, 1, 3, Blocks.SPRUCE_FENCE);
        p.set(1, 1, 1, Blocks.SPRUCE_FENCE);
        p.set(1, 1, 2, Blocks.SPRUCE_FENCE);

        // 7) Toit à deux pans + pignons
        for (int k = 0; k <= 4; k++) {
            for (int x = -6; x <= 6; x++) {
                p.set(x, 5 + k, -1 + k, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, p.d(0, 1)));
                p.set(x, 5 + k, 9 - k, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, p.d(0, -1)));
            }
        }
        for (int x = -6; x <= 6; x++) p.set(x, 9, 4, Blocks.DARK_OAK_PLANKS);
        for (int y = 5; y <= 8; y++)
            for (int z = y - 5; z <= 13 - y; z++) {
                p.set(-5, y, z, sapin);
                p.set(5, y, z, sapin);
                for (int x = -4; x <= 4; x++) p.set(x, y, z, AIR);
            }
        p.set(-5, 6, 4, Blocks.GLASS);
        p.set(5, 6, 4, Blocks.GLASS);

        // 8) Cheminée (dehors, au fond à droite) + âtre
        for (int y = 1; y <= 10; y++) p.set(3, y, 9, Blocks.BRICKS);
        p.set(3, 11, 9, Blocks.CAMPFIRE);
        p.set(3, 1, 8, Blocks.CAMPFIRE);
        p.set(3, 2, 8, Blocks.BRICKS);
        p.set(2, 1, 8, Blocks.BRICKS);
        p.set(4, 1, 8, Blocks.BRICKS);

        // 9) Guirlande et lanternes sous l'avant-toit
        for (int x = -5; x <= 5; x++) p.set(x, 4, -1, Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        for (int x : new int[]{-2, 2}) p.set(x, 3, -1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));

        // 10) Intérieur : lit, dépôt, établi, four, sapin, lumière
        Direction tete = p.d(0, 1);
        p.set(-3, 1, 6, Blocks.BED.red().defaultBlockState().setValue(BedBlock.FACING, tete).setValue(BedBlock.PART, BedPart.FOOT));
        p.set(-3, 1, 7, Blocks.BED.red().defaultBlockState().setValue(BedBlock.FACING, tete).setValue(BedBlock.PART, BedPart.HEAD));
        p.set(4, 1, 7, chest(p.d(-1, 0)));
        depots.add(new int[]{4, 1, 7});
        textes.add(new int[]{4, 2, 7, 0});
        p.set(4, 1, 4, Blocks.CRAFTING_TABLE);
        p.set(4, 1, 5, Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, p.d(-1, 0)));
        p.set(4, 1, 3, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        p.set(-4, 1, 7, Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        p.set(-4, 2, 7, Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        p.set(-4, 3, 7, Blocks.GLOWSTONE);
        p.set(0, 8, 4, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        for (int x = -1; x <= 1; x++) for (int z = 4; z <= 6; z++) p.set(x, 1, z, Blocks.CARPET.red());
        p.set(1, 1, 7, Blocks.LANTERN);
        return p;
    }

    private static BlockState chest(Direction face) {
        return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, face).setValue(ChestBlock.TYPE, ChestType.SINGLE);
    }

    /** Pose un coffre tourné vers (dx,dz) ; avec un cadre pré-réglé si frames != null. */
    private static int coffre(Plan p, int x, int y, int z, int dx, int dz, List<int[]> frames, int preset) {
        p.set(x, y, z, chest(p.d(dx, dz)));
        if (frames != null && preset < PRESETS.length) {
            frames.add(new int[]{x, y, z, dx, dz, preset});
            return preset + 1;
        }
        return preset;
    }

    // ------------------------------------------------------------------ construction / retrait

    public static String construire(ServerLevel level, BlockPos pied, Direction av) {
        charger(level.getServer());
        BlockPos devant = pied.relative(av, 4);
        level.getChunkAt(devant); // charge le chunk pour avoir la vraie hauteur du sol
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, devant.getX(), devant.getZ()) - 1;
        BlockPos o = devant.atY(y);
        for (Maison m : maisons) {
            BlockPos mo = new BlockPos(m.origine[0], m.origine[1], m.origine[2]);
            if (Math.hypot(mo.getX() - o.getX(), mo.getZ() - o.getZ()) < 30) return "Une maison existe déjà trop près (" + mo.toShortString() + ").";
        }
        int id = maisons.stream().mapToInt(m -> m.id).max().orElse(0) + 1;
        List<int[]> frames = new ArrayList<>(), depots = new ArrayList<>(), textes = new ArrayList<>();
        Plan p = concevoir(o, av, id, frames, depots, textes);

        // pose : ordre de bas en haut (le plan écrase déjà les doublons)
        List<Map.Entry<Long, BlockState>> l = new ArrayList<>(p.blocs.entrySet());
        l.sort(Comparator.comparingInt(e -> BlockPos.getY(e.getKey())));
        List<String> jrn = new ArrayList<>();
        for (var e : l) {
            BlockPos pos = BlockPos.of(e.getKey());
            BlockEntity ancien = level.getBlockEntity(pos);
            if (ancien instanceof Container c) c.clearContent(); // pas de coffre de mineshaft qui vomit son butin
            level.setBlock(pos, e.getValue(), Block.UPDATE_CLIENTS);
            if (!e.getValue().isAir()) jrn.add(pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + BuiltInRegistries.BLOCK.getKey(e.getValue().getBlock()));
        }
        try {
            Files.write(journal(level.getServer(), id), jrn, StandardCharsets.UTF_8);
        } catch (Exception ex) {
            NoelMod.LOGGER.error("[NoelMod] journal de maison non écrit", ex);
        }

        // cadres pré-réglés
        String tag = "noelmod_maison_" + id;
        int poses = 0;
        for (int[] f : frames) {
            Direction face = p.d(f[3], f[4]);
            BlockPos fp = p.w(f[0], f[1], f[2]).relative(face);
            ItemFrame cadre = new ItemFrame(level, fp, face);
            cadre.setItem(new ItemStack(PRESETS[f[5]]), false);
            cadre.addTag(tag);
            if (level.addFreshEntity(cadre)) poses++;
        }
        if (poses < frames.size()) NoelMod.LOGGER.warn("[NoelMod] maison #{} : {}/{} cadres posés", id, poses, frames.size());
        Maison m = new Maison();
        m.id = id;
        m.origine = new int[]{o.getX(), o.getY(), o.getZ()};
        m.avant = av.getName();
        for (int[] d : depots) {
            BlockPos dp = p.w(d[0], d[1], d[2]);
            m.depots.add(new int[]{dp.getX(), dp.getY(), dp.getZ()});
        }
        BlockPos a = p.w(-8, -6, -2), b = p.w(8, -1, 11);
        m.boite = new int[]{Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()), b.getY(), Math.max(a.getZ(), b.getZ())};
        maisons.add(m);
        sauver(level.getServer());
        Fx.broadcast(level.getServer(), "§6§l🏠 Une maison de Noël vient d'être construite ! §r§7(" + o.getX() + " " + o.getY() + " " + o.getZ()
                + ") Salle des coffres à tri automatique au sous-sol.");
        return null;
    }

    public static String retirer(ServerLevel level, BlockPos pres) {
        MinecraftServer s = level.getServer();
        charger(s);
        Maison cible = null;
        double best = 60 * 60;
        for (Maison m : maisons) {
            double dx = m.origine[0] - pres.getX(), dz = m.origine[2] - pres.getZ(), d = dx * dx + dz * dz;
            if (d < best) { best = d; cible = m; }
        }
        if (cible == null) return "Aucune maison à moins de 60 blocs.";
        List<String> lignes;
        try {
            lignes = new ArrayList<>(Files.readAllLines(journal(s, cible.id), StandardCharsets.UTF_8));
        } catch (Exception e) {
            return "Journal de la maison introuvable.";
        }
        Collections.reverse(lignes);
        int base = cible.origine[1];
        List<ItemStack> recup = new ArrayList<>();
        for (String li : lignes) {
            String[] t = li.split(" ");
            BlockPos pos = new BlockPos(Integer.parseInt(t[0]), Integer.parseInt(t[1]), Integer.parseInt(t[2]));
            Block bl = BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse(t[3]));
            BlockState st = level.getBlockState(pos);
            if (!st.is(bl)) continue;
            if (level.getBlockEntity(pos) instanceof Container c) {
                for (int i = 0; i < c.getContainerSize(); i++) if (!c.getItem(i).isEmpty()) recup.add(c.getItem(i).copy());
                c.clearContent();
            }
            level.setBlock(pos, pos.getY() < base ? Blocks.STONE.defaultBlockState() : AIR, Block.UPDATE_CLIENTS);
        }
        // cadres et textes
        AABB zone = new AABB(cible.boite[0] - 2, cible.boite[1] - 2, cible.boite[2] - 2, cible.boite[3] + 3, base + 16, cible.boite[5] + 3);
        String tag = "noelmod_maison_" + cible.id;
        for (Entity e : level.getEntitiesOfClass(Entity.class, zone, e -> e.entityTags().contains(tag))) {
            if (e instanceof ItemFrame f && !f.getItem().isEmpty() && !estPreset(f.getItem())) recup.add(f.getItem().copy());
            e.discard();
        }
        // le contenu des coffres revient à la surface, devant la porte
        double x = cible.origine[0] + 0.5, y = base + 1.2, z = cible.origine[2] + 0.5;
        for (ItemStack it : recup) {
            ItemEntity ie = new ItemEntity(level, x, y, z, it);
            ie.setDefaultPickUpDelay();
            level.addFreshEntity(ie);
        }
        maisons.remove(cible);
        sauver(s);
        try { Files.deleteIfExists(journal(s, cible.id)); } catch (Exception ignored) {}
        return null;
    }

    private static boolean estPreset(ItemStack st) {
        for (Item i : PRESETS) if (st.is(i) && st.getCount() == 1) return true;
        return false;
    }

    static Maison premiere(MinecraftServer s) { charger(s); return maisons.isEmpty() ? null : maisons.get(0); }

    /** Les maisons n'ont plus de textes flottants : on retire ceux des anciennes versions dès qu'ils se chargent. */
    public static void entiteChargee(Entity e) {
        if (!(e instanceof net.minecraft.world.entity.Display.TextDisplay)) return;
        for (String t : e.entityTags())
            if (t.startsWith("noelmod_maison_")) { NoelMod.plus(1, e::discard); return; }
    }

    public static List<String> liste(MinecraftServer s) {
        charger(s);
        List<String> r = new ArrayList<>();
        for (Maison m : maisons) r.add("#" + m.id + " : " + m.origine[0] + " " + m.origine[1] + " " + m.origine[2]);
        return r;
    }

    // ------------------------------------------------------------------ tri

    /** Comestibles qui ont leur propre coffre (récoltes, butin) : jamais rangés avec les plats. */
    private static final Set<Item> RECOLTES = Set.of(Items.CARROT, Items.POTATO, Items.BEETROOT, Items.MELON_SLICE,
            Items.ROTTEN_FLESH, Items.SPIDER_EYE, Items.SWEET_BERRIES, Items.GLOW_BERRIES, Items.POISONOUS_POTATO,
            Items.CHORUS_FRUIT, Items.APPLE, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE, Items.GOLDEN_CARROT);

    /** Famille d'un objet (même famille = même coffre si aucun cadre identique). */
    static String famille(ItemStack st) {
        record T(TagKey<Item> tag, String nom) {}
        T[] tags = {
                new T(ItemTags.LOGS, "buches"), new T(ItemTags.PLANKS, "planches"), new T(ItemTags.SAPLINGS, "pousses"),
                new T(ItemTags.LEAVES, "feuilles"), new T(ItemTags.WOOL, "laine"), new T(ItemTags.SAND, "sable"),
                new T(ItemTags.STONE_BRICKS, "briques"), new T(ItemTags.TERRACOTTA, "terre_cuite"), new T(ItemTags.COALS, "charbon"),
                new T(ItemTags.ARROWS, "fleches"), new T(ItemTags.FISHES, "poissons"), new T(ItemTags.EGGS, "oeufs"),
                new T(ItemTags.CANDLES, "bougies"), new T(ItemTags.BANNERS, "bannieres"), new T(ItemTags.BEDS, "lits"),
                new T(ItemTags.BOATS, "bateaux"), new T(ItemTags.SWORDS, "armes"),
                new T(ItemTags.PICKAXES, "outils"), new T(ItemTags.AXES, "outils"), new T(ItemTags.SHOVELS, "outils"), new T(ItemTags.HOES, "outils"),
        };
        for (T t : tags) if (st.is(t.tag())) return t.nom();
        if (st.is(Items.BOW) || st.is(Items.CROSSBOW) || st.is(Items.TRIDENT) || st.is(Items.MACE)) return "armes";
        if (st.has(DataComponents.EQUIPPABLE) && st.has(DataComponents.MAX_DAMAGE)) return "armure";
        if (st.has(DataComponents.FOOD) && !RECOLTES.contains(st.getItem())) return "nourriture";
        if (st.getItem() instanceof BlockItem bi && bi.getBlock().defaultBlockState().is(BlockTags.BASE_STONE_OVERWORLD)) return "pierres";
        return null;
    }

    static void relire(ServerLevel level, Maison m) {
        AABB zone = new AABB(m.boite[0], m.boite[1], m.boite[2], m.boite[3] + 1, m.boite[4] + 1, m.boite[5] + 1);
        Set<BlockPos> depots = new HashSet<>();
        for (int[] d : m.depots) depots.add(new BlockPos(d[0], d[1], d[2]));
        List<BlockPos> coffres = new ArrayList<>();
        for (BlockPos q : BlockPos.betweenClosed(m.boite[0], m.boite[1], m.boite[2], m.boite[3], m.boite[4], m.boite[5])) {
            if (depots.contains(q)) continue;
            BlockEntity be = level.getBlockEntity(q);
            if (be instanceof Container && !(be instanceof HopperBlockEntity)) coffres.add(q.immutable());
        }
        Map<BlockPos, ItemStack> cadres = new HashMap<>();
        for (ItemFrame f : level.getEntitiesOfClass(ItemFrame.class, zone.inflate(1), f -> !f.getItem().isEmpty())) {
            BlockPos support = f.getPos().relative(f.getDirection().getOpposite());
            cadres.put(support, f.getItem());
        }
        m.coffres = coffres;
        m.cadres = cadres;
        m.relu = NoelMod.tick();
    }

    private static Container conteneur(ServerLevel level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        if (st.getBlock() instanceof ChestBlock cb) return ChestBlock.getContainer(cb, st, level, pos, true);
        return level.getBlockEntity(pos) instanceof Container c ? c : null;
    }

    /** Range une pile dans la salle : cadre identique → même famille → trop-plein. Renvoie le reste. */
    static ItemStack ranger(ServerLevel level, Maison m, ItemStack pile) {
        if (pile.isEmpty()) return pile;
        String fam = famille(pile);
        List<BlockPos> exacts = new ArrayList<>(), familles = new ArrayList<>(), divers = new ArrayList<>();
        for (BlockPos c : m.coffres) {
            ItemStack cadre = m.cadres.get(c);
            if (cadre == null) divers.add(c);
            else if (cadre.is(pile.getItem())) exacts.add(c);
            else if (fam != null && fam.equals(famille(cadre))) familles.add(c);
        }
        for (List<BlockPos> groupe : List.of(exacts, familles, divers)) {
            for (BlockPos c : groupe) {
                Container cont = conteneur(level, c);
                if (cont == null) continue;
                int avant = pile.getCount();
                pile = HopperBlockEntity.addItem(null, cont, pile, null);
                if (pile.getCount() != avant) cont.setChanged();
                if (pile.isEmpty()) return pile;
            }
        }
        return pile;
    }

    public static void tick(MinecraftServer s) {
        if (NoelMod.tick() % 10 != 0) return;
        charger(s);
        if (maisons.isEmpty()) return;
        ServerLevel level = s.overworld();
        for (Maison m : maisons) {
            BlockPos d0 = new BlockPos(m.depots.get(0)[0], m.depots.get(0)[1], m.depots.get(0)[2]);
            if (!level.isLoaded(d0)) continue;
            if (!m.sansTextes) {
                // anciennes versions : on retire les textes flottants au-dessus des coffres
                m.sansTextes = true;
                AABB z = new AABB(m.boite[0] - 2, m.boite[1] - 2, m.boite[2] - 2, m.boite[3] + 3, m.boite[4] + 12, m.boite[5] + 3);
                String tag = "noelmod_maison_" + m.id;
                for (Entity e : level.getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class, z, e -> e.entityTags().contains(tag)))
                    e.discard();
            }
            if (NoelMod.tick() - m.relu >= 100) relire(level, m);
            int budget = 9;
            for (int[] d : m.depots) {
                BlockPos dp = new BlockPos(d[0], d[1], d[2]);
                if (!level.isLoaded(dp) || !(level.getBlockEntity(dp) instanceof Container dep)) continue;
                boolean bouge = false;
                for (int i = 0; i < dep.getContainerSize() && budget > 0; i++) {
                    ItemStack st = dep.getItem(i);
                    if (st.isEmpty()) continue;
                    budget--;
                    int avant = st.getCount();
                    ItemStack reste = ranger(level, m, st.copy());
                    if (reste.getCount() != avant) {
                        dep.setItem(i, reste);
                        bouge = true;
                    }
                }
                if (bouge) {
                    dep.setChanged();
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, dp.getX() + 0.5, dp.getY() + 1.0, dp.getZ() + 0.5, 4, 0.25, 0.1, 0.25, 0.02);
                }
            }
        }
    }

    // ------------------------------------------------------------------ Maj + clic droit sur un dépôt

    public static InteractionResult utiliser(ServerPlayer p, InteractionHand main, BlockHitResult hit) {
        if (maisons == null || maisons.isEmpty()) return InteractionResult.PASS;
        BlockPos pos = hit.getBlockPos();
        // clic droit normal sur le dépôt de l'étage : terminal de recherche
        if (!p.isShiftKeyDown()) {
            if (main != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            for (Maison m : maisons)
                for (int[] d : m.depots)
                    if (d[1] >= m.origine[1] && pos.getX() == d[0] && pos.getY() == d[1] && pos.getZ() == d[2]) {
                        Terminal.ouvrir(p, m, pos.immutable());
                        return InteractionResult.SUCCESS;
                    }
            return InteractionResult.PASS;
        }
        if (main != InteractionHand.MAIN_HAND || !p.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        for (Maison m : maisons) {
            for (int[] d : m.depots) {
                if (pos.getX() != d[0] || pos.getY() != d[1] || pos.getZ() != d[2]) continue;
                ServerLevel level = (ServerLevel) p.level();
                relire(level, m);
                var inv = p.getInventory();
                int ranges = 0, restants = 0;
                for (int i = 9; i < 36; i++) {
                    ItemStack st = inv.getItem(i);
                    if (st.isEmpty()) continue;
                    int avant = st.getCount();
                    ItemStack reste = ranger(level, m, st.copy());
                    ranges += avant - reste.getCount();
                    restants += reste.getCount();
                    inv.setItem(i, reste);
                }
                if (ranges > 0) {
                    Fx.sonJoueur(p, SoundEvents.BARREL_CLOSE, 1f, 1.2f);
                    Fx.sonJoueur(p, SoundEvents.AMETHYST_BLOCK_CHIME, 0.6f, 1.6f);
                }
                Fx.actionBar(p, ranges > 0
                        ? "§a📦 " + ranges + " objets rangés dans la salle des coffres" + (restants > 0 ? " §7(" + restants + " sans place)" : "")
                        : restants > 0 ? "§cLa salle des coffres est pleine !" : "§7Rien à ranger (la barre rapide est gardée).");
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }
}
