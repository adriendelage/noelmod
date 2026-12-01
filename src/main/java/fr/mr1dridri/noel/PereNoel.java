package fr.mr1dridri.noel;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Le Père Noël passe la nuit près d'un joueur ; chacun peut lui parler une fois pour un cadeau. */
public final class PereNoel {
    private PereNoel() {}

    public static final String TAG = "noelmod_pere_noel";
    private static final String NOM = "§c§l🎅 Père Noël";

    private static UUID santa;

    /** Le Père Noël actuellement présent (ou null). */
    public static net.minecraft.world.entity.Entity entite() {
        return santa == null || santaLevel == null ? null : santaLevel.getEntity(santa);
    }
    private static ServerLevel santaLevel;
    private static long finTick;
    private static final Set<UUID> servis = new HashSet<>();
    private static boolean nuitPrecedente = false;
    private static long visitePrevue = -1;

    private static final String[] MERCI = {
            "Ho ho ho ! Tu as été très sage cette année, %s !",
            "Tiens %s, je l'ai emballé moi-même. Enfin... un lutin l'a fait.",
            "Joyeux Noël %s ! Ne l'ouvre pas avant... bon, ouvre-le maintenant.",
            "Ho ho ho ! Rudolph m'a dit que tu avais bien construit cette année, %s.",
            "%s ! Tu es sur la liste des enfants sages. De justesse.",
    };
    private static final String[] DEJA = {
            "Ho ho ho ! Un seul cadeau par visite, petit malin !",
            "Je t'ai vu, %s... tu as déjà eu le tien !",
            "Les lutins comptent les cadeaux, %s. Tu as déjà eu ta part !",
    };

    /** Profil « texture du pack » : assets/noelmod/textures/entity/pere_noel.png */
    public static ResolvableProfile skinPereNoel() {
        JsonObject json = new JsonObject();
        json.addProperty("texture", NoelMod.MOD_ID + ":entity/pere_noel");
        json.addProperty("model", "wide");
        return ResolvableProfile.CODEC.parse(JsonOps.INSTANCE, json)
                .resultOrPartial(err -> NoelMod.LOGGER.warn("[NoelMod] skin du Père Noël invalide : {}", err))
                .orElse(null);
    }

    public static boolean present() {
        return santa != null;
    }

    public static void tick(MinecraftServer s) {
        if (!NoelMod.config.pereNoel || !NoelMod.saisonActive()) {
            if (present()) partir(s, true);
            return;
        }
        ServerLevel ow = s.overworld();
        boolean nuit = ow.isDarkOutside();
        RandomSource rnd = ow.getRandom();

        if (nuit && !nuitPrecedente && !present() && rnd.nextDouble() < NoelMod.config.pereNoelChanceParNuit) {
            visitePrevue = NoelMod.tick() + 200 + rnd.nextInt(2400); // entre 10 s et 2 min après la tombée de la nuit
        }
        nuitPrecedente = nuit;

        if (visitePrevue > 0 && NoelMod.tick() >= visitePrevue) {
            visitePrevue = -1;
            List<ServerPlayer> joueurs = ow.players();
            if (!joueurs.isEmpty() && nuit) {
                arriver(s, joueurs.get(rnd.nextInt(joueurs.size())));
            }
        }

        if (present()) {
            Entity e = santaLevel.getEntity(santa);
            if (e == null || e.isRemoved()) {
                reset();
                return;
            }
            if (NoelMod.tick() >= finTick) { // il reste toute la durée prévue, de jour comme de nuit
                partir(s, true);
                return;
            }
            if (NoelMod.tick() % 10 == 0) {
                santaLevel.sendParticles(ParticleTypes.SNOWFLAKE, e.getX(), e.getY() + 2.3, e.getZ(), 4, 0.5, 0.2, 0.5, 0.01);
                ServerPlayer proche = null;
                double best = 16 * 16;
                for (ServerPlayer p : santaLevel.players()) {
                    double d = p.distanceToSqr(e);
                    if (d < best) {
                        best = d;
                        proche = p;
                    }
                }
                if (proche != null && e instanceof Mannequin m) {
                    m.lookAt(EntityAnchorArgument.Anchor.EYES, proche.getEyePosition());
                    m.setYHeadRot(m.getYRot());
                    m.setYBodyRot(m.getYRot());
                }
            }
            if (NoelMod.tick() % 400 == 0) {
                Fx.son(santaLevel, e.getX(), e.getY(), e.getZ(), SoundEvents.NOTE_BLOCK_BELL, 1.5f, 1.2f);
            }
        }
    }

    /** Fait apparaître le Père Noël près du joueur. */
    public static boolean arriver(MinecraftServer s, ServerPlayer cible) {
        return arriver(s, cible.level(), cible.getX(), cible.getY(), cible.getZ(), cible.getPlainTextName());
    }

