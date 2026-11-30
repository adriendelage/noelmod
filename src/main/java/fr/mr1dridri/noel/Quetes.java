package fr.mr1dridri.noel;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.BiPredicate;

/** 3 quêtes du jour (les mêmes pour tout le monde), récompensées par des cadeaux et des flocons. */
public final class Quetes {
    private Quetes() {}

    enum Evenement { TUE, CASSE, CADEAU, BOULE }

    record Quete(String texte, int objectif, Evenement ev, BiPredicate<LivingEntity, BlockState> filtre) {}

    private static boolean type(LivingEntity e, EntityType<?> t) {
        return e != null && e.getType() == t;
    }

    static final List<Quete> POOL = List.of(
            new Quete("Tuer 10 zombies", 10, Evenement.TUE, (e, b) -> type(e, EntityTypes.ZOMBIE)),
            new Quete("Tuer 8 squelettes", 8, Evenement.TUE, (e, b) -> type(e, EntityTypes.SKELETON)),
            new Quete("Tuer 5 creepers", 5, Evenement.TUE, (e, b) -> type(e, EntityTypes.CREEPER)),
            new Quete("Tuer 6 araignées", 6, Evenement.TUE, (e, b) -> type(e, EntityTypes.SPIDER)),
            new Quete("Tuer 15 monstres", 15, Evenement.TUE, (e, b) -> e instanceof Enemy),
            new Quete("Couper 32 bûches", 32, Evenement.CASSE, (e, b) -> b.is(BlockTags.LOGS)),
            new Quete("Miner 16 minerais de fer", 16, Evenement.CASSE, (e, b) -> b.is(BlockTags.IRON_ORES)),
            new Quete("Miner 20 minerais de charbon", 20, Evenement.CASSE, (e, b) -> b.is(Blocks.COAL_ORE) || b.is(Blocks.DEEPSLATE_COAL_ORE)),
            new Quete("Miner 64 blocs de pierre", 64, Evenement.CASSE, (e, b) -> b.is(BlockTags.BASE_STONE_OVERWORLD)),
            new Quete("Récolter 32 cultures mûres", 32, Evenement.CASSE, (e, b) -> b.getBlock() instanceof CropBlock c && c.isMaxAge(b)),
            new Quete("Pelleter 24 blocs de neige", 24, Evenement.CASSE, (e, b) -> b.is(Blocks.SNOW) || b.is(Blocks.SNOW_BLOCK) || b.is(Blocks.POWDER_SNOW)),
            new Quete("Ouvrir 2 cadeaux", 2, Evenement.CADEAU, (e, b) -> true),
            new Quete("Lancer 32 boules de neige", 32, Evenement.BOULE, (e, b) -> true));

    /** Les 3 quêtes du jour, tirées au sort à partir de la date. */
    public static List<Quete> duJour() {
        LocalDate d = NoelMod.aujourdhui();
        List<Quete> l = new ArrayList<>(POOL);
        java.util.Collections.shuffle(l, new Random(d.toEpochDay() * 7919L));
        return l.subList(0, 3);
    }

    private static int[] progres(ServerPlayer p) {
        String date = NoelMod.aujourdhui().toString();
        if (!date.equals(NoelMod.data.quetesDate)) {
            NoelMod.data.quetesDate = date;
            NoelMod.data.quetesProgres.clear();
        }
        return NoelMod.data.quetesProgres.computeIfAbsent(p.getUUID().toString(), k -> new int[3]);
    }

    private static void evenement(ServerPlayer p, Evenement ev, LivingEntity e, BlockState b) {
        if (NoelMod.data == null || !NoelMod.config.quetes || !NoelMod.saisonActive()) return;
        List<Quete> qs = duJour();
        int[] pr = progres(p);
        boolean change = false;
        for (int i = 0; i < 3; i++) {
            Quete q = qs.get(i);
            if (pr[i] < 0 || q.ev() != ev || !q.filtre().test(e, b)) continue;
            pr[i]++;
            change = true;
            if (pr[i] >= q.objectif()) {
                pr[i] = -1;
                Fx.msg(p, "§a✔ Quête du jour terminée : §f" + q.texte() + " §a! §7(cadeau + 10 ❄)");
                Cadeaux.donner(p, Cadeaux.creer(Cadeaux.Type.PERE_NOEL, 0));
                Flocons.ajouter(p, 10, "quête");
                Fx.sonJoueur(p, SoundEvents.PLAYER_LEVELUP, 0.7f, 1.6f);
                if (pr[0] < 0 && pr[1] < 0 && pr[2] < 0) {
                    Fx.msg(p, "§6§l🎉 Les 3 quêtes du jour sont terminées ! §r§6Bonus : un cadeau rare + 10 ❄");
                    Cadeaux.donner(p, Cadeaux.creer(Cadeaux.Type.BATAILLE, 0));
                    NoelMod.plus(40, () -> Flocons.ajouter(p, 10, "bonus des 3 quêtes"));
                }
            } else if (q.objectif() >= 10 && pr[i] % Math.max(1, q.objectif() / 4) == 0) {
                Fx.actionBar(p, "§e📜 " + q.texte() + " : §f" + pr[i] + "/" + q.objectif());
            }
        }
        if (change) NoelMod.data.save();
    }

    public static void tue(ServerPlayer p, LivingEntity e) { evenement(p, Evenement.TUE, e, null); }
    public static void casse(ServerPlayer p, BlockState b) { evenement(p, Evenement.CASSE, null, b); }
    public static void cadeauOuvert(ServerPlayer p) { evenement(p, Evenement.CADEAU, null, null); }
    public static void bouleLancee(ServerPlayer p) { evenement(p, Evenement.BOULE, null, null); }

    public static void afficher(ServerPlayer p) {
        if (!NoelMod.config.quetes || !NoelMod.saisonActive()) {
            Fx.msg(p, "§7Les quêtes du Père Noël reviennent en décembre !");
            return;
        }
        List<Quete> qs = duJour();
        int[] pr = progres(p);
        StringBuilder sb = new StringBuilder("§6§l📜 Quêtes du jour du Père Noël §r§7(" + NoelMod.aujourdhui() + ")\n");
        for (int i = 0; i < 3; i++) {
            Quete q = qs.get(i);
            sb.append(pr[i] < 0 ? "§a✔ §7§m" + q.texte() + "§r" : "§e• §f" + q.texte() + " §7(" + pr[i] + "/" + q.objectif() + ")").append('\n');
        }
        sb.append("§7Récompense : un cadeau + 10 ❄ par quête, bonus si les 3 sont finies. Nouvelles quêtes demain !");
        p.sendSystemMessage(Fx.txt(sb.toString()));
    }
}
