package app.steel;

import java.util.ArrayList;
import java.util.List;

/** The guitar and workout sessions. No Android code here, so it can be tested on a computer. */
class Train {
    static final int GUITAR = 0, WORKOUT = 1, LEVELS = 10, PER_LEVEL = 6;
    static class Step {
        final String title, detail; final int secs, bpm; // secs 0: tap when done
        Step(String t, String d, int s, int b) { title = t; detail = d; secs = s; bpm = b; }
    }
    static final String[] CHORDS = {"Em to Am", "Am to C", "G to D", "C to G", "G, D, Em, C", "A, D, E", "Small F to C", "Bm to G", "Full barre F to C", "A song's chords, without stopping"};
    static final String[] RIFF = {"E5 power chord with palm muting, down strokes only", "Move between E5 and G5, palm muted", "E5, G5, A5. Keep the unused strings quiet", "A5, C5, D5, two bars each", "Two down strokes per click on E5 and A5", "A gallop on the low E: one long, two short", "Palm mute, then open up on beats 2 and 4", "Alternate picking on a one-string riff", "Slide between power chords without lifting", "Write your own four-bar riff"};
    static final String[] LEAD = {"A minor pentatonic, first shape (frets 5 to 8), going up", "The same shape, up and down", "The same shape, strict down-up picking", "Hammer-ons on every string of the shape", "Pull-offs on every string of the shape", "Bends: G string, fret 7, up two frets in pitch", "Vibrato: hold each note for four clicks", "A minor pentatonic, second shape (frets 7 to 10)", "Join the first and second shapes", "Improvise over a backing track"};
    static final int[] PUSH = {6, 8, 10, 5, 6, 8, 10, 12, 14, 16};

    static int bpm(int level) { return 55 + 5 * level; }
    static int rounds(int level) { return level < 3 ? 2 : 3; }

    static List<Step> steps(int what, int level) {
        List<Step> l = new ArrayList<Step>();
        int i = level - 1, b = bpm(level);
        if (what == GUITAR) {
            l.add(new Step("Warm up", "Frets 1, 2, 3, 4 with one finger each, on every string. One note per click.", 180, b));
            l.add(new Step("Chord changes", CHORDS[i] + ". Change every four clicks.", 180, b));
            l.add(new Step("Riff", RIFF[i] + ".", 180, b));
            l.add(new Step("Lead", LEAD[i] + ".", 180, b));
            l.add(new Step("Play what you love", "Any song or riff. Turn it up.", 180, 0));
            return l;
        }
        l.add(new Step("Warm up", "March on the spot, circle your arms, loosen your hips.", 120, 0));
        for (int r = 1; r <= rounds(level); r++) {
            String of = "Round " + r + " of " + rounds(level) + ". ";
            l.add(new Step((8 + 2 * i) + " squats", of + "Heels down, chest up.", 0, 0));
            l.add(new Step(PUSH[i] + (level < 4 ? " knee push-ups" : " push-ups"), of + "Body straight, slow on the way down.", 0, 0));
            l.add(new Step((5 + i) + " lunges each leg", of + "Step back, then drive up.", 0, 0));
            l.add(new Step((10 + 2 * i) + " glute bridges", of + "Squeeze at the top.", 0, 0));
            l.add(new Step("Plank", of + "Hold and keep breathing.", 20 + 5 * i, 0));
            if (r < rounds(level)) l.add(new Step("Rest", "Walk around and breathe.", 60, 0));
        }
        l.add(new Step("Cool down", "Stretch your legs, chest and hips.", 120, 0));
        return l;
    }
}
