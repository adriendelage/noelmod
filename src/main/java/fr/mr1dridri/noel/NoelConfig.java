package fr.mr1dridri.noel;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Configuration éditable dans config/noelmod.json (rechargeable avec /noel reload). */
public class NoelConfig {
    /** Active le mod en dehors de décembre (utile pour tester). */
    public boolean actifToutLeTemps = false;
    /** Force le jour de décembre utilisé (1-31). 0 = date réelle. */
    public int jourForce = 0;

    // --- Calendrier de l'Avent ---
    public boolean avent = true;

    // --- Père Noël ---
    public boolean pereNoel = true;
    /** Chance (0-1) que le Père Noël passe chaque nuit. */
    public double pereNoelChanceParNuit = 1.0;
    /** Durée de sa visite en secondes. */
    public int pereNoelDureeSecondes = 180;

    // --- Ambiance ---
    public boolean flocons = true;
    public boolean titreConnexion = true;
    public boolean motdFestif = true;
    public String motd = "§c❄ §fServeur de Noël §c❄ §a— Calendrier de l'Avent ouvert !";
    public boolean clochesMinuit = true;
    public boolean feuxArtificeNoel = true;
    /** Chance (0-1) qu'un zombie apparaisse avec un bonnet rouge de lutin. */
    public double chanceZombieLutin = 0.35;
    /** Chance (0-1) qu'un monstre tué par un joueur lâche un cadeau. */
    public double chanceCadeauMonstre = 0.03;

    // --- Villages décorés ---
    /** Décore automatiquement les villages quand un joueur s'en approche. */
    public boolean villagesDecores = true;
    public boolean villagesSapin = true;
    public boolean villagesLanternes = true;
    /** Lumières sous les débords de toit + guirlandes tendues au-dessus des rues. */
    public boolean villagesGuirlandes = true;
    /** Lampadaires (barrière + lanterne) le long des chemins. */
    public boolean villagesLampadaires = true;
    public boolean villagesNeige = true;

    // --- Traîneaux du Père Noël (structures avec coffre de cadeaux) ---
    public boolean traineaux = true;
    /** En moyenne 1 traîneau pour N chunks (200 ≈ un tous les 225 blocs, moins en terrain accidenté). */
    public int traineauxRarete = 200;

    // --- Grinch ---
    public boolean grinch = true;
    public double grinchChanceParNuit = 0.35;
    public int grinchDureeSecondes = 150;

    // --- Réveillon (24 décembre minuit, heure réelle du serveur) ---
    public boolean reveillon = true;

    // --- Tempête de neige ---
    public boolean tempete = true;
    /** Chance qu'une tempête se lève, testée toutes les 5 minutes. */
    public double tempeteChance = 0.06;
    public int tempeteDureeMinutes = 5;

    // --- Chasse aux cadeaux (une par jour) ---
    public boolean chasse = true;
    /** Heure réelle à partir de laquelle la chasse du jour démarre (si un joueur est connecté). */
    public int chasseHeure = 18;
    public int chasseDistanceMin = 150;
    public int chasseDistanceMax = 500;

    // --- Rennes ---
    public boolean rennes = true;
    public int rennesMax = 16;

    // --- Lutins marchands ---
    public boolean lutins = true;
    /** Chance (toutes les minutes) qu'un lutin arrive près d'un joueur s'il n'y en a pas déjà un. */
    public double lutinChance = 0.04;
    public int lutinDureeMinutes = 15;

    // --- Bonshommes de neige vivants ---
    public boolean bonshommes = true;
    public int bonshommesMax = 10;

    // --- Accueil (chalet de spawn, guide, règles) ---
    public String nomServeur = "Serveur de Dridri";
    public java.util.List<String> regles = java.util.List.of(
            "Respecte tout le monde : pas d'insultes ni de harcèlement.",
            "Pas de grief : ne casse pas et ne vole pas les constructions des autres.",
            "Pas de triche (x-ray, fly, hacks...).",
            "Le PvP, c'est seulement si les deux joueurs sont d'accord (ou pendant /bataille).",
            "Construis à au moins 50 blocs du spawn pour garder le chalet dégagé.",
            "Amuse-toi et profite des animations de Noël (/noel) !");
    public boolean kitBienvenue = true;
    public boolean commandeSpawn = true;
    /** /home : retour à son lit (ou ancre de réapparition). */
    public boolean commandeHome = true;
    /** Temps d'immobilité avant la téléportation (annulée si on bouge ou si on est touché). 0 = instantané. */
    public int homeAttenteSecondes = 3;
    /** Délai entre deux /home (les OP n'en ont pas). */
    public int homeRechargeSecondes = 60;

