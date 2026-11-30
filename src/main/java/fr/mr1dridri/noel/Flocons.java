package fr.mr1dridri.noel;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Monnaie de Noël « flocons » gagnée dans les animations, affichée dans la liste des joueurs (Tab). */
public final class Flocons {
    private Flocons() {}

    private static final String OBJECTIF = "noel_flocons";
    private static final String EQUIPE = "noel_champion";

    public static int de(String uuid) {
        return NoelMod.data.flocons.getOrDefault(uuid, 0);
    }

    public static void ajouter(ServerPlayer p, int n, String raison) {
        if (NoelMod.data == null || n <= 0) return;
        String id = p.getUUID().toString();
        NoelMod.data.noms.put(id, p.getPlainTextName());
        int total = NoelMod.data.flocons.merge(id, n, Integer::sum);
        NoelMod.data.save();
        Fx.actionBar(p, "§b+" + n + " ❄ flocons §7(" + raison + ") §8— total §b" + total);
        majScore(p.level().getServer(), p.getScoreboardName(), total);
    }

    private static Objective objectif(MinecraftServer s) {
        ServerScoreboard sb = s.getScoreboard();
        Objective o = sb.getObjective(OBJECTIF);
        if (o == null) {
            o = sb.addObjective(OBJECTIF, ObjectiveCriteria.DUMMY, Fx.txt("§b❄ Flocons"), ObjectiveCriteria.RenderType.INTEGER, true, null);
        }
        return o;
    }

    private static void majScore(MinecraftServer s, String nom, int total) {
        if (!NoelMod.config.floconsTab) return;
        s.getScoreboard().getOrCreatePlayerScore(ScoreHolder.forNameOnly(nom), objectif(s)).set(total);
    }

    /** Au démarrage et à la connexion : affiche les flocons dans le Tab. */
    public static void afficherTab(MinecraftServer s) {
        if (!NoelMod.config.floconsTab) return;
        Objective o = objectif(s);
        s.getScoreboard().setDisplayObjective(DisplaySlot.LIST, o);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            majScore(s, p.getScoreboardName(), de(p.getUUID().toString()));
        }
    }

    public static List<Map.Entry<String, Integer>> classement() {
        List<Map.Entry<String, Integer>> l = new ArrayList<>(NoelMod.data.flocons.entrySet());
        l.sort((a, b) -> b.getValue() - a.getValue());
        return l;
    }

    /** Toutes les minutes : le n°1 porte le titre « 🎅 Champion de Noël » dans le Tab et le chat. */
    public static void tick(MinecraftServer s) {
        if (NoelMod.data == null || NoelMod.tick() % 1200 != 100 || !NoelMod.config.floconsTab) return;
        ServerScoreboard sb = s.getScoreboard();
        PlayerTeam equipe = sb.getPlayerTeam(EQUIPE);
        if (equipe == null) {
            equipe = sb.addPlayerTeam(EQUIPE);
            equipe.setPlayerPrefix(Component.literal("§6🎅 "));
        }
        List<Map.Entry<String, Integer>> l = classement();
        String champion = l.isEmpty() ? null : NoelMod.data.noms.get(l.get(0).getKey());
        for (String membre : new ArrayList<>(equipe.getPlayers())) {
            if (!membre.equals(champion)) sb.removePlayerFromTeam(membre, equipe);
        }
        if (champion != null && !equipe.getPlayers().contains(champion) && sb.getPlayersTeam(champion) == null) {
            sb.addPlayerToTeam(champion, equipe);
            Fx.broadcast(s, "§6🎅 §e" + champion + " §6est le nouveau §lChampion de Noël §r§6avec §b" + l.get(0).getValue() + " ❄ §6!");
        }
    }

    public static void afficherClassement(ServerPlayer p) {
        List<Map.Entry<String, Integer>> l = classement();
        StringBuilder sb = new StringBuilder("§b§l❄ Classement des flocons\n");
        String moi = p.getUUID().toString();
        int monRang = -1;
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i).getKey().equals(moi)) monRang = i + 1;
            if (i < 10) {
                sb.append(i == 0 ? "§6🎅 " : "§e" + (i + 1) + ". ").append("§f").append(NoelMod.data.noms.getOrDefault(l.get(i).getKey(), "?"))
                        .append(" §7— §b").append(l.get(i).getValue()).append(" ❄\n");
            }
        }
        if (l.isEmpty()) sb.append("§7Personne n'a encore de flocons !\n");
        sb.append("§7Toi : §b").append(de(moi)).append(" ❄").append(monRang > 0 ? " §7(" + monRang + "e)" : "")
                .append("\n§8Gagne des flocons : quêtes, Avent, Père Noël, Grinch, Krampus, chasse, course, bataille, concours.");
        p.sendSystemMessage(Fx.txt(sb.toString()));
    }
}
