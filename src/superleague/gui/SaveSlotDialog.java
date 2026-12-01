package superleague.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

// Pick a slot to save into (1..3) or to load from (autosave + 1..3). Returns the slot, or -1 when cancelled.
final class SaveSlotDialog extends JDialog {
    private int chosen = -1;

    private SaveSlotDialog(Component parent, boolean saving) {
        super(SwingUtilities.getWindowAncestor(parent), saving ? "저장하기" : "불러오기", ModalityType.APPLICATION_MODAL);
        JPanel rows = new JPanel(new GridLayout(0, 1, 0, 10));
        rows.setOpaque(false);
        for (int slot = saving ? 1 : 0; slot <= SaveStore.SLOTS; slot++) {
            String desc = SaveStore.describe(slot);
            JPanel row = new JPanel(new BorderLayout(14, 0));
            row.setBackground(Theme.CARD);
            row.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.BORDER),
                    BorderFactory.createEmptyBorder(12, 16, 12, 12)));
            JPanel text = new JPanel(new GridLayout(2, 1, 0, 2));
            text.setOpaque(false);
            text.add(Theme.label(SaveStore.slotName(slot), Font.BOLD, 15, Theme.TEXT));
            text.add(Theme.label(desc == null ? "비어 있음" : desc, Font.PLAIN, 13, Theme.MUTED));
            row.add(text, BorderLayout.CENTER);
            JButton pick = saving ? Theme.primaryButton(desc == null ? "여기에 저장" : "덮어쓰기")
                    : Theme.primaryButton("불러오기");
            pick.setEnabled(saving || (desc != null && !desc.startsWith("읽을 수 없는")));
            int s = slot;
            pick.addActionListener(e -> {
                if (saving && desc != null && Dialogs.show(this, "덮어쓰기", SaveStore.slotName(s) + "에 덮어쓸까요?",
                        java.util.List.of("기존 저장: " + desc), Dialogs.Tone.WARN, null, "취소", "덮어쓰기") != 1) {
                    return;
                }
                chosen = s;
                dispose();
            });
            JPanel btn = new JPanel(new java.awt.GridBagLayout());
            btn.setOpaque(false);
            btn.add(pick);
            row.add(btn, BorderLayout.EAST);
            rows.add(row);
        }
        JButton cancel = Theme.secondaryButton("취소");
        cancel.addActionListener(e -> dispose());
        JPanel foot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        foot.setOpaque(false);
        foot.add(cancel);

        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Theme.BG);
        root.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));
        root.add(Theme.label(saving ? "어느 칸에 저장할까요?" : "어떤 저장을 불러올까요?", Font.BOLD, 18, Theme.TEXT),
                BorderLayout.NORTH);
        root.add(rows, BorderLayout.CENTER);
        root.add(foot, BorderLayout.SOUTH);
        setContentPane(root);
        pack();
        setSize(Math.max(getWidth(), 620), getHeight());
        setLocationRelativeTo(parent);
    }

    static int pick(Component parent, boolean saving) {
        SaveSlotDialog d = new SaveSlotDialog(parent, saving);
        d.setVisible(true);
        return d.chosen;
    }
}
