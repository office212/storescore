import com.storescore.engine.catalog.*;
import com.storescore.engine.compose.*;
import com.storescore.engine.model.*;
import com.storescore.engine.recipe.*;
import com.storescore.engine.synth.*;
import com.storescore.engine.tools.CliKt;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Renders the pieces of tracks.txt exactly as the app plays them, and writes beside each what the page tells about it: java -cp engine Tracks.java tracks.txt OUT */
public class Tracks {
    static final double SR = 44100;

    public static void main(String[] a) throws Exception {
        Path out = Path.of(a[1]); Files.createDirectories(out);
        List<String> lines = Files.readAllLines(Path.of(a[0])).stream().filter(l -> !l.isBlank() && !l.startsWith("#")).toList();
        try (var pool = Executors.newFixedThreadPool(3)) {
            List<Future<?>> jobs = new ArrayList<>();
            for (String line : lines) jobs.add(pool.submit(() -> { one(line, out); return null; }));
            for (Future<?> j : jobs) j.get();
        }
    }

    static void one(String line, Path out) throws Exception {
            String[] f = line.trim().split("\\s+");
            Path wav = out.resolve(f[1] + ".wav");
            if (Files.exists(wav)) return;
            StyleSpec style = Styles.INSTANCE.get(f[3]);
            long seed = Long.parseLong(f[5]); int sec = Integer.parseInt(f[7]);
            Piece piece; L10n character = null;
            if (f[0].equals("feed")) {
                Recipes r = recipes();
                Proposal p = r.feed(new MusicRecipe(f[3], Arrays.asList(f[4].split(",")), null, null, null, null), seed, sec, null).at(Integer.parseInt(f[6]));
                piece = r.compose(p.getRequest()); character = p.getCharacter();
            } else piece = ProceduralComposer.INSTANCE.compose(style, request(f[3], seed, sec));
            write(CliKt.mastered(piece), piece.getTotalFrames(), wav);
            Files.writeString(out.resolve(f[1] + ".json"), describe(piece, style, character, f));
            System.out.println(f[1] + "  " + piece.getTitle().getEn());
    }

    static String describe(Piece piece, StyleSpec style, L10n character, String[] f) {
        StringBuilder b = new StringBuilder("{\"title\":" + text(piece.getTitle()) + ",\"style\":" + text(style.getName()) + ",\"seed\":" + f[5] + ",\"length\":" + piece.getTotalFrames() / SR);
        if (character != null) b.append(",\"character\":" + text(character));
        Set<String> band = new LinkedHashSet<>();
        if (!f[4].equals("-")) band.addAll(Arrays.asList(f[4].split(",")));
        for (PartSpec p : piece.getParts()) band.add(p.getInstrumentId());
        StringJoiner parts = new StringJoiner(",", ",\"band\":[", "]");
        for (String id : band) {
            InstrumentInfo i = null;
            for (InstrumentInfo x : SynthBank.INSTANCE.getAll()) if (x.getId().equals(id)) i = x;
            parts.add("{\"id\":" + quote(id) + ",\"sound\":" + quote(i.getSource().startsWith("Recorded relative") ? "relative" : i.getSource().startsWith("Recorded") ? "recorded" : "computed") + ",\"name\":" + text(i.getName()) + "}");
        }
        b.append(parts);
        // The line of the tune, as the app draws it: where the leading voice is, or nothing where it rests.
        StringJoiner line = new StringJoiner(",", ",\"tune\":[", "]");
        int n = 260; double step = piece.getTotalFrames() / (double) n; double[] pitch = new double[n]; Arrays.fill(pitch, Double.NaN);
        for (int k = 0; k < piece.getSections().size(); k++) {
            Role lead = piece.getSections().get(k).getTune(); if (lead == null) lead = Role.LEAD;
            for (NoteEvent e : piece.events(k)) if (e.role == lead)
                for (int i = Math.max(0, (int) (e.start / step)); i < n && i * step < e.start + e.frames; i++)
                    if (Double.isNaN(pitch[i]) || e.pitch > pitch[i]) pitch[i] = e.pitch;
        }
        for (double p : pitch) line.add(Double.isNaN(p) ? "0" : String.format(Locale.ROOT, "%.1f", p));
        return b.append(line).append("}").toString();
    }

    static String quote(String s) { return '"' + s.replace("\\", "\\\\").replace("\"", "\\\"") + '"'; }
    static String text(L10n t) { return "{\"en\":" + quote(t.getEn()) + ",\"he\":" + quote(t.getHe()) + "}"; }

    static Recipes recipes() throws Exception {
        for (var c : Recipes.class.getConstructors()) if (c.getParameterCount() == 6)
            return (Recipes) c.newInstance(Styles.INSTANCE, SynthBank.INSTANCE, ProceduralComposer.INSTANCE, null, 8, null);
        throw new IllegalStateException("Recipes changed");
    }

    static PieceRequest request(String id, long seed, int sec) throws Exception {
        for (var c : PieceRequest.class.getConstructors()) {
            Class<?>[] p = c.getParameterTypes();
            if (p.length >= 4 && p[p.length - 1] != kotlin.jvm.internal.DefaultConstructorMarker.class && !p[p.length - 1].getName().contains("SerializationConstructorMarker")) {
                Object[] v = new Object[p.length]; v[0] = id; v[1] = seed; v[2] = sec; v[3] = new MixerState(Map.of());
                return (PieceRequest) c.newInstance(v);
            }
        }
        throw new IllegalStateException("PieceRequest changed");
    }

    static void write(AudioSource src, long frames, Path file) throws IOException {
        ByteBuffer b = ByteBuffer.allocate(4 * 4096).order(ByteOrder.LITTLE_ENDIAN); Path part = Path.of(file + ".part");
        try (var o = new BufferedOutputStream(Files.newOutputStream(part))) {
            int data = (int) (frames * 4);
            b.put("RIFF".getBytes()).putInt(36 + data).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 2)
                .putInt((int) SR).putInt((int) SR * 4).putShort((short) 4).putShort((short) 16).put("data".getBytes()).putInt(data);
            o.write(b.array(), 0, 44);
            float[] x = new float[2 * 4096];
            for (long done = 0; done < frames; ) {
                int n = src.render(x, 0, (int) Math.min(4096, frames - done));
                if (n <= 0) throw new IOException("ended early");
                b.clear();
                for (int i = 0; i < 2 * n; i++) b.putShort((short) Math.round(Math.max(-1f, Math.min(1f, x[i])) * 32767));
                o.write(b.array(), 0, 4 * n); done += n;
            }
        }
        Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
