package fr.mr1dridri.noel;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Flocons, titres de bienvenue, cloches de minuit, lutins zombies, feux d'artifice du 24-25. */
public final class Ambiance {
    private Ambiance() {}

    private static final String TAG_VU = "noelmod_vu";
    private static long dernierMinuit = -1;

    public static void auDemarrage(MinecraftServer s) {
        if (NoelMod.config.motdFestif && NoelMod.saisonActive()) {
            s.setMotd(NoelMod.config.motd);
        }
    }

    public static int joursAvantNoel() {
        LocalDate d = NoelMod.aujourdhui();
        LocalDate noel = LocalDate.of(d.getYear(), 12, 25);
        if (d.isAfter(noel)) noel = noel.plusYears(1);
        return (int) ChronoUnit.DAYS.between(d, noel);
    }

    public static String compteARebours() {
        int j = joursAvantNoel();
        if (j == 0) return "§c§lC'est Noël aujourd'hui ! 🎄";
        if (j == 1) return "§6C'est le réveillon : Noël c'est demain !";
        return "§fPlus que §e§l" + j + " §fjours avant Noël !";
    }

    public static void connexion(ServerPlayer p) {
        if (!NoelMod.saisonActive()) return;
        if (NoelMod.config.titreConnexion) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(15, 70, 20));
            p.connection.send(new ClientboundSetTitleTextPacket(Fx.txt("§c❄ §fJoyeux Noël §c❄")));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Fx.txt(compteARebours())));
        }
        NoelMod.plus(40, () -> {
            if (p.isRemoved()) return;
            Fx.msg(p, "§fBienvenue §e" + p.getPlainTextName() + "§f ! " + compteARebours());
            LocalDate d = NoelMod.aujourdhui();
            if (NoelMod.config.avent && d.getDayOfMonth() <= 25 && (d.getMonthValue() == 12 || NoelMod.config.actifToutLeTemps)
                    && !NoelMod.data.aOuvert(d.getYear(), p.getUUID().toString(), d.getDayOfMonth())) {
                Fx.msg(p, "§e🎁 La case du jour de ton calendrier de l'Avent t'attend : §f/avent");
            }
            if (NoelMod.config.quetes) Fx.msg(p, "§6📜 Tes quêtes du jour t'attendent : §f/quetes");
            Fx.msg(p, "§7Tape §f/noel §7pour voir tout ce qui t'attend.");
            Fx.sonJoueur(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.2f);
        });
    }

    public static void tick(MinecraftServer s) {
        if (!NoelMod.saisonActive()) return;
        long t = NoelMod.tick();

        // Flocons autour des joueurs qui sont dehors.
        if (NoelMod.config.flocons && t % 5 == 0) {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                ServerLevel lvl = p.level();
                if (lvl.dimension() != Level.OVERWORLD) continue;
                int top = lvl.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getBlockX(), p.getBlockZ());
                if (p.getY() + 1 < top) continue; // sous un toit / dans une grotte
                lvl.sendParticles(p, ParticleTypes.SNOWFLAKE, false, false, p.getX(), p.getY() + 8, p.getZ(), 12, 9, 3, 9, 0.01);
            }
        }

        ServerLevel ow = s.overworld();
        long jour = ow.getOverworldClockTime() % 24000L;

        // Cloches de minuit (heure du jeu).
        if (NoelMod.config.clochesMinuit && jour >= 18000 && jour < 18020 && t - dernierMinuit > 1000) {
            dernierMinuit = t;
            Fx.broadcast(s, "§e🔔 Minuit sonne... §7les lutins sont au travail !");
            for (int i = 0; i < 6; i++) {
                NoelMod.plus(i * 25, () -> {
                    for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                        Fx.son(p.level(), p.getX(), p.getY(), p.getZ(), SoundEvents.BELL_BLOCK, 0.6f, 1.0f);
                    }
                });
            }
        }

        // 24 et 25 décembre : feux d'artifice réguliers autour des joueurs.
        LocalDate d = NoelMod.aujourdhui();
        if (NoelMod.config.feuxArtificeNoel && d.getMonthValue() == 12 && (d.getDayOfMonth() == 24 || d.getDayOfMonth() == 25)
                && t % 2400 == 0) {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                for (int i = 0; i < 3; i++) {
                    final int k = i;
                    NoelMod.plus(i * 15, () -> Fx.feuArtifice(p.level(),
                            p.getX() + (p.getRandom().nextDouble() - 0.5) * 16, p.getY() + 1,
                            p.getZ() + (p.getRandom().nextDouble() - 0.5) * 16, 1 + k % 2));
                }
            }
        }
    }

    /** Lutins zombies : bonnet rouge sur certains zombies. Nettoyage des Pères Noël fantômes. */
    public static void entiteChargee(Entity e, ServerLevel level) {
        PereNoel.nettoyer(e);
        Grinch.nettoyer(e);
        Krampus.nettoyer(e);
        Rennes.charge(e);
        Lutins.charge(e);
        Bonshommes.charge(e);
        if (e.getType() != EntityTypes.ZOMBIE || !(e instanceof Mob mob)) return;
        if (e.entityTags().contains(TAG_VU)) return;
        e.addTag(TAG_VU);
        if (!NoelMod.saisonActive()) return;
        if (!mob.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) return;
        if (level.getRandom().nextDouble() < NoelMod.config.chanceZombieLutin) {
            mob.setItemSlot(EquipmentSlot.HEAD, Cadeaux.teint(Items.LEATHER_HELMET, "§cBonnet de lutin", Fx.ROUGE));
            mob.setDropChance(EquipmentSlot.HEAD, 0.1f);
        }
    }

    /** Petite chance qu'un monstre tué lâche un cadeau. */
    public static void mort(LivingEntity e, DamageSource source) {
        Grinch.mort(e, source);
        Krampus.mort(e, source);
        if (source.getEntity() instanceof ServerPlayer qp) Quetes.tue(qp, e);
        if (!NoelMod.saisonActive()) return;
        if (!(e instanceof Enemy) || !(source.getEntity() instanceof ServerPlayer tueur)) return;
        if (!(e.level() instanceof ServerLevel lvl)) return;
        if (lvl.getRandom().nextDouble() < NoelMod.config.chanceCadeauMonstre) {
            e.spawnAtLocation(lvl, Cadeaux.creer(Cadeaux.Type.MONSTRE, 0));
            Fx.actionBar(tueur, "§a🎁 Ce monstre avait volé un cadeau !");
            Fx.sonJoueur(tueur, SoundEvents.NOTE_BLOCK_CHIME.value(), 1f, 1.8f);
        }
    }
}
