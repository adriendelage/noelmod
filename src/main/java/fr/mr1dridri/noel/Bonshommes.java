package fr.mr1dridri.noel;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.golem.SnowGolem;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Bonshommes de neige vivants qui lancent des boules de neige (inoffensives) sur les joueurs pour jouer. */
public final class Bonshommes {
    private Bonshommes() {}

    public static final String TAG = "noelmod_bonhomme";
    private static final Set<UUID> bonshommes = new HashSet<>();

    public static void charge(Entity e) {
        if (e.entityTags().contains(TAG) && e instanceof SnowGolem g) {
            bonshommes.add(e.getUUID());
            Outils.viderObjectifs(g, false, true); // les objectifs ne sont pas sauvegardés : on refait le ménage au chargement
        }
    }

    public static void tick(MinecraftServer s) {
        ServerLevel ow = s.overworld();
        long t = NoelMod.tick();
        if (t % 40 == 0 && !bonshommes.isEmpty()) {
            for (UUID id : new ArrayList<>(bonshommes)) {
                Entity e = ow.getEntity(id);
                if (e == null) continue;
                if (e.isRemoved()) { bonshommes.remove(id); continue; }
                if (e instanceof SnowGolem g) g.setTarget(Outils.plusProche(ow, g, 10, true));
            }
        }
        if (t % 600 != 200 || !NoelMod.config.bonshommes || !NoelMod.saisonActive()) return;
        List<ServerPlayer> joueurs = ow.players();
        if (joueurs.isEmpty() || bonshommes.size() >= NoelMod.config.bonshommesMax) return;
        RandomSource rnd = ow.getRandom();
        if (rnd.nextFloat() < 0.35f) apparaitre(ow, joueurs.get(rnd.nextInt(joueurs.size())).blockPosition(), 12, 24);
    }

    public static boolean apparaitre(ServerLevel level, BlockPos pres, int min, int max) {
        RandomSource rnd = level.getRandom();
        BlockPos p = Outils.solAutour(level, pres, min, max, rnd);
        if (p == null) return false;
        if (level.getBiome(p).value().getBaseTemperature() > 1.0f) return false; // il fondrait (désert, savane...)
        SnowGolem g = EntityTypes.SNOW_GOLEM.create(level, EntitySpawnReason.EVENT);
        if (g == null) return false;
        g.snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, rnd.nextFloat() * 360, 0);
        g.setCustomName(Fx.txt("§f⛄ Bonhomme de neige"));
        g.setCustomNameVisible(true);
        g.setPersistenceRequired();
        g.addTag(TAG);
        Outils.viderObjectifs(g, false, true);
        if (!level.addFreshEntity(g)) return false;
        bonshommes.add(g.getUUID());
        Fx.flocons(level, g.getX(), g.getY() + 1, g.getZ(), 20, 0.6);
        return true;
    }
}
