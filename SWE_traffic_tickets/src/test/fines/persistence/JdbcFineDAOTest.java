package fines.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fines.domain.Detection;
import fines.domain.Fine;
import fines.speedcamera.Location;
import fines.testutil.DbTestSupport;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Integration tests of JdbcFineDAO on the PostgreSQL test database with the real schema and demo data. */
class JdbcFineDAOTest {

    private static final Location LOCATION = new Location("Via Roma 1, Roma", 41.902783, 12.496366);
    private static final Instant WHEN = Instant.parse("2026-10-26T10:30:00Z");

    private JdbcFineDAO dao;

    @BeforeEach
    void setUp() {
        dao = new JdbcFineDAO(DbTestSupport.freshDatabase());
    }

    private static Fine issued(UUID id, int owner, Instant detectedAt, Location location) {
        Detection d = new Detection("AVX-001", "AB123CD", 68, 50, detectedAt, location);
        return Fine.restore(id, 33_000, owner, LocalDate.of(2026, 12, 25), d, "ISSUED", null, null, null);
    }

    @Test
    void aFineSurvivesASaveAndALoad() {
        UUID id = UUID.randomUUID();
        dao.save(issued(id, 1, WHEN, LOCATION));

        Fine loaded = dao.findById(id).get();
        assertEquals(id, loaded.getId());
        assertEquals(33_000L, loaded.getAmountCents());
        assertEquals(1, loaded.getOwnerId());
        assertEquals(LocalDate.of(2026, 12, 25), loaded.getDueDate());
        assertEquals("ISSUED", loaded.getState().getState());
        assertEquals(new Detection("AVX-001", "AB123CD", 68, 50, WHEN, LOCATION), loaded.getDetection());
        assertFalse(loaded.getRuling().isPresent());
    }

    @Test
    void theLocationIsOptional() {
        UUID id = UUID.randomUUID();
        dao.save(issued(id, 1, WHEN, null));
        assertFalse(dao.findById(id).get().getDetection().getLocation().isPresent());
    }

    @Test
    void aMissingFineIsEmpty() {
        assertEquals(Optional.empty(), dao.findById(UUID.randomUUID()));
    }

    @Test
    void everyReadReturnsANewObject() {
        UUID id = UUID.randomUUID();
        dao.save(issued(id, 1, WHEN, LOCATION));
        assertTrue(dao.findById(id).get() != dao.findById(id).get());
    }

    @Test
    void theFinesOfAnOwnerAreOrderedByDetectionTime() {
        UUID early = UUID.randomUUID();
        UUID late = UUID.randomUUID();
        dao.save(issued(late, 1, Instant.parse("2027-01-01T00:00:00Z"), LOCATION));
        dao.save(issued(early, 1, Instant.parse("2026-01-01T00:00:00Z"), LOCATION));

        List<Fine> fines = dao.findByOwner(1);   // Mario also has one fine in the demo data (2026-10-26)
        assertEquals(3, fines.size());
        assertEquals(early, fines.get(0).getId());
        assertEquals(late, fines.get(2).getId());
    }

    @Test
    void anOwnerSeesOnlyHisFines() {
        assertTrue(dao.findByOwner(1).stream().allMatch(f -> f.getOwnerId() == 1));
        assertTrue(dao.findByOwner(999).isEmpty());
    }

    @Test
    void updateChangesTheStateAndStoresTheRuling() {
        UUID id = UUID.randomUUID();
        dao.save(issued(id, 4, WHEN, LOCATION));

        Detection d = new Detection("AVX-001", "AB123CD", 68, 50, WHEN, LOCATION);
        dao.update(Fine.restore(id, 33_000, 4, LocalDate.of(2026, 12, 25), d, "CANCELLED", 7,
            "Detection error", LocalDate.of(2026, 11, 2)));

        Fine loaded = dao.findById(id).get();
        assertEquals("CANCELLED", loaded.getState().getState());
        assertEquals(7, loaded.getRuling().get().getJudgeId());
        assertEquals("Detection error", loaded.getRuling().get().getReason());
        assertEquals(LocalDate.of(2026, 11, 2), loaded.getRuling().get().getDate());
    }

    @Test
    void updatingAMissingFineFails() {
        assertThrows(IllegalStateException.class, () -> dao.update(issued(UUID.randomUUID(), 1, WHEN, LOCATION)));
    }

    @Test
    void savingTheSameIdTwiceFails() {
        UUID id = UUID.randomUUID();
        dao.save(issued(id, 1, WHEN, LOCATION));
        assertThrows(DataAccessException.class, () -> dao.save(issued(id, 1, WHEN, LOCATION)));
    }

    @Test
    void theDemoDataIsReadable() {
        Fine cancelled = dao.findById(UUID.fromString("550e8400-e29b-41d4-a716-446655440005")).get();
        assertEquals("CANCELLED", cancelled.getState().getState());
        assertEquals(7, cancelled.getRuling().get().getJudgeId());
        assertEquals("Via dei Fori Imperiali, Roma", cancelled.getDetection().getLocation().get().getAddress());
    }
}
