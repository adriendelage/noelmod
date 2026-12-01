package fr.mr1dridri.noel;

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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Montures de Noël, 100 % côté serveur (entités vanilla décorées) :
 * renne (cheval rapide), chameau des Rois mages (2 places) et traîneau volant (happy ghast, 4 places).
 * Une monture par joueur, invoquée avec /monture, qui repart toute seule quand on la laisse.
 */
public final class Montures {
    private Montures() {}

    public static final String TAG = "noelmod_monture";

    public enum Type {
        RENNE("renne", "§c🦌 Renne", "rapide et sauteur", 0),
        CHAMEAU("chameau", "§6🐪 Chameau des Rois mages", "2 places, passe les obstacles", 1),
        TRAINEAU("traineau", "§b🛷 Traîneau volant", "vole, 4 places", 2);

        final String id, nom, desc;
        final int rang;
        Type(String id, String nom, String desc, int rang) { this.id = id; this.nom = nom; this.desc = desc; this.rang = rang; }

        int seuil() {
            return switch (this) {
                case RENNE -> NoelMod.config.montureSeuilRenne;
                case CHAMEAU -> NoelMod.config.montureSeuilChameau;
                case TRAINEAU -> NoelMod.config.montureSeuilTraineau;
            };
        }

        static Type depuis(String s) {
            for (Type t : values()) if (t.id.equalsIgnoreCase(s)) return t;
            return null;
        }
    }

    private record Invoquee(UUID entite, ServerLevel niveau, Type type) {}

    /** joueur → sa monture actuelle */
    private static final Map<UUID, Invoquee> actives = new HashMap<>();
    /** monture → joueur */
    private static final Map<UUID, UUID> proprietaires = new HashMap<>();
    /** monture → ticks passés sans cavalier */
    private static final Map<UUID, Integer> abandon = new HashMap<>();
    private static final Map<UUID, Long> dernierAppel = new HashMap<>();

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

    // ------------------------------------------------------------ commandes

