package fr.mr1dridri.noel;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Concours du plus beau sapin : inscription, visites, votes (un par joueur), podium récompensé. */
public final class Concours {
    private Concours() {}

    public static void inscrire(ServerPlayer p) {
        String id = p.getUUID().toString();
        if (NoelMod.data.concoursOuvert) {
            Fx.msg(p, "§7Les votes sont ouverts : les inscriptions sont closes.");
            return;
        }
        NoelMod.data.noms.put(id, p.getPlainTextName());
        NoelMod.data.sapins.put(id, new int[]{p.getBlockX(), p.getBlockY(), p.getBlockZ()});
        NoelMod.data.save();
        Fx.msg(p, "§a🎄 Ton sapin est inscrit ici §7(" + p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ() + ")§a ! Refais §f/sapin inscrire§a pour changer l'emplacement.");
    }

    public static void liste(ServerPlayer p) {
        StringBuilder sb = new StringBuilder("§2§l🎄 Concours de sapins §r§7(" + (NoelMod.data.concoursOuvert ? "§avotes ouverts" : "§einscriptions ouvertes") + "§7)\n");
        for (var e : NoelMod.data.sapins.entrySet()) {
            int[] c = e.getValue();
            sb.append("§f• §e").append(NoelMod.data.noms.getOrDefault(e.getKey(), "?")).append(" §7(").append(c[0]).append(" ").append(c[1]).append(" ").append(c[2]).append(")\n");
        }
        if (NoelMod.data.sapins.isEmpty()) sb.append("§7Aucun sapin inscrit. §f/sapin inscrire §7devant le tien !\n");
        sb.append("§7/sapin inscrire | /sapin visiter <joueur> | /vote <joueur>");
        p.sendSystemMessage(Fx.txt(sb.toString()));
    }

    private static String idDe(String nom) {
        for (var e : NoelMod.data.sapins.keySet()) {
            if (NoelMod.data.noms.getOrDefault(e, "").equalsIgnoreCase(nom)) return e;
        }
        return null;
    }

    public static List<String> nomsInscrits() {
        List<String> l = new ArrayList<>();
        for (String id : NoelMod.data.sapins.keySet()) l.add(NoelMod.data.noms.getOrDefault(id, "?"));
        return l;
    }

    public static void visiter(ServerPlayer p, String nom) {
        if (!NoelMod.data.concoursOuvert) {
            Fx.msg(p, "§7Les visites sont possibles pendant les votes uniquement.");
            return;
        }
        String id = idDe(nom);
        if (id == null) {
            Fx.msg(p, "§7Pas de sapin inscrit pour §e" + nom);
            return;
        }
        int[] c = NoelMod.data.sapins.get(id);
        p.teleportTo(NoelMod.server.overworld(), c[0] + 0.5, c[1], c[2] + 3.5, java.util.Set.of(), 180f, 0f, true);
        Fx.msg(p, "§aBienvenue devant le sapin de §e" + nom + "§a ! Pour voter : §f/vote " + nom);
    }

    public static void voter(ServerPlayer p, String nom) {
        if (!NoelMod.data.concoursOuvert) {
            Fx.msg(p, "§7Les votes ne sont pas ouverts.");
            return;
        }
        String id = idDe(nom);
        if (id == null) {
            Fx.msg(p, "§7Pas de sapin inscrit pour §e" + nom);
            return;
        }
        if (id.equals(p.getUUID().toString())) {
            Fx.msg(p, "§7Voter pour soi-même ? Pas très esprit de Noël, ça !");
            return;
        }
        String ancien = NoelMod.data.votes.put(p.getUUID().toString(), id);
        NoelMod.data.save();
        Fx.msg(p, ancien == null ? "§aVote enregistré pour §e" + nom + "§a !" : "§aVote changé : tu votes maintenant pour §e" + nom + "§a.");
    }

    public static void ouvrir(MinecraftServer s) {
        NoelMod.data.concoursOuvert = true;
        NoelMod.data.votes.clear();
        NoelMod.data.save();
        Fx.broadcast(s, "§2§l🎄 Les votes du concours de sapins sont ouverts ! §r§fVisitez avec §e/sapin visiter <joueur>§f et votez avec §e/vote <joueur>§f.");
    }

    public static void fermer(MinecraftServer s) {
        Map<String, Integer> comptes = new HashMap<>();
        for (String cible : NoelMod.data.votes.values()) comptes.merge(cible, 1, Integer::sum);
        List<Map.Entry<String, Integer>> l = new ArrayList<>(comptes.entrySet());
        l.sort((a, b) -> b.getValue() - a.getValue());
        NoelMod.data.concoursOuvert = false;
        NoelMod.data.save();
        if (l.isEmpty()) {
            Fx.broadcast(s, "§2🎄 Concours de sapins terminé... sans aucun vote !");
            return;
        }
        String[] med = {"§6🥇", "§7🥈", "§c🥉"};
        int[] lots = {5, 3, 2};
        StringBuilder sb = new StringBuilder("§2§l🎄 Résultats du concours de sapins :");
        for (int i = 0; i < Math.min(3, l.size()); i++) {
            String id = l.get(i).getKey();
            sb.append("\n ").append(med[i]).append(" §f").append(NoelMod.data.noms.getOrDefault(id, "?")).append(" §7— §e").append(l.get(i).getValue()).append(" vote(s)");
            ServerPlayer p = s.getPlayerList().getPlayer(java.util.UUID.fromString(id));
            if (p != null) {
                for (int k = 0; k < lots[i]; k++) Cadeaux.donner(p, Cadeaux.creer(Cadeaux.Type.PERE_NOEL, 0));
                Flocons.ajouter(p, new int[]{30, 20, 10}[i], "concours de sapins");
                if (i == 0) Cadeaux.tenuePereNoel().forEach(it -> Cadeaux.donner(p, it));
                Fx.feuArtifice(p.level(), p.getX(), p.getY() + 1, p.getZ(), 1);
            }
        }
        s.getPlayerList().broadcastSystemMessage(Fx.txt(sb.toString()), false);
    }
}
