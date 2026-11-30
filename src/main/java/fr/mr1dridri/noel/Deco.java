package fr.mr1dridri.noel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Surcouche graphique côté serveur : décorations flottantes (entités d'affichage : textes lumineux,
 * étoiles géantes) et zone de biome enneigé (vraie neige, ciel froid) réversible.
 */
public final class Deco {
    private Deco() {}

    public static final String TAG = "noelmod_deco";

    private static void cmd(MinecraftServer s, String c) {
        var src = s.createCommandSourceStack().withLevel(s.overworld());
        if (System.getProperty("noelmod.debug") == null) src = src.withSuppressedOutput();
        else NoelMod.LOGGER.info("DEBUG cmd {}", c);
        s.getCommands().performPrefixedCommand(src, c);
    }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }

    /** Texte flottant lumineux, toujours face au joueur. */
    public static void texte(MinecraftServer s, double x, double y, double z, String json, float echelle, String tag) {
        cmd(s, "summon minecraft:text_display " + f(x) + " " + f(y) + " " + f(z) + " {text:" + json
                + ",billboard:\"center\",background:0,shadow:1b,brightness:{sky:15,block:15},Tags:[\"" + TAG + "\",\"" + tag + "\"],"
                + "transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:["
                + echelle + "f," + echelle + "f," + echelle + "f]}}");
    }

    /** Bloc géant flottant (ex. étoile en pierre lumineuse), avec une rotation donnée en quaternion. */
    public static void bloc(MinecraftServer s, double x, double y, double z, String bloc, float echelle, float[] rot, String tag) {
        float t = -echelle / 2f; // centré sur la position
        cmd(s, "summon minecraft:block_display " + f(x) + " " + f(y) + " " + f(z) + " {block_state:\"" + bloc + "\","
                + "brightness:{sky:15,block:15},Tags:[\"" + TAG + "\",\"" + tag + "\"],"
                + "transformation:{left_rotation:[" + rot[0] + "f," + rot[1] + "f," + rot[2] + "f," + rot[3] + "f],right_rotation:[0f,0f,0f,1f],"
                + "translation:[" + t + "f," + t + "f," + t + "f],scale:[" + echelle + "f," + echelle + "f," + echelle + "f]}}");
    }

    /** Étoile de Noël géante : deux cubes lumineux tournés de 45° l'un par rapport à l'autre. */
    public static void etoile(MinecraftServer s, double x, double y, double z, float taille, String tag) {
        float c = (float) Math.cos(Math.PI / 8), sn = (float) Math.sin(Math.PI / 8);
        bloc(s, x, y, z, "minecraft:glowstone", taille, new float[]{0f, 0f, sn, c}, tag);          // 45° autour de Z
        bloc(s, x, y, z, "minecraft:gold_block", taille * 0.8f, new float[]{sn, 0f, 0f, c}, tag);   // 45° autour de X
        bloc(s, x, y, z, "minecraft:glowstone", taille * 0.6f, new float[]{0f, sn, 0f, c}, tag);   // 45° autour de Y
    }

    public static void retirer(MinecraftServer s, String tag) {
        cmd(s, "kill @e[tag=" + tag + "]");
    }

    // ------------------------------------------------------------------ zone de neige (biome)

    private static final String BIOME_NEIGE = "minecraft:snowy_taiga";
    private static final ArrayDeque<String> fileCommandes = new ArrayDeque<>();

    private static Path journalBiomes(MinecraftServer s) {
        return s.getWorldPath(LevelResource.ROOT).resolve("noelmod_biomes.txt");
    }

    public static void tick(MinecraftServer s) {
        for (int i = 0; i < 40 && !fileCommandes.isEmpty(); i++) cmd(s, fileCommandes.poll());
    }

    /** Passe une zone carrée autour de {@code centre} en taïga enneigée, en notant les biomes d'origine. */
    public static String zoneNeige(ServerLevel level, BlockPos centre, int rayon) {
        MinecraftServer s = level.getServer();
        if (Files.exists(journalBiomes(s))) return "Une zone enneigée existe déjà (/noel neigezone retirer d'abord).";
        int sol = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, centre.getX(), centre.getZ());
        int y1 = Math.max(level.getMinY(), sol - 24) & ~3, y2 = Math.min(level.getMaxY(), sol + 64) | 3;
        int x1 = (centre.getX() - rayon) & ~15, x2 = ((centre.getX() + rayon) & ~15) + 15;
        int z1 = (centre.getZ() - rayon) & ~15, z2 = ((centre.getZ() + rayon) & ~15) + 15;
        var registre = level.registryAccess().lookupOrThrow(Registries.BIOME);
        List<String> journal = new ArrayList<>();
        journal.add("#zone " + x1 + " " + y1 + " " + z1 + " " + x2 + " " + y2 + " " + z2);
        // biomes d'origine, cellule par cellule (4×4×4), regroupés par plages en X
        for (int y = y1; y <= y2; y += 4) {
            for (int z = z1; z <= z2; z += 4) {
                String courant = null;
                int debut = x1;
                for (int x = x1; x <= x2 + 4; x += 4) {
                    String b = x <= x2 ? level.getBiome(new BlockPos(x, y, z)).unwrapKey().map(k -> k.identifier().toString()).orElse("minecraft:plains") : null;
                    if (courant != null && !courant.equals(b)) {
                        journal.add(debut + " " + y + " " + z + " " + (x - 1) + " " + (y + 3) + " " + (z + 3) + " " + courant);
                        debut = x;
                    }
                    if (courant == null || !courant.equals(b)) {
                        courant = b;
                        debut = x;
                    }
                }
            }
        }
        try {
            Files.write(journalBiomes(s), journal, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "Impossible d'enregistrer les biomes d'origine.";
        }
        for (int cx = x1; cx <= x2; cx += 16)
            for (int cz = z1; cz <= z2; cz += 16)
                fileCommandes.add("fillbiome " + cx + " " + y1 + " " + cz + " " + (cx + 15) + " " + y2 + " " + (cz + 15) + " " + BIOME_NEIGE);
        return null;
    }

    public static String retirerZoneNeige(MinecraftServer s) {
        Path f = journalBiomes(s);
        if (!Files.exists(f)) return "Aucune zone enneigée à retirer.";
        try {
            for (String l : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                if (l.startsWith("#") || l.isBlank()) continue;
                String[] t = l.split(" ");
                fileCommandes.add("fillbiome " + t[0] + " " + t[1] + " " + t[2] + " " + t[3] + " " + t[4] + " " + t[5] + " " + t[6]);
            }
            Files.delete(f);
        } catch (Exception e) {
            return "Journal des biomes illisible.";
        }
        return null;
    }
}
