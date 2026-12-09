package fines.persistence;

import fines.speedcamera.Configuration;
import fines.speedcamera.Location;
import fines.speedcamera.Period;
import fines.speedcamera.SpeedCameraMap;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * PostgreSQL implementation of SpeedCameraMap: tables "speed_cameras" and "speed_camera_configurations".
 * The history only grows towards the future: a past period is never modified (like ExternalMapper).
 * Wrap it in a CachedSpeedCameraMap to avoid a query for every measurement.
 */
public class JdbcSpeedCameraMap implements SpeedCameraMap {

    private final ConnectionProvider connections;
    private final Clock clock;

    public JdbcSpeedCameraMap(ConnectionProvider connections, Clock clock) {
        this.connections = Objects.requireNonNull(connections);
        this.clock = Objects.requireNonNull(clock);
    }

    /** @return the periods in chronological order (empty if the camera is unknown) */
    @Override
    public List<Period> history(String cameraId) {
        String sql = "SELECT valid_from, speed_limit, address, latitude, longitude "
            + "FROM speed_camera_configurations WHERE camera_id = ? ORDER BY valid_from";
        try (Connection c = connections.open(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, cameraId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Period> periods = new ArrayList<>();
                while (rs.next()) {
                    Location location = new Location(rs.getString("address"),
                        rs.getDouble("latitude"), rs.getDouble("longitude"));
                    periods.add(new Period(rs.getObject("valid_from", OffsetDateTime.class).toInstant(),
                        new Configuration(rs.getInt("speed_limit"), location)));
                }
                return periods;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Cannot read the history of speed camera " + cameraId, e);
        }
    }

    @Override
    public void schedule(String cameraId, Instant from, Configuration configuration) {
        Objects.requireNonNull(cameraId);
        Objects.requireNonNull(from);
        Objects.requireNonNull(configuration);
        if (!from.isAfter(clock.instant())) {
            throw new IllegalArgumentException("Il passato non si modifica: l'inizio deve essere futuro");
        }
        try (Connection c = connections.open()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement camera = c.prepareStatement(
                        "INSERT INTO speed_cameras (id) VALUES (?) ON CONFLICT DO NOTHING")) {
                    camera.setString(1, cameraId);
                    camera.executeUpdate();
                }
                try (PreparedStatement ps = c.prepareStatement("INSERT INTO speed_camera_configurations "
                        + "(camera_id, valid_from, speed_limit, address, latitude, longitude) VALUES (?,?,?,?,?,?)")) {
                    ps.setString(1, cameraId);
                    ps.setObject(2, OffsetDateTime.ofInstant(from, ZoneOffset.UTC));
                    ps.setInt(3, configuration.getLimit());
                    ps.setString(4, configuration.getLocation().getAddress());
                    ps.setDouble(5, configuration.getLocation().getLatitude());
                    ps.setDouble(6, configuration.getLocation().getLongitude());
                    ps.executeUpdate();
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                if ("23505".equals(e.getSQLState())) {   // unique_violation: same camera and same start
                    throw new IllegalStateException("Esiste già una configurazione con questo inizio");
                }
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Cannot schedule a configuration for speed camera " + cameraId, e);
        }
    }
}
