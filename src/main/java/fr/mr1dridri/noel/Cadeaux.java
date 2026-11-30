package fr.mr1dridri.noel;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

/** Les cadeaux : un sac rouge (bundle) qui s'ouvre d'un clic droit. */
public final class Cadeaux {
    private Cadeaux() {}

    public static final String TAG = "noelmod_cadeau";

    public enum Type { AVENT, PERE_NOEL, MONSTRE, BATAILLE }

    private static Component ligne(String s) {
        return Component.literal(s).withStyle(Style.EMPTY.withItalic(false));
    }

    public static ItemStack creer(Type type, int jour) {
        ItemStack s = new ItemStack(Items.DYED_BUNDLE.red());
        String nom = switch (type) {
            case AVENT -> "§c§l🎁 Case n°" + jour + " de l'Avent";
            case PERE_NOEL -> "§c§l🎅 Cadeau du Père Noël";
            case MONSTRE -> "§a§l🎁 Cadeau oublié par un lutin";
            case BATAILLE -> "§b§l🏆 Cadeau du champion des boules de neige";
        };
        s.set(DataComponents.CUSTOM_NAME, ligne(nom));
        s.set(DataComponents.LORE, new ItemLore(List.of(
                ligne("§7Un paquet emballé avec soin..."),
                ligne("§eClic droit §7pour l'ouvrir !"))));
        s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        s.set(DataComponents.RARITY, Rarity.EPIC);
        CompoundTag t = new CompoundTag();
        t.putString(TAG, type.name());
        t.putInt("jour", jour);
        t.putInt("graine", RandomSource.create().nextInt());
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        if (NoelMod.config.packRessources) {
            String modele = switch (type) {
                case AVENT -> "cadeau_rouge";
                case PERE_NOEL -> "cadeau_or";
                case MONSTRE -> "cadeau_vert";
                case BATAILLE -> "cadeau_bleu";
            };
            s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(NoelMod.MOD_ID, modele));
        }
        return s;
    }

    public static boolean estCadeau(ItemStack s) {
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        return d != null && d.copyTag().getString(TAG).isPresent();
    }

    public static void donner(ServerPlayer p, ItemStack s) {
        if (!p.getInventory().add(s) && !s.isEmpty()) {
            p.spawnAtLocation(p.level(), s);
        }
    }

    /** Ouvre le cadeau tenu en main. */
    public static void ouvrir(ServerPlayer p, ItemStack cadeau) {
        CompoundTag t = cadeau.get(DataComponents.CUSTOM_DATA).copyTag();
        Type type;
        try {
            type = Type.valueOf(t.getStringOr(TAG, "MONSTRE"));
        } catch (IllegalArgumentException e) {
            type = Type.MONSTRE;
        }
        int jour = t.getIntOr("jour", 0);

        List<ItemStack> contenu = new ArrayList<>();
        // On rend ce que le joueur aurait glissé dans le sac.
        BundleContents bc = cadeau.get(DataComponents.BUNDLE_CONTENTS);
        if (bc != null) bc.itemCopies().forEach(contenu::add);

        RandomSource rnd = p.getRandom();
        switch (type) {
            case AVENT -> contenu.addAll(Avent.recompense(jour, rnd));
            case PERE_NOEL -> {
                contenu.addAll(tirage(rnd, 2));
                if (rnd.nextFloat() < 0.35f) contenu.addAll(tirageRare(rnd));
            }
            case MONSTRE -> contenu.addAll(tirage(rnd, 1));
            case BATAILLE -> {
                contenu.addAll(tirage(rnd, 2));
                contenu.addAll(tirageRare(rnd));
            }
        }

        cadeau.shrink(1);
        Quetes.cadeauOuvert(p);
        ServerLevel level = p.level();
        StringBuilder liste = new StringBuilder();
        for (ItemStack s : contenu) {
            if (s.isEmpty()) continue;
            if (!liste.isEmpty()) liste.append("§7, ");
            liste.append("§f").append(s.getCount()).append("× ").append(s.getHoverName().getString());
            donner(p, s);
        }
        Fx.msg(p, "§aTu as ouvert ton cadeau : " + liste);
        Fx.paillettes(level, p.getX(), p.getY() + 1.2, p.getZ(), 20);
        Fx.sonJoueur(p, SoundEvents.PLAYER_LEVELUP, 0.7f, 1.4f);
        Fx.sonJoueur(p, SoundEvents.BUNDLE_DROP_CONTENTS, 1f, 1f);
    }

    // ------------------------------------------------------------------ tables de butin

    private static ItemStack it(Item i, int n) {
        return new ItemStack(i, n);
    }

    private static ItemStack nomme(Item i, int n, String nom) {
        ItemStack s = new ItemStack(i, n);
        s.set(DataComponents.CUSTOM_NAME, ligne(nom));
        return s;
    }

    /** Lot commun. */
    public static List<ItemStack> tirage(RandomSource rnd, int nb) {
        List<ItemStack> out = new ArrayList<>();
        for (int k = 0; k < nb; k++) {
            out.add(switch (rnd.nextInt(16)) {
                case 0 -> nomme(Items.COOKIE, 8 + rnd.nextInt(9), "§6Biscuits de Mère Noël");
                case 1 -> it(Items.PUMPKIN_PIE, 4);
                case 2 -> it(Items.CAKE, 1);
                case 3 -> nomme(Items.SWEET_BERRIES, 16, "§cBaies de houx");
                case 4 -> it(Items.SNOW_BLOCK, 32);
                case 5 -> it(Items.PACKED_ICE, 16);
                case 6 -> it(Items.LANTERN, 8);
                case 7 -> nomme(Items.SPRUCE_SAPLING, 4, "§2Petit sapin de Noël");
                case 8 -> fusees(8);
                case 9 -> it(Items.IRON_INGOT, 6 + rnd.nextInt(6));
                case 10 -> it(Items.GOLD_INGOT, 4 + rnd.nextInt(4));
                case 11 -> it(Items.EXPERIENCE_BOTTLE, 8 + rnd.nextInt(8));
                case 12 -> it(Items.EMERALD, 4 + rnd.nextInt(5));
                case 13 -> nomme(Items.COAL, 3, "§8Charbon (tu n'as pas été sage...)");
                case 14 -> it(Items.GLOW_BERRIES, 12);
                default -> it(Items.SNOWBALL, 16);
            });
        }
        return out;
    }

    /** Lot rare. */
    public static List<ItemStack> tirageRare(RandomSource rnd) {
        int r = rnd.nextInt(100);
        if (r < 30) return List.of(it(Items.DIAMOND, 2 + rnd.nextInt(3)));
        if (r < 45) return List.of(it(Items.GOLDEN_APPLE, 2));
        if (r < 58) return List.of(it(Items.NAME_TAG, 1));
        if (r < 68) return List.of(it(Items.SADDLE, 1));
        if (r < 78) return List.of(it(Items.MUSIC_DISC_CAT, 1));
        if (r < 88) return List.of(it(Items.NETHERITE_SCRAP, 1));
        if (r < 95) return List.of(it(Items.TOTEM_OF_UNDYING, 1));
        return List.of(it(Items.ENCHANTED_GOLDEN_APPLE, 1));
    }

    public static ItemStack fusees(int n) {
        ItemStack s = new ItemStack(Items.FIREWORK_ROCKET, n);
        s.set(DataComponents.CUSTOM_NAME, ligne("§cFusées du Nouvel An"));
        return s;
    }

    /** Tenue complète de Père Noël (cuir teint en rouge). */
    public static List<ItemStack> tenuePereNoel() {
        return List.of(
                teint(Items.LEATHER_HELMET, "§cBonnet du Père Noël", Fx.ROUGE),
                teint(Items.LEATHER_CHESTPLATE, "§cManteau du Père Noël", Fx.ROUGE),
                teint(Items.LEATHER_LEGGINGS, "§cPantalon du Père Noël", Fx.ROUGE),
                teint(Items.LEATHER_BOOTS, "§8Bottes du Père Noël", 0x212121));
    }

    public static ItemStack teint(Item i, String nom, int couleur) {
        ItemStack s = new ItemStack(i);
        s.set(DataComponents.DYED_COLOR, new DyedItemColor(couleur));
        if (nom != null) s.set(DataComponents.CUSTOM_NAME, ligne(nom));
        return s;
    }
}
