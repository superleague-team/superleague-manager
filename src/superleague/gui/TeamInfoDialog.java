package superleague.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.Comparator;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import superleague.game.Season;
import superleague.model.Player;
import superleague.model.Team;

// Scouting view of any club: manager, standing, hype contribution and the full squad.
final class TeamInfoDialog extends JDialog {

    private TeamInfoDialog(Component parent, Season season, Team team) {
        super(SwingUtilities.getWindowAncestor(parent), team.name() + " 구단 정보", ModalityType.APPLICATION_MODAL);
        boolean mine = team == season.userTeam();

        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setBackground(Theme.NAVY);
        header.setBorder(BorderFactory.createEmptyBorder(16, 24, 14, 24));
        header.add(Theme.label(team.country() + " · " + team.tier().name() + "등급 · 목표 " + team.tier().targetLabel(),
                Font.PLAIN, 13, Theme.ON_DARK_MUTED));
        header.add(Theme.label(team.name(), Font.BOLD, 28, java.awt.Color.WHITE));
        String style = mine && team.managerStyle() != null ? " (" + team.managerStyle().label + ")" : "";
        header.add(Theme.label("감독 " + season.managerOf(team) + style + "  ·  선호 전술 " + team.preferredTactic().label()
                + "  ·  " + team.formation().label(), Font.PLAIN, 14, java.awt.Color.WHITE));

        List<Team> byContribution = season.teams().stream()
                .sorted(Comparator.comparingDouble((Team t) -> -season.hype().contribution().getOrDefault(t, 0.0))).toList();
        Player star = team.starPlayer();
        String summary = String.format("<html><b>%s</b> · %d승 %d무 %d패 · 승점 %d · 득실 %+d &nbsp;|&nbsp; 사기 %d"
                        + " &nbsp;|&nbsp; 이번 시즌 흥행 기여 <b>%+.1f</b> (리그 %d위) &nbsp;|&nbsp; 주장 %s · 스타 %s · 부상 %d명</html>",
                season.positionLabel(team), team.won(), team.drawn(), team.lost(), team.points(), team.goalDifference(),
                team.morale(), season.hype().contribution().getOrDefault(team, 0.0), byContribution.indexOf(team) + 1,
                team.captain(0) == null ? "-" : team.captain(0).name(), star == null ? "-" : star.name(), team.injuredCount());

        List<Player> rows = team.squad().stream()
                .sorted(Comparator.comparing(Player::position).thenComparing(Comparator.comparingInt(Player::rating).reversed()))
                .toList();
        List<Player> xi = team.startingEleven();
        DefaultTableModel model = Tables.model("포지션", "이름", "나이", "능력", "체력", "경기", "골", "도움", "상태");
        for (Player p : rows) {
            String status = !p.isAvailable() ? "부상 (" + p.injuredRounds() + ")" : xi.contains(p) ? "주전" : "";
            String mark = p == team.captain(0) ? " (C)" : p == team.captain(1) || p == team.captain(2) ? " (VC)" : "";
            model.addRow(new Object[]{p.positions(), p.name() + mark, p.age(), p.rating(), p.condition(), p.appearances(),
                    p.goals(), p.assists(), status});
        }
        JTable table = Tables.table(model, row -> false, 1);
        Tables.widths(table, 84, 170, 44, 50, 50, 44, 40, 40, 80);
        table.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        table.setToolTipText("선수를 누르면 세부 능력을 볼 수 있습니다.");
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                int row = table.rowAtPoint(e.getPoint());
                if (row >= 0) {
                    PlayerCard.show(TeamInfoDialog.this, rows.get(row), team.name());
                }
            }
        });

        JPanel body = new JPanel(new BorderLayout(0, 10));
        body.setBackground(Theme.BG);
        body.setBorder(BorderFactory.createEmptyBorder(12, 16, 6, 16));
        body.add(Theme.label(summary, Font.PLAIN, 13, Theme.TEXT), BorderLayout.NORTH);
        body.add(Theme.card("선수단 " + rows.size() + "명", Tables.scroll(table)), BorderLayout.CENTER);

        JButton close = Theme.primaryButton("닫기");
        close.addActionListener(e -> dispose());
        JPanel foot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 16, 10));
        foot.setBackground(Theme.BG);
        foot.add(close);

        JPanel root = new JPanel(new BorderLayout());
        root.add(header, BorderLayout.NORTH);
        root.add(body, BorderLayout.CENTER);
        root.add(foot, BorderLayout.SOUTH);
        setContentPane(root);
        getRootPane().setDefaultButton(close);
        setSize(860, 680);
        setLocationRelativeTo(parent);
    }

    static void show(Component parent, Season season, Team team) {
        new TeamInfoDialog(parent, season, team).setVisible(true);
    }
}
