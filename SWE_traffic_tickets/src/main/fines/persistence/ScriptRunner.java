package fines.persistence;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Runs an SQL script (schema, seed data) statement by statement through JDBC.
 * It lets the application and the tests create the tables and load the demo data
 * without the psql command line tool.
 */
public final class ScriptRunner {

    private ScriptRunner() {}

    public static void run(ConnectionProvider connections, Path script) {
        try {
            runText(connections, new String(Files.readAllBytes(script), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new DataAccessException("Cannot read the script " + script, e);
        }
    }

    public static void runText(ConnectionProvider connections, String script) {
        Objects.requireNonNull(connections);
        try (Connection c = connections.open(); Statement st = c.createStatement()) {
            for (String sql : split(script)) {
                try {
                    st.execute(sql);
                } catch (SQLException e) {
                    throw new DataAccessException("Script statement failed: " + abbreviate(sql), e);
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Cannot run the script", e);
        }
    }

    /** Splits on ';' outside quotes and drops "--" comments. Empty statements are skipped. */
    public static List<String> split(String script) {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuote = false;
        for (int i = 0; i < script.length(); i++) {
            char ch = script.charAt(i);
            if (inQuote) {
                current.append(ch);
                if (ch == '\'') {
                    if (i + 1 < script.length() && script.charAt(i + 1) == '\'') {   // '' is an escaped quote
                        current.append('\'');
                        i++;
                    } else {
                        inQuote = false;
                    }
                }
            } else if (ch == '\'') {
                inQuote = true;
                current.append(ch);
            } else if (ch == '-' && i + 1 < script.length() && script.charAt(i + 1) == '-') {
                while (i < script.length() && script.charAt(i) != '\n') {
                    i++;
                }
                current.append('\n');
            } else if (ch == ';') {
                addIfNotEmpty(statements, current);
            } else {
                current.append(ch);
            }
        }
        addIfNotEmpty(statements, current);
        return statements;
    }

    private static void addIfNotEmpty(List<String> statements, StringBuilder current) {
        String sql = current.toString().trim();
        current.setLength(0);
        if (!sql.isEmpty()) {
            statements.add(sql);
        }
    }

    private static String abbreviate(String sql) {
        String oneLine = sql.replaceAll("\\s+", " ");
        return oneLine.length() > 120 ? oneLine.substring(0, 120) + "..." : oneLine;
    }
}
