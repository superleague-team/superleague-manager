package superleague.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.Comparator;
import java.time.LocalDate;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.table.DefaultTableModel;
import superleague.data.SquadLoader;
import superleague.game.Ending;
import superleague.game.OwnerReview;
import superleague.game.Perk;
import superleague.game.Reward;
import superleague.game.RoundReport;
import superleague.game.Season;
import superleague.game.Verdict;
import superleague.model.Player;
import superleague.model.Tactic;
import superleague.model.Team;
import superleague.model.TrainingIntensity;
import superleague.sim.Fixture;
import superleague.sim.MatchResult;
import superleague.sim.MatchStats;

class GamePanel extends JPanel {
    private final Season season;
    private final Team team;
    private final Runnable onNewGame;

    private final JLabel teamName = Theme.label("", Font.BOLD, 24, Color.WHITE);
    private final JLabel roundInfo = Theme.label("", Font.PLAIN, 14, Theme.ON_DARK_MUTED);
    private final JLabel nextTitle = Theme.label("다음 경기", Font.PLAIN, 12, Theme.ON_DARK_MUTED);
    private final JLabel nextOpponent = Theme.label("", Font.BOLD, 18, Color.WHITE);
    private final JLabel nextDetail = Theme.label("", Font.PLAIN, 13, Theme.ON_DARK_MUTED);

    private final JProgressBar moraleBar = bar(-100, 100);
    private final JProgressBar trainingBar = bar(0, 100);
    private final JProgressBar facilityBar = bar(0, Team.MAX_FACILITY);
    private final JProgressBar hypeBar = bar(0, 100);
    private final JLabel hypeValue = valueLabel();
    private final JLabel moraleValue = valueLabel();
    private final JLabel trainingValue = valueLabel();
    private final JLabel facilityValue = valueLabel();
    private final JLabel squadInfo = Theme.label("", Font.PLAIN, 12, Theme.MUTED);
    private final JLabel performanceValue = Theme.label("", Font.BOLD, 30, Theme.TEXT);
    private final JLabel performanceDetail = Theme.label("", Font.PLAIN, 12, Theme.MUTED);
    private final JLabel tacticHint = Theme.label("", Font.BOLD, 12, Theme.ACCENT);
    private final JLabel tacticDetail = Theme.label("", Font.PLAIN, 12, Theme.MUTED);
    private final JLabel intensityDetail = Theme.label("", Font.PLAIN, 12, Theme.MUTED);

    private Widgets.Segmented intensitySeg;
    private Widgets.Segmented tacticSeg;
    private final Widgets.Chip tierChip = new Widgets.Chip("", Theme.ACCENT);
    private final Widgets.SeasonProgress seasonProgress = new Widgets.SeasonProgress();
    private final JButton playButton = Theme.primaryButton("경기 진행  ▶");
    private final JButton autoButton = Theme.secondaryButton("시즌 끝까지 자동 진행");
    private String lastResultLine;
    private boolean gameOver;
    @SuppressWarnings("unchecked")
    private final JComboBox<Player>[] captainBoxes = new JComboBox[3];
    private boolean syncingCaptains;
    private final JButton toMatchButton = Theme.secondaryButton("경기일까지  ▶▶");

