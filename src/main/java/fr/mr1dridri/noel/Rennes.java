package fr.mr1dridri.noel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Troupeaux de rennes (chevaux apprivoisables) ; Rudolph a le nez rouge qui brille. */
public final class Rennes {
    private Rennes() {}

    public static final String TAG = "noelmod_renne";
    public static final String TAG_RUDOLPH = "noelmod_rudolph";
    private static final String[] NOMS = {"Tornade", "Danseur", "Furie", "Fringant", "Comète", "Cupidon", "Tonnerre", "Éclair"};
    private static final DustParticleOptions NEZ = new DustParticleOptions(0xFF1A1A, 1.3f);

    private static final Set<UUID> rennes = new HashSet<>();
    private static final Set<UUID> rudolphs = new HashSet<>();

    public static void charge(Entity e) {
        if (e.entityTags().contains(TAG)) rennes.add(e.getUUID());
        if (e.entityTags().contains(TAG_RUDOLPH)) rudolphs.add(e.getUUID());
    }

    public static void tick(MinecraftServer s) {
        ServerLevel ow = s.overworld();
        long t = NoelMod.tick();
        if (t % 4 == 0 && !rudolphs.isEmpty()) {
            for (UUID id : new ArrayList<>(rudolphs)) {
                Entity e = ow.getEntity(id);
                if (e == null) continue; // déchargé
                if (e.isRemoved()) { rudolphs.remove(id); continue; }
                Vec3 regard = Vec3.directionFromRotation(0, e.getYRot());
                ow.sendParticles(NEZ, e.getX() + regard.x * 1.15, e.getY() + 1.45, e.getZ() + regard.z * 1.15, 1, 0.03, 0.03, 0.03, 0);
            }
        }
        if (t % 1200 != 600 || !NoelMod.config.rennes || !NoelMod.saisonActive()) return;
        rennes.removeIf(id -> { Entity e = ow.getEntity(id); return e != null && e.isRemoved(); });
        List<ServerPlayer> joueurs = ow.players();
        if (joueurs.isEmpty() || rennes.size() >= NoelMod.config.rennesMax) return;
        RandomSource rnd = ow.getRandom();
        if (rnd.nextFloat() < 0.3f) troupeau(ow, joueurs.get(rnd.nextInt(joueurs.size())).blockPosition(), false);
    }

    /** Fait apparaître un troupeau de 3 à 5 rennes entre 30 et 50 blocs. */
    public static int troupeau(ServerLevel level, BlockPos pres, boolean proche) {
        RandomSource rnd = level.getRandom();
        BlockPos centre = Outils.solAutour(level, pres, proche ? 6 : 30, proche ? 12 : 50, rnd);
        if (centre == null) return 0;
        int n = 3 + rnd.nextInt(3);
        List<String> noms = new ArrayList<>(List.of(NOMS));
        java.util.Collections.shuffle(noms, new java.util.Random(rnd.nextLong()));
        boolean rudolph = rudolphs.isEmpty();
        int poses = 0;
        for (int i = 0; i < n; i++) {
            BlockPos p = Outils.solAutour(level, centre, 0, 4, rnd);
            if (p == null) p = centre;
            Horse h = EntityTypes.HORSE.create(level, EntitySpawnReason.EVENT);
            if (h == null) continue;
            h.snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, rnd.nextFloat() * 360, 0);
            boolean estRudolph = rudolph && i == 0;
            h.setCustomName(Fx.txt(estRudolph ? "§c§lRudolph" : "§6" + noms.get(i % noms.size())));
            h.setCustomNameVisible(true);
            h.setPersistenceRequired();
            h.addTag(TAG);
            if (estRudolph) h.addTag(TAG_RUDOLPH);
            if (level.addFreshEntity(h)) {
                rennes.add(h.getUUID());
                if (estRudolph) rudolphs.add(h.getUUID());
                poses++;
            }
        }
        if (poses > 0) {
            for (ServerPlayer p : level.players()) {
                if (p.blockPosition().distSqr(centre) < 80 * 80) {
                    Fx.actionBar(p, "§6🦌 Un troupeau de rennes passe dans les environs" + (rudolph ? " §c(Rudolph est avec eux !)" : "") + "§6...");
                    Fx.sonJoueur(p, SoundEvents.HORSE_AMBIENT, 0.6f, 1.2f);
                }
            }
        }
        return poses;
    }
}
