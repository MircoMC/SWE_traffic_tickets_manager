package fines.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fines.testutil.DbTestSupport;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Optional;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Integration tests of JdbcPlateRegistry (ownership history of the plates) on the PostgreSQL test database. */
class JdbcPlateRegistryTest {

    private static final Instant NOW = Instant.parse("2026-11-01T12:00:00Z");

    private JdbcPlateRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new JdbcPlateRegistry(DbTestSupport.freshDatabase(), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void theOwnerDependsOnTheInstant() {
        assertEquals(Optional.empty(), registry.ownerAt("AB123CD", Instant.parse("2023-12-31T23:59:59Z")));
        assertEquals(Optional.of(1), registry.ownerAt("AB123CD", Instant.parse("2024-01-01T00:00:00Z")));
        assertEquals(Optional.of(1), registry.ownerAt("AB123CD", NOW));
    }

    @Test
    void anOwnershipTransferKeepsTheHistory() {
        assertEquals(Optional.of(1), registry.ownerAt("XY999ZZ", Instant.parse("2026-09-14T23:59:59Z")));
        assertEquals(Optional.of(3), registry.ownerAt("XY999ZZ", Instant.parse("2026-09-15T00:00:00Z")));
    }

    @Test
    void spellingVariantsAreTheSamePlate() {
        assertEquals(Optional.of(1), registry.ownerAt(" ab123cd ", NOW));
        assertEquals(Optional.of(1), registry.currentOwner("ab123cd"));
    }

    @Test
    void unknownPlateHasNoOwner() {
        assertEquals(Optional.empty(), registry.currentOwner("ZZ000ZZ"));
    }

    @Test
    void thePlatesOfAnOwnerAreTheCurrentOnes() {
        assertEquals(new TreeSet<>(Arrays.asList("AB123CD")), registry.platesOf(1));       // XY999ZZ was sold
        assertEquals(new TreeSet<>(Arrays.asList("GH789IJ", "XY999ZZ")), registry.platesOf(3));
        assertTrue(registry.platesOf(999).isEmpty());
    }

    @Test
    void assigningAPlateInThePastInsertsHistory() {
        registry.assign("NEW111AA", 2, Instant.parse("2025-01-01T00:00:00Z"));
        assertEquals(Optional.of(2), registry.ownerAt("NEW111AA", Instant.parse("2025-06-01T00:00:00Z")));
        assertEquals(Optional.empty(), registry.ownerAt("NEW111AA", Instant.parse("2024-12-31T00:00:00Z")));
    }

    @Test
    void assigningTheSameInstantTwiceReplacesTheOwner() {
        Instant since = Instant.parse("2025-01-01T00:00:00Z");
        registry.assign("NEW222BB", 2, since);
        registry.assign("NEW222BB", 3, since);
        assertEquals(Optional.of(3), registry.ownerAt("NEW222BB", NOW));
    }

    @Test
    void assignWithoutInstantStartsNow() {
        registry.assign("AB123CD", 2);   // sale: from NOW (the fixed clock) the owner is user 2
        assertEquals(Optional.of(2), registry.ownerAt("AB123CD", NOW));
        assertEquals(Optional.of(1), registry.ownerAt("AB123CD", NOW.minusSeconds(1)));
    }

    @Test
    void anUnknownOwnerIsRejectedByTheDatabase() {
        assertThrows(DataAccessException.class, () -> registry.assign("NEW333CC", 999, NOW));
    }
}
