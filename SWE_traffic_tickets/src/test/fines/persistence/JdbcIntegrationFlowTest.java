package fines.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fines.domain.Fine;
import fines.domain.FineService;
import fines.payments.PaymentService;
import fines.speedcamera.CachedSpeedCameraMap;
import fines.speedcamera.Measurement;
import fines.speedcamera.SpeedCheck;
import fines.testutil.DbTestSupport;
import fines.users.Judge;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The whole system on the PostgreSQL test database: measurement, fine, payment, cancellation, restart. */
class JdbcIntegrationFlowTest {

    private static final Instant NOW = Instant.parse("2026-11-01T12:00:00Z");

    private ConnectionProvider db;
    private Clock clock;
    private JdbcFineDAO dao;
    private FineService service;
    private SpeedCheck check;

    @BeforeEach
    void setUp() {
        db = DbTestSupport.freshDatabase();
        clock = Clock.fixed(NOW, ZoneOffset.UTC);
        dao = new JdbcFineDAO(db);
        service = new FineService(dao, new JdbcPlateRegistry(db, clock), new PaymentService(), clock);
        service.addObserver(new JdbcFineEventLog(db, clock));
        check = new SpeedCheck(new CachedSpeedCameraMap(new JdbcSpeedCameraMap(db, clock), clock),
            service::createFine);
    }

    private UUID fineFor(String plate, int speed, String camera) {
        return check.evaluate(new Measurement(camera, plate, speed, NOW)).get();
    }

    private List<String> events(UUID fineId) throws SQLException {
        List<String> result = new ArrayList<>();
        try (Connection c = db.open();
             PreparedStatement ps = c.prepareStatement("SELECT event FROM fine_events WHERE fine_id = ? ORDER BY id")) {
            ps.setObject(1, fineId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(rs.getString(1));
                }
            }
        }
        return result;
    }

    @Test
    void aMeasurementBecomesAFineWithTheOwnerAndThePositionInForce() {
        UUID id = fineFor("AB123CD", 92, "AVX-001");
        Fine fine = service.getCopy(id);
        assertEquals(1, fine.getOwnerId());                                   // owner of the plate at that instant
        assertEquals(15_000L + 42 * 1_000L, fine.getAmountCents());           // limit 50 in force at NOW
        assertEquals(LocalDate.of(2026, 12, 31), fine.getDueDate());
        assertEquals("Via Roma 1, Roma", fine.getDetection().getLocation().get().getAddress());
        assertEquals(1, dao.findByOwner(1).stream().filter(f -> f.getId().equals(id)).count());
    }

    @Test
    void paymentAndTheEventLogAreStoredInTheDatabase() throws SQLException {
        UUID id = fineFor("AB123CD", 92, "AVX-001");
        assertTrue(service.pay(id));
        service.awaitNotifications();
        assertEquals("PAID", dao.findById(id).get().getState().getState());
        assertEquals(List.of("ISSUED", "PAID"), events(id));
    }

    @Test
    void aFineIsStillThereAfterARestart() {
        UUID id = fineFor("AB123CD", 92, "AVX-001");
        FineService restarted = new FineService(new JdbcFineDAO(db), new JdbcPlateRegistry(db, clock),
            new PaymentService(), clock);
        assertEquals("ISSUED", restarted.getState(id).getState());
        assertTrue(restarted.pay(id));
        assertEquals("PAID", new JdbcFineDAO(db).findById(id).get().getState().getState());
    }

    @Test
    void aJudgeCancelsAndTheRulingIsStored() throws SQLException {
        UUID id = fineFor("EF456GH", 130, "AVX-003");
        service.cancellationFor(new Judge(7, "judge")).cancel(id, "Detection error");
        service.awaitNotifications();
        Fine stored = dao.findById(id).get();
        assertEquals("CANCELLED", stored.getState().getState());
        assertEquals(7, stored.getRuling().get().getJudgeId());
        assertEquals(List.of("ISSUED", "CANCELLED"), events(id));
    }

    @Test
    void aPaidFineCannotBeCancelledAndTheDatabaseKeepsPaid() {
        UUID id = fineFor("EF456GH", 130, "AVX-003");
        service.pay(id);
        try {
            service.cancellationFor(new Judge(7, "judge")).cancel(id, "Appeal");
        } catch (IllegalStateException expected) {
            // a paid fine cannot be cancelled
        }
        assertEquals("PAID", dao.findById(id).get().getState().getState());
    }
}
