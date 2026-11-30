package fr.mr1dridri.noel;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;

import java.time.LocalDate;
import java.util.Map;
import java.util.TreeSet;

/** Chaussettes de Noël (bannières) : on en accroche une, et le 25 décembre elle contient des cadeaux. */
public final class Chaussettes {
    private Chaussettes() {}

    public static InteractionResult utiliserBloc(ServerPlayer p, InteractionHand main, BlockHitResult hit) {
        BlockPos cible = hit.getBlockPos();
        // 1) Ouvrir sa chaussette
        for (Map.Entry<String, int[]> e : NoelMod.data.chaussettes.entrySet()) {
            int[] c = e.getValue();
            if (c[0] != cible.getX() || c[1] != cible.getY() || c[2] != cible.getZ()) continue;
            if (!p.level().getBlockState(cible).is(BlockTags.BANNERS)) continue;
            if (main != InteractionHand.MAIN_HAND) return InteractionResult.SUCCESS;
            ouvrir(p, e.getKey());
            return InteractionResult.SUCCESS;
        }
        // 2) Accrocher une chaussette : on regarde après la pose où la bannière a atterri
        ItemStack s = p.getItemInHand(main);
        if (Objets.estChaussette(s)) {
            BlockPos pose = p.level().getBlockState(cible).canBeReplaced() ? cible : cible.relative(hit.getDirection());
            NoelMod.plus(1, () -> {
                if (p.level().getBlockState(pose).is(BlockTags.BANNERS)) {
                    NoelMod.data.chaussettes.put(p.getUUID().toString(), new int[]{pose.getX(), pose.getY(), pose.getZ()});
                    NoelMod.data.save();
                    Fx.msg(p, "§a🧦 Ta chaussette est accrochée ! §7Reviens faire un clic droit dessus le §e25 décembre§7.");
                    Fx.sonJoueur(p, SoundEvents.WOOL_PLACE, 1f, 1.2f);
                }
            });
        }
        return InteractionResult.PASS;
    }

    private static void ouvrir(ServerPlayer p, String proprietaire) {
        if (!proprietaire.equals(p.getUUID().toString())) {
            String nom = NoelMod.data.noms.getOrDefault(proprietaire, "quelqu'un d'autre");
            Fx.msg(p, "§7Ce n'est pas ta chaussette, c'est celle de §e" + nom + "§7 !");
            return;
        }
        LocalDate d = NoelMod.aujourdhui();
        if (!(d.getMonthValue() == 12 && d.getDayOfMonth() >= 25)) {
            Fx.msg(p, "§7Elle est encore vide... le Père Noël passe dans la nuit du §e24 au 25 décembre§7 !");
            return;
        }
        String annee = String.valueOf(d.getYear());
        TreeSet<String> ouvertes = NoelMod.data.chaussettesOuvertes.computeIfAbsent(annee, k -> new TreeSet<>());
        if (!ouvertes.add(proprietaire)) {
            Fx.msg(p, "§7Ta chaussette est vide, tu l'as déjà ouverte cette année !");
            return;
        }
        NoelMod.data.save();
        Cadeaux.donner(p, Cadeaux.creer(Cadeaux.Type.PERE_NOEL, 0));
        Cadeaux.donner(p, Cadeaux.creer(Cadeaux.Type.PERE_NOEL, 0));
        Cadeaux.donner(p, new ItemStack(Items.COOKIE, 8));
        Cadeaux.donner(p, Objets.chocolatChaud(p.level().registryAccess(), 2));
        Fx.paillettes(p.level(), p.getX(), p.getY() + 1, p.getZ(), 20);
        Fx.sonJoueur(p, SoundEvents.PLAYER_LEVELUP, 0.8f, 1.3f);
        Fx.msg(p, "§a🧦 Ta chaussette était pleine : §e2 cadeaux§a, des biscuits et du chocolat chaud !");
    }
}