    /** Fait apparaître le Père Noël autour d'une position (x, y, z). */
    public static boolean arriver(MinecraftServer s, ServerLevel level, double cx, double cy, double cz, String nomLieu) {
        if (present()) partir(s, false);
        RandomSource rnd = level.getRandom();
        double angle = rnd.nextDouble() * Math.PI * 2;
        double dist = 4 + rnd.nextDouble() * 3;
        int x = (int) Math.floor(cx + Math.cos(angle) * dist);
        int z = (int) Math.floor(cz + Math.sin(angle) * dist);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (Math.abs(y - cy) > 6) { // falaise, grotte... on se pose juste à côté
            x = (int) Math.floor(cx) + 2;
            z = (int) Math.floor(cz);
            y = (int) Math.floor(cy);
        }

        Mannequin m = EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.EVENT);
        if (m == null) return false;
        m.snapTo(x + 0.5, y, z + 0.5, rnd.nextFloat() * 360f, 0f);
        m.setCustomName(Fx.txt(NOM));
        m.setCustomNameVisible(true);
        m.setPermanentlyInvulnerable(true);
        ResolvableProfile skin = NoelMod.config.packRessources ? skinPereNoel() : null;
        if (skin != null) {
            m.setComponent(DataComponents.PROFILE, skin); // skin fourni par le pack de ressources
        } else {
            m.setItemSlot(EquipmentSlot.HEAD, Cadeaux.teint(Items.LEATHER_HELMET, null, Fx.ROUGE));
            m.setItemSlot(EquipmentSlot.CHEST, Cadeaux.teint(Items.LEATHER_CHESTPLATE, null, Fx.ROUGE));
            m.setItemSlot(EquipmentSlot.LEGS, Cadeaux.teint(Items.LEATHER_LEGGINGS, null, Fx.ROUGE));
            m.setItemSlot(EquipmentSlot.FEET, Cadeaux.teint(Items.LEATHER_BOOTS, null, 0x212121));
        }
        m.setItemSlot(EquipmentSlot.MAINHAND, Cadeaux.creer(Cadeaux.Type.PERE_NOEL, 0));
        m.addTag(TAG);
        // À définir AVANT addFreshEntity : l'événement de chargement d'entité appelle nettoyer(),
        // qui supprimerait sinon ce Père Noël en le prenant pour un fantôme.
        santa = m.getUUID();
        santaLevel = level;
        if (!level.addFreshEntity(m)) {
            reset();
            return false;
        }
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), "data merge entity " + m.getUUID() + " {immovable:1b}");
        Carte.balise(m, Carte.COUL_PERE_NOEL);

        finTick = NoelMod.tick() + NoelMod.config.pereNoelDureeSecondes * 20L;
        servis.clear();

        level.sendParticles(ParticleTypes.CLOUD, m.getX(), m.getY() + 1, m.getZ(), 40, 0.6, 1, 0.6, 0.05);
        Fx.paillettes(level, m.getX(), m.getY() + 1, m.getZ(), 30);
        for (int i = 0; i < 4; i++) {
            final int k = i;
            NoelMod.plus(i * 12, () -> Fx.feuArtifice(level, m.getX() + (k - 1.5) * 3, m.getY() + 1, m.getZ() + (k % 2 == 0 ? 3 : -3), 1));
        }
        Fx.jingleBells(s);
        int minutes = Math.max(1, NoelMod.config.pereNoelDureeSecondes / 60);
        Fx.broadcast(s, "§c§lHo ho ho ! §r§fLe §cPère Noël §fvient d'atterrir près de §e" + nomLieu
                + " §7(" + x + " " + y + " " + z + ")§f ! Faites-lui un §eclic droit §fpour recevoir un cadeau. Il repart dans §e" + minutes + " min§f !");
        return true;
    }

    private static final java.util.Map<UUID, Long> dernierClic = new java.util.HashMap<>();

    public static void interaction(ServerPlayer p, Entity e) {
        if (!e.getUUID().equals(santa)) return;
        // Le client envoie souvent deux paquets par clic (interact_at + interact) : on dédoublonne.
        Long dernier = dernierClic.put(p.getUUID(), NoelMod.tick());
        if (dernier != null && NoelMod.tick() - dernier < 5) return;
        RandomSource rnd = p.getRandom();
        String nom = p.getPlainTextName();
        if (servis.add(p.getUUID())) {
            Cadeaux.donner(p, Cadeaux.creer(Cadeaux.Type.PERE_NOEL, 0));
            Flocons.ajouter(p, 2, "Père Noël");
            p.sendSystemMessage(Fx.txt("§c<🎅 Père Noël> §f" + String.format(MERCI[rnd.nextInt(MERCI.length)], nom)));
            Fx.paillettes(p.level(), e.getX(), e.getY() + 1.5, e.getZ(), 20);
            Fx.son(p.level(), e.getX(), e.getY(), e.getZ(), SoundEvents.NOTE_BLOCK_CHIME, 1f, 1.5f);
            Fx.sonJoueur(p, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 1f);
        } else {
            p.sendSystemMessage(Fx.txt("§c<🎅 Père Noël> §f" + String.format(DEJA[rnd.nextInt(DEJA.length)], nom)));
        }
    }

    public static void partir(MinecraftServer s, boolean effets) {
        if (santa != null && santaLevel != null) {
            Entity e = santaLevel.getEntity(santa);
            if (e != null) {
                if (effets) {
                    santaLevel.sendParticles(ParticleTypes.CLOUD, e.getX(), e.getY() + 1, e.getZ(), 50, 0.6, 1.2, 0.6, 0.08);
                    Fx.feuArtifice(santaLevel, e.getX(), e.getY() + 1, e.getZ(), 2);
                    Fx.son(santaLevel, e.getX(), e.getY(), e.getZ(), SoundEvents.NOTE_BLOCK_BELL, 2f, 0.8f);
                }
                e.discard();
            }
            if (effets) Fx.broadcast(s, "§fLe §cPère Noël §fs'envole vers d'autres cheminées... 🦌 §7(" + servis.size() + " cadeau(x) distribué(s))");
        }
        reset();
    }

    /** Retire un Père Noël « fantôme » resté dans le monde après un redémarrage. */
    public static void nettoyer(Entity e) {
        if (e.entityTags().contains(TAG) && !e.getUUID().equals(santa)) {
            NoelMod.plus(0, e::discard);
        }
    }

    private static void reset() {
        santa = null;
        santaLevel = null;
        servis.clear();
    }
}
