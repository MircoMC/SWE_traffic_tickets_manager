package fines.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fines.speedcamera.Configuration;
import fines.speedcamera.Location;
import fines.speedcamera.Period;
import fines.testutil.DbTestSupport;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Integration tests of JdbcSpeedCameraMap (history of the configurations) on the PostgreSQL test database. */
class JdbcSpeedCameraMapTest {

    private static final Instant NOW = Instant.parse("2026-11-01T12:00:00Z");
    private static final Location MILAN = new Location("Corso Buenos Aires 10, Milano", 45.464204, 9.19);

    private JdbcSpeedCameraMap map;

    @BeforeEach
    void setUp() {
        map = new JdbcSpeedCameraMap(DbTestSupport.freshDatabase(), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void theHistoryIsInChronologicalOrder() {
        List<Period> history = map.history("AVX-001");
        assertEquals(2, history.size());
        assertEquals(Instant.parse("2020-01-01T00:00:00Z"), history.get(0).getFrom());
        assertEquals(50, history.get(0).getConfiguration().getLimit());
        assertEquals(70, history.get(1).getConfiguration().getLimit());   // scheduled for 2026-12-01
        assertEquals("Via Roma 1, Roma", history.get(0).getConfiguration().getLocation().getAddress());
    }

    @Test
    void theConfigurationInForceDependsOnTheInstant() {
        List<Period> history = map.history("AVX-001");
        assertEquals(50, Period.configurationAt(history, NOW).get().getLimit());
        assertEquals(70, Period.configurationAt(history, Instant.parse("2026-12-01T00:00:00Z")).get().getLimit());
        assertEquals(50, Period.configurationAt(history, Instant.parse("2026-11-30T23:59:59Z")).get().getLimit());
    }

    @Test
    void anUnknownCameraHasAnEmptyHistory() {
        assertTrue(map.history("AVX-099").isEmpty());
    }

    @Test
    void aFutureChangeIsAppended() {
        map.schedule("AVX-002", Instant.parse("2027-01-01T00:00:00Z"), new Configuration(60, MILAN));
        List<Period> history = map.history("AVX-002");
        assertEquals(2, history.size());
        assertEquals(70, history.get(0).getConfiguration().getLimit());
        assertEquals(60, history.get(1).getConfiguration().getLimit());
    }

    @Test
    void thePastAndThePresentCannotBeChanged() {
        assertThrows(IllegalArgumentException.class,
            () -> map.schedule("AVX-002", NOW.minusSeconds(1), new Configuration(60, MILAN)));
        assertThrows(IllegalArgumentException.class,
            () -> map.schedule("AVX-002", NOW, new Configuration(60, MILAN)));
        assertEquals(1, map.history("AVX-002").size());
    }

    @Test
    void theSameStartTwiceIsRejectedAndNothingIsChanged() {
        Instant from = Instant.parse("2027-01-01T00:00:00Z");
        map.schedule("AVX-002", from, new Configuration(60, MILAN));
        assertThrows(IllegalStateException.class, () -> map.schedule("AVX-002", from, new Configuration(40, MILAN)));
        assertEquals(60, map.history("AVX-002").get(1).getConfiguration().getLimit());
    }

    @Test
    void aNewCameraIsCreatedWithItsFirstConfiguration() {
        map.schedule("AVX-099", Instant.parse("2027-01-01T00:00:00Z"), new Configuration(80, MILAN));
        assertEquals(1, map.history("AVX-099").size());
    }
}
