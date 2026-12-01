package fr.mr1dridri.noel;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Spawn des nouveaux joueurs : un chalet de Noël avec un guide (PNJ) qui explique les règles
 * et offre un kit de départ, un message de bienvenue et la commande /spawn.
 */
public final class Accueil {
    private Accueil() {}

    public static final String TAG_GUIDE = "noelmod_guide";
    private static final Map<UUID, Long> dernierSpawn = new HashMap<>();
    private static final Map<UUID, Long> dernierClic = new HashMap<>();
    private static long prochaineMusique = 0;

    // ------------------------------------------------------------------ construction du chalet

    /** Construit le chalet devant le joueur, place le guide et y fixe le point d'apparition du monde. */
    public static BlockPos construire(ServerPlayer p) {
        return construire(p.level(), p.blockPosition(), p.getDirection());
    }

    /** @param d direction vers laquelle s'étend le chalet (la porte fait face à l'opposé, vers {@code pied}) */
    public static BlockPos construire(ServerLevel level, BlockPos pied, Direction d) {
        Direction droite = d.getClockWise();
        BlockPos devant = pied.relative(d, 3);
        int y0 = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, devant.getX(), devant.getZ()) - 1;
        BlockPos o = new BlockPos(devant.getX(), y0, devant.getZ()); // coin avant-centre, niveau du plancher

        Batisseur b = new Batisseur(level, o, d, droite);

        // Dégagement du terrain
        for (int lx = -1; lx <= 9; lx++)
            for (int lz = -1; lz <= 8; lz++)
                for (int ly = 1; ly <= 12; ly++) b.vider(lx, ly, lz);

        BlockState planches = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState rondin = Blocks.SPRUCE_LOG.defaultBlockState();
        BlockState pierre = Blocks.STONE_BRICKS.defaultBlockState();

