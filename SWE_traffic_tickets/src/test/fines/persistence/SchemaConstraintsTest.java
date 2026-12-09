package fines.persistence;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import fines.testutil.DbTestSupport;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The rules that the schema itself enforces, whatever the application does. */
class SchemaConstraintsTest {

    private ConnectionProvider db;

    @BeforeEach
    void setUp() {
        db = DbTestSupport.freshDatabase();
    }

    private void execute(String sql) throws SQLException {
        try (Connection c = db.open(); Statement st = c.createStatement()) {
            st.execute(sql);
        }
    }

    /** A fine for Mario's plate with the given state, speed/limit, location and ruling columns. */
    private String fine(String state, int speed, int limit, String location, String ruling) {
        return "INSERT INTO fines (id, owner_id, amount_cents, due_date, state, camera_id, plate, detected_speed, "
            + "speed_limit, detected_at, location_address, latitude, longitude, judge_id, ruling_reason, ruling_date) "
            + "VALUES ('" + UUID.randomUUID() + "', 1, 33000, '2026-12-25', '" + state + "', 'AVX-001', 'AB123CD', "
            + speed + ", " + limit + ", '2026-10-26 10:30:00+00:00', " + location + ", " + ruling + ")";
    }

    private static final String NO_LOCATION = "NULL, NULL, NULL";
    private static final String LOCATION = "'Via Roma 1, Roma', 41.9, 12.4";
    private static final String NO_RULING = "NULL, NULL, NULL";

    @Test
    void aValidFineIsAccepted() {
        assertDoesNotThrow(() -> execute(fine("ISSUED", 68, 50, LOCATION, NO_RULING)));
        assertDoesNotThrow(() -> execute(fine("CANCELLED", 68, 50, NO_LOCATION, "7, 'Detection error', '2026-11-02'")));
    }

    @Test
    void theSpeedMustExceedTheLimit() {
        assertThrows(SQLException.class, () -> execute(fine("ISSUED", 50, 50, LOCATION, NO_RULING)));
    }

    @Test
    void theStateMustBeOneOfTheKnownOnes() {
        assertThrows(SQLException.class, () -> execute(fine("LOST", 68, 50, LOCATION, NO_RULING)));
    }

    @Test
    void aCancelledFineNeedsAJudgeAndAJudgeMeansCancelled() {
        assertThrows(SQLException.class, () -> execute(fine("CANCELLED", 68, 50, LOCATION, NO_RULING)));
        assertThrows(SQLException.class,
            () -> execute(fine("ISSUED", 68, 50, LOCATION, "7, 'Detection error', '2026-11-02'")));
    }

    @Test
    void aRulingNeedsAReasonAndADate() {
        assertThrows(SQLException.class, () -> execute(fine("CANCELLED", 68, 50, LOCATION, "7, NULL, NULL")));
    }

    @Test
    void aJudgeCannotCancelHisOwnFines() {
        String own = "INSERT INTO fines (id, owner_id, amount_cents, due_date, state, camera_id, plate, detected_speed, "
            + "speed_limit, detected_at, judge_id, ruling_reason, ruling_date) VALUES ('" + UUID.randomUUID()
            + "', 7, 33000, '2026-12-25', 'CANCELLED', 'AVX-001', 'AB123CD', 68, 50, '2026-10-26 10:30:00+00:00', "
            + "7, 'Detection error', '2026-11-02')";
        assertThrows(SQLException.class, () -> execute(own));
    }

    @Test
    void theLocationIsAllOrNothing() {
        assertThrows(SQLException.class, () -> execute(fine("ISSUED", 68, 50, "'Via Roma 1, Roma', NULL, NULL", NO_RULING)));
        assertThrows(SQLException.class, () -> execute(fine("ISSUED", 68, 50, "NULL, 41.9, 12.4", NO_RULING)));
    }

    @Test
    void coordinatesMustBeValid() {
        assertThrows(SQLException.class, () -> execute(fine("ISSUED", 68, 50, "'Nowhere', 91, 12.4", NO_RULING)));
        assertThrows(SQLException.class, () -> execute(fine("ISSUED", 68, 50, "'Nowhere', 41.9, 181", NO_RULING)));
    }

    @Test
    void foreignKeysAreEnforced() {
        String unknownCamera = fine("ISSUED", 68, 50, LOCATION, NO_RULING).replace("'AVX-001'", "'AVX-099'");
        String unknownOwner = fine("ISSUED", 68, 50, LOCATION, NO_RULING).replace(", 1, 33000", ", 999, 33000");
        assertThrows(SQLException.class, () -> execute(unknownCamera));
        assertThrows(SQLException.class, () -> execute(unknownOwner));
    }

    @Test
    void aPlateMustBeNormalized() {
        assertThrows(SQLException.class,
            () -> execute("INSERT INTO plate_ownerships (plate, owner_id, since) VALUES ('ab123cd', 1, '2030-01-01 00:00:00+00:00')"));
    }

    @Test
    void anOfficeCodeBelongsToOneAccountOnly() {
        assertThrows(SQLException.class, () -> execute(
            "INSERT INTO office_accounts (user_id, office_code, role, password_salt, password_hash) "
            + "VALUES (1, 'POL-4581', 'POLICE_OFFICER', decode('00','hex'), decode('00','hex'))"));
    }

    @Test
    void anOfficeAccountNeedsAPrivateAccountFirst() {
        assertThrows(SQLException.class, () -> execute(
            "INSERT INTO office_accounts (user_id, office_code, role, password_salt, password_hash) "
            + "VALUES (999, 'POL-9999', 'POLICE_OFFICER', decode('00','hex'), decode('00','hex'))"));
    }

    @Test
    void theEventsOfAFineMustBeKnownAndReferenceAnExistingFine() {
        assertThrows(SQLException.class, () -> execute("INSERT INTO fine_events (fine_id, event, occurred_at, author_id) "
            + "VALUES ('550e8400-e29b-41d4-a716-446655440000', 'LOST', '2026-11-02 10:00:00+00:00', NULL)"));
        assertThrows(SQLException.class, () -> execute("INSERT INTO fine_events (fine_id, event, occurred_at, author_id) "
            + "VALUES ('" + UUID.randomUUID() + "', 'PAID', '2026-11-02 10:00:00+00:00', NULL)"));
    }
}
