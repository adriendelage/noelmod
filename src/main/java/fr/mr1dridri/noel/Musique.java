package fr.mr1dridri.noel;

import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayList;
import java.util.List;

/**
 * Chants de Noël traditionnels (domaine public) joués en notes de note block.
 * Notation : "NOTE:durée" (durée en unités), ex. "G4:3 A4:1" ; "R:2" = silence.
 */
public final class Musique {
    private Musique() {}

    public record Chant(String id, String titre, Holder<SoundEvent> instrument, int ticksParUnite, int transposition, String partition) {
        /** {note block 0..24 ou -1, durée en ticks} */
        List<int[]> notes() {
            List<int[]> out = new ArrayList<>();
            for (String t : partition.trim().split("\\s+")) {
                String[] p = t.split(":");
                int duree = Integer.parseInt(p[1]) * ticksParUnite;
                out.add(new int[]{p[0].equals("R") ? -1 : Math.max(0, Math.min(24, noteBlock(p[0]) + transposition)), duree});
            }
            return out;
        }

        int dureeTicks() {
            return notes().stream().mapToInt(n -> n[1]).sum();
        }
    }

    /** F#3 = 0 ... F#5 = 24 */
    static int noteBlock(String nom) {
        String[] gamme = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};
        String lettre = nom.substring(0, nom.length() - 1);
        int octave = nom.charAt(nom.length() - 1) - '0';
        int idx = java.util.Arrays.asList(gamme).indexOf(lettre);
        int midi = (octave + 1) * 12 + idx;
        return midi - 54;
    }

    public static final List<Chant> CHANTS = List.of(
            new Chant("vive_le_vent", "Vive le vent (Jingle Bells)", SoundEvents.NOTE_BLOCK_BELL, 2, 0,
                    "E4:2 E4:2 E4:4 E4:2 E4:2 E4:4 E4:2 G4:2 C4:3 D4:1 E4:6 R:2 "
                            + "F4:2 F4:2 F4:3 F4:1 F4:2 E4:2 E4:2 E4:1 E4:1 E4:2 D4:2 D4:2 E4:2 D4:4 G4:4 "
                            + "E4:2 E4:2 E4:4 E4:2 E4:2 E4:4 E4:2 G4:2 C4:3 D4:1 E4:6 R:2 "
                            + "F4:2 F4:2 F4:3 F4:1 F4:2 E4:2 E4:2 E4:1 E4:1 G4:2 G4:2 F4:2 D4:2 C4:8"),
            new Chant("douce_nuit", "Douce nuit (Silent Night)", SoundEvents.NOTE_BLOCK_CHIME, 4, 0,
                    "G4:3 A4:1 G4:2 E4:6 G4:3 A4:1 G4:2 E4:6 D5:4 D5:2 B4:6 C5:4 C5:2 G4:6 "
                            + "A4:4 A4:2 C5:3 B4:1 A4:2 G4:3 A4:1 G4:2 E4:6 A4:4 A4:2 C5:3 B4:1 A4:2 G4:3 A4:1 G4:2 E4:6 "
                            + "D5:4 D5:2 F5:3 D5:1 B4:2 C5:6 E5:6 C5:3 G4:1 E4:2 G4:3 F4:1 D4:2 C4:12"),
            new Chant("we_wish", "We Wish You a Merry Christmas", SoundEvents.NOTE_BLOCK_BELL, 3, 0,
                    "D4:2 G4:2 G4:1 A4:1 G4:1 F#4:1 E4:2 E4:2 E4:2 A4:2 A4:1 B4:1 A4:1 G4:1 F#4:2 D4:2 D4:2 "
                            + "B4:2 B4:1 C5:1 B4:1 A4:1 G4:2 E4:2 D4:1 D4:1 E4:2 A4:2 F#4:2 G4:4 R:2 "
                            + "D4:2 G4:2 G4:1 A4:1 G4:1 F#4:1 E4:2 E4:2 E4:2 A4:2 A4:1 B4:1 A4:1 G4:1 F#4:2 D4:2 D4:2 "
                            + "B4:2 B4:1 C5:1 B4:1 A4:1 G4:2 E4:2 D4:1 D4:1 E4:2 A4:2 F#4:2 G4:6"),
            new Chant("deck_the_halls", "Deck the Halls", SoundEvents.NOTE_BLOCK_FLUTE, 3, -2,
                    "D5:3 C5:1 B4:2 A4:2 G4:2 A4:2 B4:2 G4:2 A4:1 B4:1 C5:1 A4:1 B4:3 A4:1 G4:2 F#4:2 G4:4 "
                            + "D5:3 C5:1 B4:2 A4:2 G4:2 A4:2 B4:2 G4:2 A4:1 B4:1 C5:1 A4:1 B4:3 A4:1 G4:2 F#4:2 G4:4 "
                            + "A4:3 B4:1 C5:2 A4:2 B4:3 C5:1 D5:2 A4:2 B4:1 C#5:1 D5:2 E5:1 F#5:1 G5:2 F#5:2 E5:2 D5:4 "
                            + "D5:3 C5:1 B4:2 A4:2 G4:2 A4:2 B4:2 G4:2 E5:1 E5:1 E5:1 E5:1 D5:3 C5:1 B4:2 A4:2 G4:4"));

    public static Chant chant(String id) {
        for (Chant c : CHANTS) if (c.id().equals(id)) return c;
        return null;
    }

    public static Chant auHasard(net.minecraft.util.RandomSource rnd) {
        return CHANTS.get(rnd.nextInt(CHANTS.size()));
    }

    /** Joue un chant pour tous les joueurs (chacun l'entend à sa position). */
    public static int jouerPourTous(MinecraftServer s, Chant c) {
        int t = 0;
        for (int[] n : c.notes()) {
            if (n[0] >= 0) {
                final float pitch = (float) Math.pow(2.0, (n[0] - 12) / 12.0);
                NoelMod.plus(t, () -> {
                    for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                        p.level().playSound(null, p.getX(), p.getY() + 1, p.getZ(), c.instrument(), SoundSource.RECORDS, 0.8f, pitch);
                    }
                });
            }
            t += n[1];
        }
        return t;
    }

    /** Joue un chant à un endroit (entendu dans les environs). */
    public static int jouerIci(ServerLevel level, double x, double y, double z, Chant c) {
        int t = 0;
        for (int[] n : c.notes()) {
            if (n[0] >= 0) {
                final float pitch = (float) Math.pow(2.0, (n[0] - 12) / 12.0);
                NoelMod.plus(t, () -> level.playSound(null, x, y, z, c.instrument(), SoundSource.RECORDS, 1.5f, pitch));
            }
            t += n[1];
        }
        return t;
    }
}
