package fr.mr1dridri.noel;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Bataille de boules de neige chronométrée : 1 point par joueur touché, podium et cadeaux à la fin. */
public final class Bataille {
    private Bataille() {}

    private static boolean actif = false;
    private static long debutTick, finTick;
    private static final Map<UUID, Integer> scores = new HashMap<>();
    private static final Map<UUID, String> noms = new HashMap<>();
    private static ServerBossEvent barre;

    public static boolean active() {
        return actif;
    }

    public static boolean demarrer(MinecraftServer s, int minutes) {
        if (actif) return false;
        actif = true;
        scores.clear();
        noms.clear();
        debutTick = NoelMod.tick();
        finTick = debutTick + minutes * 1200L;
        barre = new ServerBossEvent(UUID.randomUUID(), Fx.txt("§b❄ Bataille de boules de neige"),
                BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) barre.addPlayer(p);
        Fx.broadcast(s, "§b§l❄ BATAILLE DE BOULES DE NEIGE ! ❄ §r§f" + minutes + " min — chaque joueur touché = §e1 point§f."
                + " Boules de neige rechargées automatiquement. Le podium gagne des cadeaux !");
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            recharger(p);
            Fx.sonJoueur(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.5f);
        }
        majBarre();
        return true;
    }

    public static void tick(MinecraftServer s) {
        if (!actif) return;
        long t = NoelMod.tick();
        if (t >= finTick) {
            arreter(s, true);
            return;
        }
        if (t % 20 == 0) majBarre();
        if (t % 100 == 0) {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) recharger(p);
        }
        long reste = (finTick - t) / 20;
        if (reste <= 5 && reste >= 1 && (finTick - t) % 20 == 0) {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                Fx.actionBar(p, "§c§lFin dans " + reste + "...");
                Fx.sonJoueur(p, SoundEvents.NOTE_BLOCK_HARP.value(), 1f, 1.5f);
            }
        }
    }

    private static void majBarre() {
        if (barre == null) return;
        long t = NoelMod.tick();
        long reste = Math.max(0, (finTick - t) / 20);
        String leader = "personne";
        int best = 0;
        for (var e : scores.entrySet()) {
            if (e.getValue() > best) {
                best = e.getValue();
                leader = noms.getOrDefault(e.getKey(), "?");
            }
        }
        barre.setName(Fx.txt(String.format("§b❄ Bataille §f%d:%02d §7| §6👑 %s §7(%d)", reste / 60, reste % 60, leader, best)));
        barre.setProgress(Math.max(0f, Math.min(1f, (float) (finTick - t) / (float) (finTick - debutTick))));
    }

    private static void recharger(ServerPlayer p) {
        Inventory inv = p.getInventory();
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(Items.SNOWBALL)) n += s.getCount();
        }
        int manque = NoelMod.config.batailleRecharge - n;
        if (manque > 0) inv.add(new ItemStack(Items.SNOWBALL, manque));
    }

    /** Appelé par le mixin quand une boule de neige touche une entité. */
    public static void touche(Snowball boule, EntityHitResult hit) {
        if (!actif) return;
        Entity cible = hit.getEntity();
        if (!(boule.getOwner() instanceof ServerPlayer tireur) || !(cible instanceof ServerPlayer touche) || tireur == touche) return;
        ServerLevel lvl = touche.level();

        int sc = scores.merge(tireur.getUUID(), 1, Integer::sum);
        noms.put(tireur.getUUID(), tireur.getPlainTextName());
        noms.putIfAbsent(touche.getUUID(), touche.getPlainTextName());
        scores.putIfAbsent(touche.getUUID(), 0);

        if (NoelMod.config.batailleDegats > 0) {
            touche.hurtServer(lvl, boule.damageSources().thrown(boule, tireur), NoelMod.config.batailleDegats);
        }
        lvl.sendParticles(ParticleTypes.ITEM_SNOWBALL, touche.getX(), touche.getY() + 1.2, touche.getZ(), 15, 0.3, 0.4, 0.3, 0.1);
        Fx.actionBar(tireur, "§b+1 ❄ §fTouché §e" + touche.getPlainTextName() + " §7(score : " + sc + ")");
        Fx.actionBar(touche, "§fTouché par §e" + tireur.getPlainTextName() + " §f!");
        Fx.son(lvl, tireur.getX(), tireur.getY(), tireur.getZ(), SoundEvents.ARROW_HIT_PLAYER, 0.6f, 1.6f);
        Fx.son(lvl, touche.getX(), touche.getY(), touche.getZ(), SoundEvents.PLAYER_HURT_FREEZE, 0.8f, 1.2f);
        if (sc % 10 == 0) {
            Fx.broadcast(NoelMod.server, "§e" + tireur.getPlainTextName() + " §fen est à §b§l" + sc + " §fpoints ! ❄");
        }
    }

    public static void connexion(ServerPlayer p) {
        if (actif && barre != null) {
            barre.addPlayer(p);
            recharger(p);
            Fx.msg(p, "§bUne bataille de boules de neige est en cours ! Lance-toi !");
        }
    }

    public static List<Map.Entry<UUID, Integer>> classement() {
        List<Map.Entry<UUID, Integer>> l = new ArrayList<>(scores.entrySet());
        l.sort((a, b) -> b.getValue() - a.getValue());
        return l;
    }

    public static void afficherScores(ServerPlayer p) {
        if (!actif) {
            Fx.msg(p, "§7Aucune bataille en cours.");
            return;
        }
        StringBuilder sb = new StringBuilder("§b§l❄ Scores de la bataille\n");
        int rang = 1;
        for (var e : classement()) {
            sb.append("§e").append(rang++).append(". §f").append(noms.get(e.getKey())).append(" §7— §b").append(e.getValue()).append('\n');
        }
        if (scores.isEmpty()) sb.append("§7Personne n'a encore touché personne !");
        p.sendSystemMessage(Fx.txt(sb.toString().trim()));
    }

    public static void arreter(MinecraftServer s, boolean annonce) {
        if (!actif) return;
        actif = false;
        if (barre != null) {
            barre.removeAllPlayers();
            barre = null;
        }
        if (!annonce || s == null) return;

        List<Map.Entry<UUID, Integer>> top = classement();
        top.removeIf(e -> e.getValue() <= 0);
        if (top.isEmpty()) {
            Fx.broadcast(s, "§bLa bataille est terminée... personne n'a marqué ! ❄");
            return;
        }
        String[] medailles = {"§6🥇", "§7🥈", "§c🥉"};
        int[] lots = {3, 2, 1};
        StringBuilder sb = new StringBuilder("§b§l❄ Fin de la bataille ! Podium :");
        for (int i = 0; i < Math.min(3, top.size()); i++) {
            var e = top.get(i);
            sb.append("\n ").append(medailles[i]).append(" §f").append(noms.get(e.getKey())).append(" §7— §b").append(e.getValue()).append(" pts");
            ServerPlayer p = s.getPlayerList().getPlayer(e.getKey());
            if (p != null) {
                for (int k = 0; k < lots[i]; k++) Cadeaux.donner(p, Cadeaux.creer(Cadeaux.Type.BATAILLE, 0));
                Flocons.ajouter(p, new int[]{20, 10, 5}[i], "bataille");
                if (i == 0) {
                    for (int k = 0; k < 3; k++) {
                        NoelMod.plus(k * 10, () -> Fx.feuArtifice(p.level(), p.getX(), p.getY() + 1, p.getZ(), 1));
                    }
                }
            }
        }
        s.getPlayerList().broadcastSystemMessage(Fx.txt(sb.toString()), false);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) Fx.sonJoueur(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
    }
}
