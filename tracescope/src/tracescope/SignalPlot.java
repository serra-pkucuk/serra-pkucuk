package tracescope;

import java.awt.*;
import java.awt.event.*;
import java.util.List;
import java.util.function.IntConsumer;
import javax.swing.*;

final class SignalPlot extends JPanel {
    static final Color INK = new Color(0x112638), TEAL = new Color(0x56dfc2);
    private final List<Reading> rows;
    private List<Finding> events = List.of();
    private final IntConsumer onSelect;
    private int cursor;

    SignalPlot(List<Reading> rows, IntConsumer onSelect) {
        this.rows = rows;
        this.onSelect = onSelect;
        setBackground(INK);
        setPreferredSize(new Dimension(860, 300));
        addMouseListener(new MouseAdapter() {
            public void mousePressed(MouseEvent e) {
                double ratio = (e.getX() - 62.0) / Math.max(1, getWidth() - 96);
                onSelect.accept((int)Math.round(Math.max(0, Math.min(1, ratio)) * (rows.size() - 1)));
            }
        });
    }

    void show(List<Finding> findings, int index) {
        events = findings;
        cursor = index;
        repaint();
    }

    private int x(int i) {
        return 62 + (getWidth() - 96) * i / Math.max(1, rows.size() - 1);
    }

    private int y(int adc) {
        return getHeight() - 42 - adc * (getHeight() - 96) / 1023;
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D)graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setFont(new Font("SansSerif", Font.BOLD, 12));
        g.setColor(TEAL);
        g.drawString("ADC   /   RAW COUNTS", 22, 29);
        g.setColor(Color.WHITE);
        var r = rows.get(cursor);
        g.drawString("SEQ  " + r.seq() + "      UPTIME  " + r.seconds() + " s      ADC  " + r.adc(),
                     getWidth() - 310, 29);
        g.setFont(new Font("Monospaced", Font.PLAIN, 12));
        for (int level : new int[]{0, 256, 512, 768, 1023}) {
            g.setColor(new Color(0x2a4053));
            g.drawLine(62, y(level), getWidth() - 34, y(level));
            g.setColor(new Color(0xadc1cf));
            g.drawString(String.format("%4d", level), 20, y(level) + 4);
        }
        int step = Math.max(1, (rows.size() + 7) / 8);
        for (int i = 0; i < rows.size(); i += step)
            g.drawString("#" + rows.get(i).seq(), x(i) - 7, getHeight() - 16);
        for (var event : events) {
            int a = x(event.start()), b = x(event.end());
            g.setColor(new Color(255, 179, 88, 35));
            g.fillRect(a - 5, y(1023), b - a + 10, y(0) - y(1023));
            g.setColor(new Color(0xffbd75));
            g.fillOval(a - 4, y(1023) - 4, 8, 8);
        }
        g.setColor(TEAL);
        g.setStroke(new BasicStroke(2.3f));
        for (int i = 0; i < rows.size(); i++) {
            int h = y(rows.get(i).adc());
            if (i > 0 && rows.get(i).continues(rows.get(i - 1)))
                g.drawLine(x(i - 1), y(rows.get(i - 1).adc()), x(i), h);
            g.fillOval(x(i) - 2, h - 2, 5, 5);
        }
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(1));
        g.drawLine(x(cursor), y(1023), x(cursor), y(0));
        g.fillOval(x(cursor) - 5, y(r.adc()) - 5, 11, 11);
        g.dispose();
    }
}
