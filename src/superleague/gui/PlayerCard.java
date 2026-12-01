package superleague.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import superleague.model.Attributes;
import superleague.model.Formation;
import superleague.model.Player;
import superleague.model.Role;

final class PlayerCard extends JDialog {
    private static final Color DIVIDER = new Color(0xD8DCE6);

    private PlayerCard(Component parent, Player p, String teamName) {
        super(SwingUtilities.getWindowAncestor(parent), p.name(), ModalityType.APPLICATION_MODAL);

        JPanel head = new JPanel();
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        head.setBackground(Color.WHITE);
        head.setBorder(BorderFactory.createEmptyBorder(26, 36, 24, 36));

        JPanel title = row();
        JLabel ovr = Theme.label(" " + p.rating() + " ", Font.BOLD, 15, Color.WHITE);
        ovr.setOpaque(true);
        ovr.setBackground(Theme.NAVY);
        ovr.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        title.add(ovr);
        title.add(Box.createHorizontalStrut(12));
        title.add(Theme.label(p.name(), Font.BOLD, 30, Theme.TEXT));
        head.add(title);
        head.add(Box.createVerticalStrut(12));

        JPanel positions = row();
        positions.add(positionRating(p, p.role()));
        for (Role r : p.secondary()) {
            positions.add(Box.createHorizontalStrut(16));
            positions.add(positionRating(p, r));
        }
        head.add(positions);
        head.add(Box.createVerticalStrut(10));

        head.add(infoRow(p.age() + "세", p.height() + "cm", p.weight() + "kg", p.foot().label(),
                "최대 " + p.potential(), "성장 " + (p.growth() > 0 ? "+" + p.growth() : "0")));
        head.add(Box.createVerticalStrut(8));
        head.add(infoRow(teamName, p.nationality().isBlank() ? "국적 미상" : p.nationality(),
                "체력 " + p.condition() + "%", "출전 " + p.appearances() + " · 골 " + p.goals(),
                p.isAvailable() ? "출전 가능" : "부상 " + p.injuredRounds() + "경기", "개인 훈련: " + p.trainingLabel()));

        String[] style = Attributes.playStyle(p);
        String[][] profile = Attributes.profile(p);
        JPanel styleBox = new JPanel(new BorderLayout(0, 4));
        styleBox.setBackground(Theme.ACCENT_SOFT);
        styleBox.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 4, 0, 0, Theme.ACCENT),
                BorderFactory.createEmptyBorder(10, 14, 10, 14)));
        styleBox.add(Theme.label("플레이 스타일 · " + style[0], Font.BOLD, 17, Theme.TEXT), BorderLayout.NORTH);
        styleBox.add(Theme.label(String.format("%s   |   %s · %s · %s", style[1], profile[0][1], profile[2][1], profile[3][1]),
                Font.PLAIN, 13, Theme.MUTED), BorderLayout.CENTER);
        styleBox.setAlignmentX(LEFT_ALIGNMENT);
        head.add(Box.createVerticalStrut(14));
        head.add(styleBox);

        JPanel grid = new JPanel(new BorderLayout());
        grid.setBackground(Theme.BG);
        grid.setBorder(BorderFactory.createEmptyBorder(16, 24, 12, 24));
        grid.add(new GroupsView(p), BorderLayout.CENTER);
        javax.swing.JScrollPane gridScroll = new javax.swing.JScrollPane(grid);
        gridScroll.setBorder(BorderFactory.createEmptyBorder());
        gridScroll.getVerticalScrollBar().setUnitIncrement(16);

        JButton close = Theme.primaryButton("닫기");
        close.addActionListener(e -> dispose());
        JPanel foot = new JPanel(new BorderLayout());
        foot.setBackground(Theme.BG);
        foot.setBorder(BorderFactory.createEmptyBorder(0, 36, 18, 36));
        foot.add(Theme.label("세부 능력 1~20, 경기에서 쓰이는 곳별로 묶음 · ● 이 포지션 핵심 능력 · 묶음 점수 = 평균",
                Font.PLAIN, 11, Theme.MUTED), BorderLayout.WEST);
        foot.add(close, BorderLayout.EAST);

        JPanel body = new JPanel(new BorderLayout());
        body.add(gridScroll, BorderLayout.CENTER);
        body.add(foot, BorderLayout.SOUTH);

        JPanel root = new JPanel(new BorderLayout());
        root.add(head, BorderLayout.NORTH);
        root.add(body, BorderLayout.CENTER);
        setContentPane(root);
        getRootPane().setDefaultButton(close);
        pack();
        // Small screens: the attribute groups scroll instead of the card running off the bottom.
        setSize(Math.max(getWidth(), 1000), Math.min(getHeight(), java.awt.Toolkit.getDefaultToolkit().getScreenSize().height - 60));
        setResizable(false);
        setLocationRelativeTo(parent);
    }

    static void show(Component parent, Player p, String teamName) {
        if (p != null) {
            new PlayerCard(parent, p, teamName).setVisible(true);
        }
    }

    // Attributes grouped by where the match engine uses them.
    private static final Object[][] FIELD_GROUPS = {
            {"득점력", "누가 골을 넣나", new String[]{"골 결정력", "침착성", "오프 더 볼", "중거리 슛", "천재성"}},
            {"공격 기여", "팀 공격력", new String[]{"드리블", "퍼스트 터치", "패스", "시야", "개인기", "가속도", "판단력", "민첩성"}},
            {"수비 기여", "팀 수비력", new String[]{"태클", "일대일 마크", "수비 위치 선정", "집중력", "예측력", "몸싸움", "주력", "팀워크"}},
            {"공중·세트피스", "공중볼·세트피스 득점", new String[]{"헤더", "점프 거리", "코너킥", "프리킥", "장거리 스로인", "크로스"}},
            {"체력·내구성", "체력 소모·부상 위험", new String[]{"지구력", "타고난 체력", "활동량", "균형 감각"}},
            {"멘탈", "사기·카드·승부차기", new String[]{"리더십", "적극성", "승부욕", "대담성", "페널티킥"}}};
    private static final Object[][] KEEPER_GROUPS = {
            {"선방", "팀 수비력", new String[]{"반사 신경", "핸들링", "일대일", "집중력", "민첩성"}},
            {"공중볼", "팀 수비력", new String[]{"공중볼 장악", "공중볼 처리", "펀칭 성향", "점프 거리"}},
            {"빌드업", "팀 공격력", new String[]{"킥", "스로잉", "패스", "퍼스트 터치"}},
            {"위치·판단", "팀 수비력", new String[]{"러싱 아웃 성향", "의사소통", "예측력", "판단력", "괴팍함"}},
            {"체력·내구성", "부상 위험", new String[]{"지구력", "타고난 체력", "균형 감각"}},
            {"멘탈", "사기·승부차기", new String[]{"리더십", "침착성", "대담성", "승부욕"}}};

    private static Color grade(double v) {
        return v >= 16 ? new Color(0x16A34A) : v >= 13 ? new Color(0x2563EB) : v >= 10 ? new Color(0xD97706) : new Color(0xDC2626);
    }

    private static final class GroupsView extends javax.swing.JComponent {
        private static final int ROW = 21;
        private final Player p;
        private final Object[][] groups;

        GroupsView(Player p) {
            this.p = p;
            this.groups = p.position() == superleague.model.Position.GK ? KEEPER_GROUPS : FIELD_GROUPS;
            int[] h = new int[2];
            for (int i = 0; i < groups.length; i++) {
                h[i % 2] += boxHeight(i) + 12;
            }
            setPreferredSize(new java.awt.Dimension(940, Math.max(h[0], h[1])));
        }

        private int boxHeight(int i) {
            return 36 + ((String[]) groups[i][2]).length * ROW;
        }

        @Override
        protected void paintComponent(java.awt.Graphics g0) {
            java.awt.Graphics2D g = (java.awt.Graphics2D) g0.create();
            g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int colW = (getWidth() - 16) / 2;
            int[] ys = {0, 0};
            for (int gi = 0; gi < groups.length; gi++) {
                String[] names = (String[]) groups[gi][2];
                int col = gi % 2;
                int x = col * (colW + 16);
                int y = ys[col];
                int h = boxHeight(gi);
                double avg = 0;
                for (String n : names) {
                    avg += Math.round(p.detail(n) / 10);
                }
                avg /= names.length;
                g.setColor(Theme.CARD);
                g.fillRoundRect(x, y, colW, h, 14, 14);
                g.setColor(Theme.BORDER);
                g.drawRoundRect(x, y, colW - 1, h - 1, 14, 14);
                g.setColor(grade(avg));
                g.fillRoundRect(x, y, 6, h, 6, 6);
                g.setFont(Theme.font(Font.BOLD, 15));
                g.setColor(Theme.TEXT);
                g.drawString((String) groups[gi][0], x + 16, y + 23);
                int tw = g.getFontMetrics().stringWidth((String) groups[gi][0]);
                g.setFont(Theme.font(Font.PLAIN, 11));
                g.setColor(Theme.MUTED);
                g.drawString("\u2192 " + groups[gi][1], x + 26 + tw, y + 23);
                g.setFont(Theme.font(Font.BOLD, 15));
                g.setColor(grade(avg));
                String score = String.format("%.1f", avg);
                g.drawString(score, x + colW - 16 - g.getFontMetrics().stringWidth(score), y + 23);
                int barX = x + 150;
                int barW = colW - 210;
                int yy = y + 36;
                for (String n : names) {
                    int v = (int) Math.round(p.detail(n) / 10);
                    boolean key = Attributes.mark(p.role(), n) == 2;
                    g.setFont(Theme.font(key ? Font.BOLD : Font.PLAIN, 13));
                    g.setColor(Theme.TEXT);
                    g.drawString((key ? "\u25CF " : "") + n, x + 16, yy + 12);
                    g.setColor(Theme.TRACK);
                    g.fillRoundRect(barX, yy + 3, barW, 10, 10, 10);
                    g.setColor(grade(v));
                    g.fillRoundRect(barX, yy + 3, barW * Math.min(20, v) / 20, 10, 10, 10);
                    g.setFont(Theme.font(Font.BOLD, 13));
                    g.drawString(String.valueOf(v), barX + barW + 14, yy + 13);
                    yy += ROW;
                }
                ys[col] += h + 12;
            }
            g.dispose();
        }
    }

    static Color colorFor(int v) {
        return v >= 180 ? new Color(0xC81E3A) : v >= 150 ? new Color(0x9333EA) : v >= 120 ? new Color(0x4F46E5)
                : new Color(0x6B7280);
    }

    private static JPanel row() {
        JPanel r = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        r.setOpaque(false);
        r.setAlignmentX(LEFT_ALIGNMENT);
        return r;
    }

    private static JPanel positionRating(Player p, Role role) {
        JPanel r = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        r.setOpaque(false);
        int value = (int) Math.round(p.rating() * Formation.roleValue(p, role.name()));
        r.add(Theme.label(role.name(), Font.BOLD, 22, Theme.positionColor(role.group())));
        r.add(Theme.label(String.valueOf(value), Font.PLAIN, 22, Theme.TEXT));
        return r;
    }

    private static JPanel infoRow(String... items) {
        JPanel r = row();
        for (int i = 0; i < items.length; i++) {
            if (i > 0) {
                JLabel bar = Theme.label("  |  ", Font.PLAIN, 15, DIVIDER);
                r.add(bar);
            }
            r.add(Theme.label(items[i], Font.PLAIN, 16, Theme.MUTED));
        }
        return r;
    }
}
