package superleague.game;

import java.util.ArrayList;
import java.util.List;
import superleague.model.Tactic;
import superleague.model.Team;
import superleague.sim.MatchEvent;
import superleague.sim.MatchResult;

// League-wide popularity. Every round the whole league's matches move it; if it stays too low the league collapses.
public final class LeagueHype implements java.io.Serializable {
    // Pinned so code edits do not invalidate save files.
    private static final long serialVersionUID = -6813352166194726244L;
    // ---- Tuning: all balance numbers live here ----
    public static final double START = 70;
    public static final double DECAY = 2.0;

    public static final double CLOSE_GAME = 0.3;
    public static final double LATE_DRAMA = 0.5;
    public static final double GOAL_FEST = 0.3;
    public static final double GOALLESS = -0.4;
    public static final double ROUT = -0.4;
    public static final int GOAL_FEST_GOALS = 4;
    public static final int ROUT_MARGIN = 3;
    public static final int LATE_MINUTE = 80;

    public static final double RACE_TIGHT = 0.5;
    public static final double RACE_DECIDED = -0.5;
    public static final int RACE_TIGHT_GAP = 3;
    public static final int RACE_DECIDED_GAP = 10;

    public static final double USER_SHOW = 0.3;
    public static final double USER_PARK_BUS = -0.5;
    public static final double USER_WIN = 0.2;
    public static final double USER_LOSS = -0.2;

    public static final double STAR_LEFT = -5;

    public static final double CROWD_LINE = 55;
    public static final double CRISIS_LINE = 45;
    public static final double COLLAPSE_LINE = 35;
    public static final int COLLAPSE_ROUNDS = 3;
    public static final double SPONSOR_LINE = 85;
    public static final int SPONSOR_ROUNDS = 5;
    public static final int SPONSORS_PER_SEASON = 2;
    // ------------------------------------------------

    private double value = START;
    private int roundsBelowCollapse;
    private int roundsAboveSponsor;
    private int sponsorsThisSeason;
    private int sponsors;
    private boolean inCrisis;
    private boolean collapsed;
    private final List<Double> history = new ArrayList<>(List.of(START));
    // Season-long hype contribution per club and "hype goals" per player; null in saves made before awards existed.
    private java.util.Map<Team, Double> contribution;
    private java.util.Map<superleague.model.Player, Integer> hypeGoals;
    private int userGuardians;

    public record Update(double before, double after, List<String> reasons, List<String> alerts, boolean sponsorJoined) {
    }

    // titleGap: points between 1st and 2nd, or -1 when there is no league table to race for (post-season).
    public Update afterRound(List<MatchResult> results, Team user, Tactic userTactic, int titleGap) {
        double before = value;
        double change = -DECAY;
        int close = 0;
        int drama = 0;
        int fest = 0;
        int goalless = 0;
        int routs = 0;
        for (MatchResult r : results) {
            int margin = Math.abs(r.homeGoals() - r.awayGoals());
            int goals = r.homeGoals() + r.awayGoals();
            if (goals == 0) {
                goalless++;
            } else if (margin <= 1) {
                close++;
            }
            if (margin >= ROUT_MARGIN) {
                routs++;
            }
            if (goals >= GOAL_FEST_GOALS) {
                fest++;
            }
            if (margin <= 1 && lastGoalMinute(r) >= LATE_MINUTE) {
                drama++;
            }
            credit(r);
        }
        List<String> reasons = new ArrayList<>();
        reasons.add(String.format("높은 기대치 %+.1f", -DECAY));
        change += add(reasons, "접전", close, CLOSE_GAME);
        change += add(reasons, "막판 드라마", drama, LATE_DRAMA);
        change += add(reasons, "골 잔치", fest, GOAL_FEST);
        change += add(reasons, "0:0", goalless, GOALLESS);
        change += add(reasons, "일방적 경기", routs, ROUT);

        if (titleGap >= 0 && titleGap <= RACE_TIGHT_GAP) {
            change += RACE_TIGHT;
            reasons.add(String.format("치열한 선두 경쟁 %+.1f", RACE_TIGHT));
        } else if (titleGap >= RACE_DECIDED_GAP) {
            change += RACE_DECIDED;
            reasons.add(String.format("선두 독주 %+.1f", RACE_DECIDED));
        }

        MatchResult mine = results.stream().filter(r -> r.fixture().involves(user)).findFirst().orElse(null);
        if (mine != null) {
            int gf = mine.goalsFor(user);
            int ga = mine.goalsAgainst(user);
            boolean attacking = userTactic == Tactic.ATTACKING || userTactic == Tactic.VERY_ATTACKING;
            if (attacking && gf + ga >= 3) {
                change += USER_SHOW;
                reasons.add(String.format("우리 팀 공격 축구 %+.1f", USER_SHOW));
            }
            if (userTactic == Tactic.VERY_DEFENSIVE && gf == 0) {
                change += USER_PARK_BUS;
                reasons.add(String.format("우리 팀 잠그기 %+.1f", USER_PARK_BUS));
            }
            double fans = gf > ga ? USER_WIN : gf < ga ? USER_LOSS : 0;
            if (fans != 0) {
                change += fans;
                reasons.add(String.format("팬·언론 반응 %+.1f", fans));
            }
        }

        value = clamp(value + change);
        List<String> alerts = new ArrayList<>();
        boolean sponsor = checkThresholds(alerts, true);
        history.add(value);
        return new Update(before, value, reasons, alerts, sponsor);
    }

