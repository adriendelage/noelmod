package fr.mr1dridri.noel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/** Le Grinch vole des cadeaux et s'enfuit : l'attraper (le tuer) rend les cadeaux. */
public final class Grinch {
    private Grinch() {}

    public static final String TAG = "noelmod_grinch";
    private static final int VERT = 0x4CAF50;

    private static UUID id;

    /** L'entité actuellement présente (ou null). */
    public static net.minecraft.world.entity.Entity entite() {
        return id == null || niveau == null ? null : niveau.getEntity(id);
    }
    private static ServerLevel niveau;
    private static long fin;
    private static boolean nuitPrecedente;
    private static boolean prevu;

    private static final String[] MOQUERIES = {
            "Hé hé hé... vous ne m'attraperez jamais !",
            "Noël, c'est surfait !",
            "Ces cadeaux sont à MOI maintenant !",
            "Trop lents, les lutins !",
            "Je vais tout jeter du haut de la montagne !",
    };

    public static boolean present() {
        return id != null;
    }

    public static void tick(MinecraftServer s) {
        if (!NoelMod.config.grinch || !NoelMod.saisonActive()) {
            if (present()) fuite(s, false);
            return;
        }
        ServerLevel ow = s.overworld();
        boolean nuit = ow.isDarkOutside();
        RandomSource rnd = ow.getRandom();
        if (nuit && !nuitPrecedente && !present() && !prevu && rnd.nextDouble() < NoelMod.config.grinchChanceParNuit) {
            prevu = true;
            NoelMod.plus(1200 + rnd.nextInt(3600), () -> {
                prevu = false;
                List<ServerPlayer> joueurs = ow.players();
                if (!joueurs.isEmpty() && !present()) apparaitre(s, joueurs.get(rnd.nextInt(joueurs.size())));
            });
        }
        nuitPrecedente = nuit;

        if (!present()) return;
        Entity e = niveau.getEntity(id);
        if (e == null || e.isRemoved()) {
            reset();
            return;
        }
        if (NoelMod.tick() >= fin) {
            fuite(s, true);
            return;
        }
        if (!(e instanceof Zombie z)) return;
        if (NoelMod.tick() % 10 == 0) {
            ServerPlayer p = Outils.plusProche(niveau, z, 40, true);
            if (p != null) {
                Vec3 fuite = z.position().subtract(p.position()).multiply(1, 0, 1);
                if (fuite.lengthSqr() < 0.01) fuite = new Vec3(1, 0, 0);
                Vec3 cible = z.position().add(fuite.normalize().scale(10));
                z.getNavigation().moveTo(cible.x, cible.y, cible.z, 1.5);
            }
            niveau.sendParticles(ParticleTypes.HAPPY_VILLAGER, z.getX(), z.getY() + 1, z.getZ(), 3, 0.3, 0.5, 0.3, 0.05);
        }
        if (NoelMod.tick() % 200 == 0) {
            String m = MOQUERIES[niveau.getRandom().nextInt(MOQUERIES.length)];
            for (ServerPlayer p : niveau.players()) {
                if (p.distanceToSqr(z) < 48 * 48) p.sendSystemMessage(Fx.txt("§2<Le Grinch> §a" + m));
            }
            Fx.son(niveau, z.getX(), z.getY(), z.getZ(), SoundEvents.WITCH_CELEBRATE, 1f, 1.3f);
        }
    }

    public static boolean apparaitre(MinecraftServer s, ServerPlayer cible) {
        return apparaitre(s, cible.level(), cible.blockPosition(), cible.getPlainTextName());
    }

