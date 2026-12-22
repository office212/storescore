import com.storescore.engine.catalog.Styles;
import com.storescore.engine.compose.ProceduralComposer;
import com.storescore.engine.model.*;
import com.storescore.engine.tools.CliKt;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Renders many tracks in one JVM, started as a single source file against any engine jar (old or new):
 *   java -cp engine.jar Render.java OUT_DIR SECONDS THREADS BREAK SOLO < list
 * Each list line: CATEGORY style seed. Beside every wav goes a .tsv score, so that the pictures can show the true lead.
 * BREAK other than "none" damages the piece on purpose; it exists only to test the listening models.
 */
public class Render {
    static final int SR = 44100;

    public static void main(String[] a) throws Exception {
        Path out = Path.of(a[0]); int sec = Integer.parseInt(a[1]); String mode = a[3], solo = a[4];
        Files.createDirectories(out);
        List<String> lines = new BufferedReader(new InputStreamReader(System.in)).lines()
            .filter(l -> !l.isBlank() && !l.startsWith("#")).toList();
        ExecutorService pool = Executors.newFixedThreadPool(Integer.parseInt(a[2]));
        AtomicInteger failed = new AtomicInteger();
        for (String line : lines) pool.submit(() -> {
            String[] f = line.trim().split("\\s+");
            File wav = out.resolve(f[0] + "__" + f[1] + "__" + f[2] + ".wav").toFile();
            try {
                if (!wav.exists()) one(f[1], Long.parseLong(f[2]), sec, mode, solo, wav);
                System.out.println(wav);
            } catch (Throwable t) { failed.incrementAndGet(); System.err.println("FAILED " + line + ": " + t); t.printStackTrace(); }
        });
        pool.shutdown(); pool.awaitTermination(10, TimeUnit.HOURS);
        System.exit(failed.get() == 0 ? 0 : 1);
    }

