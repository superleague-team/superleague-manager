package superleague.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.util.List;
import javax.swing.JComponent;
import superleague.game.LeagueHype;

// League hype round by round, with the crowd / crisis / collapse / sponsor lines drawn across.
final class HypeChart extends JComponent {
    private final List<Double> values;

    HypeChart(List<Double> values) {
        this.values = values;
        setPreferredSize(new Dimension(400, 150));
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int left = 30;
        int top = 8;
        int w = getWidth() - left - 8;
        int h = getHeight() - top - 18;
        double lo = 20;
        double hi = 100;
        g.setFont(Theme.font(Font.PLAIN, 10));
        double[][] lines = {{LeagueHype.SPONSOR_LINE, 0x16A34A}, {LeagueHype.CROWD_LINE, 0xD97706},
                {LeagueHype.CRISIS_LINE, 0xEA580C}, {LeagueHype.COLLAPSE_LINE, 0xDC2626}};
        for (double[] l : lines) {
            int y = top + (int) ((hi - l[0]) / (hi - lo) * h);
            g.setColor(new Color((int) l[1]));
            g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1f, new float[]{4f, 4f}, 0f));
            g.drawLine(left, y, left + w, y);
            g.drawString(String.valueOf((int) l[0]), 4, y + 4);
        }
        g.setColor(Theme.MUTED);
        g.drawString("라운드", left + w - 30, top + h + 14);
        if (values.size() < 2) {
            g.dispose();
            return;
        }
        Path2D path = new Path2D.Double();
        for (int i = 0; i < values.size(); i++) {
            double x = left + (double) i / (values.size() - 1) * w;
            double v = Math.max(lo, Math.min(hi, values.get(i)));
            double y = top + (hi - v) / (hi - lo) * h;
            if (i == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }
        g.setStroke(new BasicStroke(2.5f));
        g.setColor(Theme.ACCENT);
        g.draw(path);
        g.dispose();
    }
}