    public static boolean apparaitre(MinecraftServer s, ServerLevel level, BlockPos centre, String nomLieu) {
        if (present()) return false;
        BlockPos pos = Outils.solAutour(level, centre, 10, 16, level.getRandom());
        if (pos == null) pos = centre.offset(3, 0, 0);
        Zombie z = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.EVENT);
        if (z == null) return false;
        z.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        z.setCustomName(Fx.txt("§2§lLe Grinch"));
        z.setCustomNameVisible(true);
        z.setItemSlot(EquipmentSlot.HEAD, Cadeaux.teint(Items.LEATHER_HELMET, null, VERT)); // le casque l'empêche de brûler au soleil
        z.setItemSlot(EquipmentSlot.CHEST, Cadeaux.teint(Items.LEATHER_CHESTPLATE, null, VERT));
        z.setItemSlot(EquipmentSlot.LEGS, Cadeaux.teint(Items.LEATHER_LEGGINGS, null, VERT));
        z.setItemSlot(EquipmentSlot.FEET, Cadeaux.teint(Items.LEATHER_BOOTS, null, VERT));
        z.setItemSlot(EquipmentSlot.MAINHAND, Cadeaux.creer(Cadeaux.Type.PERE_NOEL, 0));
        for (EquipmentSlot slot : EquipmentSlot.values()) z.setDropChance(slot, 0f);
        var vie = z.getAttribute(Attributes.MAX_HEALTH);
        if (vie != null) vie.setBaseValue(40);
        z.setHealth(40);
        var vitesse = z.getAttribute(Attributes.MOVEMENT_SPEED);
        if (vitesse != null) vitesse.setBaseValue(0.3);
        z.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 600, 0));
        z.setPersistenceRequired();
        z.addTag(TAG);
        Outils.viderObjectifs(z, true, true);
        id = z.getUUID();
        niveau = level;
        if (!level.addFreshEntity(z)) {
            reset();
            return false;
        }
        Carte.balise(z, Carte.COUL_GRINCH);
        fin = NoelMod.tick() + NoelMod.config.grinchDureeSecondes * 20L;
        level.sendParticles(ParticleTypes.LARGE_SMOKE, z.getX(), z.getY() + 1, z.getZ(), 30, 0.5, 1, 0.5, 0.02);
        Fx.son(level, z.getX(), z.getY(), z.getZ(), SoundEvents.WITCH_CELEBRATE, 1.5f, 0.8f);
        Fx.broadcast(s, "§2§l😈 Le Grinch §r§aa volé des cadeaux près de §e" + nomLieu
                + "§a ! Attrapez-le avant qu'il ne s'échappe (§e" + NoelMod.config.grinchDureeSecondes / 60 + " min§a) — il brille dans le noir !");
        return true;
    }

    /** Appelé à la mort d'une entité. */
    public static void mort(LivingEntity e, DamageSource source) {
        if (!e.entityTags().contains(TAG) || !(e.level() instanceof ServerLevel lvl)) return;
        RandomSource rnd = lvl.getRandom();
        int n = 3 + rnd.nextInt(3);
        for (int i = 0; i < n; i++) e.spawnAtLocation(lvl, Cadeaux.creer(Cadeaux.Type.PERE_NOEL, 0));
        e.spawnAtLocation(lvl, Cadeaux.tirageRare(rnd).get(0));
        for (int i = 0; i < 3; i++) {
            final int k = i;
            NoelMod.plus(i * 8, () -> Fx.feuArtifice(lvl, e.getX() + k - 1, e.getY() + 1, e.getZ(), 1));
        }
        String qui = source.getEntity() instanceof ServerPlayer p ? p.getPlainTextName() : "quelqu'un";
        if (source.getEntity() instanceof ServerPlayer tueur) Flocons.ajouter(tueur, 25, "Grinch");
        Fx.broadcast(NoelMod.server, "§a🎉 §e" + qui + " §aa attrapé le Grinch ! Les §e" + n + " cadeaux §avolés sont récupérés !");
        reset();
    }

    public static void fuite(MinecraftServer s, boolean annonce) {
        if (present() && niveau != null) {
            Entity e = niveau.getEntity(id);
            if (e != null) {
                if (annonce) niveau.sendParticles(ParticleTypes.LARGE_SMOKE, e.getX(), e.getY() + 1, e.getZ(), 40, 0.5, 1, 0.5, 0.05);
                e.discard();
            }
            if (annonce) Fx.broadcast(s, "§2😈 Le Grinch s'est échappé avec les cadeaux... §7Il reviendra une autre nuit !");
        }
        reset();
    }

    public static void nettoyer(Entity e) {
        if (e.entityTags().contains(TAG) && !e.getUUID().equals(id)) NoelMod.plus(0, e::discard);
    }

    private static void reset() {
        id = null;
        niveau = null;
    }
}