    public static void menu(ServerPlayer p) {
        int f = Flocons.de(p.getUUID().toString());
        MutableComponent m = Component.empty();
        m.append(Fx.txt("§6§l🦌 Montures de Noël §r§7(tu as §f" + f + " ❄§7)"));
        for (Type t : Type.values()) {
            boolean ok = debloquee(p, t);
            m.append(Fx.txt("\n "));
            if (ok) {
                m.append(Fx.txt("§a[Appeler] ").copy().withStyle(st -> st
                        .withClickEvent(new ClickEvent.RunCommand("/monture " + t.id))
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal("§7/monture " + t.id)))));
            } else {
                m.append(Fx.txt("§8[🔒 " + t.seuil() + " ❄] "));
            }
            m.append(Fx.txt(t.nom + " §7— " + t.desc));
        }
        m.append(Fx.txt("\n§8Les montures se débloquent en cumulant des flocons ❄ (quêtes, cadeaux, événements)."
                + "\n§8Elle repart toute seule si tu la laisses " + NoelMod.config.montureAbandonSecondes + " s. §e/monture renvoyer"));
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
        renvoyer(p, false);

        Mob m = creer(lvl, p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getPlainTextName(), p, t);
        if (m == null) { Fx.msg(p, "§cImpossible d'appeler ta monture ici."); return; }
        dernierAppel.put(p.getUUID(), NoelMod.tick());
        actives.put(p.getUUID(), new Invoquee(m.getUUID(), lvl, t));
        proprietaires.put(m.getUUID(), p.getUUID());
        abandon.put(m.getUUID(), 0);

        lvl.sendParticles(ParticleTypes.CLOUD, m.getX(), m.getY() + 1, m.getZ(), 30, 0.6, 0.8, 0.6, 0.03);
        Fx.flocons(lvl, m.getX(), m.getY() + 1, m.getZ(), 40, 1);
        Fx.son(lvl, m.getX(), m.getY(), m.getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), 1f, 1.4f);
        Fx.son(lvl, m.getX(), m.getY(), m.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.2f);
        p.startRiding(m, true, true);
        Fx.actionBar(p, t.nom + " §fest arrivé ! §7(" + t.desc + ")");
    }

    static Mob creer(ServerLevel lvl, double x, double y, double z, float yaw, String nom, LivingEntity p, Type t) {
        EntityType<? extends Mob> type = switch (t) {
            case RENNE -> EntityTypes.HORSE;
            case CHAMEAU -> EntityTypes.CAMEL;
            case TRAINEAU -> EntityTypes.HAPPY_GHAST;
        };
        Mob m = type.create(lvl, EntitySpawnReason.MOB_SUMMONED);
        if (m == null) return null;
        m.snapTo(x, y, z, yaw, 0);
        m.addTag(TAG);
        m.setPersistenceRequired();
        m.setPermanentlyInvulnerable(true);
        m.setCustomNameVisible(true);

        if (m instanceof AbstractHorse h) {
            h.setTamed(true);
            if (p != null) h.setOwner(p);
            h.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
        }
        switch (t) {
            case RENNE -> {
                m.setCustomName(Fx.txt("§c🦌 Renne de §f" + nom));
                m.setItemSlot(EquipmentSlot.BODY, Cadeaux.teint(Items.LEATHER_HORSE_ARMOR, null, Fx.ROUGE));
                base(m, Attributes.MOVEMENT_SPEED, 0.34);
                base(m, Attributes.JUMP_STRENGTH, 0.95);
                base(m, Attributes.MAX_HEALTH, 30);
            }
            case CHAMEAU -> {
                m.setCustomName(Fx.txt("§6🐪 Chameau de §f" + nom));
                base(m, Attributes.MOVEMENT_SPEED, 0.12);
            }
            case TRAINEAU -> {
                m.setCustomName(Fx.txt("§b🛷 Traîneau de §f" + nom));
                m.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.HARNESS.red()));
                base(m, Attributes.FLYING_SPEED, 0.08);
            }
        }
        m.setHealth(m.getMaxHealth());
        if (!lvl.addFreshEntity(m)) return null;
        // la monture brille légèrement pour la retrouver facilement
        m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, false, false));
        return m;
    }

    private static void base(Mob m, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double v) {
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
        if (e != null) disparaitre(e);
        if (message) Fx.msg(p, i.type().nom + " §7est reparti au pôle Nord. ✨");
    }

    private static void disparaitre(Entity e) {
        if (e.level() instanceof ServerLevel lvl) {
            lvl.sendParticles(ParticleTypes.CLOUD, e.getX(), e.getY() + 1, e.getZ(), 25, 0.6, 0.8, 0.6, 0.03);
            Fx.flocons(lvl, e.getX(), e.getY() + 1, e.getZ(), 30, 1);
            Fx.son(lvl, e.getX(), e.getY(), e.getZ(), SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8f, 1.6f);
        }
        e.ejectPassengers();
        e.discard();
    }

    // ------------------------------------------------------------ événements

    public static void tick(MinecraftServer s) {
        long t = NoelMod.tick();
        if (t % 4 == 0) {
            for (Invoquee i : actives.values()) {
                Entity e = i.niveau().getEntity(i.entite());
                if (e == null || !e.isVehicle()) continue;
                double vx = e.getDeltaMovement().horizontalDistanceSqr();
                if (vx < 0.002 && i.type() != Type.TRAINEAU) continue;
                if (i.type() == Type.TRAINEAU) {
                    i.niveau().sendParticles(ParticleTypes.SNOWFLAKE, e.getX(), e.getY() + 0.5, e.getZ(), 4, 1.2, 0.3, 1.2, 0.01);
                    i.niveau().sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY() + 0.2, e.getZ(), 1, 0.8, 0.1, 0.8, 0.0);
                } else {
                    i.niveau().sendParticles(ParticleTypes.SNOWFLAKE, e.getX(), e.getY() + 0.3, e.getZ(), 3, 0.4, 0.1, 0.4, 0.01);
                }
            }
        }
        if (t % 40 == 0) {
            // grelots du traîneau
            for (Invoquee i : actives.values()) {
                if (i.type() != Type.TRAINEAU) continue;
                Entity e = i.niveau().getEntity(i.entite());
                if (e != null && e.isVehicle() && e.getDeltaMovement().lengthSqr() > 0.001)
                    Fx.son(i.niveau(), e.getX(), e.getY(), e.getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), 0.5f, 1.8f);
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
            else if (e.isVehicle()) abandon.put(i.entite(), 0);
            else if (abandon.merge(i.entite(), 20, Integer::sum) >= NoelMod.config.montureAbandonSecondes * 20) {
                fin = true;
                Fx.actionBar(p, i.type().nom + " §7est reparti au pôle Nord.");
            }
            if (fin) {
                if (e != null) disparaitre(e);
                proprietaires.remove(i.entite());
                abandon.remove(i.entite());
                it.remove();
            }
        }
    }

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

    /**
     * Clic droit sur une monture : le renne est réservé à son propriétaire ; chameau et traîneau
     * acceptent des passagers mais personne ne peut retirer la selle / le harnais (cisailles, etc.).
     */
    public static InteractionResult interaction(Player joueur, Entity e, InteractionHand main) {
        if (!estMonture(e)) return InteractionResult.PASS;
        UUID proprio = proprietaires.get(e.getUUID());
        boolean estProprio = joueur.getUUID().equals(proprio);
        if (joueur.isShiftKeyDown()) {
            // pas d'inventaire : la selle / l'armure / le harnais restent sur la monture
            if (estProprio && joueur instanceof ServerPlayer sp && main == InteractionHand.MAIN_HAND)
                Fx.actionBar(sp, "§7Pour renvoyer ta monture : §e/monture renvoyer");
            return InteractionResult.FAIL;
        }
        ItemStack tenu = joueur.getItemInHand(main);
        if (!tenu.isEmpty() && !estProprio) return InteractionResult.FAIL;
        if (tenu.is(Items.SHEARS) || tenu.is(Items.LEAD) || tenu.is(Items.NAME_TAG)) return InteractionResult.FAIL;
        if (!estProprio && e.getType() == EntityTypes.HORSE) {
            if (joueur instanceof ServerPlayer sp && main == InteractionHand.MAIN_HAND)
                Fx.actionBar(sp, "§7Ce renne n'est pas à toi. §e/monture §7pour appeler le tien !");
            return InteractionResult.FAIL;
        }
        if (estProprio && (tenu.is(Items.SADDLE) || tenu.is(net.minecraft.tags.ItemTags.HARNESSES))) return InteractionResult.FAIL;
        return InteractionResult.PASS;
    }

    /** Les montures ne prennent pas de dégâts (en plus de l'invulnérabilité). */
    public static boolean invulnerable(LivingEntity e) {
        return estMonture(e);
    }
}
