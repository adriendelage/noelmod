package fr.mr1dridri.noel;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Calendrier de l'Avent : une case par jour du 1er au 25 décembre. */
public final class Avent {
    private Avent() {}

    public static void ouvrirCase(ServerPlayer p) {
        if (!NoelMod.config.avent) {
            Fx.msg(p, "§7Le calendrier de l'Avent est désactivé.");
            return;
        }
        LocalDate d = NoelMod.aujourdhui();
        int jour = d.getDayOfMonth();
        if (d.getMonthValue() != 12 && !NoelMod.config.actifToutLeTemps) {
            Fx.msg(p, "§7Le calendrier ouvre le §f1er décembre§7. Patience, petit lutin !");
            return;
        }
        if (jour > 25) {
            Fx.msg(p, "§7Le calendrier est terminé pour cette année... rendez-vous l'an prochain !");
            return;
        }
        String uuid = p.getUUID().toString();
        if (NoelMod.data.aOuvert(d.getYear(), uuid, jour)) {
            Fx.msg(p, "§7Tu as déjà ouvert la case n°§f" + jour + "§7. Reviens demain !");
            return;
        }
        NoelMod.data.marquer(d.getYear(), uuid, jour);
        Cadeaux.donner(p, Cadeaux.creer(Cadeaux.Type.AVENT, jour));
        Flocons.ajouter(p, 2, "Avent");
        Fx.msg(p, "§aTu ouvres la case n°§f§l" + jour + "§a du calendrier ! §7(clic droit sur le cadeau pour l'ouvrir)");
        Fx.paillettes(p.level(), p.getX(), p.getY() + 1, p.getZ(), 16);
        Fx.sonJoueur(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.2f);
        if (jour == 25) {
            Fx.broadcast(NoelMod.server, "§6" + p.getPlainTextName() + " §ea ouvert la dernière case du calendrier ! §cJoyeux Noël !");
        }
    }

    public static void afficherCalendrier(ServerPlayer p) {
        LocalDate d = NoelMod.aujourdhui();
        Set<Integer> ouverts = NoelMod.data.getJours(d.getYear(), p.getUUID().toString());
        boolean decembre = d.getMonthValue() == 12 || NoelMod.config.actifToutLeTemps;
        int aujourdhui = decembre ? d.getDayOfMonth() : 0;
        StringBuilder sb = new StringBuilder("§c§l🎄 Calendrier de l'Avent " + d.getYear() + " §r§7(" + ouverts.size() + "/25)\n");
        for (int j = 1; j <= 25; j++) {
            String c;
            if (ouverts.contains(j)) c = "§a✔";
            else if (j == aujourdhui) c = "§e🎁";
            else if (j < aujourdhui) c = "§8✘";
            else c = "§7🔒";
            sb.append(String.format("§f%02d%s ", j, c));
            if (j % 5 == 0) sb.append('\n');
        }
        sb.append("§7✔ ouverte  §e🎁 à ouvrir aujourd'hui (§f/avent§7)  §8✘ ratée  §7🔒 à venir");
        p.sendSystemMessage(Fx.txt(sb.toString()));
    }

    /** Contenu de la case {@code jour}. Fixe et un peu de hasard, avec une montée en puissance vers le 25. */
    public static List<ItemStack> recompense(int jour, RandomSource rnd) {
        List<ItemStack> out = new ArrayList<>();
        switch (jour) {
            case 1 -> { out.add(new ItemStack(Items.COOKIE, 16)); out.add(new ItemStack(Items.SNOWBALL, 16)); out.add(Objets.chaussette()); }
            case 2 -> { out.add(new ItemStack(Items.LANTERN, 8)); }
            case 3 -> { out.add(new ItemStack(Items.IRON_INGOT, 12)); }
            case 4 -> { out.add(new ItemStack(Items.SPRUCE_SAPLING, 8)); out.add(new ItemStack(Items.SNOW_BLOCK, 32)); }
            case 5 -> { out.add(new ItemStack(Items.GOLD_INGOT, 8)); }
            case 6 -> { out.add(Cadeaux.fusees(16)); } // Saint-Nicolas
            case 7 -> { out.add(new ItemStack(Items.EXPERIENCE_BOTTLE, 16)); }
            case 8 -> { out.add(new ItemStack(Items.EMERALD, 8)); }
            case 9 -> { out.add(new ItemStack(Items.PUMPKIN_PIE, 8)); }
            case 10 -> { out.add(new ItemStack(Items.DIAMOND, 2)); }
            case 11 -> { out.add(new ItemStack(Items.PACKED_ICE, 32)); out.add(new ItemStack(Items.BLUE_ICE, 4)); }
            case 12 -> { out.add(new ItemStack(Items.NAME_TAG, 2)); }
            case 13 -> { out.add(new ItemStack(Items.GOLDEN_CARROT, 16)); }
            case 14 -> { out.add(new ItemStack(Items.SADDLE, 1)); }
            case 15 -> { out.add(new ItemStack(Items.DIAMOND, 3)); }
            case 16 -> { out.add(new ItemStack(Items.CAKE, 1)); out.add(Objets.chocolatChaud(NoelMod.server.registryAccess(), 4)); }
            case 17 -> { out.add(new ItemStack(Items.EXPERIENCE_BOTTLE, 32)); }
            case 18 -> { out.add(new ItemStack(Items.GOLDEN_APPLE, 3)); }
            case 19 -> { out.add(new ItemStack(Items.EMERALD, 16)); }
            case 20 -> { out.add(new ItemStack(Items.MUSIC_DISC_CAT, 1)); }
            case 21 -> { out.add(new ItemStack(Items.DIAMOND, 4)); }
            case 22 -> { out.add(new ItemStack(Items.NETHERITE_SCRAP, 2)); }
            case 23 -> { out.add(new ItemStack(Items.TOTEM_OF_UNDYING, 1)); }
            case 24 -> out.addAll(Cadeaux.tenuePereNoel()); // réveillon : déguise-toi !
            case 25 -> {
                out.add(new ItemStack(Items.DIAMOND, 8));
                out.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 1));
                out.add(new ItemStack(Items.ELYTRA, 1));
                out.add(Cadeaux.fusees(32));
            }
            default -> out.addAll(Cadeaux.tirage(rnd, 1));
        }
        // Un petit bonus aléatoire dans chaque case.
        out.addAll(Cadeaux.tirage(rnd, 1));
        return out;
    }
}
