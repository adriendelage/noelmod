package fr.mr1dridri.noel;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;

/** Données persistantes (dans le dossier du monde) : cases de l'Avent ouvertes. */
public class NoelData {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** année -> uuid joueur -> jours ouverts */
    private Map<String, Map<String, TreeSet<Integer>>> avent = new HashMap<>();
    // --- Chasse aux cadeaux ---
    public String chasseDate;
    public int[] chassePos;
    public boolean chasseActive;
    public String chasseGagnant;
    // --- Course de traîneaux ---
    public int[] courseDepart, courseArrivee;
    public Map<String, Long> courseRecords = new HashMap<>();
    // --- Concours de sapins ---
    public boolean concoursOuvert;
    public Map<String, int[]> sapins = new HashMap<>();
    public Map<String, String> votes = new HashMap<>();
    // --- Chaussettes ---
    public Map<String, int[]> chaussettes = new HashMap<>();
    public Map<String, TreeSet<String>> chaussettesOuvertes = new HashMap<>();
    // --- Réveillon ---
    public Map<String, TreeSet<String>> reveillonServis = new HashMap<>();
    public Map<String, Boolean> reveillonDeclenche = new HashMap<>();
    // --- Accueil / spawn ---
    public String guide;
    public int[] spawnChalet;
    public float spawnYaw;
    public TreeSet<String> connus = new TreeSet<>();
    public TreeSet<String> kitDonne = new TreeSet<>();
    // --- Quêtes, flocons, Krampus ---
    public String quetesDate;
    public Map<String, int[]> quetesProgres = new HashMap<>();
    public Map<String, Integer> flocons = new HashMap<>();
    public String krampusSemaine;
    /** uuid -> pseudo (pour les classements) */
    public Map<String, String> noms = new HashMap<>();
    /** Joueurs qui ont demandé à ne plus voir l'invitation Xaero's Minimap. */
    public TreeSet<String> xaeroMasque = new TreeSet<>();

    private transient Path file;

    public static NoelData load(Path file) {
        NoelData d = null;
        try {
            if (Files.exists(file)) {
                d = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), new TypeToken<NoelData>() {}.getType());
            }
        } catch (Exception e) {
            NoelMod.LOGGER.error("[NoelMod] données illisibles, on repart de zéro", e);
        }
        if (d == null) d = new NoelData();
        if (d.avent == null) d.avent = new HashMap<>();
        if (d.courseRecords == null) d.courseRecords = new HashMap<>();
        if (d.sapins == null) d.sapins = new HashMap<>();
        if (d.votes == null) d.votes = new HashMap<>();
        if (d.chaussettes == null) d.chaussettes = new HashMap<>();
        if (d.chaussettesOuvertes == null) d.chaussettesOuvertes = new HashMap<>();
        if (d.reveillonServis == null) d.reveillonServis = new HashMap<>();
        if (d.reveillonDeclenche == null) d.reveillonDeclenche = new HashMap<>();
        if (d.noms == null) d.noms = new HashMap<>();
        if (d.connus == null) d.connus = new TreeSet<>();
        if (d.quetesProgres == null) d.quetesProgres = new HashMap<>();
        if (d.flocons == null) d.flocons = new HashMap<>();
        if (d.kitDonne == null) d.kitDonne = new TreeSet<>();
        d.file = file;
        return d;
    }

    public boolean aOuvert(int annee, String uuid, int jour) {
        return getJours(annee, uuid).contains(jour);
    }

    public TreeSet<Integer> getJours(int annee, String uuid) {
        return avent.computeIfAbsent(String.valueOf(annee), k -> new HashMap<>()).computeIfAbsent(uuid, k -> new TreeSet<>());
    }

    public void marquer(int annee, String uuid, int jour) {
        getJours(annee, uuid).add(jour);
        save();
    }

    public void save() {
        if (file == null) return;
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (Exception e) {
            NoelMod.LOGGER.error("[NoelMod] impossible d'enregistrer les données", e);
        }
    }
}
