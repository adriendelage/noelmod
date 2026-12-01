package fr.mr1dridri.noel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Montures, 100 % côté serveur (aucun mod client) :
 * <ul>
 *   <li><b>Noël</b> (contrôle vanilla) : renne, chameau des Rois mages, traîneau volant, baleine céleste.</li>
 *   <li><b>Fantastiques</b> (pilotées par le serveur à partir des touches du cavalier) : n'importe quel mob
 *       devient une monture — agrandi via l'attribut {@code scale}, avec vol, nage, double saut et un pouvoir (Ctrl).</li>
 * </ul>
 * Une monture par joueur, invoquée avec /monture, qui repart toute seule quand on la laisse.
 */
public final class Montures {
    private Montures() {}

    public static final String TAG = "noelmod_monture";

    /** N = contrôle vanilla, S = sol, V = vol, E = eau (nage, lente à terre). */
    public enum Mode { N, S, V, E }

    enum Cat {
        NOEL("§c§lNoël"), TERRE("§2§lTerre"), CIEL("§b§lCiel"), EAU("§3§lEau");
        final String nom;
        Cat(String n) { nom = n; }
    }

    public enum Type {
        // --- Noël (contrôle vanilla) ---
        RENNE("renne", "§c🦌 Renne", Cat.NOEL, Mode.N, EntityTypes.HORSE, 0, 0, 1, 1, 0, "rapide et sauteur", null),
        CHAMEAU("chameau", "§6🐪 Chameau des Rois mages", Cat.NOEL, Mode.N, EntityTypes.CAMEL, 0, 0, 1, 2, 30, "2 places, passe les obstacles", null),
        TRAINEAU("traineau", "§b🛷 Traîneau volant", Cat.NOEL, Mode.N, EntityTypes.HAPPY_GHAST, 0, 0, 1, 4, 100, "vole, 4 places", null),
        // --- Terre ---
        LICORNE("licorne", "§dLicorne", Cat.TERRE, Mode.S, EntityTypes.HORSE, 0.50, 0.75, 1, 1, 150, "traînée arc-en-ciel", "Bénédiction : régénère les cavaliers"),
        OURS("ours", "§fOurs polaire", Cat.TERRE, Mode.S, EntityTypes.POLAR_BEAR, 0.38, 0.55, 1.35, 2, 50, "2 places, costaud", "Rugissement : repousse les monstres"),
        DESTRIER("destrier", "§8Destrier maudit", Cat.TERRE, Mode.S, EntityTypes.SKELETON_HORSE, 0.55, 0.7, 1, 1, 300, "sabots de flammes d'âme, résistance au feu", "Galop infernal : accélération"),
        MAMMOUTH("mammouth", "§6Mammouth de guerre", Cat.TERRE, Mode.S, EntityTypes.RAVAGER, 0.32, 0.5, 1.5, 3, 300, "3 places, colosse", "Piétinement : onde de choc"),
        TIGRE("tigre", "§bTigre des neiges", Cat.TERRE, Mode.S, EntityTypes.OCELOT, 0.52, 0.7, 2.4, 1, 150, "gèle l'eau sous ses pattes", "Bond : saut en avant"),
        CERF("cerf", "§dCerf de cristal", Cat.TERRE, Mode.S, EntityTypes.GOAT, 0.46, 0.8, 1.6, 1, 50, "bois scintillants", "Lueur de cristal : révèle les monstres"),
        QILIN("qilin", "§6Qilin", Cat.TERRE, Mode.S, EntityTypes.HORSE, 0.5, 0.75, 1, 1, 150, "rebondit en l'air sur un nuage (double saut)", "Nuage : chute lente"),
        KITSUNE("kitsune", "§fKitsune", Cat.TERRE, Mode.S, EntityTypes.FOX, 0.5, 0.65, 2.6, 1, 50, "feux follets bleus", "Pas de renard : ruée éclair"),
        LOUP("loup", "§7Loup lunaire", Cat.TERRE, Mode.S, EntityTypes.WOLF, 0.5, 0.65, 2.0, 1, 50, "vision nocturne", "Hurlement : révèle les monstres au loin"),
        TREANT("treant", "§2Tréant moussu", Cat.TERRE, Mode.S, EntityTypes.SNIFFER, 0.24, 0.45, 1.1, 3, 300, "3 places dans ses branches, fait fleurir", "Sève : soigne et fait éclore des fleurs"),
        RHINO("rhino", "§7Rhino cornu", Cat.TERRE, Mode.S, EntityTypes.RAVAGER, 0.42, 0.5, 1.0, 3, 150, "3 places (archers dans le palanquin)", "Charge : fonce et renverse"),
        JACKALOPE("jackalope", "§fJackalope", Cat.TERRE, Mode.S, EntityTypes.RABBIT, 0.42, 1.15, 3.0, 1, 50, "sauts gigantesques", "Super bond"),
        // --- Ciel ---
        PEGASE("pegase", "§fPégase", Cat.CIEL, Mode.V, EntityTypes.HORSE, 0.7, 0, 1, 1, 300, "cheval ailé", "Coup d'aile : accélération"),
        GRIFFON("griffon", "§eGriffon", Cat.CIEL, Mode.V, EntityTypes.PARROT, 0.72, 0, 3.2, 1, 150, "rapace royal", "Piqué : plongeon foudroyant"),
        PHENIX("phenix", "§cPhénix", Cat.CIEL, Mode.V, EntityTypes.PARROT, 0.75, 0, 3.2, 1, 500, "ailes de feu, résistance au feu", "Tornade de flammes"),
        PHALENE("phalene", "§9Phalène lunaire", Cat.CIEL, Mode.V, EntityTypes.ALLAY, 0.6, 0, 3.0, 1, 300, "uniquement sous la lune", "Poudre de lune : chute lente + vision nocturne"),
        BALEINE("baleine", "§9Baleine céleste", Cat.CIEL, Mode.N, EntityTypes.HAPPY_GHAST, 0, 0, 1.4, 6, 500, "6 places sur son dos", null),
        LIBELLULE("libellule", "§aLibellule émeraude", Cat.CIEL, Mode.V, EntityTypes.BEE, 1.0, 0, 2.6, 1, 300, "la plus rapide des volantes", "Turbo"),
        BELIER("belier", "§fBélier nimbus", Cat.CIEL, Mode.V, EntityTypes.SHEEP, 0.55, 0, 1.6, 2, 300, "flotte sur un nuage et fait pleuvoir (pousse les cultures)", "Averse : éteint le feu, arrose"),
        // --- Eau ---
        TORTUE("tortue", "§2Tortue-dragon", Cat.EAU, Mode.E, EntityTypes.TURTLE, 0.55, 0.42, 3.0, 2, 150, "2 places, respiration aquatique", "Carapace : résistance"),
        NARVAL("narval", "§3Narval des marées", Cat.EAU, Mode.E, EntityTypes.DOLPHIN, 0.75, 0.5, 1.6, 1, 150, "nageur ultra-rapide, puissance de conduit", "Ruée des marées");

