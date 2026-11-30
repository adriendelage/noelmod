package fr.mr1dridri.noel;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;

import java.util.List;

/** Petits effets visuels et sonores réutilisables. */
public final class Fx {
    private Fx() {}

    public static final String PREFIXE = "§c[§f❄ Noël ❄§c] §r";

    public static final int ROUGE = 0xE53935;
    public static final int VERT = 0x2E7D32;
    public static final int OR = 0xFFD54F;
    public static final int BLANC = 0xFFFFFF;

    /** Avec le pack de ressources, les émojis sont remplacés par des icônes en pixel art (police du pack). */
    private static final String[][] ICONES = {{"❄", "\uE000"}, {"🎁", "\uE001"}, {"🎄", "\uE002"}, {"🎅", "\uE003"}};

    public static Component txt(String s) {
        if (NoelMod.config != null && NoelMod.config.packRessources) s = icones(s);
        return Component.literal(s);
    }

    /** Remplace les émojis par les glyphes du pack, en blanc (pour garder leurs couleurs), puis restaure la couleur du texte. */
    static String icones(String s) {
        StringBuilder out = new StringBuilder();
        String couleur = "§f";
        String styles = "";
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            String c = new String(Character.toChars(cp));
            if (cp == '§' && i + 1 < s.length()) {
                char code = Character.toLowerCase(s.charAt(i + 1));
                if ("0123456789abcdef".indexOf(code) >= 0) { couleur = "§" + code; styles = ""; }
                else if (code == 'r') { couleur = "§f"; styles = ""; }
                else styles += "§" + code;
                out.append(s, i, i + 2);
                i += 2;
                continue;
            }
            String glyphe = null;
            for (String[] ic : ICONES) if (ic[0].equals(c)) glyphe = ic[1];
            if (glyphe != null) out.append("§f").append(glyphe).append(couleur).append(styles);
            else out.append(c);
            i += Character.charCount(cp);
        }
        return out.toString();
    }

    public static void broadcast(MinecraftServer server, String msg) {
        server.getPlayerList().broadcastSystemMessage(txt(PREFIXE + msg), false);
    }

    public static void msg(ServerPlayer p, String msg) {
        p.sendSystemMessage(txt(PREFIXE + msg));
    }

    public static void actionBar(ServerPlayer p, String msg) {
        p.sendOverlayMessage(txt(msg));
    }

    /** Lance une fusée de feu d'artifice festive. */
    public static void feuArtifice(ServerLevel level, double x, double y, double z, int vol) {
        var rnd = level.getRandom();
        FireworkExplosion.Shape[] formes = {FireworkExplosion.Shape.LARGE_BALL, FireworkExplosion.Shape.STAR, FireworkExplosion.Shape.BURST, FireworkExplosion.Shape.SMALL_BALL};
        int[][] palettes = {{ROUGE, BLANC}, {VERT, OR}, {ROUGE, VERT, OR}, {BLANC, 0x90CAF9}};
        int[] pal = palettes[rnd.nextInt(palettes.length)];
        FireworkExplosion explosion = new FireworkExplosion(
                formes[rnd.nextInt(formes.length)], IntList.of(pal), IntList.of(BLANC), true, true);
        ItemStack fusee = new ItemStack(Items.FIREWORK_ROCKET);
        fusee.set(DataComponents.FIREWORKS, new Fireworks(vol, List.of(explosion)));
        level.addFreshEntity(new FireworkRocketEntity(level, x, y, z, fusee));
    }

    public static void son(ServerLevel level, double x, double y, double z, SoundEvent son, float volume, float pitch) {
        level.playSound(null, x, y, z, son, SoundSource.PLAYERS, volume, pitch);
    }

    public static void son(ServerLevel level, double x, double y, double z, Holder<SoundEvent> son, float volume, float pitch) {
        level.playSound(null, x, y, z, son, SoundSource.RECORDS, volume, pitch);
    }

    /** Son joué à la position du joueur (entendu par lui et ses voisins). */
    public static void sonJoueur(ServerPlayer p, SoundEvent son, float volume, float pitch) {
        son(p.level(), p.getX(), p.getY(), p.getZ(), son, volume, pitch);
    }

    public static void flocons(ServerLevel level, double x, double y, double z, int n, double spread) {
        level.sendParticles(ParticleTypes.SNOWFLAKE, x, y, z, n, spread, spread, spread, 0.02);
    }

    public static void paillettes(ServerLevel level, double x, double y, double z, int n) {
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, x, y, z, n, 0.6, 0.6, 0.6, 0.1);
        level.sendParticles(ParticleTypes.END_ROD, x, y, z, n / 2, 0.4, 0.6, 0.4, 0.05);
    }

    /** « Vive le vent » pour tout le monde. */
    public static void jingleBells(MinecraftServer server) {
        Musique.jouerPourTous(server, Musique.chant("vive_le_vent"));
    }
}
