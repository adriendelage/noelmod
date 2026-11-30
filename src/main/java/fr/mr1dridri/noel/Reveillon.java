package fr.mr1dridri.noel;

import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

import java.time.LocalDateTime;
import java.util.TreeSet;

/** Le 24 décembre à minuit (heure réelle du serveur) : compte à rebours, feu d'artifice géant, cadeau pour tous. */
public final class Reveillon {
    private Reveillon() {}

    private static int derniereSeconde = -1;

    public static void tick(MinecraftServer s) {
        if (NoelMod.tick() % 5 != 0 || NoelMod.data == null) return;
        tickNouvelAn(s);
        if (!NoelMod.config.reveillon) return;
        LocalDateTime t = LocalDateTime.now();
        if (t.getMonthValue() == 12 && t.getDayOfMonth() == 24 && t.getHour() == 23 && t.getMinute() == 59 && t.getSecond() >= 50) {
            int reste = 60 - t.getSecond();
            if (reste != derniereSeconde) {
                derniereSeconde = reste;
                for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                    titre(p, "§c§l" + reste, "§fBientôt Noël...", 0, 22, 0);
                    Fx.sonJoueur(p, SoundEvents.NOTE_BLOCK_BELL.value(), 1f, reste <= 3 ? 2f : 1f);
                }
            }
        }
        if (t.getMonthValue() == 12 && t.getDayOfMonth() == 25 && t.getHour() == 0) {
            String annee = String.valueOf(t.getYear());
            if (!Boolean.TRUE.equals(NoelMod.data.reveillonDeclenche.get(annee))) {
                NoelMod.data.reveillonDeclenche.put(annee, true);
                NoelMod.data.save();
                declencher(s);
            }
        }
    }

    private static int derniereSecondeNA = -1;

    private static void tickNouvelAn(MinecraftServer s) {
        if (!NoelMod.config.nouvelAn) return;
        LocalDateTime t = LocalDateTime.now();
        if (t.getMonthValue() == 12 && t.getDayOfMonth() == 31 && t.getHour() == 23 && t.getMinute() == 59 && t.getSecond() >= 50) {
            int reste = 60 - t.getSecond();
            if (reste != derniereSecondeNA) {
                derniereSecondeNA = reste;
                for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                    titre(p, "§e§l" + reste, "§fBientôt " + (t.getYear() + 1) + "...", 0, 22, 0);
                    Fx.sonJoueur(p, SoundEvents.NOTE_BLOCK_PLING.value(), 1f, reste <= 3 ? 2f : 1f);
                }
            }
        }
        if (t.getMonthValue() == 1 && t.getDayOfMonth() == 1 && t.getHour() == 0) {
            String cle = "nouvel-an-" + t.getYear();
            if (!Boolean.TRUE.equals(NoelMod.data.reveillonDeclenche.get(cle))) {
                NoelMod.data.reveillonDeclenche.put(cle, true);
                NoelMod.data.save();
                nouvelAn(s);
            }
        }
    }

    public static void nouvelAn(MinecraftServer s) {
        int annee = LocalDateTime.now().getMonthValue() == 1 ? LocalDateTime.now().getYear() : LocalDateTime.now().getYear() + 1;
        Fx.broadcast(s, "§e§l🎆 BONNE ANNÉE " + annee + " À TOUS ! 🎆");
        ServerLevel ow = s.overworld();
        var spawn = ow.getRespawnData().pos();
        for (int i = 0; i < 60; i++) {
            final int k = i;
            NoelMod.plus(i * 5, () -> Fx.feuArtifice(ow, spawn.getX() + (k % 9 - 4) * 3, spawn.getY() + 2, spawn.getZ() + (k % 7 - 3) * 3, 1 + k % 3));
        }
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            titre(p, "§e§l🎆 BONNE ANNÉE ! 🎆", "§f" + annee + " commence !", 10, 100, 30);
            for (int i = 0; i < 12; i++) {
                final int k = i;
                NoelMod.plus(i * 8, () -> Fx.feuArtifice(p.level(), p.getX() + (k % 4 - 1.5) * 4, p.getY() + 1, p.getZ() + (k % 3 - 1) * 4, 1 + k % 2));
            }
            Cadeaux.donner(p, Cadeaux.fusees(32));
        }
    }

    public static void declencher(MinecraftServer s) {
        Fx.broadcast(s, "§c§l🎄 MINUIT ! JOYEUX NOËL À TOUS ! 🎄");
        Fx.jingleBells(s);
        ServerLevel ow = s.overworld();
        var spawn = ow.getRespawnData().pos();
        for (int i = 0; i < 40; i++) {
            final int k = i;
            NoelMod.plus(i * 6, () -> Fx.feuArtifice(ow, spawn.getX() + (k % 7 - 3) * 4, spawn.getY() + 2, spawn.getZ() + (k % 5 - 2) * 4, 1 + k % 3));
        }
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            titre(p, "§c§l🎄 JOYEUX NOËL ! 🎄", "§fLe Père Noël est passé...", 10, 100, 30);
            for (int i = 0; i < 8; i++) {
                final int k = i;
                NoelMod.plus(i * 10, () -> Fx.feuArtifice(p.level(), p.getX() + (k % 3 - 1) * 5, p.getY() + 1, p.getZ() + (k % 2 == 0 ? 4 : -4), 1));
            }
            servir(p);
        }
    }

    /** Le cadeau du réveillon, une fois par an et par joueur (aussi à la connexion le 25). */
    public static void servir(ServerPlayer p) {
        String annee = String.valueOf(NoelMod.aujourdhui().getYear());
        TreeSet<String> servis = NoelMod.data.reveillonServis.computeIfAbsent(annee, k -> new TreeSet<>());
        if (!servis.add(p.getUUID().toString())) return;
        NoelMod.data.save();
        for (int i = 0; i < 3; i++) Cadeaux.donner(p, Cadeaux.creer(Cadeaux.Type.PERE_NOEL, 0));
        Cadeaux.donner(p, Cadeaux.fusees(16));
        Fx.msg(p, "§a🎁 Le Père Noël t'a laissé §e3 cadeaux §aet des fusées pour fêter Noël !");
    }

    public static void connexion(ServerPlayer p) {
        if (!NoelMod.config.reveillon) return;
        var d = NoelMod.aujourdhui();
        String annee = String.valueOf(d.getYear());
        if (d.getMonthValue() == 12 && d.getDayOfMonth() == 25 && Boolean.TRUE.equals(NoelMod.data.reveillonDeclenche.get(annee))) {
            NoelMod.plus(60, () -> { if (!p.isRemoved()) servir(p); });
        }
    }

    public static void titre(ServerPlayer p, String titre, String sous, int in, int stay, int out) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(in, stay, out));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Fx.txt(sous)));
        p.connection.send(new ClientboundSetTitleTextPacket(Fx.txt(titre)));
    }
}
