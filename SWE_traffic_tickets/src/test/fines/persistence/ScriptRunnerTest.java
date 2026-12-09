package fines.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Pure tests (no database): how a script is split into statements. */
class ScriptRunnerTest {

    @Test
    void statementsAreSplitOnSemicolons() {
        List<String> sql = ScriptRunner.split("CREATE TABLE a (x INTEGER);\nINSERT INTO a VALUES (1);\n");
        assertEquals(2, sql.size());
        assertEquals("CREATE TABLE a (x INTEGER)", sql.get(0));
    }

    @Test
    void commentsAreDropped() {
        List<String> sql = ScriptRunner.split("-- header; with a semicolon\nSELECT 1; -- trailing; comment\nSELECT 2;");
        assertEquals(List.of("SELECT 1", "SELECT 2"), sql);
    }

    @Test
    void semicolonsAndDashesInsideStringsAreKept() {
        List<String> sql = ScriptRunner.split("INSERT INTO t VALUES ('a;b -- c', 'it''s');");
        assertEquals(1, sql.size());
        assertEquals("INSERT INTO t VALUES ('a;b -- c', 'it''s')", sql.get(0));
    }

    @Test
    void lastStatementWithoutSemicolonIsKept() {
        assertEquals(List.of("SELECT 1"), ScriptRunner.split("SELECT 1"));
    }

    @Test
    void emptyScriptHasNoStatements() {
        assertTrue(ScriptRunner.split("  \n-- only a comment\n;;").isEmpty());
    }
}
