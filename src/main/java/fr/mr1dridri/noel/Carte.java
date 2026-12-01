package fr.mr1dridri.noel;

import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.net.URI;
import java.util.UUID;

/**
 * Cartes & minimaps.
 * <ul>
 *   <li>Balises de la <b>barre de localisation vanilla</b> (aucun mod requis) : Père Noël, Grinch,
 *       Krampus et guide du chalet apparaissent comme des points colorés en haut de l'écran.</li>
 *   <li>Compatibilité <b>Xaero's Minimap</b> (mod client, chaque joueur l'installe lui-même) :
 *       codes serveur invisibles pour le mode fair-play / désactivation.</li>
 *   <li>{@code /carte} : guide d'installation cliquable + liste des lieux avec coordonnées copiables.</li>
 * </ul>
 */
public final class Carte {
    private Carte() {}

    // Codes reconnus par Xaero's Minimap / World Map lorsqu'ils arrivent dans le chat (invisibles).
    private static final String XAERO_FAIRPLAY = "§f§a§i§r§x§a§e§r§o";
    private static final String XAERO_SANS_MINIMAP = "§n§o§m§i§n§i§m§a§p";
    private static final String XAERO_RESET = "§r§e§s§e§t§x§a§e§r§o";

    public static final int COUL_PERE_NOEL = 0xE53935;
    public static final int COUL_GRINCH = 0x43A047;
    public static final int COUL_KRAMPUS = 0x6D1B1B;
    public static final int COUL_GUIDE = 0xFFD54F;

    private static final String URL_FABRIC = "https://fabricmc.net/use/installer/";
    private static final String URL_MINIMAP = "https://modrinth.com/mod/xaeros-minimap";
    private static final String URL_WORLDMAP = "https://modrinth.com/mod/xaeros-world-map";

    /** Fait apparaître l'entité sur la barre de localisation de tous les joueurs, avec une couleur. */
    public static void balise(Entity e, int couleur) {
        if (e == null || NoelMod.config == null || !NoelMod.config.balisesCarte) return;
        if (!(e.level() instanceof ServerLevel lvl)) return;
        MinecraftServer s = lvl.getServer();
        var src = s.createCommandSourceStack().withSuppressedOutput();
        String id = e.getUUID().toString();
        s.getCommands().performPrefixedCommand(src, "attribute " + id + " minecraft:waypoint_transmit_range base set 60000000");
        s.getCommands().performPrefixedCommand(src, "waypoint modify " + id + " color hex " + String.format("%06X", couleur & 0xFFFFFF));
    }

