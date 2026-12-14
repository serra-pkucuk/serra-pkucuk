package tracescope;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class TraceFile {
    private TraceFile() {}

    public static List<Reading> read(Path path) throws IOException {
        try (var input = Files.newBufferedReader(path)) {
            if (!"seq,seconds,adc,boot".equals(input.readLine()))
                throw new IOException("Expected header seq,seconds,adc,boot");
            List<Reading> rows = new ArrayList<>();
            String line;
            while ((line = input.readLine()) != null) {
                if (rows.size() == 10000) throw new IOException("Limit is 10,000 samples");
                try {
                    String[] f = line.split(",", -1);
                    if (f.length != 4 || !(f[3].equals("0") || f[3].equals("1")))
                        throw new IllegalArgumentException("Expected four fields and a binary boot flag");
                    var r = new Reading(Long.parseLong(f[0]), Long.parseLong(f[1]),
                                        Integer.parseInt(f[2]), f[3].equals("1"));
                    if (!rows.isEmpty()) {
                        long delta = r.distanceFrom(rows.get(rows.size() - 1));
                        if (delta == 0 || delta > Reading.MASK / 2)
                            throw new IllegalArgumentException("Duplicate or reversed sequence");
                    }
                    rows.add(r);
                } catch (IllegalArgumentException e) {
                    throw new IOException("Line " + (rows.size() + 2) + " — " + e.getMessage(), e);
                }
            }
            if (rows.isEmpty()) throw new IOException("No readings");
            return List.copyOf(rows);
        }
    }

    public static String report(List<Reading> rows, List<Finding> findings) {
        var text = new StringBuilder("seq,end_seq,event,evidence\n");
        for (var f : findings) {
            text.append(rows.get(f.start()).seq()).append(',').append(rows.get(f.end()).seq())
                .append(',').append(f.kind()).append(',').append(f.detail()).append('\n');
        }
        return text.toString();
    }
}
