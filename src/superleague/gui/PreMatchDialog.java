package superleague.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import superleague.game.Season;
import superleague.game.TeamTalk;
import superleague.model.Tactic;
import superleague.model.Team;

// Match-day screen before kick-off: preview, a last look at tactics, and the team talk.
final class PreMatchDialog extends JDialog {
    private final Season season;
    private final Team team;
    private final String lastResult;
    private final Runnable onTacticsChanged;
    private final JPanel previewHolder = new JPanel(new BorderLayout());
    private boolean kickoff;

    private PreMatchDialog(Component parent, Season season, Team team, String lastResult, Runnable onTacticsChanged) {
        super(SwingUtilities.getWindowAncestor(parent), "경기 전 라커룸", ModalityType.APPLICATION_MODAL);
        this.season = season;
        this.team = team;
        this.lastResult = lastResult;
        this.onTacticsChanged = onTacticsChanged;

        previewHolder.setOpaque(false);
        refreshPreview();

        JLabel reaction = Theme.label("<html><font color='#64748B'>선수들에게 마지막으로 한마디 해 주세요. 한 번만 고를 수 있습니다.</font></html>",
                Font.PLAIN, 14, Theme.TEXT);
        JPanel talks = new JPanel(new GridLayout(2, 2, 10, 10));
        talks.setOpaque(false);
        JButton[] buttons = new JButton[TeamTalk.values().length];
        for (TeamTalk talk : TeamTalk.values()) {
            JButton b = Theme.secondaryButton("“" + talk.line + "”");
            b.setToolTipText(talk.hint);
            b.addActionListener(e -> {
                String result = season.teamTalk(talk);
                for (JButton other : buttons) {
                    other.setEnabled(false);
                }
                b.setText("선택함: “" + talk.line + "”");
                boolean good = result.contains("(사기 +");
                reaction.setText("<html><b><font color='" + (good ? "#16A34A" : "#DC2626") + "'>" + result + "</font></b></html>");
                onTacticsChanged.run();
                refreshPreview();
            });
            buttons[talk.ordinal()] = b;
            talks.add(b);
        }
        if (season.talkGiven()) {
            for (JButton b : buttons) {
                b.setEnabled(false);
            }
            reaction.setText("<html><font color='#64748B'>이번 경기 당부의 말은 이미 했습니다.</font></html>");
        }
        JPanel talkBody = new JPanel(new BorderLayout(0, 10));
        talkBody.setOpaque(false);
        talkBody.add(talks, BorderLayout.CENTER);
        talkBody.add(reaction, BorderLayout.SOUTH);

        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setBackground(Theme.BG);
        content.add(previewHolder, BorderLayout.CENTER);
        content.add(Theme.card("경기 전 당부의 말", talkBody), BorderLayout.SOUTH);
        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        JButton cancel = Theme.secondaryButton("나중에");
        cancel.addActionListener(e -> dispose());
        JButton tactics = Theme.secondaryButton("전술 조정");
        tactics.addActionListener(e -> openTactics());
        JButton scout = Theme.secondaryButton("상대 팀 정보");
        scout.addActionListener(e -> {
            superleague.sim.Fixture f = season.nextUserFixture();
            if (f != null) {
                TeamInfoDialog.show(this, season, f.opponentOf(team));
            }
        });
        JButton go = Theme.primaryButton("킥오프  ▶");
        go.addActionListener(e -> {
            int empty = 11 - team.startingEleven().size();
            if (empty > 0) {
                int answer = Dialogs.show(this, "선발 명단", "선발 자리 " + empty + "곳이 비어 있습니다.",
                        java.util.List.of("빈 자리를 채워야 킥오프할 수 있습니다.",
                                "\"자동으로 채우기\"를 누르면 빈 자리에 가장 알맞은 선수를 넣습니다. 이미 넣은 선수는 그대로 둡니다."),
                        Dialogs.Tone.WARN, null, "직접 채우기", "자동으로 채우기");
                if (answer == 1) {
                    team.validateLineup();
                    onTacticsChanged.run();
                    refreshPreview();
                } else {
                    openTactics();
                }
                return;
            }
            kickoff = true;
            dispose();
        });
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setOpaque(false);
        footer.add(cancel);
        footer.add(scout);
        footer.add(tactics);
        footer.add(go);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Theme.BG);
        root.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        root.add(scroll, BorderLayout.CENTER);
        root.add(footer, BorderLayout.SOUTH);
        setContentPane(root);
        getRootPane().setDefaultButton(go);
        setSize(920, Math.min(800, java.awt.Toolkit.getDefaultToolkit().getScreenSize().height - 60));
        setLocationRelativeTo(parent);
    }

    // Returns true when the manager kicks off; false means "not yet" and the match stays on today.
    static boolean show(Component parent, Season season, Team team, String lastResult, Runnable onTacticsChanged) {
        PreMatchDialog d = new PreMatchDialog(parent, season, team, lastResult, onTacticsChanged);
        d.setVisible(true);
        return d.kickoff;
    }

    private void refreshPreview() {
        previewHolder.removeAll();
        previewHolder.add(new MatchPreview(season, team, lastResult, null), BorderLayout.CENTER);
        previewHolder.revalidate();
        previewHolder.repaint();
    }

    private void openTactics() {
        JDialog dialog = new JDialog(this, "경기 전 전술", ModalityType.APPLICATION_MODAL);
        Tactic[] values = Tactic.values();
        String[] names = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            names[i] = values[i].label();
        }
        Widgets.Segmented mentality = new Widgets.Segmented(names, i -> team.setTactic(values[i]));
        mentality.setSelectedIndex(team.tactic().ordinal());
        TacticsPanel[] holder = new TacticsPanel[1];
        holder[0] = new TacticsPanel(team, () -> holder[0].refresh(true), mentality);
        holder[0].refresh(true);
        JButton done = Theme.primaryButton("완료");
        done.addActionListener(e -> dialog.dispose());
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        south.setOpaque(false);
        south.add(done);
        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(Theme.BG);
        root.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        root.add(holder[0], BorderLayout.CENTER);
        root.add(south, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.setSize(1100, Math.min(760, java.awt.Toolkit.getDefaultToolkit().getScreenSize().height - 40));
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
        onTacticsChanged.run();
        refreshPreview();
    }
}