    static void one(String styleId, long seed, int sec, String mode, String solo, File wav) throws Exception {
        StyleSpec style = Styles.INSTANCE.get(styleId);
        MixerState mix = new MixerState(Map.of());
        if (!solo.equals("-")) mix = mix.with(Role.valueOf(solo), new PartMix(null, 1f, false, true));
        // Found by reflection because PieceRequest gained a field after v0.9.0.
        PieceRequest req = request(styleId, seed, sec, mix);
        Piece piece = ProceduralComposer.INSTANCE.compose(style, req);
        if (!mode.equals("none")) piece = new Broken(piece, mode, seed);
        AudioSource src = mode.equals("sine") ? new Sine(piece) : CliKt.mastered(piece);
        File tmp = new File(wav.getPath() + ".part");
        writeWav(src, piece.getTotalFrames(), tmp);
        score(piece, style, new File(wav.getPath().replaceAll("\\.wav$", ".tsv")));
        Files.move(tmp.toPath(), wav.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    static void writeWav(AudioSource src, long frames, File file) throws IOException {
        var b = java.nio.ByteBuffer.allocate(4 * 4096 + 44).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        try (var o = new BufferedOutputStream(new FileOutputStream(file))) {
            int data = (int) (frames * 4);
            b.put("RIFF".getBytes()).putInt(36 + data).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 2)
                .putInt(SR).putInt(SR * 4).putShort((short) 4).putShort((short) 16).put("data".getBytes()).putInt(data);
            o.write(b.array(), 0, 44);
            float[] x = new float[2 * 4096];
            for (long done = 0; done < frames; ) {
                int n = src.render(x, 0, (int) Math.min(4096, frames - done));
                if (n <= 0) throw new IOException("ended after " + done + " of " + frames);
                b.clear();
                for (int i = 0; i < 2 * n; i++) b.putShort((short) Math.round(Math.max(-1f, Math.min(1f, x[i])) * 32767));
                o.write(b.array(), 0, 4 * n); done += n;
            }
        }
    }

    static PieceRequest request(String id, long seed, int sec, MixerState mix) throws Exception {
        for (var c : PieceRequest.class.getConstructors()) {
            Class<?>[] p = c.getParameterTypes();
            if (p.length >= 4 && p[p.length - 1] != kotlin.jvm.internal.DefaultConstructorMarker.class
                && !p[p.length - 1].getName().contains("SerializationConstructorMarker")) {
                Object[] v = new Object[p.length];
                v[0] = id; v[1] = seed; v[2] = sec; v[3] = mix;
                return (PieceRequest) c.newInstance(v);
            }
        }
        throw new IllegalStateException("PieceRequest changed");
    }

    static void score(Piece piece, StyleSpec style, File file) throws IOException {
        try (PrintWriter w = new PrintWriter(file, "UTF-8")) {
            w.println("#style\t" + style.getId() + "\t" + style.getScale() + "\t" + style.getHarmony() + "\t" + style.getRhythm());
            for (PartSpec p : piece.getParts()) w.printf(Locale.ROOT, "#part\t%s\t%s\t%.1f%n", p.getRole(), p.getInstrumentId(), p.getGainDb());
            for (SectionInfo s : piece.getSections())
                w.printf(Locale.ROOT, "#section\t%.3f\t%s\t%.1f\t%d%n", s.getStartFrame() / (double) SR, s.getLabel(), s.getBpm(), s.getRootMidi());
            for (int i = 0; i < piece.getSections().size(); i++) for (NoteEvent e : piece.events(i))
                w.printf(Locale.ROOT, "%s\t%.4f\t%.4f\t%.3f\t%.3f%n", e.role, e.start / (double) SR, e.frames / (double) SR, e.pitch, e.velocity);
        }
    }

    /** The same piece with one kind of damage. */
    static class Broken implements Piece {
        final Piece p; final String mode; final long seed;
        final Set<Role> kits = EnumSet.of(Role.DRUMS, Role.PERC);
        Broken(Piece p, String mode, long seed) { this.p = p; this.mode = mode; this.seed = seed; }
        public PieceRequest getRequest() { return p.getRequest(); }
        public L10n getTitle() { return p.getTitle(); }
        public long getTotalFrames() { return p.getTotalFrames(); }
        public List<PartSpec> getParts() { return p.getParts(); }
        public float getSpace() { return p.getSpace(); }
        public List<SectionInfo> getSections() { return p.getSections(); }
        public List<NoteEvent> events(int i) {
            Random r = new Random(seed * 1000003 + i);
            List<NoteEvent> in = p.events(i), out = new ArrayList<>();
            float root = p.getSections().get(i).getRootMidi();
            Map<Role, List<Float>> bag = new HashMap<>();
            for (NoteEvent e : in) bag.computeIfAbsent(e.role, k -> new ArrayList<>()).add(e.pitch);
            for (var b : bag.values()) Collections.shuffle(b, r);
            for (NoteEvent e : in) {
                boolean tune = e.role == Role.LEAD || e.role == Role.COUNTER;
                float pitch = e.pitch, glide = e.glideFrom; long start = e.start;
                if (!kits.contains(e.role)) switch (mode) {
                    // Right notes of the scale, right rhythm, no line: tests "melody", nothing else.
                    case "shuffle" -> { if (tune) { pitch = bag.get(e.role).remove(bag.get(e.role).size() - 1); glide = Float.NaN; } }
                    // Any semitone near the original, all parts: plainly wrong notes.
                    case "random" -> { pitch = Math.round(e.pitch) + r.nextInt(13) - 6; glide = Float.NaN; }
                    // Every note out by up to 60 cents.
                    case "detune" -> { pitch = e.pitch + (r.nextFloat() - 0.5f) * 1.2f; }
                    // The tune a semitone above its accompaniment.
                    case "clash" -> { if (tune) { pitch = e.pitch + 1; glide = Float.isNaN(glide) ? glide : glide + 1; } }
                    // Quarter tones flattened to the piano's twelve notes: a wrong maqam that is still a clean scale.
                    case "equal" -> { pitch = Math.round(e.pitch - 0.01f); glide = Float.isNaN(glide) ? glide : Math.round(glide - 0.01f); }
                    // The tune's 2nd, 3rd, 6th and 7th degrees moved a semitone: a wrong mode against the drone.
                    case "wrongmode" -> { int d = Math.floorMod(Math.round(e.pitch - root), 12);
                        if (tune && d != 0 && d != 5 && d != 7) pitch += (d == 3 || d == 1 || d == 8 || d == 10) ? 1 : -1; }
                }
                if (mode.equals("jitter")) start = Math.max(0, start + (long) ((r.nextGaussian()) * 0.09 * SR));
                int frames = (int) Math.min(e.frames, p.getTotalFrames() - start - 1);
                if (frames > 0) out.add(new NoteEvent(e.role, start, frames, pitch, e.velocity, e.articulation, glide));
            }
            out.sort(Comparator.comparingLong(e -> e.start));
            return out;
        }
    }

    /** The same notes on bare sine beeps and noise ticks: the cheapest timbre there is. */
    static class Sine implements AudioSource {
        final float[] buf; int pos = 0;
        Sine(Piece p) {
            int n = (int) p.getTotalFrames(); buf = new float[n]; Random r = new Random(1);
            Map<Role, Float> gain = new HashMap<>();
            for (PartSpec s : p.getParts()) gain.put(s.getRole(), (float) Math.pow(10, s.getGainDb() / 20) * 0.12f);
            for (int i = 0; i < p.getSections().size(); i++) for (NoteEvent e : p.events(i)) {
                boolean kit = e.role == Role.DRUMS || e.role == Role.PERC;
                double w = 2 * Math.PI * 440 * Math.pow(2, (e.pitch - 69) / 12) / SR; float g = gain.getOrDefault(e.role, 0.1f) * e.velocity;
                int len = kit ? SR / 25 : e.frames;
                for (int k = 0; k < len && e.start + k < n; k++) {
                    float env = Math.min(1f, Math.min(k / 200f, (len - k) / 400f));
                    buf[(int) e.start + k] += g * env * (kit ? r.nextFloat() * 2 - 1 : (float) Math.sin(w * k));
                }
            }
            // Not mastered: the judge levels every track to the same loudness before scoring.
            float peak = 1e-6f; for (float x : buf) peak = Math.max(peak, Math.abs(x));
            for (int k = 0; k < n; k++) buf[k] *= 0.7f / peak;
        }
        public int render(float[] out, int offset, int frames) {
            int n = Math.min(frames, buf.length - pos);
            for (int i = 0; i < n; i++) { out[2 * (offset + i)] = buf[pos + i]; out[2 * (offset + i) + 1] = buf[pos + i]; }
            pos += Math.max(n, 0); return Math.max(n, 0);
        }
    }
}