    // --- Quêtes du jour, flocons ---
    public boolean quetes = true;
    /** Affiche les flocons dans la liste des joueurs (Tab) et le titre de Champion de Noël. */
    public boolean floconsTab = true;

    // --- Krampus (boss hebdomadaire) ---
    public boolean krampus = true;
    /** Jour de la semaine (MONDAY ... SUNDAY) et heure réelle du rendez-vous. */
    public String krampusJour = "SATURDAY";
    public int krampusHeure = 20;
    public int krampusVie = 300;
    public int krampusDureeMinutes = 10;

    // --- Musique et Nouvel An ---
    /** Le chalet joue des chants de Noël quand un joueur est à proximité. */
    public boolean musiqueChalet = true;
    public boolean nouvelAn = true;

    // --- Pack de ressources ---
    /** true quand le pack de Noël est imposé dans server.properties : textures des cadeaux + skin du Père Noël. */
    public boolean packRessources = false;

    // --- Bataille de boules de neige ---
    public int batailleDureeMinutesParDefaut = 5;
    /** Dégâts infligés par une boule de neige pendant la bataille (1.0 = un demi-cœur). */
    public float batailleDegats = 1.0f;
    public int batailleRecharge = 16;

    // --- Cartes & minimap ---
    /** Père Noël, Grinch et Krampus apparaissent sur la barre de localisation vanilla (couleur dédiée). */
    public boolean balisesCarte = true;
    /** Le guide du chalet apparaît aussi sur la barre de localisation (point doré). */
    public boolean baliseChalet = true;
    /** Xaero's Minimap : mode fair-play (pas de radar d'entités ni de mode grotte). */
    public boolean xaeroFairPlay = false;
    /** Xaero's Minimap : désactive complètement la minimap des joueurs. */
    public boolean xaeroDesactiverMinimap = false;
    /** Envoie le code de réinitialisation Xaero à la connexion (lève un ancien fair-play). */
    public boolean xaeroResetALaConnexion = false;
    /** À la connexion, invite les joueurs qui n'ont pas Xaero's Minimap à l'installer (liens cliquables). */
    public boolean xaeroInviter = true;
    /** Expulse (avec le lien) les joueurs sans Xaero's Minimap. Les opérateurs sont exemptés. */
    public boolean xaeroObligatoire = false;

    // --- Montures de Noël (/monture) ---
    public boolean montures = true;
    /** Flocons ❄ cumulés nécessaires pour débloquer chaque monture (les OP ont tout). */
    public int montureSeuilRenne = 0;
    public int montureSeuilChameau = 30;
    public int montureSeuilTraineau = 100;
    /** La monture repart si personne ne la monte pendant ce temps. */
    public int montureAbandonSecondes = 60;
    /** Seuils des montures fantastiques (id → flocons ❄ cumulés). Complété automatiquement au démarrage. */
    public java.util.Map<String, Integer> montureSeuils = new java.util.LinkedHashMap<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static NoelConfig load(Path file) {
        try {
            if (Files.exists(file)) {
                NoelConfig cfg = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), NoelConfig.class);
                if (cfg != null) {
                    cfg.save(file); // réécrit avec les éventuelles nouvelles options
                    return cfg;
                }
            }
        } catch (Exception e) {
            NoelMod.LOGGER.error("[NoelMod] config illisible, valeurs par défaut utilisées", e);
        }
        NoelConfig cfg = new NoelConfig();
        cfg.save(file);
        return cfg;
    }

    public void save(Path file) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (IOException e) {
            NoelMod.LOGGER.error("[NoelMod] impossible d'écrire la config", e);
        }
    }
}