        // Plancher + fondations
        for (int lx = 0; lx <= 8; lx++)
            for (int lz = 0; lz <= 6; lz++) {
                b.pose(lx, 0, lz, planches);
                b.fondation(lx, lz);
            }
        // Murs
        for (int ly = 1; ly <= 3; ly++) {
            for (int lx = 0; lx <= 8; lx++) {
                b.pose(lx, ly, 0, (lx == 0 || lx == 8) ? rondin : planches);
                b.pose(lx, ly, 6, (lx == 0 || lx == 8) ? rondin : planches);
            }
            for (int lz = 1; lz <= 5; lz++) {
                b.pose(0, ly, lz, planches);
                b.pose(8, ly, lz, planches);
            }
        }
        for (int lx = 0; lx <= 8; lx++) { b.pose(lx, 4, 0, planches); b.pose(lx, 4, 6, planches); }
        // Fenêtres
        BlockState vitre = Blocks.GLASS_PANE.defaultBlockState();
        b.pose(2, 2, 0, vitre); b.pose(6, 2, 0, vitre);
        b.pose(2, 2, 6, vitre); b.pose(6, 2, 6, vitre);
        b.pose(0, 2, 3, vitre); b.pose(8, 2, 3, vitre);
        // Pignons
        int[][] pignon = {{4, 0, 6}, {5, 1, 5}, {6, 2, 4}, {7, 3, 3}};
        for (int[] g : pignon)
            for (int lz = g[1]; lz <= g[2]; lz++) { b.pose(0, g[0], lz, planches); b.pose(8, g[0], lz, planches); }
        // Toit à deux pans (escaliers d'épicéa) + faîtage
        int[][] pans = {{4, -1, 7}, {5, 0, 6}, {6, 1, 5}, {7, 2, 4}};
        for (int[] r : pans) {
            for (int lx = -1; lx <= 9; lx++) {
                b.pose(lx, r[0], r[1], Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, d));
                b.pose(lx, r[0], r[2], Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, d.getOpposite()));
            }
        }
        for (int lx = -1; lx <= 9; lx++) b.pose(lx, 8, 3, Blocks.SPRUCE_SLAB.defaultBlockState());
        // Cheminée à l'arrière + cheminée intérieure
        for (int ly = 0; ly <= 10; ly++) b.forcer(4, ly, 7, pierre);
        b.forcer(4, 11, 7, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true)); // fumée visible de loin
        b.forcer(3, 1, 6, pierre); b.forcer(5, 1, 6, pierre);
        b.forcer(3, 2, 6, pierre); b.forcer(4, 2, 6, pierre); b.forcer(5, 2, 6, pierre);
        b.forcer(4, 3, 6, pierre);
        b.forcer(4, 1, 6, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false));
        // Intérieur : tapis rouge, sapin, banc, bibliothèque, lumières
        for (int lx = 2; lx <= 6; lx++) for (int lz = 2; lz <= 4; lz++) b.pose(lx, 1, lz, Blocks.CARPET.red().defaultBlockState());
        BlockState feuille = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        b.pose(1, 1, 5, feuille); b.pose(1, 2, 5, feuille); b.pose(1, 3, 5, Blocks.GLOWSTONE.defaultBlockState());
        b.pose(2, 1, 5, Blocks.WOOL.red().defaultBlockState()); // cadeau au pied du sapin
        b.pose(1, 1, 4, Blocks.WOOL.lime().defaultBlockState());
        b.pose(6, 1, 5, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, d));
        b.pose(5, 1, 5, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, d));
        b.pose(7, 1, 5, Blocks.BOOKSHELF.defaultBlockState()); b.pose(7, 2, 5, Blocks.BOOKSHELF.defaultBlockState());
        b.pose(1, 1, 1, Blocks.SPRUCE_FENCE.defaultBlockState()); b.pose(1, 2, 1, Blocks.LANTERN.defaultBlockState());
        b.pose(7, 1, 1, Blocks.SPRUCE_FENCE.defaultBlockState()); b.pose(7, 2, 1, Blocks.LANTERN.defaultBlockState());
        b.pose(4, 7, 3, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true)); // sous le faîtage
        // Extérieur : lanternes de part et d'autre de la porte
        b.pose(2, 1, -1, Blocks.SPRUCE_FENCE.defaultBlockState()); b.pose(2, 2, -1, Blocks.LANTERN.defaultBlockState());
        b.pose(6, 1, -1, Blocks.SPRUCE_FENCE.defaultBlockState()); b.pose(6, 2, -1, Blocks.LANTERN.defaultBlockState());
        // Porte (posée en dernier, sans mise à jour des voisins)
        BlockState porte = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, d).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);
        b.forcerBrut(4, 1, 0, porte.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        b.forcerBrut(4, 2, 0, porte.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));

        // Guide
        retirerGuide(level);
        BlockPos posGuide = b.monde(4, 1, 4);
        Mannequin m = EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.EVENT);
        if (m != null) {
            float yaw = d.getOpposite().toYRot();
            m.snapTo(posGuide.getX() + 0.5, posGuide.getY() + 0.07, posGuide.getZ() + 0.5, yaw, 0);
            m.setYHeadRot(yaw);
            m.setYBodyRot(yaw);
            m.setCustomName(Fx.txt("§a§l🧝 Guide du serveur"));
            m.setCustomNameVisible(true);
            m.setPermanentlyInvulnerable(true);
            int vert = 0x2E7D32;
            m.setItemSlot(EquipmentSlot.HEAD, Cadeaux.teint(Items.LEATHER_HELMET, null, Fx.ROUGE));
            m.setItemSlot(EquipmentSlot.CHEST, Cadeaux.teint(Items.LEATHER_CHESTPLATE, null, vert));
            m.setItemSlot(EquipmentSlot.LEGS, Cadeaux.teint(Items.LEATHER_LEGGINGS, null, vert));
            m.setItemSlot(EquipmentSlot.FEET, Cadeaux.teint(Items.LEATHER_BOOTS, null, Fx.ROUGE));
            m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WRITABLE_BOOK));
            m.addTag(TAG_GUIDE);
            level.addFreshEntity(m);
            NoelMod.data.guide = m.getUUID().toString();
            // inamovible : on ne peut ni le pousser ni le déplacer
            level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(),
                    "data merge entity " + m.getUUID() + " {immovable:1b,PersistenceRequired:1b}");
        }

        // Enseigne flottante au-dessus de la porte
        Deco.retirer(level.getServer(), "noelmod_deco_chalet");
        BlockPos enseigne = b.monde(4, 5, -2);
        Deco.texte(level.getServer(), enseigne.getX() + 0.5, enseigne.getY(), enseigne.getZ() + 0.5,
                "[{text:\"❄ Chalet d'accueil ❄\",color:\"white\",bold:true},{text:\"\\nParle au guide à l'intérieur !\",color:\"green\",bold:false}]",
                1.4f, "noelmod_deco_chalet");
        BlockPos etoile = b.monde(4, 10, 3);
        Deco.etoile(level.getServer(), etoile.getX() + 0.5, etoile.getY() + 0.5, etoile.getZ() + 0.5, 1.2f, "noelmod_deco_chalet");

        // Point d'apparition : juste derrière la porte, regard vers le guide
        BlockPos spawn = b.monde(4, 1, 1);
        float yawSpawn = d.toYRot();
        NoelMod.data.spawnChalet = new int[]{spawn.getX(), spawn.getY(), spawn.getZ()};
        NoelMod.data.spawnYaw = yawSpawn;
        NoelMod.data.save();
        MinecraftServer s = level.getServer();
        var src = s.createCommandSourceStack().withSuppressedOutput();
        s.getCommands().performPrefixedCommand(src, "execute in minecraft:overworld run setworldspawn "
                + spawn.getX() + " " + spawn.getY() + " " + spawn.getZ() + " " + yawSpawn + " 0");
        s.getCommands().performPrefixedCommand(src, "gamerule respawn_radius 0");
        s.getCommands().performPrefixedCommand(src, "gamerule spawnRadius 0");
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, spawn.getX() + 0.5, spawn.getY() + 1, spawn.getZ() + 0.5, 40, 3, 2, 3, 0.1);
        return spawn;
    }

    private static void retirerGuide(ServerLevel level) {
        if (NoelMod.data.guide == null) return;
        Entity e = level.getEntity(UUID.fromString(NoelMod.data.guide));
        if (e != null) e.discard();
        NoelMod.data.guide = null;
    }

    /** Pose de blocs en coordonnées locales du chalet (lx = largeur 0..8, lz = profondeur 0..6). */
    private record Batisseur(ServerLevel level, BlockPos o, Direction avant, Direction droite) {
        BlockPos monde(int lx, int ly, int lz) {
            return o.relative(droite, lx - 4).relative(avant, lz).above(ly);
        }

        void vider(int lx, int ly, int lz) {
            BlockPos p = monde(lx, ly, lz);
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }

        void pose(int lx, int ly, int lz, BlockState st) {
            level.setBlock(monde(lx, ly, lz), st, Block.UPDATE_ALL);
        }

        void forcer(int lx, int ly, int lz, BlockState st) {
            pose(lx, ly, lz, st);
        }

        void forcerBrut(int lx, int ly, int lz, BlockState st) {
            level.setBlock(monde(lx, ly, lz), st, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }

        void fondation(int lx, int lz) {
            for (int ly = -1; ly >= -8; ly--) {
                BlockPos p = monde(lx, ly, lz);
                BlockState st = level.getBlockState(p);
                if (!st.isAir() && !st.canBeReplaced() && st.getFluidState().isEmpty()) return;
                level.setBlock(p, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    // ------------------------------------------------------------------ guide, règles, bienvenue

    /** Applique l'immobilité au guide existant (chalet construit avec une ancienne version). */
    public static void proteger(MinecraftServer s) {
        if (NoelMod.data == null || NoelMod.data.guide == null) return;
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),
                "data merge entity " + NoelMod.data.guide + " {immovable:1b,PersistenceRequired:1b}");
    }

    public static void tick(MinecraftServer s) {
        if (NoelMod.tick() % 200 == 20) proteger(s);
        if (NoelMod.data == null || NoelMod.data.guide == null || NoelMod.tick() % 10 != 0) return;
        ServerLevel ow = s.overworld();
        Entity e = ow.getEntity(UUID.fromString(NoelMod.data.guide));
        if (!(e instanceof Mannequin m)) return;
        if (NoelMod.config.musiqueChalet && NoelMod.tick() >= prochaineMusique && Outils.plusProche(ow, m, 16, false) != null) {
            var chant = Musique.auHasard(ow.getRandom());
            int duree = Musique.jouerIci(ow, m.getX(), m.getY() + 1, m.getZ(), chant);
            prochaineMusique = NoelMod.tick() + duree + 1200;
        }
        ServerPlayer p = Outils.plusProche(ow, m, 8, false);
        if (p != null) {
            m.lookAt(EntityAnchorArgument.Anchor.EYES, p.getEyePosition());
            m.setYHeadRot(m.getYRot());
            m.setYBodyRot(m.getYRot());
        }
    }

    public static boolean estGuide(Entity e) {
        return e.entityTags().contains(TAG_GUIDE);
    }

    public static void parlerAuGuide(ServerPlayer p) {
        Long der = dernierClic.put(p.getUUID(), NoelMod.tick());
        if (der != null && NoelMod.tick() - der < 10) return; // double paquet du client
        afficherRegles(p);
        String id = p.getUUID().toString();
        if (NoelMod.config.kitBienvenue && NoelMod.data.kitDonne.add(id)) {
            NoelMod.data.save();
            NoelMod.plus(20, () -> {
                p.sendSystemMessage(Fx.txt("§a<🧝 Guide> §fEt voici de quoi bien démarrer. Bonne aventure, et joyeux Noël !"));
                Cadeaux.donner(p, new ItemStack(Items.STONE_SWORD));
                Cadeaux.donner(p, new ItemStack(Items.STONE_PICKAXE));
                Cadeaux.donner(p, new ItemStack(Items.STONE_AXE));
                Cadeaux.donner(p, new ItemStack(Items.BREAD, 16));
                Cadeaux.donner(p, new ItemStack(Items.TORCH, 32));
                Cadeaux.donner(p, Cadeaux.creer(Cadeaux.Type.PERE_NOEL, 0));
                Fx.sonJoueur(p, SoundEvents.PLAYER_LEVELUP, 0.7f, 1.4f);
            });
        }
    }

    public static void afficherRegles(ServerPlayer p) {
        StringBuilder sb = new StringBuilder("§a§l🧝 Guide du serveur §r§7— " + NoelMod.config.nomServeur + "\n");
        sb.append("§fBienvenue §e").append(p.getPlainTextName()).append("§f ! Voici les règles :\n");
        int i = 1;
        for (String r : NoelMod.config.regles) sb.append("§6").append(i++).append(". §f").append(r).append('\n');
        sb.append("§7Revois-les quand tu veux avec §e/regles§7. Retour au chalet : §e/spawn§7. Animations de Noël : §e/noel§7. Minimap : §e/carte§7. Montures : §e/monture");
        p.sendSystemMessage(Fx.txt(sb.toString()));
        Fx.sonJoueur(p, SoundEvents.VILLAGER_YES, 0.8f, 1.3f);
    }

    /** À la connexion : accueil spécial pour les nouveaux joueurs. */
    public static void connexion(ServerPlayer p) {
        String id = p.getUUID().toString();
        if (!NoelMod.data.connus.add(id)) return;
        NoelMod.data.save();
        NoelMod.plus(120, () -> {
            if (p.isRemoved()) return;
            Reveillon.titre(p, "§a§lBienvenue !", "§fParle au §aguide §fdans le chalet 🧝 (clic droit)", 10, 80, 20);
            Fx.broadcast(p.level().getServer(), "§a🎉 Souhaitez la bienvenue à §e" + p.getPlainTextName() + "§a, nouveau sur le serveur !");
            Fx.feuArtifice(p.level(), p.getX(), p.getY() + 1, p.getZ(), 1);
        });
    }

    /** /spawn : retour au chalet (toutes les 30 s max). */
    public static void spawn(ServerPlayer p) {
        if (!NoelMod.config.commandeSpawn) {
            Fx.msg(p, "§7La commande /spawn est désactivée.");
            return;
        }
        Long der = dernierSpawn.get(p.getUUID());
        if (der != null && NoelMod.tick() - der < 600) {
            Fx.msg(p, "§7Attends encore " + (600 - (NoelMod.tick() - der)) / 20 + " s avant de refaire /spawn.");
            return;
        }
        dernierSpawn.put(p.getUUID(), NoelMod.tick());
        ServerLevel ow = p.level().getServer().overworld();
        BlockPos sp;
        float yaw = 0;
        if (NoelMod.data.spawnChalet != null) {
            int[] c = NoelMod.data.spawnChalet;
            sp = new BlockPos(c[0], c[1], c[2]);
            yaw = NoelMod.data.spawnYaw;
        } else {
            sp = ow.getRespawnData().pos();
        }
        p.teleportTo(ow, sp.getX() + 0.5, sp.getY(), sp.getZ() + 0.5, java.util.Set.of(), yaw, 0f, true);
        Fx.sonJoueur(p, SoundEvents.ENDERMAN_TELEPORT, 0.6f, 1.2f);
    }
}
