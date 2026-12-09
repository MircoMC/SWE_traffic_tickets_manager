package fines.testutil;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import fines.persistence.ConnectionProvider;
import fines.persistence.ScriptRunner;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Gives the integration tests a clean PostgreSQL database: before every test it runs db/schema.sql
 * (which drops and recreates all the tables) and db/data.sql (the demo data).
 *
 * The database is DEDICATED to the tests (default: jdbc:postgresql://localhost:5432/fines_test, user postgres,
 * password postgres): create it once with {@code createdb fines_test}. Change it with
 * -Dfines.test.db.url, -Dfines.test.db.user and -Dfines.test.db.password.
 * The URL must contain "test": the scripts erase the tables, so a real database is refused.
 * If the database is not reachable the integration tests are skipped, they do not fail.
 */
public final class DbTestSupport {

    private static final String URL = System.getProperty("fines.test.db.url", "jdbc:postgresql://localhost:5432/fines_test");
    private static final String USER = System.getProperty("fines.test.db.user", "postgres");
    private static final String PASSWORD = System.getProperty("fines.test.db.password", "postgres");

    private static Boolean reachable;

    private DbTestSupport() {}

    /** A clean database, filled with the schema and the demo data (the test is skipped if it is not reachable). */
    public static ConnectionProvider freshDatabase() {
        if (!URL.toLowerCase().contains("test")) {
            throw new IllegalStateException("Refusing to erase " + URL + ": the test database name must contain 'test'");
        }
        ConnectionProvider db = ConnectionProvider.of(URL, USER, PASSWORD);
        assumeTrue(isReachable(db), "PostgreSQL test database not reachable at " + URL
            + " (create it with: createdb fines_test)");
        ScriptRunner.run(db, script("schema.sql"));
        ScriptRunner.run(db, script("data.sql"));
        return db;
    }

    private static synchronized boolean isReachable(ConnectionProvider db) {
        if (reachable == null) {
            try (Connection c = db.open()) {
                reachable = true;
            } catch (SQLException e) {
                reachable = false;
            }
        }
        return reachable;
    }

    /** Finds db/<name> starting from the working directory and going up (Maven, IntelliJ and command line). */
    public static Path script(String name) {
        Path dir = Paths.get("").toAbsolutePath();
        for (int i = 0; i < 5 && dir != null; i++, dir = dir.getParent()) {
            Path candidate = dir.resolve("db").resolve(name);
            if (Files.exists(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("db/" + name + " not found: run the tests from the project folder");
    }
}
