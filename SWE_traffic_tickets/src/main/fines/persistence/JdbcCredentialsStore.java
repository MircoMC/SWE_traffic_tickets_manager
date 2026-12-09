package fines.persistence;

import fines.login.CredentialsStore;
import fines.login.Role;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;

/**
 * PostgreSQL implementation of CredentialsStore.
 * Private account: tables "credentials" + "users" (username = tax code), always the CITIZEN role.
 * Office account: table "office_accounts" (tax code + office code), with the role of the office.
 * The userId is always the id of the PERSON (users.id), also for office accounts.
 */
public class JdbcCredentialsStore implements CredentialsStore {

    private final ConnectionProvider connections;

    public JdbcCredentialsStore(ConnectionProvider connections) {
        this.connections = Objects.requireNonNull(connections);
    }

    @Override
    public Optional<Entry> find(String username) {
        if (username == null) {
            return Optional.empty();
        }
        String sql = "SELECT u.id, u.tax_code, c.password_salt, c.password_hash "
            + "FROM users u JOIN credentials c ON c.user_id = u.id WHERE u.tax_code = ?";
        try (Connection c = connections.open(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(new Entry(rs.getString("tax_code"), rs.getBytes("password_salt"),
                    rs.getBytes("password_hash"), rs.getInt("id"), Role.CITIZEN)) : Optional.<Entry>empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Cannot read the credentials", e);
        }
    }

    @Override
    public Optional<Entry> findOffice(String username, String officeCode) {
        if (username == null || officeCode == null) {
            return Optional.empty();
        }
        String sql = "SELECT u.id, u.tax_code, o.role, o.password_salt, o.password_hash "
            + "FROM office_accounts o JOIN users u ON u.id = o.user_id WHERE u.tax_code = ? AND o.office_code = ?";
        try (Connection c = connections.open(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, officeCode);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(new Entry(rs.getString("tax_code"), rs.getBytes("password_salt"),
                    rs.getBytes("password_hash"), rs.getInt("id"), Role.valueOf(rs.getString("role"))))
                    : Optional.<Entry>empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Cannot read the office credentials", e);
        }
    }
}
