package superleague.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import superleague.game.Season;
import superleague.model.Player;
import superleague.model.Team;

// "Breaking news" sequence shown before the ending when the league collapses or the manager is sacked:
// a flashing banner, headlines one by one, then last words from owner, star player, fans and press.
final class CrisisDialog {
    private static final Color RED = new Color(0xB91C1C);
    private static final Color DARK = new Color(0x111827);

    private CrisisDialog() {
    }

    static void collapse(Component parent, Season season, Team team) {
        double hype = season.hype().value();
        Player star = team.starPlayer();
        String manager = managerName(team);
        show(parent, "슈퍼리그 해체", "리그 흥행 " + Math.round(hype) + " · 붕괴",
                List.of(String.format("슈퍼리그, 출범 %d시즌 만에 공식 해체 발표", season.seasonNumber()),
                        String.format("흥행 지수 %.0f… %d라운드 연속 붕괴선 아래", hype,
                                superleague.game.LeagueHype.COLLAPSE_ROUNDS),
                        "18개 구단, 원래 소속 리그로 복귀 수순",
                        season.hype().sponsors() > 0
                                ? String.format("스폰서 %d곳 일제히 계약 해지 통보", season.hype().sponsors())
                                : "중계권·스폰서 협상 전면 중단"),
                new String[][]{
                        {"구단주", "리그가 없으면 우승도 없습니다. 이건 우리 모두의 실패입니다."},
                        {star == null ? "주장" : star.name(), "이 리그에서 뛰는 게 꿈이었는데… 이제 어디서 뛰어야 할지 모르겠습니다."},
                        {"팬", "처음부터 이럴 줄 알았다. 우리 축구를 돌려 달라!"},
                        {"언론", String.format("탐욕이 만든 리그는 팬이 등을 돌리자 무너졌다. %s 감독도 그 마지막을 지켜봤다.", manager)}});
    }

    static void fired(Component parent, Season season, Team team) {
        Player star = team.starPlayer();
        String manager = managerName(team);
        String place = season.positionLabel(team);
        boolean liked = team.morale() >= 0;
        List<String> headlines = new ArrayList<>(List.of(
                String.format("%s, %s 감독 전격 경질", team.name(), manager),
                String.format("목표 '%s' 달성 실패… 최종 %s", team.tier().targetLabel(), place),
                "구단, 후임 감독 물색 착수"));
        if (season.hype().value() < superleague.game.LeagueHype.CROWD_LINE) {
            headlines.add(String.format("리그 흥행도 %.0f… 겹친 악재", season.hype().value()));
        }
        show(parent, manager + " 감독 경질", team.name() + " · " + place, headlines,
                new String[][]{
                        {"구단주", "결과로 말하는 자리입니다. 그동안 수고 많으셨습니다."},
                        {star == null ? "주장" : star.name(), liked ? "감독님께 많이 배웠습니다. 진심으로 감사했습니다."
                                : "솔직히 변화가 필요했다고 생각합니다."},
                        {"팬", liked ? "감독 혼자의 잘못은 아니다. 선수들도 책임을 느껴야 한다." : "늦었지만 옳은 결정이다."},
                        {"언론", String.format("%s등급 구단에 걸맞지 않은 성적. 경질은 예고된 수순이었다.", team.tier().name())}});
    }

    private static String managerName(Team team) {
        return team.managerName() == null || team.managerName().isBlank() ? "감독" : team.managerName();
    }

    private static void show(Component parent, String title, String sub, List<String> headlines, String[][] voices) {
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(parent), "속보", JDialog.ModalityType.APPLICATION_MODAL);

        JPanel banner = new JPanel();
        banner.setLayout(new BoxLayout(banner, BoxLayout.Y_AXIS));
        banner.setBackground(RED);
        banner.setBorder(BorderFactory.createEmptyBorder(18, 26, 18, 26));
        JLabel tag = Theme.label("속보  BREAKING NEWS", Font.BOLD, 13, Color.WHITE);
        banner.add(tag);
        banner.add(Box.createVerticalStrut(6));
        banner.add(Theme.label(title, Font.BOLD, 30, Color.WHITE));
        banner.add(Box.createVerticalStrut(4));
        banner.add(Theme.label(sub, Font.PLAIN, 14, new Color(0xFECACA)));

        List<JComponent> steps = new ArrayList<>();
        JPanel news = new JPanel();
        news.setLayout(new BoxLayout(news, BoxLayout.Y_AXIS));
        news.setOpaque(false);
        for (String h : headlines) {
            JLabel line = Theme.label("■  " + h, Font.BOLD, 17, Color.WHITE);
            line.setBorder(BorderFactory.createEmptyBorder(6, 0, 6, 0));
            line.setVisible(false);
            news.add(line);
            steps.add(line);
        }

        JPanel cards = new JPanel(new GridLayout(2, 2, 12, 12));
        cards.setOpaque(false);
        for (String[] v : voices) {
            JPanel card = new JPanel(new BorderLayout(0, 6));
            card.setBackground(new Color(0x1F2937));
            card.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 4, 0, 0, RED),
                    BorderFactory.createEmptyBorder(12, 14, 12, 14)));
            card.add(Theme.label(v[0], Font.BOLD, 13, new Color(0xFCA5A5)), BorderLayout.NORTH);
            card.add(Theme.label("<html>“" + v[1] + "”</html>", Font.PLAIN, 14, Color.WHITE), BorderLayout.CENTER);
            card.setVisible(false);
            cards.add(card);
            steps.add(card);
        }

        JPanel body = new JPanel(new BorderLayout(0, 18));
        body.setBackground(DARK);
        body.setBorder(BorderFactory.createEmptyBorder(20, 26, 10, 26));
        body.add(news, BorderLayout.NORTH);
        body.add(cards, BorderLayout.CENTER);

        JButton next = Theme.primaryButton("엔딩 보기");
        JButton skip = Theme.secondaryButton("건너뛰기");
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        footer.setBackground(DARK);
        footer.add(skip);
        footer.add(next);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(DARK);
        root.add(banner, BorderLayout.NORTH);
        root.add(body, BorderLayout.CENTER);
        root.add(footer, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.setSize(760, 640);
        dialog.setLocationRelativeTo(parent);

        int[] shown = {0};
        int[] tick = {0};
        Timer timer = new Timer(120, null);
        timer.addActionListener(e -> {
            tick[0]++;
            banner.setBackground(tick[0] % 2 == 0 || tick[0] > 12 ? RED : new Color(0x7F1D1D));
            if (tick[0] > 6 && tick[0] % 6 == 0 && shown[0] < steps.size()) {
                steps.get(shown[0]++).setVisible(true);
                root.revalidate();
            }
            if (shown[0] >= steps.size() && tick[0] > 12) {
                timer.stop();
                skip.setVisible(false);
            }
        });
        skip.addActionListener(e -> {
            steps.forEach(c -> c.setVisible(true));
            shown[0] = steps.size();
            banner.setBackground(RED);
            skip.setVisible(false);
            root.revalidate();
        });
        next.addActionListener(e -> {
            timer.stop();
            dialog.dispose();
        });
        timer.start();
        dialog.setVisible(true);
    }
}
