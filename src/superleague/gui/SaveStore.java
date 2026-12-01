package superleague.gui;

import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import superleague.game.Season;

// Save slots in the user's home folder: slot 0 = autosave, 1..3 = manual.
final class SaveStore {
    static final int SLOTS = 3;
    static final Path DIR = Path.of(System.getProperty("user.home"), "SuperLeagueManager", "saves");

    record Save(Season season, Kits.Kit kit, String kitTeam, String log, String lastResult, java.util.Vector<?> history,
                LocalDateTime savedAt)
            implements Serializable {
    }

    private SaveStore() {
    }

    static Path file(int slot) {
        return DIR.resolve(slot == 0 ? "autosave.sav" : "slot" + slot + ".sav");
    }

    static String slotName(int slot) {
        return slot == 0 ? "자동 저장" : "슬롯 " + slot;
    }

    // Write to a temp file first so a crash mid-write never corrupts an existing save.
    static void save(int slot, Save save) throws IOException {
        Files.createDirectories(DIR);
        Path tmp = DIR.resolve(file(slot).getFileName() + ".tmp");
        try (OutputStream out = Files.newOutputStream(tmp); ObjectOutputStream o = new ObjectOutputStream(out)) {
            o.writeObject(save);
        } catch (IOException e) {
            Files.deleteIfExists(tmp);
            throw e;
        }
        Files.move(tmp, file(slot), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    static Save load(int slot) throws IOException {
        try (InputStream in = Files.newInputStream(file(slot)); ObjectInputStream o = new ObjectInputStream(in)) {
            return (Save) o.readObject();
        } catch (ClassNotFoundException | ClassCastException | java.io.InvalidClassException e) {
            throw new IOException("이전 버전의 게임에서 만든 저장 파일이라 불러올 수 없습니다.", e);
        }
    }

    static boolean exists(int slot) {
        return Files.isRegularFile(file(slot));
    }

    static boolean any() {
        for (int i = 0; i <= SLOTS; i++) {
            if (exists(i)) {
                return true;
            }
        }
        return false;
    }

    // One-line summary for the slot list, or null when the slot is empty/unreadable.
    static String describe(int slot) {
        if (!exists(slot)) {
            return null;
        }
        try {
            Save s = load(slot);
            Season season = s.season();
            return String.format("%s · 시즌 %d/%d · %s · %s 저장", season.userTeam().name(), season.seasonNumber(),
                    Season.MAX_SEASONS, Season.formatDate(season.today()),
                    s.savedAt().format(DateTimeFormatter.ofPattern("MM.dd HH:mm")));
        } catch (IOException e) {
            return "읽을 수 없는 저장 파일 (" + e.getMessage() + ")";
        }
    }
}
