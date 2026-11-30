package fr.mr1dridri.noel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Un cadeau caché chaque jour ; /chasse dit si on chauffe. Le premier qui le touche gagne. */
public final class Chasse {
    private Chasse() {}

    private static final Map<UUID, Long> dernierIndice = new HashMap<>();
    private static final Map<UUID, Double> derniereDistance = new HashMap<>();

    private static Path journal() {
        return NoelMod.server.getWorldPath(LevelResource.ROOT).resolve("noelmod_chasse.txt");
    }

    private static BlockPos pos() {
        int[] p = NoelMod.data.chassePos;
        return p == null ? null : new BlockPos(p[0], p[1], p[2]);
    }

    public static void tick(MinecraftServer s) {
        if (NoelMod.data == null) return;
        long t = NoelMod.tick();
        if (t % 200 == 0 && NoelMod.config.chasse && NoelMod.saisonActive() && !s.getPlayerList().getPlayers().isEmpty()) {
            String aujourdhui = NoelMod.aujourdhui().toString();
            if (!aujourdhui.equals(NoelMod.data.chasseDate) && LocalDateTime.now().getHour() >= NoelMod.config.chasseHeure) {
                demarrer(s);
            }
        }
        if (!NoelMod.data.chasseActive || t % 10 != 0) return;
        BlockPos c = pos();
        ServerLevel ow = s.overworld();
        if (t % 20 == 0 && ow.getChunkSource().getChunkNow(c.getX() >> 4, c.getZ() >> 4) != null) {
            ow.sendParticles(ParticleTypes.END_ROD, c.getX() + 0.5, c.getY() + 1.5, c.getZ() + 0.5, 2, 0.3, 0.5, 0.3, 0.01);
        }
        for (ServerPlayer p : ow.players()) {
            if (p.isSpectator()) continue;
            if (p.distanceToSqr(c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5) < 2.5 * 2.5) {
                gagner(s, p);
                return;
            }
        }
    }

    public static boolean demarrer(MinecraftServer s) {
        ServerLevel ow = s.overworld();
        if (NoelMod.data.chasseActive) retirerCadeau(ow);
        RandomSource rnd = ow.getRandom();
        BlockPos spawn = ow.getRespawnData().pos();
        int min = NoelMod.config.chasseDistanceMin, max = Math.max(min + 1, NoelMod.config.chasseDistanceMax);
        for (int essai = 0; essai < 15; essai++) {
            double a = rnd.nextDouble() * Math.PI * 2;
            int d = min + rnd.nextInt(max - min);
            int x = spawn.getX() + (int) (Math.cos(a) * d), z = spawn.getZ() + (int) (Math.sin(a) * d);
            ow.getChunk(x >> 4, z >> 4); // charge (ou génère) le chunk
            int y = ow.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos p = new BlockPos(x, y, z);
            var sol = ow.getBlockState(p.below());
            if (sol.isAir() || !sol.getFluidState().isEmpty() || sol.canBeReplaced()) continue;
            if (!Outils.poser(ow, journal(), p, Blocks.WOOL.red().defaultBlockState())) continue;
            Outils.poser(ow, journal(), p.above(), Blocks.DYED_CANDLE.yellow().defaultBlockState().setValue(CandleBlock.LIT, true));
            NoelMod.data.chassePos = new int[]{x, y, z};
            NoelMod.data.chasseActive = true;
            NoelMod.data.chasseDate = NoelMod.aujourdhui().toString();
            NoelMod.data.chasseGagnant = null;
            NoelMod.data.save();
            dernierIndice.clear();
            derniereDistance.clear();
            String dir = Outils.direction(x - spawn.getX(), z - spawn.getZ());
            Fx.broadcast(s, "§6§l🎁 CHASSE AUX CADEAUX ! §r§fUn cadeau (laine rouge + bougie) est caché à environ §e" + (d / 50 * 50)
                    + " blocs §fdu spawn, direction §e" + dir + "§f. Tape §e/chasse §fpour savoir si tu chauffes !");
            return true;
        }
        NoelMod.LOGGER.warn("[NoelMod] aucun emplacement trouvé pour la chasse aux cadeaux");
        NoelMod.data.chasseDate = NoelMod.aujourdhui().toString(); // on réessaiera demain
        NoelMod.data.save();
        return false;
    }

    private static void gagner(MinecraftServer s, ServerPlayer p) {
        retirerCadeau(s.overworld());
        NoelMod.data.chasseActive = false;
        NoelMod.data.chasseGagnant = p.getPlainTextName();
        NoelMod.data.save();
        for (int i = 0; i < 3; i++) Cadeaux.donner(p, Cadeaux.creer(Cadeaux.Type.PERE_NOEL, 0));
        Flocons.ajouter(p, 30, "chasse aux cadeaux");
        Cadeaux.tirageRare(p.getRandom()).forEach(it -> Cadeaux.donner(p, it));
        Fx.feuArtifice(p.level(), p.getX(), p.getY() + 1, p.getZ(), 1);
        Fx.sonJoueur(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        Fx.broadcast(s, "§6🎉 §e" + p.getPlainTextName() + " §6a trouvé le cadeau caché ! §7(prochaine chasse demain à " + NoelMod.config.chasseHeure + "h)");
    }

    public static void arreter(MinecraftServer s) {
        retirerCadeau(s.overworld());
        NoelMod.data.chasseActive = false;
        NoelMod.data.save();
    }

    private static void retirerCadeau(ServerLevel ow) {
        Outils.retirerJournal(ow, journal());
    }

    /** /chasse : indice chaud/froid, une fois toutes les 15 s. */
    public static void indice(ServerPlayer p) {
        if (!NoelMod.data.chasseActive) {
            String g = NoelMod.data.chasseGagnant;
            Fx.msg(p, g != null ? "§7Le cadeau du jour a déjà été trouvé par §e" + g + "§7. Prochaine chasse demain à " + NoelMod.config.chasseHeure + "h !"
                    : "§7Pas de chasse en cours. Elle démarre chaque jour à " + NoelMod.config.chasseHeure + "h (en décembre).");
            return;
        }
        if (p.level().dimension() != Level.OVERWORLD) {
            Fx.msg(p, "§7Le cadeau est caché dans l'Overworld !");
            return;
        }
        Long der = dernierIndice.get(p.getUUID());
        if (der != null && NoelMod.tick() - der < 300) {
            Fx.msg(p, "§7Patience... nouvel indice dans " + (300 - (NoelMod.tick() - der)) / 20 + " s.");
            return;
        }
        dernierIndice.put(p.getUUID(), NoelMod.tick());
        BlockPos c = pos();
        double d = Math.sqrt(p.distanceToSqr(c.getX() + 0.5, c.getY(), c.getZ() + 0.5));
        String t;
        if (d > 300) t = "§9❄ Glacial...";
        else if (d > 150) t = "§bFroid.";
        else if (d > 75) t = "§3Frais.";
        else if (d > 35) t = "§eTiède !";
        else if (d > 12) t = "§6Chaud !!";
        else t = "§c§l🔥 BRÛLANT !!!";
        Double avant = derniereDistance.put(p.getUUID(), d);
        String tendance = avant == null ? "" : d < avant - 3 ? " §a(tu te rapproches)" : d > avant + 3 ? " §c(tu t'éloignes)" : " §7(pas de changement)";
        Fx.msg(p, t + tendance);
    }
}
