package superleague.gui;

import java.awt.Dimension;
import java.util.List;
import java.util.Random;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import superleague.data.SquadLoader;
import superleague.data.TeamData;
import superleague.game.Season;
import superleague.model.ManagerStyle;
import superleague.model.Team;

public class GameFrame extends JFrame {
    private String managerName;
    private ManagerStyle managerStyle;

    public GameFrame() {
        super("Super League Manager");
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                confirmExit();
            }
        });
        setMinimumSize(new Dimension(1180, 760));
        setIconImage(Logo.icon(64));
        showStart();
        setLocationRelativeTo(null);
    }

    public static void launch() {
        SwingUtilities.invokeLater(() -> {
            Theme.install();
            new GameFrame().setVisible(true);
        });
    }

    private void showStart() {
        show(new TitlePanel(this::showProfile, this::resume));
    }

    private void showProfile() {
        show(new ManagerPanel((name, style) -> {
            managerName = name;
            managerStyle = style;
            show(new StartPanel(this::startGame));
        }, this::showStart));
    }

    private void show(java.awt.Container panel) {
        // previous screen fades out over the new one (0.24s) instead of a hard cut
        Anim.crossFade(getRootPane(), () -> {
            setContentPane(panel);
            Theme.adapt(panel);
            revalidate();
            validate();
            repaint();
        });
    }

    private void startGame(int teamIndex, Long seed) {
        Random random = new Random(seed != null ? seed : System.currentTimeMillis());
        List<Team> teams = TeamData.createTeams();
        SquadLoader.Result data = SquadLoader.populate(teams, random);
        if (!data.warnings().isEmpty()) {
            showWarnings(data);
        }
        teams.get(teamIndex).setManager(managerName, managerStyle);
        Season season = new Season(teams, teams.get(teamIndex), random);
        GamePanel panel = new GamePanel(season, data, null, this::showStart);
        show(panel);
        javax.swing.SwingUtilities.invokeLater(() -> {
            Dialogs.show(panel, "리그 사무국 서한", "슈퍼리그에 오신 것을 환영합니다.", GamePanel.leagueWelcome(), Dialogs.Tone.INFO, null, "리그를 지키겠습니다");
            DrawDialog.show(panel, season);
        });
    }

    private void resume(SaveStore.Save save) {
        Kits.setUserKit(save.kitTeam(), save.kit());
        show(new GamePanel(save.season(), null, save, this::showStart));
    }

    private void confirmExit() {
        if (getContentPane() instanceof GamePanel game && game.inProgress()) {
            int answer = Dialogs.show(game, "게임 종료", "진행 중인 게임을 저장할까요?",
                    List.of("마지막 경기 직후 상태는 자동 저장 칸에 남아 있습니다.",
                            "지금 상태를 원하는 저장 칸에 남기려면 \"저장하고 종료\"를 누르세요."),
                    Dialogs.Tone.INFO, null, "취소", "저장하지 않고 종료", "저장하고 종료");
            if (answer == 2 && !game.saveDialog() || answer != 1 && answer != 2) {
                return;
            }
        }
        System.exit(0);
    }

    private void showWarnings(SquadLoader.Result data) {
        StringBuilder sb = new StringBuilder(data.summary()).append("\n\n");
        List<String> w = data.warnings();
        int shown = Math.min(15, w.size());
        for (int i = 0; i < shown; i++) {
            sb.append("· ").append(w.get(i)).append('\n');
        }
        if (w.size() > shown) {
            sb.append(String.format("· 외 %d건 (소식 탭에서 전체 확인)%n", w.size() - shown));
        }
        Dialogs.showScroll(this, "선수 데이터", "확인이 필요한 항목이 있습니다", sb.toString().trim());
    }
}
