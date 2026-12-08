package sruu.utils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class Logger {
    private static final DateTimeFormatter FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private Logger() {}

    private static void print(String level, String message) {
        System.out.println("[" + LocalDateTime.now().format(FORMAT) + "] ["
                + level + "] " + message);
    }

    public static void info(String message) { print("INFO", message); }
    public static void warning(String message) { print("WARNING", message); }
    public static void error(String message) { print("ERROR", message); }
}