        final String id, nom, desc, pouvoir;
        final Cat cat;
        public final Mode mode;
        final EntityType<? extends Mob> type;
        final double vitesse, saut, echelle;
        final int places, seuilDefaut;

        Type(String id, String nom, Cat cat, Mode mode, EntityType<? extends Mob> type, double vitesse, double saut,
             double echelle, int places, int seuil, String desc, String pouvoir) {
            this.id = id; this.nom = nom; this.cat = cat; this.mode = mode; this.type = type; this.vitesse = vitesse;
            this.saut = saut; this.echelle = echelle; this.places = places; this.seuilDefaut = seuil; this.desc = desc; this.pouvoir = pouvoir;
        }

        int seuil() {
            var c = NoelMod.config;
            return switch (this) {
                case RENNE -> c.montureSeuilRenne;
                case CHAMEAU -> c.montureSeuilChameau;
                case TRAINEAU -> c.montureSeuilTraineau;
                default -> c.montureSeuils.getOrDefault(id, seuilDefaut);
            };
        }

        boolean nuit() { return this == PHALENE; }

        boolean volante() { return mode == Mode.V || this == BALEINE || this == TRAINEAU; }

        static Type depuis(String s) {
            for (Type t : values()) if (t.id.equalsIgnoreCase(s)) return t;
            return null;
        }
    }

    /** État de pilotage d'une monture. */
    private static final class Etat {
        double vy;
        int sautsAir;
        boolean sautAvant, ctrlAvant;
        long recharge, dashFin;
        double dashMult = 1;
        Set<UUID> cavaliers = new HashSet<>();
    }

    private record Invoquee(UUID entite, ServerLevel niveau, Type type, Etat etat) {}

    /** joueur → sa monture actuelle */
    private static final Map<UUID, Invoquee> actives = new HashMap<>();
    /** monture → joueur */
    private static final Map<UUID, UUID> proprietaires = new HashMap<>();
    /** monture → ticks passés sans cavalier */
    private static final Map<UUID, Integer> abandon = new HashMap<>();
    private static final Map<UUID, Long> dernierAppel = new HashMap<>();
    private static boolean configCompletee;

    public static String[] ids() {
        String[] r = new String[Type.values().length];
        for (int i = 0; i < r.length; i++) r[i] = Type.values()[i].id;
        return r;
    }

