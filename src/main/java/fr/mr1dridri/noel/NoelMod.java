package fr.mr1dridri.noel;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * NoelMod — mod Fabric 100 % côté serveur : les joueurs gardent un client vanilla.
 * Calendrier de l'Avent, visite du Père Noël, ambiance hivernale, bataille de boules de neige.
 */
public class NoelMod implements ModInitializer {
    public static final String MOD_ID = "noelmod";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static NoelConfig config;
    public static NoelData data;
    public static MinecraftServer server;

    static final Path CONFIG_FILE = FabricLoader.getInstance().getConfigDir().resolve("noelmod.json");

    // ------------------------------------------------------------------ mini-planificateur
    private record Tache(long tick, Runnable action) {}
    private static final List<Tache> TACHES = new ArrayList<>();
    private static long tick = 0;

    /** Exécute une action dans {@code delai} ticks (thread serveur). */
    public static void plus(int delai, Runnable action) {
        TACHES.add(new Tache(tick + Math.max(0, delai), action));
    }

    public static long tick() {
        return tick;
    }

    // ------------------------------------------------------------------ dates
    public static LocalDate aujourdhui() {
        LocalDate d = LocalDate.now();
        if (config != null && config.jourForce > 0) {
            return LocalDate.of(d.getYear(), 12, Math.min(31, config.jourForce));
        }
        return d;
    }

    /** Vrai en décembre (ou toute l'année si l'option est activée). */
    public static boolean saisonActive() {
        return config.actifToutLeTemps || aujourdhui().getMonthValue() == 12;
    }

    public static void rechargerConfig() {
        config = NoelConfig.load(CONFIG_FILE);
    }

    @Override
    public void onInitialize() {
        rechargerConfig();

        ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            server = s;
            data = NoelData.load(s.getWorldPath(LevelResource.ROOT).resolve("noelmod_data.json"));
            Ambiance.auDemarrage(s);
            Villages.auDemarrage(s);
            Flocons.afficherTab(s);
            Traineaux.auDemarrage(s);
            LOGGER.info("[NoelMod] Ho ho ho ! Mod de Noël chargé ({}).", saisonActive() ? "saison active" : "hors saison");
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
            PereNoel.partir(s, false);
            Grinch.fuite(s, false);
            Krampus.repartir(s);
            Palais.aLArret(s);
            Maisons.aLArret(s);
            Ponts.aLArret(s);
            Bataille.arreter(s, false);
            Villages.aLArret();
            if (data != null) data.save();
            TACHES.clear();
            server = null;
        });

        ServerTickEvents.END_SERVER_TICK.register(s -> {
            tick++;
            if (!TACHES.isEmpty()) {
                List<Tache> pretes = new ArrayList<>();
                for (Iterator<Tache> it = TACHES.iterator(); it.hasNext(); ) {
                    Tache t = it.next();
                    if (t.tick() <= tick) {
                        pretes.add(t);
                        it.remove();
                    }
                }
                for (Tache t : pretes) {
                    try {
                        t.action().run();
                    } catch (Exception e) {
                        LOGGER.error("[NoelMod] erreur dans une tâche planifiée", e);
                    }
                }
            }
            Ambiance.tick(s);
            PereNoel.tick(s);
            Bataille.tick(s);
            Villages.tick(s);
            Traineaux.tick(s);
            Grinch.tick(s);
            Reveillon.tick(s);
            Tempete.tick(s);
            Chasse.tick(s);
            Rennes.tick(s);
            Lutins.tick(s);
            Bonshommes.tick(s);
            Course.tick(s);
            Accueil.tick(s);
            Krampus.tick(s);
            Flocons.tick(s);
            Palais.tick(s);
            Deco.tick(s);
            Carte.tick(s);
            Montures.tick(s);
            Home.tick(s);
            Maisons.tick(s);
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, ctx, env) -> Commandes.enregistrer(dispatcher));

        ServerPlayConnectionEvents.JOIN.register((handler, sender, s) -> {
            ServerPlayer p = handler.getPlayer();
            Ambiance.connexion(p);
            Reveillon.connexion(p);
            if (data != null) Accueil.connexion(p);
            if (data != null) Flocons.afficherTab(s);
            if (data != null) data.noms.put(p.getUUID().toString(), p.getPlainTextName());
            Bataille.connexion(p);
            Carte.connexion(p);
        });

        // Ouvrir un cadeau (clic droit dans le vide).
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
            ItemStack s = player.getItemInHand(hand);
            if (s.is(net.minecraft.world.item.Items.SNOWBALL)) Quetes.bouleLancee(sp);
            if (Cadeaux.estCadeau(s)) {
                Cadeaux.ouvrir(sp, s);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });

        // Parler au Père Noël.
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
            if (Montures.estMonture(entity)) return Montures.interaction(sp, entity, hand);
            if (Accueil.estGuide(entity)) {
                if (hand == net.minecraft.world.InteractionHand.MAIN_HAND) Accueil.parlerAuGuide(sp);
                return InteractionResult.SUCCESS;
            }
            if (entity.entityTags().contains(PereNoel.TAG)) {
                if (hand == net.minecraft.world.InteractionHand.MAIN_HAND) PereNoel.interaction(sp, entity);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });

        // Chaussettes de Noël (accrocher / ouvrir).
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (level.isClientSide() || !(player instanceof ServerPlayer sp) || data == null) return InteractionResult.PASS;
            InteractionResult r = Maisons.utiliser(sp, hand, hit);
            if (r != InteractionResult.PASS) return r;
            return Chaussettes.utiliserBloc(sp, hand, hit);
        });

        net.fabricmc.fabric.api.message.v1.ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((msg, sender, params) -> Terminal.chat(msg, sender));
        ServerEntityEvents.ENTITY_LOAD.register(Ambiance::entiteChargee);
        ServerEntityEvents.ENTITY_LOAD.register((e, lvl) -> Montures.chargee(e));
        ServerEntityEvents.ENTITY_LOAD.register((e, lvl) -> Maisons.entiteChargee(e));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, s) -> { Montures.deconnexion(handler.getPlayer()); Home.deconnexion(handler.getPlayer()); Terminal.deconnexion(handler.getPlayer()); });
        ServerLivingEntityEvents.AFTER_DEATH.register(Ambiance::mort);
        // Guide et Père Noël réellement immortels : même un joueur en créatif ne peut pas les blesser.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, montant) ->
                !(Accueil.estGuide(entity) || entity.entityTags().contains(PereNoel.TAG) || Montures.invulnerable(entity)));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, subis, bloque) -> Krampus.degat(entity, source, subis));
        net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, be) -> {
            if (player instanceof ServerPlayer sp) Quetes.casse(sp, state);
        });
    }
}
