package superleague.game;

public enum TeamTalk {
    CALM("편하게 즐기고 와라", "부담을 덜어 줍니다. 약팀을 상대로 할 때 잘 통합니다."),
    DEMAND("반드시 이겨야 한다", "강하게 몰아붙입니다. 우리가 강할 때 잘 통하고, 약할 땐 부담이 됩니다."),
    BELIEVE("너희를 믿는다", "믿음을 보여 줍니다. 분위기가 가라앉았을 때 효과가 큽니다."),
    FOCUS("상대를 얕보지 마라", "방심을 막습니다. 우리가 강할 때 잘 통합니다.");

    public final String line;
    public final String hint;

    TeamTalk(String line, String hint) {
        this.line = line;
        this.hint = hint;
    }
}
