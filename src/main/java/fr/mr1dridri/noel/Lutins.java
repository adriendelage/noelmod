package fr.mr1dridri.noel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.List;
import java.util.UUID;

/** Lutin marchand (marchand ambulant) qui vend des articles de Noël contre des émeraudes. */
public final class Lutins {
    private Lutins() {}

    public static final String TAG = "noelmod_lutin";
    private static UUID lutin;

    public static void tick(MinecraftServer s) {
        if (NoelMod.tick() % 1200 != 300 || !NoelMod.config.lutins || !NoelMod.saisonActive()) return;
        ServerLevel ow = s.overworld();
        if (lutin != null) {
            Entity e = ow.getEntity(lutin);
            if (e != null && !e.isRemoved()) return;
            if (e != null) lutin = null;
            else return; // peut-être juste déchargé
        }
        List<ServerPlayer> joueurs = ow.players();
        RandomSource rnd = ow.getRandom();
        if (!joueurs.isEmpty() && rnd.nextDouble() < NoelMod.config.lutinChance) {
            arriver(ow, joueurs.get(rnd.nextInt(joueurs.size())));
        }
    }

    public static void charge(Entity e) {
        if (e.entityTags().contains(TAG) && lutin == null) lutin = e.getUUID();
    }

    public static boolean arriver(ServerLevel level, ServerPlayer p) {
        return arriver(level, p.blockPosition(), p.getPlainTextName());
    }

    public static boolean arriver(ServerLevel level, BlockPos centre, String nomLieu) {
        BlockPos pos = Outils.solAutour(level, centre, 6, 12, level.getRandom());
        if (pos == null) return false;
        WanderingTrader t = EntityTypes.WANDERING_TRADER.create(level, EntitySpawnReason.EVENT);
        if (t == null) return false;
        t.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        t.setCustomName(Fx.txt("§a§l🧝 Lutin marchand"));
        t.setCustomNameVisible(true);
        t.setDespawnDelay(NoelMod.config.lutinDureeMinutes * 1200);
        t.addTag(TAG);
        MerchantOffers offres = t.getOffers();
        offres.clear();
        offres.addAll(offres(level));
        if (!level.addFreshEntity(t)) return false;
        lutin = t.getUUID();
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, t.getX(), t.getY() + 1, t.getZ(), 20, 0.5, 0.8, 0.5, 0.1);
        Fx.son(level, t.getX(), t.getY(), t.getZ(), SoundEvents.WANDERING_TRADER_YES, 1f, 1.4f);
        Fx.broadcast(level.getServer(), "§a🧝 Un §lLutin marchand §r§aest arrivé près de §e" + nomLieu
                + "§a ! Il vend des articles de Noël pendant §e" + NoelMod.config.lutinDureeMinutes + " min§a.");
        return true;
    }

    private static MerchantOffer offre(int emeraudes, ItemStack resultat, int maxUses) {
        return new MerchantOffer(new ItemCost(Items.EMERALD, emeraudes), resultat, maxUses, 1, 0.05f);
    }

    private static List<MerchantOffer> offres(ServerLevel level) {
        ItemStack cookies = new ItemStack(Items.COOKIE, 8);
        cookies.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Fx.txt("§6Biscuits de Mère Noël"));
        ItemStack sapins = new ItemStack(Items.SPRUCE_SAPLING, 4);
        sapins.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Fx.txt("§2Petits sapins de Noël"));
        List<ItemStack> tenue = Cadeaux.tenuePereNoel();
        return List.of(
                offre(1, cookies, 16),
                offre(1, new ItemStack(Items.SNOWBALL, 16), 16),
                offre(2, Cadeaux.fusees(8), 12),
                offre(2, Objets.chocolatChaud(level.registryAccess(), 2), 12),
                offre(3, sapins, 8),
                offre(3, Objets.chaussette(), 4),
                offre(5, tenue.get(0), 4),
                offre(6, tenue.get(1), 4),
                offre(5, tenue.get(2), 4),
                offre(4, tenue.get(3), 4),
                offre(8, Cadeaux.creer(Cadeaux.Type.PERE_NOEL, 0), 2));
    }
}
