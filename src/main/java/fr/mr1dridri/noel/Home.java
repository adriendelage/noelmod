package fr.mr1dridri.noel;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * /home : retour à son lit (ou à son ancre de réapparition, sans consommer de charge).
 * Petit temps de préparation annulé si on bouge ou si on prend des dégâts (pas d'évasion en plein combat),
 * puis délai de recharge.
 */
public final class Home {
    private Home() {}

    private record Attente(Vec3 depart, float vie, long fin) {}

    private static final Map<UUID, Attente> enCours = new HashMap<>();
    private static final Map<UUID, Long> dernier = new HashMap<>();

    public static void demander(ServerPlayer p) {
        var c = NoelMod.config;
        if (!c.commandeHome) { Fx.msg(p, "§7La commande /home est désactivée."); return; }
        if (enCours.containsKey(p.getUUID())) { Fx.msg(p, "§7Téléportation déjà en préparation…"); return; }
        if (p.getRespawnConfig() == null) {
            Fx.msg(p, "§7Tu n'as pas encore de lit. Dors (ou clique) dans un lit pour le définir. §8(/spawn : chalet)");
            return;
        }
        Long der = dernier.get(p.getUUID());
        long recharge = c.homeRechargeSecondes * 20L;
        if (der != null && NoelMod.tick() - der < recharge && !estOp(p)) {
            Fx.msg(p, "§7Attends encore §f" + (recharge - (NoelMod.tick() - der) + 19) / 20 + " s§7 avant de refaire /home.");
            return;
        }
        int attente = Math.max(0, c.homeAttenteSecondes);
        if (attente == 0) { teleporter(p); return; }
        enCours.put(p.getUUID(), new Attente(p.position(), p.getHealth(), NoelMod.tick() + attente * 20L));
        Fx.actionBar(p, "§e🛏 Retour au lit dans §f" + attente + " s§e… ne bouge pas !");
        Fx.sonJoueur(p, SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f, 1.2f);
    }

    public static void tick(MinecraftServer s) {
        if (enCours.isEmpty()) return;
        long t = NoelMod.tick();
        Iterator<Map.Entry<UUID, Attente>> it = enCours.entrySet().iterator();
        while (it.hasNext()) {
            var en = it.next();
            Attente a = en.getValue();
            ServerPlayer p = s.getPlayerList().getPlayer(en.getKey());
            if (p == null || !p.isAlive()) { it.remove(); continue; }
            if (p.position().distanceToSqr(a.depart()) > 0.6 * 0.6 && !p.isPassenger()
                    || p.isPassenger() && p.position().distanceToSqr(a.depart()) > 2.0) {
                it.remove();
                Fx.actionBar(p, "§c✖ Téléportation annulée : tu as bougé.");
                continue;
            }
            if (p.getHealth() < a.vie()) {
                it.remove();
                Fx.actionBar(p, "§c✖ Téléportation annulée : tu as été touché.");
                continue;
            }
            long reste = a.fin() - t;
            if (reste <= 0) {
                it.remove();
                teleporter(p);
            } else {
                if (reste % 20 == 0) Fx.actionBar(p, "§e🛏 Retour au lit dans §f" + reste / 20 + " s§e… ne bouge pas !");
                if (t % 4 == 0 && p.level() instanceof ServerLevel l)
                    l.sendParticles(ParticleTypes.PORTAL, p.getX(), p.getY() + 1, p.getZ(), 6, 0.4, 0.6, 0.4, 0.3);
            }
        }
    }

    private static void teleporter(ServerPlayer p) {
        TeleportTransition tr = p.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING);
        if (tr == null || tr.missingRespawnBlock()) {
            Fx.msg(p, "§cTon lit a disparu ou est bloqué. §7Pose-en un nouveau et dors dedans. §8(/spawn : chalet)");
            return;
        }
        if (p.isPassenger()) {
            Montures.renvoyer(p, false);
            p.stopRiding();
        }
        if (p.level() instanceof ServerLevel l)
            l.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 30, 0.4, 0.8, 0.4, 0.05);
        p.teleport(tr);
        p.fallDistance = 0;
        dernier.put(p.getUUID(), NoelMod.tick());
        if (p.level() instanceof ServerLevel l) {
            l.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 30, 0.4, 0.8, 0.4, 0.05);
            Fx.flocons(l, p.getX(), p.getY() + 1.5, p.getZ(), 20, 1);
        }
        Fx.sonJoueur(p, SoundEvents.ENDERMAN_TELEPORT, 0.6f, 1.2f);
        Fx.actionBar(p, "§a🛏 Te voilà chez toi. Bonne nuit !");
    }

    public static void deconnexion(ServerPlayer p) {
        enCours.remove(p.getUUID());
    }

    private static boolean estOp(ServerPlayer p) {
        return net.minecraft.commands.Commands.hasPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS).test(p.createCommandSourceStack());
    }
}