    private final JTabbedPane tabs = new JTabbedPane();
    // Fills the tab when the content is short, scrolls when the result board, other matches and news don't fit.
    private final JPanel resultPanel = new ScrollableColumn() {
        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof javax.swing.JViewport v && v.getHeight() > getPreferredSize().height;
        }
    };
    private final DefaultTableModel standingsModel =
            Tables.model("순위", "구단", "등급", "경기", "승", "무", "패", "득점", "실점", "득실", "승점", "진출");
    private final DefaultTableModel squadModel =
            Tables.model("포지션", "이름", "나이", "국적", "키", "몸무게", "주발", "현재", "최대", "성장", "체력", "출전", "득점", "상태");
    private final DefaultTableModel historyModel =
            Tables.model("라운드", "장소", "상대", "등급", "스코어", "결과");
    private List<Player> squadRows = List.of();
    private final DefaultTableModel scheduleModel =
            Tables.model("라운드", "날짜", "장소", "상대", "등급", "상대 순위", "결과", "스코어", "득점자");
    private final JTextArea newsArea = new JTextArea();
    private List<Team> standingsSnapshot = List.of();
    private final JLabel bracket = Theme.label(" ", Font.PLAIN, 12, Theme.TEXT);
    private TacticsPanel tactics;
    private TrainingPanel training;

    GamePanel(Season season, SquadLoader.Result data, SaveStore.Save loaded, Runnable onNewGame) {
        super(new BorderLayout());
        this.season = season;
        this.team = season.userTeam();
        this.onNewGame = onNewGame;
        setBackground(Theme.BG);
        if (loaded == null) {
            // A new manager picks his own XI: start with an empty board and no auto-pick.
            team.setAutoLineup(false);
            team.clearLineup();
        }

        add(buildHeader(), BorderLayout.NORTH);
        add(buildSidebar(), BorderLayout.WEST);
        add(buildTabs(), BorderLayout.CENTER);

        if (loaded != null) {
            newsArea.setText(loaded.log());
            lastResultLine = loaded.lastResult();
            for (Object row : loaded.history()) {
                historyModel.addRow((java.util.Vector<?>) row);
            }
            log(String.format("[저장] %s 저장 파일을 불러왔습니다.", loaded.savedAt().format(java.time.format.DateTimeFormatter.ofPattern("MM.dd HH:mm"))));
            showPlaceholderResult();
            refresh();
            return;
        }

        log("전술 탭에서 빈 자리를 눌러 선발 11명을 직접 채워 주세요. (\"지금 자동 선발\"로 한 번에 채울 수도 있습니다)");
        log(String.format("%s%s 감독으로 부임했습니다. 운영진 목표는 %d위 이내입니다.",
                team.managerName() == null ? "" : team.managerName() + "(" + team.managerStyle().label + ") 님이 ",
                team.name(), team.tier().targetRank()));
        leagueWelcome().forEach(line -> log("[리그 사무국] " + line));
        if (team.managerStyle() != null) {
            log("[코칭 스타일] " + team.managerStyle().label + ": " + team.managerStyle().effect);
        }
        log(String.format("총 %d시즌을 치릅니다. %s · 조별 리그 %d경기일 → 포스트시즌(플레이오프·8강·4강·결승)",
                Season.MAX_SEASONS, season.groupName(team) + " 배정", Season.REGULAR_ROUNDS));
        log("3경기마다 구단주 평가, 정규 시즌 반환점(14경기일) 중간 평가, 결승 뒤 시즌 종료 평가가 있습니다.");
        log("[선수 데이터] " + data.summary());
        data.warnings().forEach(w -> log("[선수 데이터] " + w));
        log("[선수 데이터] 선수단 탭에서 * 표시는 자동 생성된 선수입니다.");
        showPlaceholderResult();
        refresh();
    }

    private JComponent buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.NAVY);
        header.setBorder(BorderFactory.createEmptyBorder(16, 24, 16, 24));

        JPanel nameRow = new JPanel();
        nameRow.setLayout(new BoxLayout(nameRow, BoxLayout.X_AXIS));
        nameRow.setOpaque(false);
        nameRow.setAlignmentX(LEFT_ALIGNMENT);
        nameRow.add(teamName);
        nameRow.add(Box.createHorizontalStrut(10));
        nameRow.add(tierChip);
        if (team.managerStyle() != null) {
            nameRow.add(Box.createHorizontalStrut(8));
            nameRow.add(new Widgets.Chip(team.managerName() + " 감독 · " + team.managerStyle().label, Logo.GOLD.darker()));
        }

        JPanel left = new JPanel();
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setOpaque(false);
        roundInfo.setAlignmentX(LEFT_ALIGNMENT);
        left.add(nameRow);
        left.add(Box.createVerticalStrut(6));
        left.add(roundInfo);
        JPanel leftWrap = new JPanel(new java.awt.GridBagLayout());
        leftWrap.setOpaque(false);
        leftWrap.add(left);
        header.add(leftWrap, BorderLayout.WEST);

        Widgets.RoundPanel right = new Widgets.RoundPanel(null, 12);
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        right.setBackground(Theme.NAVY_LIGHT);
        right.setLine(null, 0);
        right.setBorder(BorderFactory.createEmptyBorder(10, 18, 10, 18));
        right.add(nextTitle);
        right.add(Box.createVerticalStrut(2));
        right.add(nextOpponent);
        right.add(Box.createVerticalStrut(2));
        right.add(nextDetail);
        JPanel east = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 0));
        east.setOpaque(false);
        JButton save = Theme.secondaryButton("저장");
        save.addActionListener(e -> saveDialog());
        JPanel tools = new JPanel(new java.awt.GridLayout(2, 1, 0, 6));
        tools.setOpaque(false);
        tools.add(save);
        tools.add(Theme.themeToggle(this));
        east.add(tools);
        east.add(right);
        header.add(east, BorderLayout.EAST);

        JPanel wrap = new JPanel(new BorderLayout());
        wrap.add(header, BorderLayout.CENTER);
        wrap.add(seasonProgress, BorderLayout.SOUTH);
        return wrap;
    }

    private JComponent buildSidebar() {
        JPanel side = new ScrollableColumn();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBackground(Theme.BG);
        side.setBorder(BorderFactory.createEmptyBorder(16, 16, 12, 8));

        side.add(stretch(Theme.card("팀 상태", buildStatus())));
        side.add(Box.createVerticalStrut(12));
        side.add(stretch(Theme.card("다음 상대", buildOpponent())));
        side.add(Box.createVerticalGlue());

        JScrollPane scroll = new JScrollPane(side);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getViewport().setBackground(Theme.BG);

        // top: main button (다음 날 / 경기 진행), bottom: 경기일까지 ▶▶ and 끝까지 자동
        JPanel actions = new JPanel(new BorderLayout(0, 8));
        actions.setBackground(Theme.BG);
        actions.setBorder(BorderFactory.createEmptyBorder(8, 16, 16, 8));
        playButton.addActionListener(e -> {
            if (season.isMatchDay()) {
                playRound();
            } else {
                advanceDays(false);
            }
        });
        playButton.setToolTipText("단축키: Space");
        toMatchButton.addActionListener(e -> advanceDays(true));
        toMatchButton.setToolTipText("훈련 계획대로 날짜를 넘겨 다음 경기 당일로 갑니다");
        autoButton.addActionListener(e -> autoToEnd());
        autoButton.setText("끝까지 자동");
        JPanel secondary = new JPanel(new GridLayout(1, 2, 8, 0));
        secondary.setOpaque(false);
        secondary.add(toMatchButton);
        secondary.add(autoButton);
        actions.add(playButton, BorderLayout.NORTH);
        actions.add(secondary, BorderLayout.CENTER);
        // Space anywhere in the game window = press the main button (unless a focused control uses Space itself)
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(javax.swing.KeyStroke.getKeyStroke("SPACE"), "mainAction");
        getActionMap().put("mainAction", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (playButton.isEnabled() && playButton.isShowing()) {
                    playButton.doClick();
                }
            }
        });

        JPanel column = new JPanel(new BorderLayout());
        column.setBackground(Theme.BG);
        column.setPreferredSize(new Dimension(372, 0));
        column.add(scroll, BorderLayout.CENTER);
        column.add(actions, BorderLayout.SOUTH);
        return column;
    }

    private static class ScrollableColumn extends JPanel implements javax.swing.Scrollable {
        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(java.awt.Rectangle r, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(java.awt.Rectangle r, int orientation, int direction) {
            return 64;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    private static JComponent stretch(JComponent c) {
        c.setAlignmentX(LEFT_ALIGNMENT);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
        return c;
    }

    private JComponent buildStatus() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(3, 0, 3, 8);
        g.anchor = GridBagConstraints.WEST;

        addStatRow(p, g, 0, "사기", moraleBar, moraleValue);
        addStatRow(p, g, 1, "훈련 수준", trainingBar, trainingValue);
        addStatRow(p, g, 2, "구단 시설", facilityBar, facilityValue);
        addStatRow(p, g, 3, "리그 흥행", hypeBar, hypeValue);
        hypeBar.setToolTipText(String.format("<html>리그 전체의 흥행 지수입니다.<br>%.0f 미만: 관중 감소 · %.0f 미만: 구단 탈퇴 위기<br>"
                        + "%.0f 미만이 %d라운드 이어지면 리그 붕괴 · %.0f 이상이 %d라운드 이어지면 스폰서 합류</html>",
                superleague.game.LeagueHype.CROWD_LINE, superleague.game.LeagueHype.CRISIS_LINE,
                superleague.game.LeagueHype.COLLAPSE_LINE, superleague.game.LeagueHype.COLLAPSE_ROUNDS,
                superleague.game.LeagueHype.SPONSOR_LINE, superleague.game.LeagueHype.SPONSOR_ROUNDS));

        g.gridx = 0;
        g.gridy = 4;
        g.gridwidth = 3;
        g.insets = new Insets(6, 0, 8, 0);
        p.add(squadInfo, g);

        g.gridy = 5;
        g.insets = new Insets(4, 0, 0, 0);
        p.add(Theme.label("예상 경기력", Font.PLAIN, 12, Theme.MUTED), g);
        g.gridy = 6;
        g.insets = new Insets(0, 0, 0, 0);
        p.add(performanceValue, g);
        g.gridy = 7;
        p.add(performanceDetail, g);
        return p;
    }

    private void addStatRow(JPanel p, GridBagConstraints g, int row, String name, JProgressBar bar, JLabel value) {
        g.gridy = row;
        g.gridwidth = 1;
        g.gridx = 0;
        g.weightx = 0;
        g.fill = GridBagConstraints.NONE;
        JLabel label = Theme.label(name, Font.PLAIN, 13, Theme.TEXT);
        label.setPreferredSize(new Dimension(62, 20));
        p.add(label, g);
        g.gridx = 1;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        p.add(bar, g);
        g.gridx = 2;
        g.weightx = 0;
        g.fill = GridBagConstraints.NONE;
        p.add(value, g);
    }

    private final JLabel oppName = Theme.label(" ", Font.BOLD, 16, Theme.TEXT);
    private final JLabel oppInfo = Theme.label(" ", Font.PLAIN, 12, Theme.MUTED);
    private final JLabel oppTactic = Theme.label(" ", Font.PLAIN, 12, Theme.TEXT);
    private final JLabel oppScout = Theme.label(" ", Font.BOLD, 12, Theme.WARN);
    private final JPanel oppXi = new JPanel(new java.awt.GridLayout(0, 1, 0, 1));

    private JComponent buildOpponent() {
        oppXi.setOpaque(false);
        JLabel xiTitle = Theme.label("예상 선발", Font.BOLD, 12, Theme.MUTED);
        oppTactic.setVisible(false); // shown as chips in the match preview instead
        return stack(oppName, oppInfo, oppTactic, oppScout, xiTitle, oppXi);
    }

    private void refreshOpponent(Fixture next) {
        oppXi.removeAll();
        if (next == null) {
            oppName.setText(season.isFinished() ? "시즌 종료" : "이번 라운드 경기 없음");
            oppInfo.setText(" ");
            oppTactic.setText(" ");
            oppScout.setText(" ");
            oppXi.revalidate();
            return;
        }
        Team opp = next.opponentOf(team);
        opp.autoPick();
        oppName.setText(opp.name());
        oppInfo.setText(String.format("%s등급 · %s · %s", opp.tier().name(), season.positionLabel(opp),
                next.home() == team ? "우리 홈" : "상대 홈"));
        Tactic style = opp.preferredTactic();
        oppTactic.setText(String.format("<html>운영 <b>%s</b> · 포메이션 <b>%s</b> · 팀 지시 <b>%s</b></html>",
                style.label(), opp.formation(), superleague.model.Instructions.Style.of(opp.instructions()).label));
        boolean ready = team.tactic().counters(style);
        oppScout.setText(ready ? "지금 우리 운영이 상대에 유리합니다."
                : "스카우트: " + style.family().beatenBy().label() + " 운영이 유리합니다.");
        oppScout.setForeground(ready ? Theme.GOOD : Theme.WARN);
        for (int i : TacticsPanel.displayOrder(opp)) {
            superleague.model.Formation.Slot slot = opp.slots().get(i);
            Player p = opp.slotPlayer(i);
            JPanel row = new JPanel(new BorderLayout(6, 0));
            row.setOpaque(false);
            JLabel pos = Theme.label(slot.name(), Font.BOLD, 12, Theme.positionColor(slot.group()));
            pos.setPreferredSize(new java.awt.Dimension(38, 18));
            row.add(pos, BorderLayout.WEST);
            row.add(Theme.label(p == null ? "-" : p.name(), Font.PLAIN, 12, Theme.TEXT), BorderLayout.CENTER);
            row.add(Theme.label(p == null ? "" : String.valueOf(p.rating()), Font.BOLD, 12, Theme.MUTED), BorderLayout.EAST);
            if (p != null) {
                row.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
                row.addMouseListener(new java.awt.event.MouseAdapter() {
                    @Override
                    public void mouseClicked(java.awt.event.MouseEvent e) {
                        PlayerCard.show(GamePanel.this, p, opp.name());
                    }
                });
            }
            oppXi.add(row);
        }
        oppXi.revalidate();
        oppXi.repaint();
    }

    private JComponent buildIntensity() {
        intensitySeg = new Widgets.Segmented(new String[]{"가볍게", "보통", "강하게"}, i -> {
            team.setIntensity(TrainingIntensity.values()[i]);
            refresh();
        });
        return stack(intensitySeg, intensityDetail);
    }

    private JComponent buildTactic() {
        Tactic[] values = Tactic.values();
        String[] names = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            names[i] = values[i].label();
        }
        tacticSeg = new Widgets.Segmented(names, i -> {
            team.setTactic(values[i]);
            refresh();
        });
        return stack(tacticSeg, tacticDetail, tacticHint);
    }

    private static JComponent stack(JComponent... parts) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        for (int i = 0; i < parts.length; i++) {
            parts[i].setAlignmentX(LEFT_ALIGNMENT);
            if (i > 0) {
                p.add(Box.createVerticalStrut(i == 1 ? 8 : 4));
            }
            p.add(parts[i]);
        }
        return p;
    }

    private JComponent buildTabs() {
        tabs.setFont(Theme.font(Font.BOLD, 13));
        tabs.setBackground(Theme.BG);

        resultPanel.setLayout(new BorderLayout(0, 12));
        resultPanel.setBackground(Theme.CARD);
        resultPanel.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        JScrollPane resultScroll = new JScrollPane(resultPanel);
        resultScroll.setBorder(BorderFactory.createEmptyBorder());
        resultScroll.getVerticalScrollBar().setUnitIncrement(16);
        tabs.addTab("라운드 결과", resultScroll);
        tactics = new TacticsPanel(team, this::refresh, buildTactic());
        // Small windows scroll instead of squashing the pitch, so the position grid stays readable.
        JPanel tacticsWrap = new ScrollableColumn() {
            @Override
            public boolean getScrollableTracksViewportHeight() {
                return getParent() instanceof javax.swing.JViewport v && v.getHeight() > getPreferredSize().height;
            }
        };
        tacticsWrap.setLayout(new BorderLayout());
        tacticsWrap.setOpaque(false);
        tacticsWrap.add(tactics, BorderLayout.CENTER);
        JScrollPane tacticsScroll = new JScrollPane(tacticsWrap);
        tacticsScroll.setBorder(BorderFactory.createEmptyBorder());
        tacticsScroll.getVerticalScrollBar().setUnitIncrement(16);
        tabs.addTab("전술", tacticsScroll);

        JTable standings = Tables.table(standingsModel,
                row -> row < standingsSnapshot.size() && standingsSnapshot.get(row) == team, 1);
        Tables.widths(standings, 44, 170, 44, 44, 36, 36, 36, 44, 44, 44, 48, 90);
        standings.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        standings.setToolTipText("구단을 누르면 감독과 선수단을 볼 수 있습니다.");
        standings.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                int row = standings.rowAtPoint(e.getPoint());
                if (row >= 0 && row < standingsSnapshot.size() && standingsSnapshot.get(row) != null) {
                    TeamInfoDialog.show(GamePanel.this, season, standingsSnapshot.get(row));
                }
            }
        });
        bracket.setVerticalAlignment(JLabel.TOP);
        bracket.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        JPanel standingsTab = new JPanel(new BorderLayout(0, 8));
        standingsTab.setOpaque(false);
        standingsTab.add(bracket, BorderLayout.NORTH);
        standingsTab.add(Tables.scroll(standings), BorderLayout.CENTER);
        tabs.addTab("순위표", standingsTab);

        JTable schedule = Tables.table(scheduleModel, row -> row == season.roundsPlayed(), 3);
        Tables.widths(schedule, 96, 120, 48, 150, 44, 110, 60, 56, 200);
        tabs.addTab("경기 일정", Tables.scroll(schedule));

        JTable squad = Tables.table(squadModel, row -> false, 1);
        squad.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        javax.swing.table.TableCellRenderer squadBase = squad.getDefaultRenderer(Object.class);
        squad.getColumnModel().getColumn(0).setCellRenderer((t, value, selected, focus, row, column) -> {
            java.awt.Component c = squadBase.getTableCellRendererComponent(t, value, selected, focus, row, column);
            c.setForeground(Theme.positionColor(String.valueOf(value)));
            c.setFont(c.getFont().deriveFont(Font.BOLD));
            return c;
        });
        squad.setToolTipText("선수를 누르면 세부 능력을 볼 수 있습니다.");
        squad.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                int row = squad.rowAtPoint(e.getPoint());
                if (row >= 0 && row < squadRows.size()) {
                    PlayerCard.show(GamePanel.this, squadRows.get(row), team.name());
                }
            }
        });
        Tables.widths(squad, 84, 190, 40, 80, 40, 50, 50, 40, 40, 40, 50, 40, 40, 70);
        JPanel captainRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        captainRow.setOpaque(false);
        captainRow.add(Theme.label("주장단", Font.BOLD, 13, Theme.TEXT));
        String[] titles = {"주장", "부주장", "부주장"};
        for (int i = 0; i < captainBoxes.length; i++) {
            int slot = i;
            JComboBox<Player> box = captainBoxes[i] = new JComboBox<>();
            box.setFont(Theme.font(Font.PLAIN, 13));
            box.setRenderer(new javax.swing.DefaultListCellRenderer() {
                @Override
                public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index,
                                                                       boolean selected, boolean focus) {
                    Player p = (Player) value;
                    String text = p == null ? "-" : p.name() + "  리더십 " + Math.round(p.detail("리더십"));
                    return super.getListCellRendererComponent(list, text, index, selected, focus);
                }
            });
            box.addActionListener(e -> {
                Player picked = (Player) box.getSelectedItem();
                if (!syncingCaptains && picked != null && picked != team.captain(slot)) {
                    team.setCaptain(slot, picked);
                    log("[주장단] " + picked.name() + " 선수를 " + titles[slot] + "(으)로 임명했습니다.");
                    refreshSquad();
                }
            });
            captainRow.add(Theme.label(titles[i], Font.PLAIN, 13, Theme.MUTED));
            captainRow.add(box);
        }
        for (JComboBox<Player> box : captainBoxes) {
            box.setToolTipText("경기에 나선 주장(없으면 부주장)의 리더십이 높을수록 패배 후 사기 하락이 줄고, 낮으면 커집니다.");
        }
        JPanel squadTab = new JPanel(new BorderLayout(0, 8));
        squadTab.setOpaque(false);
        squadTab.add(captainRow, BorderLayout.NORTH);
        squadTab.add(Tables.scroll(squad), BorderLayout.CENTER);
        tabs.addTab("선수단", squadTab);
        training = new TrainingPanel(team, season, this::refresh, this::advanceDays, buildIntensity());
        tabs.addTab("훈련", training);

        JTable history = Tables.table(historyModel, row -> false, 2);
        Tables.widths(history, 96, 56, 170, 44, 64, 48);
        tabs.addTab("시즌 기록", Tables.scroll(history));

        newsArea.setEditable(false);
        newsArea.setLineWrap(true);
        newsArea.setWrapStyleWord(true);
        newsArea.setFont(Theme.font(Font.PLAIN, 13));
        newsArea.setForeground(Theme.TEXT);
        newsArea.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        JScrollPane newsScroll = new JScrollPane(newsArea);
        newsScroll.setBorder(BorderFactory.createEmptyBorder());
        tabs.addTab("소식", newsScroll);

        Widgets.RoundPanel card = new Widgets.RoundPanel(new BorderLayout(), 14);
        card.setBorder(BorderFactory.createEmptyBorder(6, 8, 8, 8));
        card.add(tabs, BorderLayout.CENTER);
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setBackground(Theme.BG);
        wrap.setBorder(BorderFactory.createEmptyBorder(16, 8, 16, 16));
        wrap.add(card, BorderLayout.CENTER);
        return wrap;
    }

    private void refreshSchedule() {
        scheduleModel.setRowCount(0);
        List<Fixture> fixtures = season.userSchedule();
        List<MatchResult> results = season.userResults();
        for (int i = 0; i < season.totalRounds(); i++) {
            Fixture f = i < fixtures.size() ? fixtures.get(i) : null;
            if (f == null) {
                String note = i >= fixtures.size() ? "포스트시즌 · 대진 미정"
                        : i < Season.REGULAR_ROUNDS ? "휴식 (조별 리그 경기 없음)" : "경기 없음";
                scheduleModel.addRow(new Object[]{Season.roundLabel(i), Season.formatDate(season.dateOfRound(i)), "-", note,
                        "", "", i < season.roundsPlayed() ? "-" : "", "", ""});
                continue;
            }
            Team opp = f.opponentOf(team);
            String outcome = i == season.roundsPlayed() ? "다음 경기" : "예정";
            String score = "";
            String scorers = "";
            MatchResult r = results.stream().filter(x -> x.fixture() == f).findFirst().orElse(null);
            if (r != null) {
                int gf = r.goalsFor(team);
                int ga = r.goalsAgainst(team);
                outcome = gf > ga ? "승" : gf == ga ? "무" : "패";
                score = gf + " - " + ga;
                scorers = String.join(", ", r.fixture().home() == team ? r.homeScorers() : r.awayScorers());
            }
            scheduleModel.addRow(new Object[]{Season.roundLabel(i), Season.formatDate(season.dateOfRound(i)),
                    f.neutral() ? "중립" : f.home() == team ? "홈" : "원정", opp.name(), opp.tier().name(),
                    season.positionLabel(opp), outcome, score, scorers});
        }
    }

    private void refresh() {
        int played = season.roundsPlayed();
        refreshSchedule();
        teamName.setText(team.name());
        tierChip.set(team.tier().name() + "등급", Theme.tierColor(team.tier()));
        seasonProgress.setFraction(played / (double) season.totalRounds());
        roundInfo.setText(String.format("시즌 %d/%d (%s) · %s · %d / %d 경기일 · %s · 조별 승점 %d · %d승 %d무 %d패 · 목표 %s",
                season.seasonNumber(), Season.MAX_SEASONS, season.seasonLabel(), Season.formatDate(season.today()), played,
                season.totalRounds(), season.positionLabel(team), team.points(), team.won(), team.drawn(), team.lost(),
                team.tier().targetLabel()) + String.format(" · 리그 흥행 %.0f", season.hype().value()));

        Fixture next = season.nextUserFixture();
        refreshOpponent(next);
        if (next != null) {
            Team opp = next.opponentOf(team);
            long dDay = java.time.temporal.ChronoUnit.DAYS.between(season.today(), season.dateOfRound(played));
            nextTitle.setText(String.format("%s · %s · %s", Season.roundLabel(played),
                    next.neutral() ? "중립 구장" : next.home() == team ? "홈" : "원정",
                    dDay == 0 ? "오늘 경기" : "D-" + dDay));
            nextOpponent.setText("vs " + opp.name());
            Tactic oppStyle = opp.preferredTactic();
            nextDetail.setText(String.format("%s등급 · 주 운영 '%s'", opp.tier().name(), oppStyle.label()));
            boolean ready = team.tactic().counters(oppStyle);
            tacticHint.setText(ready
                    ? String.format("상대(%s)에 맞는 대응입니다.", oppStyle.family().label())
                    : String.format("스카우트: 상대가 %s이라 %s 운영이 유리합니다.", oppStyle.family().label(),
                    oppStyle.family().beatenBy().label()));
            tacticHint.setForeground(ready ? Theme.GOOD : Theme.WARN);
        } else if (!season.isFinished()) {
            long dDay = java.time.temporal.ChronoUnit.DAYS.between(season.today(), season.dateOfRound(played));
            nextTitle.setText(String.format("%s · %s", Season.roundLabel(played), dDay == 0 ? "오늘" : "D-" + dDay));
            nextOpponent.setText("경기 없음");
            nextDetail.setText(season.isPostseason() ? season.positionLabel(team) : "휴식 라운드 (9팀 조라 한 팀씩 쉽니다)");
            tacticHint.setText(" ");
        } else {
            nextTitle.setText("시즌 종료");
            nextOpponent.setText(season.positionLabel(team));
            nextDetail.setText(String.format("조별 승점 %d · 득실 %+d", team.points(), team.goalDifference()));
            tacticHint.setText(" ");
        }

        moraleBar.setValue(team.morale());
        moraleBar.setForeground(team.morale() >= 0 ? Theme.GOOD : Theme.BAD);
        moraleValue.setText(String.format("%+d  %s", team.morale(), Theme.signed(team.moraleModifier())));
        trainingBar.setValue(team.training());
        trainingValue.setText(String.format("%d/%d  %s", team.training(), team.trainingCap(),
                Theme.signed(team.trainingModifier())));
        facilityBar.setValue(team.facility());
        facilityValue.setText(String.format("Lv.%d  %s", team.facility(), Theme.signed(team.facilityModifier())));
        superleague.game.LeagueHype hype = season.hype();
        hypeBar.setValue((int) Math.round(hype.value()));
        hypeBar.setForeground(hype.value() < superleague.game.LeagueHype.CRISIS_LINE ? Theme.BAD
                : hype.value() < superleague.game.LeagueHype.CROWD_LINE ? new java.awt.Color(0xD97706)
                : hype.value() >= superleague.game.LeagueHype.SPONSOR_LINE ? Theme.GOOD : Theme.ACCENT);
        hypeValue.setText(String.format("%.0f  %s", hype.value(), hype.status()));
        String perks = (team.teamworkRounds() > 0 ? " · 팀워크 특전 " + team.teamworkRounds() + "경기" : "")
                + (team.trainingBoostRounds() > 0 ? " · 훈련 특전 " + team.trainingBoostRounds() + "경기" : "");
        squadInfo.setText(String.format("평균 체력 %.0f · 부상자 %d명%s", team.averageCondition(), team.injuredCount(), perks));
        performanceValue.setText(String.format("%.1f", team.performance()));
        performanceDetail.setText(String.format("선발 %.1f × (1 %s %s %s %s)", team.lineupStrength(),
                Theme.signed(team.moraleModifier()), Theme.signed(team.trainingModifier()),
                Theme.signed(team.facilityModifier()), Theme.signed(team.chemistryModifier())));

        TrainingIntensity ti = team.intensity();
        intensitySeg.setSelectedIndex(ti.ordinal());
        intensityDetail.setText(String.format("훈련 %+d · 사기 %+d · 체력 %+d · 부상 위험 %.1f%%",
                ti.trainingDelta(), ti.moraleDelta(), ti.conditionDelta(), ti.injuryChance() * 100));
        Tactic tc = team.tactic();
        tacticSeg.setSelectedIndex(tc.ordinal());
        tacticDetail.setText(String.format("득점 x%.2f · 실점 x%.2f · %s 상대로 유리",
                tc.attackFactor(), tc.concedeFactor(), tc.beatsLabel()));

        refreshStandings();
        refreshSquad();

        boolean running = !season.isFinished();
        tactics.refresh(running);
        training.refresh(running);
        playButton.setEnabled(running);
        playButton.setText(season.isMatchDay() ? "경기 진행  ▶" : "다음 날  ▶");
        autoButton.setEnabled(running);
        toMatchButton.setEnabled(running && !season.isMatchDay());
        intensitySeg.setEnabled(running);
        tacticSeg.setEnabled(running);
    }

    private void refreshStandings() {
        List<Team> rows = new java.util.ArrayList<>();
        standingsModel.setRowCount(0);
        for (List<Team> group : List.of(season.draw().groupA(), season.draw().groupB())) {
            rows.add(null);
            standingsModel.addRow(new Object[]{"", season.groupName(group.get(0)), "", "", "", "", "", "", "", "", "", ""});
            List<Team> table = season.groupStandings(group);
            for (int i = 0; i < table.size(); i++) {
                Team t = table.get(i);
                rows.add(t);
                String zone = i < 3 ? "8강 직행" : i < 5 ? "플레이오프" : "";
                standingsModel.addRow(new Object[]{i + 1, t.name(), t.tier().name(), t.played(), t.won(), t.drawn(),
                        t.lost(), t.goalsFor(), t.goalsAgainst(), String.format("%+d", t.goalDifference()), t.points(), zone});
            }
        }
        standingsSnapshot = rows;
        StringBuilder sb = new StringBuilder("<html><b>진행 방식</b> · 9팀씩 A·B조, 같은 조 홈 앤드 어웨이 16경기 + 다른 조와 9경기(MLS 방식) → 조 1~3위 8강 직행, "
                + "4·5위 플레이오프(2경기) → 8강·4강 홈 앤드 어웨이 → 5월 중립 구장 단판 결승");
        superleague.game.Stage shown = null;
        for (superleague.game.Tie tie : season.ties()) {
            if (tie.stage != shown) {
                shown = tie.stage;
                sb.append("<br><b>").append(shown.label).append("</b>");
            }
            String line = tie.summary();
            if (tie.first == team || tie.second == team) {
                line = "<font color='#2563EB'><b>" + line + "</b></font>";
            }
            sb.append("<br>&nbsp;&nbsp;").append(line);
        }
        bracket.setText(sb.append("</html>").toString());
    }

    private void refreshSquad() {
        List<Player> xi = team.startingEleven();
        List<Player> squadSnapshot = squadRows = team.squad().stream()
                .sorted(Comparator.comparing(Player::position)
                        .thenComparing(Comparator.comparingInt(Player::rating).reversed()))
                .toList();
        syncingCaptains = true;
        List<Player> byLeadership = team.squad().stream()
                .sorted(Comparator.comparingDouble((Player p) -> -p.detail("리더십"))).toList();
        for (int i = 0; i < captainBoxes.length; i++) {
            if (captainBoxes[i] != null) {
                captainBoxes[i].setModel(new javax.swing.DefaultComboBoxModel<>(byLeadership.toArray(new Player[0])));
                captainBoxes[i].setSelectedItem(team.captain(i));
            }
        }
        syncingCaptains = false;
        squadModel.setRowCount(0);
        for (Player p : squadSnapshot) {
            String status = !p.isAvailable() ? "부상 (" + p.injuredRounds() + ")" : xi.contains(p) ? "선발" : "";
            String name = (p.isGenerated() ? p.name() + " *" : p.name())
                    + (p == team.captain(0) ? " (C)" : p == team.captain(1) || p == team.captain(2) ? " (VC)" : "");
            String growth = p.growth() > 0 ? "+" + p.growth() : "";
            squadModel.addRow(new Object[]{p.positions(), name, p.age(), p.nationality(), p.height(), p.weight(),
                    p.foot().label(), p.rating(), p.potential(), growth, p.condition(), p.appearances(), p.goals(), status});
        }
    }

    // Last day's training line ("훈련 수준 52→53 · 평균 체력 ...") without its leading team-training label.
    private static String summarizeDay(List<String> report) {
        for (int i = report.size() - 1; i >= 0; i--) {
            String line = report.get(i);
            int cut = line.indexOf("훈련 수준");
            if (cut < 0) {
                cut = line.indexOf("평균 체력");
            }
            if (cut >= 0) {
                return line.substring(cut);
            }
        }
        return "";
    }

    void advanceDays(boolean toMatchDay) {
        int days = 0;
        List<String> report = new java.util.ArrayList<>();
        List<String> notable = new java.util.ArrayList<>();
        do {
            LocalDate day = season.today();
            String activity = season.activityOn(day).label;
            List<String> news = season.advanceDay();
            log(String.format("[%s] %s", Season.formatDate(day), activity));
            news.forEach(this::log);
            report.add(Season.formatDate(day) + " · " + activity);
            news.forEach(n -> report.add(n.strip()));
            news.stream().map(String::strip)
                    .filter(n -> n.startsWith(Season.GAIN) || n.startsWith(Season.TWIST) || n.contains("부상"))
                    .forEach(n -> notable.add(Season.formatDate(day) + "  " + n));
            days++;
        } while (toMatchDay && !season.isMatchDay() && !season.isFinished());
        training.showReport(report);
        refresh();
        if (!season.isFinished()) {
            LocalDate today = season.today();
            String next = season.isMatchDay() ? "오늘은 경기일입니다!" : "오늘 일정: " + season.activityOn(today).label;
            LiveMatchDialog.GoalBanner.show(getRootPane(), days == 1 ? "하루가 지났습니다" : days + "일이 지났습니다",
                    Season.formatDate(today), next, summarizeDay(report), 1400);
        }
        if (!notable.isEmpty()) {
            boolean bad = notable.stream().anyMatch(n -> n.contains(Season.TWIST) || n.contains("부상"));
            Dialogs.show(this, "훈련 보고", notable.size() + "건의 훈련 소식이 있습니다.", notable,
                    bad ? Dialogs.Tone.WARN : Dialogs.Tone.GOOD, null, "확인");
        }
        showPreview(); // after a match the result stays up; the next day shows the next match preview
    }

    static List<String> leagueWelcome() {
        return List.of("세계 최고 구단들만 모인 리그인 만큼 팬과 스폰서의 기대치도 최고입니다.",
                String.format("현재 리그 흥행 지수는 %.0f입니다. 평범한 경기만 이어지면 관심은 금세 식습니다.",
                        superleague.game.LeagueHype.START),
                String.format("흥행이 %.0f 아래로 %d라운드 이어지면 리그는 해체됩니다.",
                        superleague.game.LeagueHype.COLLAPSE_LINE, superleague.game.LeagueHype.COLLAPSE_ROUNDS),
                "접전과 골, 공격 축구, 스타 선수 관리로 리그를 지켜 주세요.");
    }

    private void playRound() {
        if (season.nextUserFixture() != null && !PreMatchDialog.show(this, season, team, lastResultLine, this::refresh)) {
            return;
        }
        String round = Season.roundLabel(season.roundsPlayed());
        RoundReport report = season.playNextRound(live -> LiveMatchDialog.show(this, live, team, round));
        recordRound(report);
        showRoundResult(report);
        tabs.setSelectedIndex(0);
        ShootoutDialog.show(this, report.shootout());
        refresh();
        afterRound(report);
        autosave();
    }

    private void autoToEnd() {
        int answer = Dialogs.show(this, "자동 진행", "시즌 끝까지 자동으로 진행할까요?",
                List.of("현재 훈련 강도, 경기 운영, 전술을 그대로 유지한 채 남은 경기를 모두 치릅니다.",
                        "중간 평가와 시즌 종료 평가는 진행 중에 따로 보여 줍니다."),
                Dialogs.Tone.INFO, null, "취소", "자동 진행");
        if (answer != 1) {
            return;
        }
        RoundReport last = null;
        while (!season.isFinished()) {
            last = season.playNextRound();
            recordRound(last);
            leagueEvents(last, true);
            if (last.ownerReview() != null) {
                ownerEvent(last.ownerReview(), true);
            }
            if (last.round() == Season.MID_SEASON_ROUND) {
                showRoundResult(last);
                refresh();
                review("중간 평가");
            }
        }
        if (last != null) {
            showRoundResult(last);
        }
        refresh();
        finishSeason();
        autosave();
    }

    private void afterRound(RoundReport report) {
        leagueEvents(report, false);
        if (report.ownerReview() != null) {
            ownerEvent(report.ownerReview(), false);
            refresh();
        }
        if (report.round() == Season.MID_SEASON_ROUND) {
            review("중간 평가");
            refresh();
        }
        if (season.isFinished()) {
            finishSeason();
        }
    }

    // League hype alerts (sponsor, crisis, collapse) and a star asking to play.
    private void leagueEvents(RoundReport report, boolean auto) {
        report.hypeAlerts().forEach(a -> log("[리그] " + a));
        if (!auto && !report.hypeAlerts().isEmpty()) {
            boolean bad = report.hypeAlerts().stream().anyMatch(a -> a.contains("위기") || a.contains("붕괴") || a.contains("떠났"));
            Dialogs.show(this, "리그 소식", String.format("리그 흥행 %.0f · %s", season.hype().value(), season.hype().status()),
                    report.hypeAlerts(), bad ? Dialogs.Tone.WARN : Dialogs.Tone.GOOD, null, "확인");
        }
        Player star = report.unhappyStar();
        if (star == null || !team.squad().contains(star)) {
            return;
        }
        if (auto) {
            season.promiseStart(star);
            log("[리그] " + star.name() + " 선수에게 다음 경기 선발을 약속했습니다. (자동 진행)");
            return;
        }
        int answer = Dialogs.show(this, "스타 선수 면담", star.name() + " 선수가 면담을 요청했습니다.",
                List.of(String.format("최근 %d경기 연속 선발에서 빠지자 불만이 커졌습니다. (능력 %d)", Season.STAR_PATIENCE, star.rating()),
                        "선발을 약속하면 다음 경기에 반드시 선발로 넣어야 합니다. 약속을 어기면 팀을 떠납니다.",
                        String.format("무시하면 %.0f%% 확률로 팀을 떠나고, 남더라도 팀 사기가 떨어집니다.", Season.STAR_LEAVE_CHANCE * 100),
                        String.format("스타가 떠나면 리그 흥행도 %.0f 떨어집니다.", -superleague.game.LeagueHype.STAR_LEFT)),
                Dialogs.Tone.WARN, null, "무시한다", "다음 경기 선발 약속");
        if (answer == 1) {
            season.promiseStart(star);
            log("[리그] " + star.name() + " 선수에게 다음 경기 선발을 약속했습니다.");
        } else {
            List<String> out = season.ignoreStar(star);
            out.forEach(o -> log("[리그] " + o));
            Dialogs.show(this, "스타 선수 면담", "면담 결과", out, Dialogs.Tone.WARN, null, "확인");
        }
        refresh();
    }

    private void recordRound(RoundReport report) {
        MatchResult r = report.userResult();
        String label = Season.roundLabel(report.round() - 1);
        if (r == null) {
            log(String.format("[%s] 우리 팀 경기 없음 · %s", label, season.positionLabel(team)));
            report.news().forEach(n -> log(String.format("[%s] %s", label, n)));
            return;
        }
        int gf = r.goalsFor(team);
        int ga = r.goalsAgainst(team);
        String outcome = gf > ga ? "승" : gf == ga ? "무" : "패";
        Team opp = r.fixture().opponentOf(team);
        historyModel.insertRow(0, new Object[]{label, r.fixture().neutral() ? "중립" : r.fixture().home() == team ? "홈" : "원정",
                opp.name(), opp.tier().name(), gf + " - " + ga, outcome});
        log(String.format("[%s] %s  %s", label, outcome, r.scoreLine()));
        report.reactions().forEach(n -> log(String.format("[%s] %s", label, n)));
        report.news().forEach(n -> log(String.format("[%s] %s", label, n)));
    }

    private void ownerEvent(OwnerReview review, boolean auto) {
        String title = "구단주 평가";
        log("[" + title + "] " + review.headline());
        List<String> lines = new java.util.ArrayList<>(review.lines());
        if (review.grade().equals("대만족")) {
            lines.add("기대 이상의 결과에 구단주가 선수단 전체에 격려금을 보냈습니다. (사기 +10)");
        }
        if (review.penalty() != null) {
            lines.add(review.penalty());
            log("[" + title + "] " + review.penalty());
        }
        if (!review.reward()) {
            if (review.penalty() == null) {
                lines.add("구단주는 기대한 만큼의 결과라며 별다른 말을 하지 않았습니다.");
            }
            if (!auto) {
                Dialogs.show(this, title, review.headline(), lines,
                        review.penalty() != null ? Dialogs.Tone.WARN : Dialogs.Tone.INFO, null, "확인");
            }
            return;
        }
        Perk[] perks = Perk.values();
        int choice = 0;
        if (!auto) {
            List<Dialogs.Option> options = new java.util.ArrayList<>();
            for (Perk p : perks) {
                String detail = p == Perk.PLAYER ? p.effect + " · 대상: " + review.mvp().name() : p.effect;
                options.add(new Dialogs.Option(p.label, detail));
            }
            lines.add("성과에 만족한 구단주가 특전을 하나 제안합니다.");
            choice = Math.max(0, Math.min(perks.length - 1,
                    Dialogs.show(this, title + " · 특전 선택", review.headline(), lines, Dialogs.Tone.GOOD, options)));
        }
        String msg = season.claimPerk(perks[choice]);
        if (msg != null) {
            log("[" + title + "] " + msg);
        }
    }

    private void showPlaceholderResult() {
        lastResultLine = null;
        showPreview();
    }

    /** Pre-match card (opponent, D-day, strength comparison) instead of a block of text. */
    private void showPreview() {
        resultPanel.removeAll();
        resultPanel.add(new MatchPreview(season, team, lastResultLine, () -> {
            int i = tabs.indexOfTab("전술");
            if (i >= 0) {
                tabs.setSelectedIndex(i);
            }
        }), BorderLayout.NORTH);
        resultPanel.revalidate();
        resultPanel.repaint();
    }

    private void showRoundResult(RoundReport report) {
        resultPanel.removeAll();
        MatchResult r = report.userResult();
        if (r == null) {
            StringBuilder sb = new StringBuilder("<html><div style='text-align:center'><b>")
                    .append(Season.roundLabel(report.round() - 1)).append(" · 우리 팀 경기 없음</b><br>")
                    .append(season.positionLabel(team)).append("<br><br>");
            report.results().forEach(x -> sb.append(x.scoreLine()).append("<br>"));
            report.news().forEach(n -> sb.append("<br>· ").append(n));
            JLabel idle = Theme.label(sb.append("</div></html>").toString(), Font.PLAIN, 14, Theme.MUTED);
            idle.setHorizontalAlignment(JLabel.CENTER);
            resultPanel.add(idle, BorderLayout.CENTER);
            resultPanel.revalidate();
            resultPanel.repaint();
            return;
        }
        int gf = r.goalsFor(team);
        int ga = r.goalsAgainst(team);
        lastResultLine = String.format("지난 경기 · %s  %s %d : %d %s  (%s)", Season.roundLabel(report.round() - 1),
                r.fixture().home().name(), r.homeGoals(), r.awayGoals(), r.fixture().away().name(),
                gf > ga ? "승리" : gf == ga ? "무승부" : "패배");
        Color tone = gf > ga ? Theme.GOOD : gf == ga ? Theme.MUTED : Theme.BAD;
        String outcome = gf > ga ? "승리" : gf == ga ? "무승부" : "패배";

        JPanel board = new JPanel(new BorderLayout(0, 6));
        board.setBackground(Theme.BG);
        board.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 4, 0, 0, tone),
                BorderFactory.createEmptyBorder(14, 18, 14, 18)));

        JLabel caption = Theme.label(String.format("%s · %s", Season.roundLabel(report.round() - 1), outcome), Font.BOLD, 13, tone);
        board.add(caption, BorderLayout.NORTH);

        JPanel scoreRow = new JPanel(new GridLayout(1, 3));
        scoreRow.setOpaque(false);
        JLabel home = Theme.label(r.fixture().home().name(), Font.BOLD, 18, Theme.TEXT);
        home.setHorizontalAlignment(JLabel.RIGHT);
        JLabel score = Theme.label(r.homeGoals() + " : " + r.awayGoals(), Font.BOLD, 34, Theme.TEXT);
        score.setHorizontalAlignment(JLabel.CENTER);
        JLabel away = Theme.label(r.fixture().away().name(), Font.BOLD, 18, Theme.TEXT);
        scoreRow.add(home);
        scoreRow.add(score);
        scoreRow.add(away);
        board.add(scoreRow, BorderLayout.CENTER);

        JPanel scorers = new JPanel(new GridLayout(1, 3));
        scorers.setOpaque(false);
        JLabel hs = Theme.label(scorerHtml(r.homeScorers(), "right"), Font.PLAIN, 12, Theme.MUTED);
        hs.setHorizontalAlignment(JLabel.RIGHT);
        hs.setVerticalAlignment(JLabel.TOP);
        JLabel as = Theme.label(scorerHtml(r.awayScorers(), "left"), Font.PLAIN, 12, Theme.MUTED);
        as.setVerticalAlignment(JLabel.TOP);
        scorers.add(hs);
        scorers.add(new JLabel());
        scorers.add(as);
        GoalTimeline stones = new GoalTimeline();
        stones.setEvents(r.events());
        JPanel replayRow = new JPanel(new BorderLayout());
        replayRow.setOpaque(false);
        MatchStats st = r.stats();
        replayRow.add(Theme.label(String.format("슈팅 %d(%d) : %d(%d) · 점유율 %d%% : %d%%",
                st.homeShots(), st.homeOnTarget(), st.awayShots(), st.awayOnTarget(),
                st.homePossession(), st.awayPossession()), Font.PLAIN, 12, Theme.MUTED), BorderLayout.WEST);
        JButton replay = Theme.secondaryButton("문자 중계 다시 보기");
        replay.addActionListener(e -> LiveMatchDialog.show(this, r, team, Season.roundLabel(report.round() - 1)));
        replayRow.add(replay, BorderLayout.EAST);
        JPanel south = new JPanel(new BorderLayout(0, 10));
        south.setOpaque(false);
        south.add(scorers, BorderLayout.NORTH);
        south.add(stones, BorderLayout.CENTER);
        south.add(replayRow, BorderLayout.SOUTH);
        board.add(south, BorderLayout.SOUTH);
        resultPanel.add(board, BorderLayout.NORTH);

        DefaultTableModel others = Tables.model("홈", "스코어", "원정");
        for (MatchResult m : report.results()) {
            if (m != r) {
                others.addRow(new Object[]{m.fixture().home().name(), m.homeGoals() + " - " + m.awayGoals(),
                        m.fixture().away().name()});
            }
        }
        JTable table = Tables.table(others, row -> false);
        JPanel center = new JPanel(new BorderLayout(0, 6));
        center.setOpaque(false);
        center.add(Theme.label("같은 라운드 다른 경기", Font.BOLD, 13, Theme.TEXT), BorderLayout.NORTH);
        JPanel list = new JPanel(new BorderLayout());
        list.setOpaque(false);
        list.add(table.getTableHeader(), BorderLayout.NORTH);
        list.add(table, BorderLayout.CENTER);
        center.add(list, BorderLayout.CENTER);
        resultPanel.add(center, BorderLayout.CENTER);

        if (!report.news().isEmpty() || !report.reactions().isEmpty()) {
            StringBuilder sb = new StringBuilder("<html><b>경기 후 반응</b>");
            report.reactions().forEach(n -> sb.append("<br>· ").append(n));
            if (!report.news().isEmpty()) {
                sb.append("<br><br><b>구단 소식</b>");
            }
            report.news().forEach(n -> sb.append("<br>· ").append(n));
            sb.append("</html>");
            JLabel news = Theme.label(sb.toString(), Font.PLAIN, 13, Theme.TEXT);
            news.setOpaque(true);
            news.setBackground(Theme.tint(0xFFF7E6, 0x3A3218));
            news.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
            resultPanel.add(news, BorderLayout.SOUTH);
        }
        resultPanel.revalidate();
        resultPanel.repaint();
    }

    private static String scorerHtml(List<String> scorers, String align) {
        if (scorers.isEmpty()) {
            return " ";
        }
        return "<html><div style='text-align:" + align + "'>" + String.join("<br>", scorers) + "</div></html>";
    }

    private void review(String title) {
        int rank = season.rankOf(team);
        Verdict verdict = Verdict.of(team.tier(), rank);
        String head = String.format("현재 %s · 목표 %s → %s", season.positionLabel(team), team.tier().targetLabel(), verdict.label());
        List<String> messages = season.boardReview(t -> askReward(title, head));
        List<String> lines = new java.util.ArrayList<>();
        switch (verdict) {
            case OUTSTANDING -> lines.add("기대를 크게 넘어선 성적에 운영진이 시설 투자와 보너스를 모두 결정했습니다.");
            case NEAR -> lines.add("운영진은 기대 수준이라며 별도 조치를 하지 않았습니다.");
            default -> {
            }
        }
        messages.forEach(m -> lines.add("· " + m));
        log("[" + title + "] " + head);
        messages.forEach(m -> log("[" + title + "] " + m));
        Dialogs.Tone tone = switch (verdict) {
            case OUTSTANDING, MET -> Dialogs.Tone.GOOD;
            case MISSED -> Dialogs.Tone.WARN;
            default -> Dialogs.Tone.INFO;
        };
        Dialogs.show(this, title, head, lines, tone, null, "확인");
    }

    private Reward askReward(String title, String head) {
        Reward[] rewards = Reward.values();
        List<Dialogs.Option> options = new java.util.ArrayList<>();
        for (Reward r : rewards) {
            options.add(new Dialogs.Option(r.label(), r.effect()));
        }
        int choice = Dialogs.show(this, title + " · 운영진 보상", head,
                List.of("목표를 달성해 운영진이 보상을 제안합니다. 하나를 고르세요."),
                Dialogs.Tone.GOOD, options);
        return rewards[Math.max(0, Math.min(rewards.length - 1, choice))];
    }

    private void finishSeason() {
        refresh();
        int rank = season.rankOf(team);
        if (season.hype().collapsed()) {
            Player scorer = team.squad().stream().max(Comparator.comparingInt(Player::goals)).orElseThrow();
            Ending collapse = new Ending("리그 붕괴", String.format("시즌 %d/%d, 흥행 부진 끝에 슈퍼리그가 해체됐습니다. "
                            + "%s의 성적과 상관없이 모든 구단이 원래 리그로 돌아갑니다.", season.seasonNumber(),
                    Season.MAX_SEASONS, team.name()), team.morale() >= 0, team.starPlayer());
            gameOver = true;
            log("[엔딩] 리그 붕괴");
            CrisisDialog.collapse(this, season, team);
            if (EndingDialog.show(this, team, season.positionLabel(team), collapse, scorer, season.career())) {
                onNewGame.run();
            }
            return;
        }
        SeasonReviewDialog.show(this, season, Ending.decide(team, rank));
        review("시즌 종료 평가");
        refresh();
        Ending ending = Ending.decide(team, rank);
        Player topScorer = team.squad().stream().max(Comparator.comparingInt(Player::goals)).orElseThrow();
        season.closeSeason(topScorer);
        log("[" + season.seasonLabel() + " 시즌 결과] " + ending.title());
        Season.Awards aw = season.awards();
        log(String.format("[리그 시상] 리그의 수호자 %s 감독(%s) · 올해의 흥행 선수 %s · 올해의 감독 %s 감독(%s)",
                season.managerOf(aw.guardian()), aw.guardian().name(),
                aw.hypePlayer() == null ? "-" : aw.hypePlayer().name(),
                season.managerOf(aw.managerOfYear()), aw.managerOfYear().name()));
        if (ending.fired() || season.isLastSeason()) {
            Ending last = ending.fired() ? ending
                    : Ending.career(team, season.titles(), season.targetsMet(), season.seasonNumber());
            if (!ending.fired()) {
                last = new Ending(last.title(), last.description() + String.format(" 리그 흥행 %.0f로 5시즌 동안 슈퍼리그를 지켜냈습니다. (스폰서 %d곳)",
                        season.hype().value(), season.hype().sponsors()), last.starStays(), last.star());
            }
            gameOver = true;
            log("[엔딩] " + last.title());
            if (ending.fired()) {
                CrisisDialog.fired(this, season, team);
            }
            if (EndingDialog.show(this, team, season.positionLabel(team), last, topScorer, season.career())) {
                onNewGame.run();
            }
            return;
        }
        List<String> lines = new java.util.ArrayList<>();
        lines.add(ending.description());
        lines.add(season.career().get(season.career().size() - 1));
        lines.add("다음 시즌: 모든 선수 나이 +1 · 31세 이상은 능력 하락 가능 · 부상/체력 초기화 · 사기는 절반으로");
        Dialogs.show(this, season.seasonLabel() + " 시즌 종료", String.format("시즌 %d/%d · %s",
                season.seasonNumber(), Season.MAX_SEASONS, ending.title()), lines, Dialogs.Tone.GOOD, null, "다음 시즌 시작");
        List<String> news = season.startNextSeason();
        log(String.format("──── 시즌 %d/%d (%s) 개막 ────", season.seasonNumber(), Season.MAX_SEASONS, season.seasonLabel()));
        news.forEach(n -> log("[새 시즌] " + n));
        historyModel.setRowCount(0);
        showPlaceholderResult();
        refresh();
        DrawDialog.show(this, season);
        refresh();
    }

    boolean inProgress() {
        return !gameOver;
    }

    // Returns false when the player cancels or the write fails.
    boolean saveDialog() {
        int slot = SaveSlotDialog.pick(this, true);
        if (slot < 0) {
            return false;
        }
        try {
            SaveStore.save(slot, snapshot());
            log("[저장] " + SaveStore.slotName(slot) + "에 저장했습니다.");
            return true;
        } catch (java.io.IOException ex) {
            Dialogs.show(this, "저장 실패", "파일을 쓰지 못했습니다.", List.of(String.valueOf(ex.getMessage())),
                    Dialogs.Tone.WARN, null, "확인");
            return false;
        }
    }

    private void autosave() {
        if (gameOver) {
            return;
        }
        try {
            SaveStore.save(0, snapshot());
        } catch (java.io.IOException ex) {
            log("[저장] 자동 저장 실패: " + ex.getMessage());
        }
    }

    private SaveStore.Save snapshot() {
        return new SaveStore.Save(season, Kits.userKit(), Kits.userTeamName(), newsArea.getText(), lastResultLine,
                new java.util.Vector<>(historyModel.getDataVector()), java.time.LocalDateTime.now());
    }

    private void log(String line) {
        newsArea.append(line + "\n");
        newsArea.setCaretPosition(newsArea.getDocument().getLength());
    }

    private static JProgressBar bar(int min, int max) {
        JProgressBar bar = new JProgressBar(min, max);
        bar.setUI(new FlatUI.Progress());
        bar.setBorderPainted(false);
        bar.setBackground(Theme.TRACK);
        bar.setForeground(Theme.ACCENT);
        bar.setPreferredSize(new Dimension(120, 12));
        return bar;
    }

    private static JLabel valueLabel() {
        JLabel label = Theme.label("", Font.PLAIN, 12, Theme.MUTED);
        label.setPreferredSize(new Dimension(100, 20));
        return label;
    }
}
