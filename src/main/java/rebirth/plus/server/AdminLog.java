package rebirth.plus.server;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Journal des actions admin et des signalements : logs/rebirth_admin.log (+ les 100 dernieres lignes en memoire). */
public final class AdminLog {
    private static final Deque<String> LAST = new ArrayDeque<>();
    private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private AdminLog() {}

    public static synchronized void log(String line) {
        String l = "[" + LocalDateTime.now().format(F) + "] " + line;
        LAST.addFirst(l);
        while (LAST.size() > 100) LAST.removeLast();
        try {
            Path p = Paths.get("logs", "rebirth_admin.log");
            Files.createDirectories(p.getParent());
            Files.writeString(p, l + System.lineSeparator(), StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {}
    }

    public static synchronized List<String> last() { return new ArrayList<>(LAST); }
}