    /** Retire une entité de la barre de localisation. */
    public static void retirerBalise(Entity e) {
        if (e == null || !(e.level() instanceof ServerLevel lvl)) return;
        MinecraftServer s = lvl.getServer();
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),
                "attribute " + e.getUUID() + " minecraft:waypoint_transmit_range base set 0");
    }

    private static boolean guideBalise;

    /** Le guide existait peut-être avant cette fonctionnalité : on (re)pose sa balise une fois chargé. */
    public static void tick(MinecraftServer s) {
        if (NoelMod.tick() % 200 != 0) return;
        Entity g = guide(s);
        if (g == null) { guideBalise = false; return; }
        if (NoelMod.config.baliseChalet && !guideBalise) { balise(g, COUL_GUIDE); guideBalise = true; }
        else if (!NoelMod.config.baliseChalet && guideBalise) { retirerBalise(g); guideBalise = false; }
    }

    static Entity guide(MinecraftServer s) {
        if (NoelMod.data == null || NoelMod.data.guide == null) return null;
        try {
            return s.overworld().getEntity(UUID.fromString(NoelMod.data.guide));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /** Xaero's Minimap / World Map détecté chez le joueur (canaux réseau déclarés par son client). */
    public static boolean aXaero(ServerPlayer p) {
        try {
            for (var id : net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.getSendable(p))
                if (id.getNamespace().startsWith("xaero")) return true;
        } catch (Throwable ignored) {}
        return false;
    }

    /** Quelques secondes après la connexion (le temps que le client déclare ses canaux) : invitation ou expulsion. */
    private static void verifier(ServerPlayer p) {
        var c = NoelMod.config;
        if (p.hasDisconnected() || c.xaeroDesactiverMinimap) return;
        if (aXaero(p)) {
            if (c.xaeroInviter) Fx.actionBar(p, "§a✔ Xaero's Minimap détecté §7— §e/carte§7 pour les lieux de Noël");
            return;
        }
        if (c.xaeroObligatoire && !Commands_isOp(p)) {
            p.connection.disconnect(Fx.txt("§c§l🗺 Xaero's Minimap est obligatoire sur ce serveur\n\n"
                    + "§f1. Installe Fabric : §e" + URL_FABRIC + "\n"
                    + "§f2. Ajoute Xaero's Minimap (Fabric 26.3) dans .minecraft/mods :\n§e" + URL_MINIMAP + "\n"
                    + "§f3. Lance le profil Fabric et reconnecte-toi !"));
            return;
        }
        if (!c.xaeroInviter || NoelMod.data == null || NoelMod.data.xaeroMasque.contains(p.getUUID().toString())) return;
        MutableComponent m = Component.empty();
        m.append(Fx.txt("§6§l🗺 Envie d'une minimap ? §r§7Ce serveur est compatible §eXaero's Minimap§7 :\n "));
        m.append(lien("§a§n[Fabric]", URL_FABRIC, "1. Installe Fabric pour Minecraft 26.3"));
        m.append(Fx.txt(" §7→ ")).append(lien("§a§n[Xaero's Minimap]", URL_MINIMAP, "2. Version Fabric 26.3 → .minecraft/mods"));
        m.append(Fx.txt(" §7→ ")).append(lien("§a§n[World Map]", URL_WORLDMAP, "Optionnel : carte plein écran (M)"));
        m.append(Fx.txt("\n "));
        m.append(Component.literal("§e[Guide complet]").withStyle(st -> st
                .withClickEvent(new ClickEvent.RunCommand("/carte"))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("§7Ouvre /carte")))));
        m.append(Component.literal(" §8[Ne plus afficher]").withStyle(st -> st
                .withClickEvent(new ClickEvent.RunCommand("/carte masquer"))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("§7Tu pourras toujours taper /carte")))));
        p.sendSystemMessage(m);
    }

    public static void masquer(ServerPlayer p) {
        if (NoelMod.data == null) return;
        String id = p.getUUID().toString();
        boolean masque = NoelMod.data.xaeroMasque.add(id);
        if (!masque) NoelMod.data.xaeroMasque.remove(id);
        NoelMod.data.save();
        Fx.msg(p, masque ? "§7L'invitation minimap ne s'affichera plus. §8(/carte masquer pour la réactiver)"
                         : "§aL'invitation minimap s'affichera de nouveau à la connexion.");
    }

    /** À la connexion : codes Xaero selon la config (toujours un reset d'abord, pour appliquer les changements). */
    public static void connexion(ServerPlayer p) {
        var c = NoelMod.config;
        if (c == null) return;
        NoelMod.plus(160, () -> verifier(p));
        if (!c.xaeroFairPlay && !c.xaeroDesactiverMinimap) {
            if (c.xaeroResetALaConnexion) p.sendSystemMessage(Component.literal(XAERO_RESET));
            return;
        }
        p.sendSystemMessage(Component.literal(XAERO_RESET));
        if (c.xaeroDesactiverMinimap) p.sendSystemMessage(Component.literal(XAERO_SANS_MINIMAP));
        else if (c.xaeroFairPlay) p.sendSystemMessage(Component.literal(XAERO_FAIRPLAY));
    }

    // ---------------------------------------------------------------- /carte

    private static MutableComponent lien(String texte, String url, String survol) {
        return Component.literal(texte).withStyle(st -> st
                .withClickEvent(new ClickEvent.OpenUrl(URI.create(url)))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("§7" + survol + "\n§8" + url))));
    }

    private static MutableComponent copier(int x, int y, int z) {
        String coords = x + " " + y + " " + z;
        return Component.literal(" §b[📋 " + coords + "]").withStyle(st -> st
                .withClickEvent(new ClickEvent.CopyToClipboard(coords))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(
                        "§7Clic : copier les coordonnées\n§8Xaero : touche §eB§8 → nouveau point de passage → colle"))));
    }

    private static MutableComponent tp(int x, int y, int z) {
        String cmd = "/tp @s " + x + " " + y + " " + z;
        return Component.literal(" §d[TP]").withStyle(st -> st
                .withClickEvent(new ClickEvent.SuggestCommand(cmd))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("§7Admin : " + cmd))));
    }

    private static void lieu(ServerPlayer p, boolean op, MutableComponent ligne, String nom, double x, double y, double z) {
        int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
        int dist = (int) Math.sqrt(p.distanceToSqr(x, y, z));
        ligne.append(Fx.txt("\n " + nom + " §7— à §f" + dist + " §7blocs")).append(copier(bx, by, bz));
        if (op) ligne.append(tp(bx, by, bz));
    }

    public static void afficher(ServerPlayer p) {
        MinecraftServer s = p.level().getServer();
        boolean op = Commands_isOp(p);
        MutableComponent m = Component.empty();
        m.append(Fx.txt("§6§l🗺 Cartes & minimap\n"));
        m.append(Fx.txt("§7La §fbarre de localisation§7 (en haut de l'écran) montre déjà, sans mod :\n"
                + " §c● §fPère Noël  §2● §fGrinch  §4● §fKrampus  §e● §fChalet du spawn\n"));
        m.append(Fx.txt("§7Pour une vraie minimap, installe §eXaero's Minimap§7 de ton côté (mod client, gratuit) :\n"));
        m.append(Fx.txt(" §71. ")).append(lien("§a§n[Installeur Fabric]", URL_FABRIC, "Installe Fabric pour Minecraft 26.3"));
        m.append(Fx.txt("\n §72. ")).append(lien("§a§n[Xaero's Minimap]", URL_MINIMAP, "Version Fabric 26.3 → dans .minecraft/mods"));
        m.append(Fx.txt(" §7+ optionnel ")).append(lien("§a§n[World Map]", URL_WORLDMAP, "Carte plein écran (touche M)"));
        m.append(Fx.txt("\n §73. §7Lance le profil §fFabric§7 et reconnecte-toi. §8(touche Y : réglages, B : point de passage)"));
        if (NoelMod.config.xaeroDesactiverMinimap) m.append(Fx.txt("\n§c⚠ La minimap Xaero est désactivée sur ce serveur."));
        else if (NoelMod.config.xaeroFairPlay) m.append(Fx.txt("\n§8Mode fair-play : radar d'entités et mode grotte désactivés."));

        m.append(Fx.txt("\n\n§6§lLieux à noter :"));
        int n = 0;
        if (NoelMod.data != null && NoelMod.data.spawnChalet != null) {
            int[] c = NoelMod.data.spawnChalet;
            lieu(p, op, m, "§e🏠 Chalet d'accueil", c[0] + 0.5, c[1], c[2] + 0.5); n++;
        }
        Entity e = PereNoel.entite();
        if (e != null) { lieu(p, op, m, "§c🎅 Père Noël §7(en ce moment !)", e.getX(), e.getY(), e.getZ()); n++; }
        e = Grinch.entite();
        if (e != null) { lieu(p, op, m, "§2😈 Grinch §7(attrapez-le !)", e.getX(), e.getY(), e.getZ()); n++; }
        e = Krampus.entite();
        if (e != null) { lieu(p, op, m, "§4👹 Krampus §7(combat de boss)", e.getX(), e.getY(), e.getZ()); n++; }
        if (NoelMod.data != null && NoelMod.data.courseDepart != null) {
            int[] c = NoelMod.data.courseDepart;
            lieu(p, op, m, "§b🛷 Départ de la course", c[0] + 0.5, c[1], c[2] + 0.5); n++;
        }
        if (NoelMod.data != null && NoelMod.data.concoursOuvert) {
            for (var en : NoelMod.data.sapins.entrySet()) {
                int[] c = en.getValue();
                if (c == null || c.length < 3) continue;
                String nom = NoelMod.data.noms.getOrDefault(en.getKey(), en.getKey());
                lieu(p, op, m, "§a🎄 Sapin de " + nom, c[0] + 0.5, c[1], c[2] + 0.5);
                if (++n > 12) break;
            }
        }
        if (n == 0) m.append(Fx.txt("\n §7Aucun lieu pour l'instant."));
        p.sendSystemMessage(m);
    }

    private static boolean Commands_isOp(ServerPlayer p) {
        return net.minecraft.commands.Commands.hasPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS)
                .test(p.createCommandSourceStack());
    }
}
