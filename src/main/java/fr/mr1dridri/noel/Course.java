package fr.mr1dridri.noel;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Course de traîneaux (bateaux sur glace) : les admins fixent le départ et l'arrivée,
 * /course go lance le chrono, classement des meilleurs temps.
 */
public final class Course {
    private Course() {}

    private static final Map<UUID, Long> depart = new HashMap<>(); // UUID -> tick de départ (après le compte à rebours)
    private static final double RAYON = 5;

    private static BlockPos pos(int[] p) {
        return p == null ? null : new BlockPos(p[0], p[1], p[2]);
    }

    public static void definir(ServerPlayer p, boolean arrivee) {
        int[] c = {p.getBlockX(), p.getBlockY(), p.getBlockZ()};
        if (arrivee) NoelMod.data.courseArrivee = c;
        else NoelMod.data.courseDepart = c;
        NoelMod.data.save();
        Fx.msg(p, "§a" + (arrivee ? "Arrivée" : "Départ") + " de la course fixé(e) ici §7(" + c[0] + " " + c[1] + " " + c[2] + ", rayon " + (int) RAYON + ")");
    }

    public static void go(ServerPlayer p) {
        BlockPos d = pos(NoelMod.data.courseDepart), a = pos(NoelMod.data.courseArrivee);
        if (d == null || a == null) {
            Fx.msg(p, "§7La piste n'est pas encore prête (un admin doit faire §f/course depart§7 et §f/course arrivee§7).");
            return;
        }
        if (!(p.getVehicle() instanceof AbstractBoat)) {
            Fx.msg(p, "§7Monte dans un bateau (ton traîneau !) avant de lancer la course.");
            return;
        }
        if (p.blockPosition().distSqr(d) > RAYON * RAYON * 4) {
            Fx.msg(p, "§7Place-toi sur la ligne de départ §7(" + d.getX() + " " + d.getY() + " " + d.getZ() + ").");
            return;
        }
        if (depart.containsKey(p.getUUID())) {
            Fx.msg(p, "§7Ta course est déjà lancée !");
            return;
        }
        depart.put(p.getUUID(), Long.MAX_VALUE);
        for (int i = 3; i >= 1; i--) {
            final int n = i;
            NoelMod.plus((3 - i) * 20, () -> {
                Reveillon.titre(p, "§e§l" + n, "§fPrêt ?", 0, 20, 0);
                Fx.sonJoueur(p, SoundEvents.NOTE_BLOCK_HARP.value(), 1f, 1f);
            });
        }
        NoelMod.plus(60, () -> {
            if (!depart.containsKey(p.getUUID())) return;
            depart.put(p.getUUID(), NoelMod.tick());
            Reveillon.titre(p, "§a§lPARTEZ !", "§f🛷 Direction la ligne d'arrivée", 0, 25, 10);
            Fx.sonJoueur(p, SoundEvents.NOTE_BLOCK_BELL.value(), 1f, 2f);
        });
    }

    public static void tick(MinecraftServer s) {
        if (depart.isEmpty()) return;
        BlockPos a = pos(NoelMod.data.courseArrivee);
        for (UUID id : new ArrayList<>(depart.keySet())) {
            ServerPlayer p = s.getPlayerList().getPlayer(id);
            long t0 = depart.get(id);
            if (p == null) { depart.remove(id); continue; }
            if (t0 == Long.MAX_VALUE) continue; // compte à rebours
            long ticks = NoelMod.tick() - t0;
            if (!(p.getVehicle() instanceof AbstractBoat)) {
                depart.remove(id);
                Fx.msg(p, "§cTu es descendu de ton traîneau : course annulée !");
                continue;
            }
            if (ticks > 20 * 600) {
                depart.remove(id);
                Fx.msg(p, "§cTemps écoulé (10 min) : course annulée.");
                continue;
            }
            if (a != null && p.blockPosition().distSqr(a) <= RAYON * RAYON) {
                depart.remove(id);
                arrivee(s, p, ticks * 50L);
                continue;
            }
            if (ticks % 10 == 0) Fx.actionBar(p, "§b🛷 " + format(ticks * 50L));
        }
    }

    private static void arrivee(MinecraftServer s, ServerPlayer p, long ms) {
        String id = p.getUUID().toString();
        NoelMod.data.noms.put(id, p.getPlainTextName());
        Long ancien = NoelMod.data.courseRecords.get(id);
        boolean record = ancien == null || ms < ancien;
        long meilleurGlobal = NoelMod.data.courseRecords.values().stream().mapToLong(Long::longValue).min().orElse(Long.MAX_VALUE);
        if (record) NoelMod.data.courseRecords.put(id, ms);
        Flocons.ajouter(p, ms < meilleurGlobal ? 20 : 5, ms < meilleurGlobal ? "record de la course" : "course");
        NoelMod.data.save();
        Reveillon.titre(p, "§a§l" + format(ms), record ? "§6Nouveau record perso !" : "§7Record perso : " + format(ancien), 5, 50, 15);
        Fx.feuArtifice(p.level(), p.getX(), p.getY() + 1, p.getZ(), 1);
        if (ms < meilleurGlobal) {
            Fx.broadcast(s, "§6🏆 §e" + p.getPlainTextName() + " §6bat le record de la course de traîneaux : §e" + format(ms) + " §6!");
        } else {
            Fx.broadcast(s, "§b🛷 §e" + p.getPlainTextName() + " §bfranchit la ligne en §e" + format(ms));
        }
    }

    public static String format(long ms) {
        return String.format("%d:%02d.%02d", ms / 60000, (ms / 1000) % 60, (ms % 1000) / 10);
    }

    public static void classement(ServerPlayer p) {
        BlockPos d = pos(NoelMod.data.courseDepart), a = pos(NoelMod.data.courseArrivee);
        StringBuilder sb = new StringBuilder("§b§l🛷 Course de traîneaux\n");
        if (d == null || a == null) sb.append("§7Piste pas encore définie par un admin.\n");
        else sb.append("§7Départ : §f").append(d.getX()).append(" ").append(d.getY()).append(" ").append(d.getZ())
                .append(" §7— arrivée : §f").append(a.getX()).append(" ").append(a.getY()).append(" ").append(a.getZ())
                .append("\n§7Dans un bateau sur la ligne de départ : §e/course go\n");
        List<Map.Entry<String, Long>> l = new ArrayList<>(NoelMod.data.courseRecords.entrySet());
        l.sort(Map.Entry.comparingByValue());
        String[] med = {"§6🥇", "§7🥈", "§c🥉", "§f4.", "§f5."};
        for (int i = 0; i < Math.min(5, l.size()); i++) {
            sb.append(med[i]).append(" §f").append(NoelMod.data.noms.getOrDefault(l.get(i).getKey(), "?"))
                    .append(" §7— §e").append(format(l.get(i).getValue())).append('\n');
        }
        if (l.isEmpty()) sb.append("§7Aucun temps enregistré pour l'instant.");
        p.sendSystemMessage(Fx.txt(sb.toString().trim()));
    }
}
