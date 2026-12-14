package tracescope;

import java.util.*;

public final class Analyzer {
    @FunctionalInterface
    public interface Rule {
        void scan(List<Reading> rows, List<Finding> results);
    }

    private final List<Rule> rules;

    public Analyzer(Rule... rules) {
        this.rules = List.of(rules);
    }

    public static Analyzer standard(int threshold) {
        if (threshold < 1) throw new IllegalArgumentException("Positive threshold required");
        return new Analyzer(Analyzer::continuity, new Spike(threshold), new Flatline(6));
    }

    public List<Finding> analyze(List<Reading> rows) {
        var results = new ArrayList<Finding>();
        for (var rule : rules) rule.scan(rows, results);
        results.sort(Comparator.comparingInt(Finding::start));
        return List.copyOf(results);
    }

    private static void continuity(List<Reading> rows, List<Finding> results) {
        for (int i = 1; i < rows.size(); i++) {
            var r = rows.get(i);
            var prev = rows.get(i - 1);
            long lost = r.distanceFrom(prev) - 1;
            if (lost > 0) results.add(new Finding(i, i, "Gap", "Missing records  /  " + lost));
            if (r.boot()) results.add(new Finding(i, i, "Restart", "New uptime segment"));
            else if (lost == 0 && !r.continues(prev))
                results.add(new Finding(i, i, "Clock", "Unexpected uptime step"));
        }
    }

    private record Spike(int threshold) implements Rule {
        public void scan(List<Reading> rows, List<Finding> results) {
            for (int i = 1; i + 1 < rows.size(); i++) {
                var a = rows.get(i - 1);
                var b = rows.get(i);
                var c = rows.get(i + 1);
                if (!b.continues(a) || !c.continues(b)) continue;
                int left = b.adc() - a.adc(), right = b.adc() - c.adc();
                if (left * right > 0 && Math.min(Math.abs(left), Math.abs(right)) >= threshold)
                    results.add(new Finding(i, i, "Spike", a.adc() + " → " + b.adc() + " → " + c.adc()));
            }
        }
    }

    private record Flatline(int minimum) implements Rule {
        public void scan(List<Reading> rows, List<Finding> results) {
            int start = 0;
            while (start < rows.size()) {
                int end = start + 1;
                while (end < rows.size() && rows.get(end).continues(rows.get(end - 1))
                       && rows.get(end).adc() == rows.get(start).adc()) end++;
                if (end - start >= minimum)
                    results.add(new Finding(start, end - 1, "Flatline",
                        (end - start) + " samples at " + rows.get(start).adc()));
                start = end;
            }
        }
    }
}