    public List<String> starLeft(String name) {
        value = clamp(value + STAR_LEFT);
        List<String> alerts = new ArrayList<>();
        alerts.add(String.format("스타 %s의 이탈 소식에 리그 흥행이 흔들립니다. (%+.0f)", name, STAR_LEFT));
        checkThresholds(alerts, false);
        return alerts;
    }

    private boolean checkThresholds(List<String> alerts, boolean roundEnd) {
        if (roundEnd) {
            roundsBelowCollapse = value < COLLAPSE_LINE ? roundsBelowCollapse + 1 : 0;
            roundsAboveSponsor = value >= SPONSOR_LINE ? roundsAboveSponsor + 1 : 0;
        }
        if (roundsBelowCollapse >= COLLAPSE_ROUNDS) {
            collapsed = true;
            alerts.add("리그 붕괴: 흥행 부진이 이어지자 구단들이 잇달아 탈퇴를 선언했습니다.");
            return false;
        }
        if (value < COLLAPSE_LINE) {
            alerts.add(String.format("붕괴 경고: 흥행 %.0f. %d라운드 안에 %.0f 이상으로 회복하지 못하면 리그가 무너집니다.",
                    value, Math.max(1, COLLAPSE_ROUNDS - roundsBelowCollapse), COLLAPSE_LINE));
        }
        if (value < CRISIS_LINE && !inCrisis) {
            inCrisis = true;
            alerts.add("구단 탈퇴 위기: 몇몇 구단이 슈퍼리그 탈퇴를 검토한다는 보도가 나왔습니다.");
        } else if (value >= CRISIS_LINE + 5) {
            inCrisis = false;
        }
        if (roundsAboveSponsor >= SPONSOR_ROUNDS && sponsorsThisSeason < SPONSORS_PER_SEASON) {
            roundsAboveSponsor = 0;
            sponsorsThisSeason++;
            sponsors++;
            alerts.add(String.format("새 스폰서 합류! 흥행 열기에 글로벌 기업이 리그 후원을 시작합니다. (누적 %d곳)", sponsors));
            return true;
        }
        return false;
    }

    public void newSeason() {
        sponsorsThisSeason = 0;
        contribution().clear();
        hypeGoals().clear();
    }

    // Same rules as the league-wide change, credited to both clubs; goals in crowd-pleasing games count for the scorer.
    private void credit(MatchResult r) {
        int margin = Math.abs(r.homeGoals() - r.awayGoals());
        int goals = r.homeGoals() + r.awayGoals();
        double m = goals == 0 ? GOALLESS : margin <= 1 ? CLOSE_GAME : 0;
        m += margin >= ROUT_MARGIN ? ROUT : 0;
        m += goals >= GOAL_FEST_GOALS ? GOAL_FEST : 0;
        m += margin <= 1 && lastGoalMinute(r) >= LATE_MINUTE ? LATE_DRAMA : 0;
        contribution().merge(r.fixture().home(), m, Double::sum);
        contribution().merge(r.fixture().away(), m, Double::sum);
        for (MatchEvent e : r.events()) {
            if (e.type() != MatchEvent.Type.GOAL || e.ownGoal() || e.player() == null) {
                continue;
            }
            int lead = e.side() == MatchEvent.Side.HOME ? e.homeScore() - e.awayScore() : e.awayScore() - e.homeScore();
            int points = (m > 0 ? 1 : 0) + (e.minute() >= LATE_MINUTE && (lead == 0 || lead == 1) ? 1 : 0);
            if (points > 0) {
                hypeGoals().merge(e.player(), points, Integer::sum);
            }
        }
    }

    public java.util.Map<Team, Double> contribution() {
        if (contribution == null) {
            contribution = new java.util.HashMap<>();
        }
        return contribution;
    }

    public java.util.Map<superleague.model.Player, Integer> hypeGoals() {
        if (hypeGoals == null) {
            hypeGoals = new java.util.HashMap<>();
        }
        return hypeGoals;
    }

    public int userGuardians() {
        return userGuardians;
    }

    public void guardianAwarded() {
        userGuardians++;
    }

    public boolean crowdDrop() {
        return value < CROWD_LINE;
    }

    // Empty stands blunt home advantage.
    public double homeAdvantageScale() {
        return crowdDrop() ? 0.5 : 1.0;
    }

    public double value() {
        return value;
    }

    public int sponsors() {
        return sponsors;
    }

    public boolean collapsed() {
        return collapsed;
    }

    public List<Double> history() {
        return history;
    }

    public String status() {
        if (collapsed) {
            return "붕괴";
        }
        if (value < COLLAPSE_LINE) {
            return "붕괴 직전";
        }
        if (value < CRISIS_LINE) {
            return "탈퇴 위기";
        }
        if (value < CROWD_LINE) {
            return "관중 감소";
        }
        return value >= SPONSOR_LINE ? "열기 최고" : "안정";
    }

    private static double add(List<String> reasons, String label, int count, double each) {
        if (count == 0) {
            return 0;
        }
        reasons.add(String.format("%s %d경기 %+.1f", label, count, count * each));
        return count * each;
    }

    private static int lastGoalMinute(MatchResult r) {
        int last = -1;
        for (MatchEvent e : r.events()) {
            if (e.type() == MatchEvent.Type.GOAL) {
                last = Math.max(last, e.minute());
            }
        }
        return last;
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(100, v));
    }
}