    private static boolean estOp(ServerPlayer p) {
        return net.minecraft.commands.Commands.hasPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS).test(p.createCommandSourceStack());
    }

    static boolean debloquee(ServerPlayer p, Type t) {
        return estOp(p) || Flocons.de(p.getUUID().toString()) >= t.seuil();
    }

    // ================================================================ commandes

    public static void menu(ServerPlayer p) {
        int f = Flocons.de(p.getUUID().toString());
        MutableComponent m = Component.empty();
        m.append(Fx.txt("§6§l🦌 Montures §r§7(tu as §f" + f + " ❄§7) — clique pour appeler"));
        Cat cat = null;
        for (Type t : Type.values()) {
            if (t.cat != cat) {
                cat = t.cat;
                m.append(Fx.txt("\n " + cat.nom + "§r "));
            }
            boolean ok = debloquee(p, t);
            String survol = t.nom + "\n§7" + t.desc
                    + (t.pouvoir != null ? "\n§eCtrl §7: " + t.pouvoir : "")
                    + (t.places > 1 ? "\n§7Places : §f" + t.places : "")
                    + (t.nuit() ? "\n§9Seulement la nuit" : "")
                    + "\n" + (ok ? "§aDébloquée — clic pour l'appeler" : "§c🔒 " + t.seuil() + " ❄ cumulés");
            String brut = t.nom.replaceAll("§.", "");
            String label = ok ? "§a" + brut : "§8" + brut + " " + t.seuil() + "❄";
            m.append(Fx.txt("[" + label + "§r] ").copy().withStyle(st -> st
                    .withClickEvent(new ClickEvent.RunCommand("/monture " + t.id))
                    .withHoverEvent(new HoverEvent.ShowText(Fx.txt(survol)))));
        }
        m.append(Fx.txt("\n§8Débloquées en cumulant des flocons ❄. En selle : §7ZQSD§8 + regard, §7Espace§8 saut / monter, §7Ctrl§8 pouvoir, §7Maj§8 descendre."
                + "\n§8Ta monture repart si tu la laisses " + NoelMod.config.montureAbandonSecondes + " s. §e/monture renvoyer"));
        p.sendSystemMessage(m);
    }

    public static void appeler(ServerPlayer p, Type t) {
        if (!NoelMod.config.montures) { Fx.msg(p, "§7Les montures sont désactivées sur ce serveur."); return; }
        if (!debloquee(p, t)) {
            Fx.msg(p, "§c🔒 " + t.nom + " §cse débloque à §f" + t.seuil() + " ❄§c (tu en as " + Flocons.de(p.getUUID().toString()) + ").");
            return;
        }
        Long der = dernierAppel.get(p.getUUID());
        if (der != null && NoelMod.tick() - der < 200 && !estOp(p)) {
            Fx.msg(p, "§7Attends encore " + (200 - (NoelMod.tick() - der)) / 20 + " s.");
            return;
        }
        if (p.isPassenger()) { Fx.msg(p, "§7Descends d'abord de ta monture actuelle."); return; }
        if (!(p.level() instanceof ServerLevel lvl)) return;
        if (t.nuit() && !lvl.isDarkOutside()) { Fx.msg(p, t.nom + " §7ne sort que la nuit, sous la lune."); return; }
        renvoyer(p, false);

        Mob m = creer(lvl, p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getPlainTextName(), p, t);
        if (m == null) { Fx.msg(p, "§cImpossible d'appeler ta monture ici."); return; }
        dernierAppel.put(p.getUUID(), NoelMod.tick());
        actives.put(p.getUUID(), new Invoquee(m.getUUID(), lvl, t, new Etat()));
        proprietaires.put(m.getUUID(), p.getUUID());
        abandon.put(m.getUUID(), 0);

        lvl.sendParticles(ParticleTypes.CLOUD, m.getX(), m.getY() + 1, m.getZ(), 30, 0.6 * t.echelle, 0.8, 0.6 * t.echelle, 0.03);
        Fx.flocons(lvl, m.getX(), m.getY() + 1, m.getZ(), 40, 1);
        Fx.son(lvl, m.getX(), m.getY(), m.getZ(), SoundEvents.NOTE_BLOCK_BELL, 1f, 1.4f);
        Fx.son(lvl, m.getX(), m.getY(), m.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.2f);
        p.startRiding(m, true, true);
        Fx.actionBar(p, t.nom + " §fest arrivé ! §7" + (t.pouvoir != null ? "(Ctrl : " + t.pouvoir + ")" : "(" + t.desc + ")"));
    }

    static Mob creer(ServerLevel lvl, double x, double y, double z, float yaw, String nom, LivingEntity p, Type t) {
        Mob m = t.type.create(lvl, EntitySpawnReason.MOB_SUMMONED);
        if (m == null) return null;
        m.snapTo(x, y, z, yaw, 0);
        m.addTag(TAG);
        m.setPersistenceRequired();
        m.setPermanentlyInvulnerable(true);
        m.setCustomNameVisible(true);
        m.setCustomName(Fx.txt(t.nom + " §7de §f" + nom));

        if (t.mode == Mode.N) {
            if (m instanceof AbstractHorse h) {
                h.setTamed(true);
                if (p != null) h.setOwner(p);
                h.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
            }
            switch (t) {
                case RENNE -> {
                    m.setItemSlot(EquipmentSlot.BODY, Cadeaux.teint(Items.LEATHER_HORSE_ARMOR, null, Fx.ROUGE));
                    base(m, Attributes.MOVEMENT_SPEED, 0.34);
                    base(m, Attributes.JUMP_STRENGTH, 0.95);
                    base(m, Attributes.MAX_HEALTH, 30);
                }
                case CHAMEAU -> base(m, Attributes.MOVEMENT_SPEED, 0.12);
                case TRAINEAU -> {
                    m.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.HARNESS.red()));
                    base(m, Attributes.FLYING_SPEED, 0.08);
                }
                case BALEINE -> {
                    m.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.HARNESS.blue()));
                    base(m, Attributes.FLYING_SPEED, 0.07);
                    base(m, Attributes.SCALE, t.echelle);
                }
                default -> {}
            }
        } else {
            // Monture pilotée par le serveur : pas d'IA, on gère toute la physique nous-mêmes.
            m.setNoAi(true);
            m.setNoGravity(true);
            m.setSilent(true);
            base(m, Attributes.SCALE, t.echelle);
            base(m, Attributes.STEP_HEIGHT, t.mode == Mode.S ? 1.1 : 0.6);
            decorer(m, t);
        }
        m.setHealth(m.getMaxHealth());
        // À enregistrer AVANT addFreshEntity : l'événement de chargement d'entité appelle chargee(),
        // qui supprimerait sinon cette monture en la prenant pour un fantôme d'avant redémarrage.
        proprietaires.put(m.getUUID(), p != null ? p.getUUID() : new UUID(0, 0));
        if (!lvl.addFreshEntity(m)) {
            proprietaires.remove(m.getUUID());
            return null;
        }
        m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, false, false));
        return m;
    }

    private static void decorer(Mob m, Type t) {
        switch (t) {
            case LICORNE -> {
                m.setComponent(DataComponents.HORSE_VARIANT, net.minecraft.world.entity.animal.equine.Variant.WHITE);
                m.setItemSlot(EquipmentSlot.BODY, Cadeaux.teint(Items.LEATHER_HORSE_ARMOR, null, 0xF48FB1));
            }
            case QILIN -> {
                m.setComponent(DataComponents.HORSE_VARIANT, net.minecraft.world.entity.animal.equine.Variant.CREAMY);
                m.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.GOLDEN_HORSE_ARMOR));
            }
            case PEGASE -> {
                m.setComponent(DataComponents.HORSE_VARIANT, net.minecraft.world.entity.animal.equine.Variant.WHITE);
                m.setItemSlot(EquipmentSlot.BODY, Cadeaux.teint(Items.LEATHER_HORSE_ARMOR, null, 0x90CAF9));
            }
            case GRIFFON -> m.setComponent(DataComponents.PARROT_VARIANT, net.minecraft.world.entity.animal.parrot.Parrot.Variant.YELLOW_BLUE);
            case PHENIX -> m.setComponent(DataComponents.PARROT_VARIANT, net.minecraft.world.entity.animal.parrot.Parrot.Variant.RED_BLUE);
            case KITSUNE -> m.setComponent(DataComponents.FOX_VARIANT, net.minecraft.world.entity.animal.fox.Fox.Variant.SNOW);
            case JACKALOPE -> m.setComponent(DataComponents.RABBIT_VARIANT, net.minecraft.world.entity.animal.rabbit.Rabbit.Variant.WHITE_SPLOTCHED);
            case BELIER -> m.setComponent(DataComponents.SHEEP_COLOR, DyeColor.WHITE);
            default -> {}
        }
    }

    private static void base(Mob m, Holder<Attribute> a, double v) {
        var inst = m.getAttribute(a);
        if (inst != null) inst.setBaseValue(v);
    }

    public static void renvoyer(ServerPlayer p, boolean message) {
        Invoquee i = actives.remove(p.getUUID());
        if (i == null) {
            if (message) Fx.msg(p, "§7Tu n'as pas de monture appelée. §e/monture");
            return;
        }
        Entity e = i.niveau().getEntity(i.entite());
        proprietaires.remove(i.entite());
        abandon.remove(i.entite());
        if (e != null) disparaitre(e, i.type());
        if (message) Fx.msg(p, i.type().nom + " §7est reparti. ✨");
    }

    private static void disparaitre(Entity e, Type t) {
        if (e.level() instanceof ServerLevel lvl) {
            lvl.sendParticles(ParticleTypes.CLOUD, e.getX(), e.getY() + 1, e.getZ(), 25, 0.6, 0.8, 0.6, 0.03);
            Fx.flocons(lvl, e.getX(), e.getY() + 1, e.getZ(), 30, 1);
            Fx.son(lvl, e.getX(), e.getY(), e.getZ(), SoundEvents.NOTE_BLOCK_CHIME, 0.8f, 1.6f);
            // les cavaliers d'une monture volante ne s'écrasent pas
            if (t.volante())
                for (Entity pa : e.getPassengers())
                    if (pa instanceof LivingEntity le) le.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 160, 0));
        }
        e.ejectPassengers();
        e.discard();
    }

    // ================================================================ pilotage

    private static ServerPlayer pilote(Entity m, UUID proprio) {
        for (Entity pa : m.getPassengers())
            if (pa instanceof ServerPlayer sp && sp.getUUID().equals(proprio)) return sp;
        return null;
    }

    /** Déplace une monture fantastique à partir des touches de son propriétaire (ou la laisse tomber / planer). */
    private static void piloter(Mob m, Invoquee i, ServerPlayer p) {
        Input in = p != null ? p.getLastClientInput() : Input.EMPTY;
        bouger(m, i, in, p != null ? p.getYRot() : m.getYRot(), p != null ? p.getXRot() : 0, p != null, p);
    }

    /** Test : simule n ticks de pilotage avec une entrée donnée ; renvoie la position finale. */
    static Vec3 simuler(ServerLevel lvl, Type t, Input in, float yaw, float pitch, int n, double x0, double y0, double z0) {
        Mob m = creer(lvl, x0, y0, z0, yaw, "Test", null, t);
        if (m == null) return null;
        Invoquee i = new Invoquee(m.getUUID(), lvl, t, new Etat());
        for (int k = 0; k < n; k++) { m.tick(); bouger(m, i, in, yaw, pitch, true, null); }
        Vec3 r = m.position();
        proprietaires.remove(m.getUUID());
        m.discard();
        return r;
    }

    private static void bouger(Mob m, Invoquee i, Input in, float yaw, float pitch, boolean pilote, ServerPlayer p) {
        Type t = i.type();
        Etat e = i.etat();
        long now = NoelMod.tick();
        boolean eau = m.isInWater();

        boolean saut = in.jump();
        boolean sautFront = saut && !e.sautAvant;
        e.sautAvant = saut;
        boolean ctrl = in.sprint();
        boolean ctrlFront = ctrl && !e.ctrlAvant;
        e.ctrlAvant = ctrl;

        boolean vol3d = t.mode == Mode.V || (t.mode == Mode.E && eau);
        if (pilote) {
            m.setYRot(yaw);
            m.setYBodyRot(yaw);
            m.setYHeadRot(yaw);
            m.setXRot(vol3d ? Math.max(-30, Math.min(30, pitch * 0.5f)) : 0);
            if (ctrlFront && t.pouvoir != null && p != null) pouvoir(m, i, p);
        }
        double vit = t.vitesse * (now < e.dashFin ? e.dashMult : 1);
        if (t.mode == Mode.E && !eau) vit = t == Type.NARVAL ? 0.08 : 0.12;

        int av = !pilote ? 0 : (in.forward() ? 1 : 0) - (in.backward() ? 1 : 0);
        int la = !pilote ? 0 : (in.left() ? 1 : 0) - (in.right() ? 1 : 0);
        if (now < e.dashFin && pilote) av = 1; // une ruée avance toujours
        double rad = Math.toRadians(m.getYRot());
        double fx = -Math.sin(rad), fz = Math.cos(rad), lx = Math.cos(rad), lz = Math.sin(rad);
        double avance = av > 0 ? 1 : av < 0 ? -0.45 : 0;

        double hx, hz, vy;
        if (vol3d) {
            double pr = Math.toRadians(pitch);
            double cp = Math.cos(pr);
            hx = (fx * avance * cp + lx * la * 0.6) * vit;
            hz = (fz * avance * cp + lz * la * 0.6) * vit;
            vy = av > 0 ? -Math.sin(pr) * vit : 0;
            if (saut) vy = Math.max(vy, vit * 0.6);
            if (!pilote) vy = t.mode == Mode.V ? 0 : 0.02; // plane / remonte doucement
            if (t == Type.NARVAL && sautFront && !m.isUnderWater()) {
                // bond hors de l'eau
                e.vy = 0.9;
                vy = 0.9;
            }
            e.sautsAir = 0;
        } else {
            hx = (fx * avance + lx * la * 0.6) * vit;
            hz = (fz * avance + lz * la * 0.6) * vit;
            if (m.onGround()) {
                e.sautsAir = 0;
                if (e.vy <= 0) e.vy = saut && t.saut > 0 ? t.saut : 0;
            } else {
                e.vy = (e.vy - 0.08) * 0.98;
                if (sautFront && t == Type.QILIN && e.sautsAir < 1) {
                    e.sautsAir++;
                    e.vy = t.saut;
                    i.niveau().sendParticles(ParticleTypes.CLOUD, m.getX(), m.getY(), m.getZ(), 25, 0.7, 0.1, 0.7, 0.02);
                    Fx.son(i.niveau(), m.getX(), m.getY(), m.getZ(), SoundEvents.WOOL_PLACE, 1f, 0.8f);
                }
            }
            if (eau && t.mode == Mode.S) e.vy = saut ? 0.12 : Math.max(e.vy, -0.05); // flotte en surface
            if (t.mode == Mode.E && m.onGround() && saut) e.vy = 0.42;
            vy = Math.max(e.vy, -3.0);
        }

        m.move(MoverType.SELF, new Vec3(hx, vy, hz));
        if (!vol3d && m.verticalCollision && e.vy > 0 && !m.onGround()) e.vy = 0;
        m.setDeltaMovement(Vec3.ZERO);
        m.fallDistance = 0;
    }

    // ================================================================ pouvoirs

    private static List<LivingEntity> monstres(ServerLevel lvl, Entity c, double r) {
        return lvl.getEntitiesOfClass(LivingEntity.class, new AABB(c.blockPosition()).inflate(r), x -> x instanceof Enemy && x.isAlive());
    }

    private static void effet(Entity m, Holder<MobEffect> eff, int ticks, int niveau) {
        for (Entity pa : m.getPassengers())
            if (pa instanceof LivingEntity le) le.addEffect(new MobEffectInstance(eff, ticks, niveau, false, false, true));
    }

    private static void repousser(LivingEntity c, double x, double z, double force) {
        double dx = c.getX() - x, dz = c.getZ() - z, d = Math.max(0.3, Math.sqrt(dx * dx + dz * dz));
        c.push(dx / d * force, 0.5, dz / d * force);
        c.needsSync = true;
    }

    private static void dash(Etat e, int ticks, double mult) {
        e.dashFin = NoelMod.tick() + ticks;
        e.dashMult = mult;
    }

    private static void pouvoir(Mob m, Invoquee i, ServerPlayer p) {
        Etat e = i.etat();
        long now = NoelMod.tick();
        if (now < e.recharge) {
            Fx.actionBar(p, "§7" + i.type().pouvoir.split(" :")[0] + " — encore §f" + (e.recharge - now + 19) / 20 + " s");
            return;
        }
        ServerLevel lvl = i.niveau();
        double x = m.getX(), y = m.getY(), z = m.getZ();
        int cd;
        switch (i.type()) {
            case LICORNE -> {
                effet(m, MobEffects.REGENERATION, 120, 1);
                for (int k = 0; k < 7; k++)
                    lvl.sendParticles(new DustParticleOptions(arcEnCiel(k / 7f), 1.5f), x, y + 1.5, z, 12, 1.2, 0.8, 1.2, 0);
                Fx.son(lvl, x, y, z, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, 1.4f);
                cd = 30;
            }
            case OURS -> {
                for (LivingEntity c : monstres(lvl, m, 6)) repousser(c, x, z, 1.6);
                lvl.sendParticles(ParticleTypes.SNOWFLAKE, x, y + 1, z, 60, 3, 0.5, 3, 0.1);
                Fx.son(lvl, x, y, z, SoundEvents.POLAR_BEAR_WARNING, 2f, 0.8f);
                cd = 12;
            }
            case DESTRIER -> {
                dash(e, 80, 1.6);
                lvl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y + 0.5, z, 40, 0.6, 0.3, 0.6, 0.05);
                Fx.son(lvl, x, y, z, SoundEvents.SKELETON_HORSE_AMBIENT, 1.5f, 0.6f);
                cd = 20;
            }
            case MAMMOUTH -> {
                for (LivingEntity c : monstres(lvl, m, 6)) {
                    c.hurtServer(lvl, lvl.damageSources().playerAttack(p), 6);
                    repousser(c, x, z, 1.4);
                }
                lvl.sendParticles(ParticleTypes.EXPLOSION, x, y + 0.2, z, 8, 3, 0.1, 3, 0);
                Fx.son(lvl, x, y, z, SoundEvents.RAVAGER_ROAR, 2f, 0.7f);
                cd = 15;
            }
            case TIGRE -> {
                e.vy = 0.75;
                m.setOnGround(false);
                dash(e, 14, 2.2);
                Fx.son(lvl, x, y, z, SoundEvents.OCELOT_AMBIENT, 1.5f, 0.6f);
                cd = 6;
            }
            case CERF, LOUP -> {
                boolean loup = i.type() == Type.LOUP;
                for (LivingEntity c : monstres(lvl, m, loup ? 32 : 24)) c.addEffect(new MobEffectInstance(MobEffects.GLOWING, 300, 0));
                lvl.sendParticles(loup ? ParticleTypes.GLOW : ParticleTypes.END_ROD, x, y + 2, z, 50, 1.5, 1, 1.5, 0.05);
                if (loup) Fx.son(lvl, x, y, z, SoundEvents.ENDER_DRAGON_GROWL, 0.6f, 1.8f);
                else Fx.son(lvl, x, y, z, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.5f, 1f);
                cd = 30;
            }
            case QILIN -> {
                effet(m, MobEffects.SLOW_FALLING, 160, 0);
                lvl.sendParticles(ParticleTypes.CLOUD, x, y, z, 40, 1, 0.2, 1, 0.02);
                cd = 15;
            }
            case KITSUNE -> {
                dash(e, 8, 3.5);
                lvl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y + 1, z, 40, 0.8, 0.6, 0.8, 0.02);
                Fx.son(lvl, x, y, z, SoundEvents.FOX_TELEPORT, 1.5f, 1f);
                cd = 6;
            }
            case TREANT -> {
                effet(m, MobEffects.REGENERATION, 160, 0);
                fleurir(lvl, m.blockPosition(), 4, 1f);
                Fx.son(lvl, x, y, z, SoundEvents.SNIFFER_HAPPY, 1.5f, 0.7f);
                cd = 30;
            }
            case RHINO -> {
                dash(e, 30, 1.8);
                Fx.son(lvl, x, y, z, SoundEvents.RAVAGER_ROAR, 1.5f, 1.2f);
                cd = 15;
            }
            case JACKALOPE -> {
                if (!m.onGround()) return;
                e.vy = 1.6;
                m.setOnGround(false);
                lvl.sendParticles(ParticleTypes.CLOUD, x, y, z, 20, 0.5, 0.1, 0.5, 0.02);
                Fx.son(lvl, x, y, z, SoundEvents.RABBIT_JUMP, 1.5f, 0.7f);
                cd = 5;
            }
            case PEGASE, GRIFFON, LIBELLULE -> {
                Type t = i.type();
                dash(e, t == Type.GRIFFON ? 20 : 15, t == Type.GRIFFON ? 2.5 : t == Type.LIBELLULE ? 1.6 : 2.2);
                lvl.sendParticles(ParticleTypes.SWEEP_ATTACK, x, y + 1, z, 3, 0.5, 0.3, 0.5, 0);
                Fx.son(lvl, x, y, z, SoundEvents.PHANTOM_FLAP, 2f, t == Type.LIBELLULE ? 1.8f : 0.8f);
                cd = t == Type.LIBELLULE ? 10 : 8;
            }
            case PHENIX -> {
                for (int k = 0; k < 60; k += 2) {
                    final int kk = k;
                    NoelMod.plus(k + 1, () -> {
                        if (!m.isAlive()) return;
                        double a = kk * 0.35;
                        for (int s = 0; s < 4; s++) {
                            double rr = 1.2 + s * 1.0, h = s * 1.1;
                            for (int b = 0; b < 3; b++) {
                                double ang = a + s * 0.8 + b * 2.094;
                                lvl.sendParticles(ParticleTypes.FLAME, m.getX() + Math.cos(ang) * rr, m.getY() + h, m.getZ() + Math.sin(ang) * rr, 2, 0.05, 0.1, 0.05, 0.01);
                            }
                        }
                    });
                }
                for (LivingEntity c : monstres(lvl, m, 7)) {
                    c.igniteForSeconds(6);
                    c.hurtServer(lvl, lvl.damageSources().playerAttack(p), 4);
                }
                Fx.son(lvl, x, y, z, SoundEvents.BLAZE_SHOOT, 2f, 0.6f);
                cd = 20;
            }
            case PHALENE -> {
                effet(m, MobEffects.SLOW_FALLING, 600, 0);
                effet(m, MobEffects.NIGHT_VISION, 600, 0);
                lvl.sendParticles(ParticleTypes.END_ROD, x, y + 1, z, 60, 2, 1, 2, 0.02);
                Fx.son(lvl, x, y, z, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 1.8f);
                cd = 30;
            }
            case BELIER -> {
                arroser(lvl, m, 6, 1f);
                lvl.sendParticles(ParticleTypes.CLOUD, x, y + 2.5, z, 80, 3, 0.4, 3, 0.01);
                lvl.sendParticles(ParticleTypes.FALLING_WATER, x, y, z, 120, 3, 0.3, 3, 0);
                Fx.son(lvl, x, y, z, SoundEvents.WEATHER_RAIN_ABOVE, 1.5f, 1f);
                cd = 20;
            }
            case TORTUE -> {
                effet(m, MobEffects.RESISTANCE, 200, 1);
                lvl.sendParticles(ParticleTypes.BUBBLE, x, y + 1, z, 60, 1.5, 1, 1.5, 0.05);
                Fx.son(lvl, x, y, z, SoundEvents.TURTLE_SHAMBLE, 2f, 0.6f);
                cd = 30;
            }
            case NARVAL -> {
                dash(e, 15, 2.5);
                lvl.sendParticles(ParticleTypes.SPLASH, x, y + 1, z, 40, 0.8, 0.3, 0.8, 0.1);
                Fx.son(lvl, x, y, z, SoundEvents.DOLPHIN_JUMP, 1.5f, 1f);
                cd = 6;
            }
            default -> { return; }
        }
        e.recharge = now + cd * 20L;
    }

    private static int arcEnCiel(float h) {
        return java.awt.Color.HSBtoRGB(h, 0.75f, 1f) & 0xFFFFFF;
    }

    private static final Block[] FLEURS = {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.AZURE_BLUET, Blocks.OXEYE_DAISY, Blocks.SHORT_GRASS};

    private static void fleurir(ServerLevel lvl, BlockPos c, int r, float chance) {
        var rnd = lvl.getRandom();
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-r, -2, -r), c.offset(r, 1, r))) {
            if (rnd.nextFloat() > chance * 0.35f) continue;
            if (lvl.getBlockState(q).is(Blocks.GRASS_BLOCK) && lvl.getBlockState(q.above()).isAir()) {
                lvl.setBlockAndUpdate(q.above(), FLEURS[rnd.nextInt(FLEURS.length)].defaultBlockState());
                lvl.sendParticles(ParticleTypes.HAPPY_VILLAGER, q.getX() + 0.5, q.getY() + 1.3, q.getZ() + 0.5, 3, 0.3, 0.2, 0.3, 0);
            }
        }
    }

    /** Pluie du bélier : éteint le feu et fait pousser les cultures sous lui. */
    private static void arroser(ServerLevel lvl, Entity m, int r, float chance) {
        var rnd = lvl.getRandom();
        BlockPos base = m.blockPosition();
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r || rnd.nextFloat() > chance) continue;
                for (int dy = 0; dy > -24; dy--) {
                    BlockPos q = base.offset(dx, dy, dz);
                    BlockState s = lvl.getBlockState(q);
                    if (s.is(Blocks.FIRE)) { lvl.removeBlock(q, false); break; }
                    if (s.getBlock() instanceof CropBlock crop) {
                        if (!crop.isMaxAge(s)) crop.growCrops(lvl, q, s);
                        break;
                    }
                    if (!s.isAir()) break;
                }
            }
    }

    /** Givre du tigre des neiges : l'eau sous ses pattes devient de la glace qui fond ensuite. */
    private static void geler(ServerLevel lvl, Entity m) {
        BlockPos c = m.blockPosition().below();
        int r = 3;
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-r, 0, -r), c.offset(r, 0, r))) {
            if (q.distSqr(c) > r * r) continue;
            BlockState s = lvl.getBlockState(q);
            if (s.is(Blocks.WATER) && s.getFluidState().isSource() && lvl.getBlockState(q.above()).isAir()) {
                lvl.setBlockAndUpdate(q, Blocks.FROSTED_ICE.defaultBlockState());
                lvl.scheduleTick(q.immutable(), Blocks.FROSTED_ICE, 60 + lvl.getRandom().nextInt(60));
            }
        }
    }

    // ================================================================ tick

    public static void tick(MinecraftServer s) {
        if (!configCompletee) {
            configCompletee = true;
            boolean ajout = false;
            for (Type t : Type.values())
                if (t.cat != Cat.NOEL && NoelMod.config.montureSeuils.putIfAbsent(t.id, t.seuilDefaut) == null) ajout = true;
            if (ajout) NoelMod.config.save(NoelMod.CONFIG_FILE);
        }
        long t = NoelMod.tick();

        for (var en : actives.entrySet()) {
            Invoquee i = en.getValue();
            if (!(i.niveau().getEntity(i.entite()) instanceof Mob m)) continue;
            ServerPlayer pil = pilote(m, en.getKey());
            if (i.type().mode != Mode.N) piloter(m, i, pil);
            boolean bouge = m.getX() != m.xo || m.getZ() != m.zo || m.getY() != m.yo;
            if (t % 3 == 0 && m.isVehicle() && bouge) trainee(i, m, t);
            if (t % 10 == 0) passif(i, m, t);
            // cavaliers descendus en plein vol : chute lente
            if (i.type().volante()) {
                Set<UUID> now = new HashSet<>();
                for (Entity pa : m.getPassengers()) now.add(pa.getUUID());
                if (!m.onGround()) for (UUID u : i.etat().cavaliers)
                    if (!now.contains(u) && s.getPlayerList().getPlayer(u) instanceof ServerPlayer sp)
                        sp.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 160, 0));
                i.etat().cavaliers = now;
            }
        }

        if (t % 40 == 0) {
            for (Invoquee i : actives.values()) {
                if (i.type() != Type.TRAINEAU) continue;
                Entity e = i.niveau().getEntity(i.entite());
                if (e != null && e.isVehicle() && e.getDeltaMovement().lengthSqr() > 0.001)
                    Fx.son(i.niveau(), e.getX(), e.getY(), e.getZ(), SoundEvents.NOTE_BLOCK_BELL, 0.5f, 1.8f);
            }
        }
        if (t % 20 != 0) return;
        Iterator<Map.Entry<UUID, Invoquee>> it = actives.entrySet().iterator();
        while (it.hasNext()) {
            var en = it.next();
            Invoquee i = en.getValue();
            Entity e = i.niveau().getEntity(i.entite());
            ServerPlayer p = s.getPlayerList().getPlayer(en.getKey());
            boolean fin = false;
            if (e == null || !e.isAlive()) fin = true;
            else if (p == null) fin = true;
            else if (i.type().nuit() && !i.niveau().isDarkOutside()) {
                fin = true;
                Fx.actionBar(p, i.type().nom + " §7s'envole avec le lever du jour…");
            } else if (e.isVehicle()) abandon.put(i.entite(), 0);
            else if (abandon.merge(i.entite(), 20, Integer::sum) >= NoelMod.config.montureAbandonSecondes * 20) {
                fin = true;
                Fx.actionBar(p, i.type().nom + " §7est reparti.");
            }
            if (fin) {
                if (e != null) disparaitre(e, i.type());
                proprietaires.remove(i.entite());
                abandon.remove(i.entite());
                it.remove();
            }
        }
    }

    private static void trainee(Invoquee i, Mob m, long t) {
        ServerLevel l = i.niveau();
        double x = m.getX(), y = m.getY(), z = m.getZ(), w = 0.4 * i.type().echelle;
        ParticleOptions p = switch (i.type()) {
            case LICORNE -> new DustParticleOptions(arcEnCiel((t % 60) / 60f), 1.4f);
            case DESTRIER, KITSUNE -> ParticleTypes.SOUL_FIRE_FLAME;
            case QILIN, PHENIX -> ParticleTypes.FLAME;
            case CERF, PHALENE -> ParticleTypes.END_ROD;
            case LOUP -> ParticleTypes.GLOW;
            case TREANT, LIBELLULE -> ParticleTypes.HAPPY_VILLAGER;
            case RHINO, MAMMOUTH -> ParticleTypes.POOF;
            case PEGASE, GRIFFON, BALEINE -> ParticleTypes.CLOUD;
            case BELIER -> ParticleTypes.FALLING_WATER;
            case TORTUE, NARVAL -> m.isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.SPLASH;
            default -> ParticleTypes.SNOWFLAKE;
        };
        double dy = i.type() == Type.BELIER ? -0.3 : 0.2;
        l.sendParticles(p, x, y + dy, z, i.type() == Type.TRAINEAU ? 4 : 3, w, 0.15, w, 0.01);
        if (i.type() == Type.BELIER) l.sendParticles(ParticleTypes.CLOUD, x, y + 0.1, z, 3, 0.8, 0.05, 0.8, 0.0);
        if (i.type() == Type.TRAINEAU) l.sendParticles(ParticleTypes.END_ROD, x, y + 0.2, z, 1, 0.8, 0.1, 0.8, 0.0);
    }

    private static void passif(Invoquee i, Mob m, long t) {
        ServerLevel l = i.niveau();
        boolean seconde = t % 20 == 0;
        switch (i.type()) {
            case DESTRIER, PHENIX -> { if (seconde) effet(m, MobEffects.FIRE_RESISTANCE, 60, 0); }
            case LOUP -> { if (seconde) effet(m, MobEffects.NIGHT_VISION, 400, 0); }
            case TORTUE -> { if (seconde) effet(m, MobEffects.WATER_BREATHING, 60, 0); }
            case NARVAL -> { if (seconde) effet(m, MobEffects.CONDUIT_POWER, 60, 0); }
            case TIGRE -> { if (m.isVehicle()) geler(l, m); }
            case TREANT -> { if (seconde && m.isVehicle() && m.onGround()) fleurir(l, m.blockPosition(), 2, 0.25f); }
            case BELIER -> {
                if (!seconde || !m.isVehicle()) break;
                l.sendParticles(ParticleTypes.CLOUD, m.getX(), m.getY() + 0.2, m.getZ(), 10, 1, 0.1, 1, 0);
                arroser(l, m, 3, 0.15f);
            }
            default -> {}
        }
    }

    // ================================================================ événements

    /** Monture « fantôme » rechargée après un redémarrage : on la retire. */
    public static void chargee(Entity e) {
        if (e.entityTags().contains(TAG) && !proprietaires.containsKey(e.getUUID())) {
            NoelMod.plus(1, e::discard);
        }
    }

    public static boolean estMonture(Entity e) {
        return e.entityTags().contains(TAG);
    }

    public static void deconnexion(ServerPlayer p) {
        renvoyer(p, false);
    }

    private static Type typeDe(Entity e) {
        UUID proprio = proprietaires.get(e.getUUID());
        Invoquee i = proprio == null ? null : actives.get(proprio);
        return i == null ? null : i.type();
    }

    /**
     * Clic droit sur une monture : le propriétaire monte dessus ; les autres joueurs prennent une place libre
     * (montures à plusieurs places, propriétaire en selle). Personne ne peut retirer la selle / le harnais
     * ni ouvrir l'inventaire.
     */
    public static InteractionResult interaction(Player joueur, Entity e, InteractionHand main) {
        if (!estMonture(e)) return InteractionResult.PASS;
        UUID proprio = proprietaires.get(e.getUUID());
        boolean estProprio = joueur.getUUID().equals(proprio);
        Type t = typeDe(e);
        ServerPlayer sp = joueur instanceof ServerPlayer s ? s : null;
        if (joueur.isShiftKeyDown()) {
            if (estProprio && sp != null && main == InteractionHand.MAIN_HAND)
                Fx.actionBar(sp, "§7Pour renvoyer ta monture : §e/monture renvoyer");
            return InteractionResult.FAIL;
        }
        ItemStack tenu = joueur.getItemInHand(main);
        if (tenu.is(Items.SHEARS) || tenu.is(Items.LEAD) || tenu.is(Items.NAME_TAG) || tenu.is(Items.SADDLE)
                || tenu.is(net.minecraft.tags.ItemTags.HARNESSES)) return InteractionResult.FAIL;
        if (t == null || joueur.isPassenger()) return InteractionResult.FAIL;

        if (t.mode == Mode.N && estProprio) return tenu.isEmpty() ? InteractionResult.PASS : InteractionResult.FAIL;
        if (main != InteractionHand.MAIN_HAND) return InteractionResult.SUCCESS;
        boolean proprioEnSelle = pilote(e, proprio) != null;
        if (!estProprio && !proprioEnSelle) {
            if (sp != null) Fx.actionBar(sp, "§7Cette monture n'est pas à toi. §e/monture §7pour appeler la tienne !");
            return InteractionResult.FAIL;
        }
        if (e.getPassengers().size() >= t.places) {
            if (sp != null) Fx.actionBar(sp, "§7Plus de place sur " + t.nom + "§7 (" + t.places + " places).");
            return InteractionResult.FAIL;
        }
        joueur.startRiding(e, true, true);
        return InteractionResult.SUCCESS;
    }

    /** Les montures ne prennent pas de dégâts (en plus de l'invulnérabilité). */
    public static boolean invulnerable(LivingEntity e) {
        return estMonture(e);
    }
}
