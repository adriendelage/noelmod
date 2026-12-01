package fr.mr1dridri.noel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Vex;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Le Krampus : boss hebdomadaire à affronter à plusieurs, barre de vie, lutins maléfiques, butin pour chaque participant. */
public final class Krampus {
    private Krampus() {}

    public static final String TAG = "noelmod_krampus";
    private static UUID id;

    /** L'entité actuellement présente (ou null). */
    public static net.minecraft.world.entity.Entity entite() {
        return id == null || niveau == null ? null : niveau.getEntity(id);
    }
    private static ServerLevel niveau;
    private static long fin;
    private static ServerBossEvent barre;
    private static final Map<UUID, Float> degats = new HashMap<>();
    private static final Map<UUID, String> noms = new HashMap<>();
    private static boolean annonce;

    public static boolean present() {
        return id != null;
    }

    public static void tick(MinecraftServer s) {
        long t = NoelMod.tick();
        // Rendez-vous hebdomadaire automatique
        if (t % 200 == 50 && NoelMod.config.krampus && NoelMod.saisonActive() && !present() && !annonce
                && !s.getPlayerList().getPlayers().isEmpty()) {
            LocalDateTime now = LocalDateTime.now();
            String semaine = now.getYear() + "-S" + now.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
            DayOfWeek jour = DayOfWeek.valueOf(NoelMod.config.krampusJour.toUpperCase());
            if (now.getDayOfWeek() == jour && now.getHour() >= NoelMod.config.krampusHeure && !semaine.equals(NoelMod.data.krampusSemaine)) {
                NoelMod.data.krampusSemaine = semaine;
                NoelMod.data.save();
                ServerLevel ow = s.overworld();
                BlockPos spawn = ow.getRespawnData().pos();
                BlockPos lieu = Outils.solAutour(ow, spawn, 35, 50, ow.getRandom());
                if (lieu == null) lieu = spawn.offset(40, 0, 0);
                final BlockPos l = lieu;
                annonce = true;
                Fx.broadcast(s, "§4§l👹 LE KRAMPUS ARRIVE ! §r§cIl apparaîtra dans §e2 minutes §cen §e" + l.getX() + " " + l.getY() + " " + l.getZ()
                        + " §c(près du spawn). Rassemblez-vous et équipez-vous !");
                for (ServerPlayer p : s.getPlayerList().getPlayers()) Fx.sonJoueur(p, SoundEvents.RAVAGER_ROAR, 0.6f, 0.6f);
                NoelMod.plus(1800, () -> Fx.broadcast(s, "§4👹 Le Krampus arrive dans §e30 secondes§4..."));
                NoelMod.plus(2400, () -> {
                    annonce = false;
                    apparaitre(s, ow, l);
                });
            }
        }

        if (!present()) return;
        if (t >= fin) {
            repartir(s);
            return;
        }
        Entity e = niveau.getEntity(id);
        if (!(e instanceof Ravager r) || e.isRemoved()) return; // chunk déchargé : on attend
        if (t % 20 == 0) {
            barre.setProgress(Math.max(0f, r.getHealth() / r.getMaxHealth()));
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                boolean proche = p.level() == niveau && p.distanceToSqr(r) < 96 * 96;
                if (proche) barre.addPlayer(p);
                else barre.removePlayer(p);
            }
            niveau.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, r.getX(), r.getY() + 2.5, r.getZ(), 6, 0.8, 0.5, 0.8, 0.02);
        }
        if (t % 500 == 0) invoquerLutins(r);
    }

    public static boolean apparaitre(MinecraftServer s, ServerLevel level, BlockPos pos) {
        if (present()) return false;
        Ravager r = EntityTypes.RAVAGER.create(level, EntitySpawnReason.EVENT);
        if (r == null) return false;
        r.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
        r.setCustomName(Fx.txt("§4§l👹 Krampus"));
        r.setCustomNameVisible(true);
        var vie = r.getAttribute(Attributes.MAX_HEALTH);
        if (vie != null) vie.setBaseValue(NoelMod.config.krampusVie);
        r.setHealth(NoelMod.config.krampusVie);
        var attaque = r.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attaque != null) attaque.setBaseValue(9);
        r.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 900, 0));
        r.setPersistenceRequired();
        r.addTag(TAG);
        id = r.getUUID();
        niveau = level;
        if (!level.addFreshEntity(r)) {
            id = null;
            return false;
        }
        Carte.balise(r, Carte.COUL_KRAMPUS);
        fin = NoelMod.tick() + NoelMod.config.krampusDureeMinutes * 1200L;
        degats.clear();
        noms.clear();
        barre = new ServerBossEvent(UUID.randomUUID(), Fx.txt("§4§l👹 Krampus"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, r.getX(), r.getY() + 1, r.getZ(), 80, 1.5, 1.5, 1.5, 0.05);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, r.getX(), r.getY() + 1, r.getZ(), 60, 1.5, 1.5, 1.5, 0.05);
        Fx.son(level, r.getX(), r.getY(), r.getZ(), SoundEvents.WITHER_SPAWN, 2f, 0.8f);
        Fx.broadcast(s, "§4§l👹 LE KRAMPUS EST LÀ ! §r§c(" + pos.getX() + " " + pos.getY() + " " + pos.getZ() + ") Battez-le en §e"
                + NoelMod.config.krampusDureeMinutes + " min §cpour récupérer les cadeaux qu'il a volés !");
        return true;
    }

    private static void invoquerLutins(Ravager r) {
        RandomSource rnd = niveau.getRandom();
        Fx.son(niveau, r.getX(), r.getY(), r.getZ(), SoundEvents.EVOKER_PREPARE_SUMMON, 1.5f, 0.7f);
        Fx.son(niveau, r.getX(), r.getY(), r.getZ(), SoundEvents.RAVAGER_ROAR, 1.5f, 0.8f);
        for (int i = 0; i < 3; i++) {
            Vex v = EntityTypes.VEX.create(niveau, EntitySpawnReason.EVENT);
            if (v == null) continue;
            v.snapTo(r.getX() + rnd.nextGaussian(), r.getY() + 2, r.getZ() + rnd.nextGaussian(), 0, 0);
            v.setCustomName(Fx.txt("§cLutin maléfique"));
            v.setLimitedLife(20 * 25);
            niveau.addFreshEntity(v);
        }
    }

    /** Dégâts subis par une entité : on note qui frappe le Krampus. */
    public static void degat(LivingEntity e, DamageSource source, float subis) {
        if (!present() || !e.getUUID().equals(id) || subis <= 0) return;
        if (source.getEntity() instanceof ServerPlayer p) {
            degats.merge(p.getUUID(), subis, Float::sum);
            noms.put(p.getUUID(), p.getPlainTextName());
        }
    }

    public static void mort(LivingEntity e, DamageSource source) {
        if (!e.entityTags().contains(TAG) || !e.getUUID().equals(id)) return;
        MinecraftServer s = NoelMod.server;
        List<Map.Entry<UUID, Float>> l = new ArrayList<>(degats.entrySet());
        l.sort((a, b) -> Float.compare(b.getValue(), a.getValue()));
        StringBuilder sb = new StringBuilder(l.isEmpty() ? "§6§l🎉 Le Krampus est vaincu !"
                : "§6§l🎉 Le Krampus est vaincu ! §r§6Les cadeaux volés sont rendus à §e" + l.size() + " §6participant(s) :");
        for (int i = 0; i < l.size(); i++) {
            UUID u = l.get(i).getKey();
            if (i < 3) sb.append("\n §e").append(i + 1).append(". §f").append(noms.get(u)).append(" §7— ").append(Math.round(l.get(i).getValue())).append(" dégâts");
            ServerPlayer p = s.getPlayerList().getPlayer(u);
            if (p == null) continue;
            for (int k = 0; k < 3; k++) Cadeaux.donner(p, Cadeaux.creer(Cadeaux.Type.PERE_NOEL, 0));
            Cadeaux.tirageRare(p.getRandom()).forEach(it -> Cadeaux.donner(p, it));
            Flocons.ajouter(p, i == 0 ? 30 : 15, "Krampus");
            if (i == 0) {
                Cadeaux.donner(p, Cadeaux.creer(Cadeaux.Type.BATAILLE, 0));
                Cadeaux.donner(p, Cadeaux.creer(Cadeaux.Type.BATAILLE, 0));
            }
        }
        s.getPlayerList().broadcastSystemMessage(Fx.txt(sb.toString()), false);
        if (e.level() instanceof ServerLevel lvl) {
            for (int i = 0; i < 6; i++) {
                final int k = i;
                NoelMod.plus(i * 8, () -> Fx.feuArtifice(lvl, e.getX() + (k % 3 - 1) * 3, e.getY() + 1, e.getZ() + (k % 2 == 0 ? 3 : -3), 1));
            }
        }
        reset();
    }

    public static void repartir(MinecraftServer s) {
        if (present() && niveau != null) {
            Entity e = niveau.getEntity(id);
            if (e != null) {
                niveau.sendParticles(ParticleTypes.LARGE_SMOKE, e.getX(), e.getY() + 1, e.getZ(), 80, 1.5, 1.5, 1.5, 0.05);
                e.discard();
            }
            Fx.broadcast(s, "§4👹 Le Krampus repart dans ses montagnes avec les cadeaux... §7Il reviendra la semaine prochaine !");
        }
        reset();
    }

    public static void nettoyer(Entity e) {
        if (e.entityTags().contains(TAG) && !e.getUUID().equals(id)) NoelMod.plus(0, e::discard);
    }

    private static void reset() {
        id = null;
        niveau = null;
        if (barre != null) {
            barre.removeAllPlayers();
            barre = null;
        }
        degats.clear();
    }
}
