package tracescope;

import java.awt.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

final class Workbench extends JPanel {
    private final List<Reading> rows;
    private final SignalPlot plot;
    private final JLabel count = new JLabel();
    private final DefaultTableModel model = new DefaultTableModel(
        new String[]{"Event", "Sequence", "Evidence"}, 0) {
        @Override public boolean isCellEditable(int row, int col) { return false; }
    };
    private final JTable table = new JTable(model);
    private List<Finding> findings = List.of();
    private int cursor;

    Workbench(Path path, List<Reading> rows) {
        super(new BorderLayout(0, 14));
        this.rows = rows;
        this.plot = new SignalPlot(rows, this::inspect);
        setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        setBackground(new Color(0xf2f5f7));
        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        var title = new JLabel("TraceScope");
        title.setFont(new Font("SansSerif", Font.BOLD, 27));
        title.setForeground(SignalPlot.INK);
        bar.add(title, BorderLayout.WEST);
        var actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        var threshold = new JSpinner(new SpinnerNumberModel(180, 1, 1023, 10));
        threshold.addChangeListener(e -> analyze((int)threshold.getValue()));
        actions.add(new JLabel("Spike threshold"));
        actions.add(threshold);
        var open = new JButton("Open CSV");
        open.addActionListener(e -> choose(false));
        var export = new JButton("Export findings");
        export.addActionListener(e -> choose(true));
        actions.add(open);
        actions.add(export);
        bar.add(actions, BorderLayout.EAST);
        var info = new JLabel(path.getFileName() + "    /    " + rows.size()
                              + " samples    /    Click a sample or select an event");
        info.setForeground(new Color(0x455d70));
        info.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
        bar.add(info, BorderLayout.SOUTH);
        add(bar, BorderLayout.NORTH);
        add(plot, BorderLayout.CENTER);

        var bottom = new JPanel(new BorderLayout(0, 8));
        bottom.setOpaque(false);
        count.setForeground(SignalPlot.INK);
        count.setFont(new Font("SansSerif", Font.BOLD, 16));
        bottom.add(count, BorderLayout.NORTH);
        table.setRowHeight(31);
        table.setShowVerticalLines(false);
        table.setGridColor(new Color(0xe2eaef));
        table.setFont(new Font("SansSerif", Font.PLAIN, 14));
        table.setSelectionBackground(new Color(0xc9f6eb));
        table.setSelectionForeground(SignalPlot.INK);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(e -> {
            int index = table.getSelectedRow();
            if (index >= 0 && !e.getValueIsAdjusting()) inspect(findings.get(index).start());
        });
        var scroll = new JScrollPane(table);
        scroll.setColumnHeaderView(table.getTableHeader());
        scroll.setPreferredSize(new Dimension(840, 160));
        scroll.getViewport().setBackground(Color.WHITE);
        bottom.add(scroll, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        analyze(180);
        if (!findings.isEmpty()) table.setRowSelectionInterval(0, 0);
    }

    void inspect(int index) {
        cursor = index;
        plot.show(findings, cursor);
    }

    void analyze(int threshold) {
        table.clearSelection();
        findings = Analyzer.standard(threshold).analyze(rows);
        model.setRowCount(0);
        for (var f : findings) {
            String range = "#" + rows.get(f.start()).seq();
            if (f.start() != f.end()) range += " – #" + rows.get(f.end()).seq();
            model.addRow(new Object[]{f.kind(), range, f.detail()});
        }
        count.setText("Findings   /   " + findings.size());
        inspect(cursor);
    }

    private void choose(boolean save) {
        var picker = new JFileChooser();
        int choice = save ? picker.showSaveDialog(this) : picker.showOpenDialog(this);
        if (choice != JFileChooser.APPROVE_OPTION) return;
        Path file = picker.getSelectedFile().toPath();
        try {
            if (save) {
                Files.writeString(file, TraceFile.report(rows, findings), StandardOpenOption.CREATE_NEW);
            } else {
                var next = new Workbench(file, TraceFile.read(file));
                var frame = (JFrame)SwingUtilities.getWindowAncestor(this);
                frame.setContentPane(next);
                frame.revalidate();
                frame.repaint();
            }
        } catch (IOException e) {
            String message = e instanceof FileAlreadyExistsException ? "Choose a new filename" : e.getMessage();
            JOptionPane.showMessageDialog(this, message, "File error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
