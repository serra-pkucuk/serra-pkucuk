package tracescope;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.*;

public class Checks {
    static void layout(Container c) {
        c.doLayout();
        for (Component child : c.getComponents())
            if (child instanceof Container nested) layout(nested);
    }

    static void invalid(String data) throws IOException {
        var file = Files.createTempFile("trace", ".csv");
        try {
            Files.writeString(file, data);
            TraceFile.read(file);
            throw new AssertionError("Invalid trace accepted");
        } catch (IOException expected) {
            assert expected.getMessage() != null;
        } finally {
            Files.deleteIfExists(file);
        }
    }

    public static void main(String[] args) throws Exception {
        Path path = Path.of("examples/bench.csv");
        var rows = TraceFile.read(path);
        var analyzer = Analyzer.standard(180);
        var events = analyzer.analyze(rows);
        assert rows.size() == 59;
        assert events.stream().map(Finding::kind).toList().equals(List.of("Spike","Flatline","Gap","Restart"));
        assert events.stream().map(f -> rows.get(f.start()).seq()).toList().equals(List.of(12L,22L,38L,43L));
        assert events.get(1).end() == 31;
        assert Analyzer.standard(600).analyze(rows).size() == 3;
        assert analyzer.analyze(List.of(new Reading(Reading.MASK, 1, 2, false),
                                        new Reading(0, 2, 2, false))).isEmpty();
        var discontinuous = List.of(new Reading(0,0,1,true), new Reading(1,1,900,false),
                                    new Reading(2,4,1,false));
        assert analyzer.analyze(discontinuous).equals(List.of(new Finding(2,2,"Clock","Unexpected uptime step")));
        String header = "seq,seconds,adc,boot\n";
        for (String bad : List.of("", "0,0,1024,1", "0,0,0,2", "0,0,0,1\n0,1,2,0",
                                  "3,1,1,0\n2,2,1,0", "1,a,0,0")) invalid(header + bad);
        invalid("wrong header");
        SwingUtilities.invokeAndWait(() -> {
            var panel = new Workbench(path, rows);
            panel.inspect(12);
            panel.setSize(980, 620);
            layout(panel);
            var image = new BufferedImage(980, 620, BufferedImage.TYPE_INT_RGB);
            var g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            panel.printAll(g);
            g.dispose();
            try {
                ImageIO.write(image, "png", new File("build/preview.png"));
            } catch (IOException e) { throw new UncheckedIOException(e); }
            panel.analyze(600);
            panel.inspect(58);
        });
        System.out.println("PASS   rules, ordering, input errors, rollover and Swing rendering");
    }
}
