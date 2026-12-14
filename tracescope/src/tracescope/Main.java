package tracescope;

import java.nio.file.*;
import javax.swing.*;

public final class Main {
    public static void main(String[] args) throws Exception {
        Path path = Path.of(args.length == 0 ? "examples/bench.csv" : args[0]);
        var rows = TraceFile.read(path);
        if (args.length == 2 && args[1].equals("--report")) {
            System.out.print(TraceFile.report(rows, Analyzer.standard(180).analyze(rows)));
            return;
        }
        SwingUtilities.invokeLater(() -> {
            var frame = new JFrame("TraceScope");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setContentPane(new Workbench(path, rows));
            frame.pack();
            frame.setMinimumSize(frame.getSize());
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}
