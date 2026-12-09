package fines.login;

import java.util.Optional;

/**
 * Read access to the stored credentials. A person has a PRIVATE account (tax code + password, always a citizen)
 * and zero or more OFFICE accounts (tax code + office code + password, with the role of the office).
 * Passwords are never kept in clear text: only salt and hash.
 */
public interface CredentialsStore {

    Optional<Entry> find(String username);

    Optional<Entry> findOffice(String username, String officeCode);

    /** One stored row: who it belongs to (userId is the id of the PERSON) and with which role. */
    final class Entry {
        private final String username;
        private final byte[] salt;
        private final byte[] hash;
        private final int userId;
        private final Role role;

        public Entry(String username, byte[] salt, byte[] hash, int userId, Role role) {
            this.username = username;
            this.salt = salt.clone();
            this.hash = hash.clone();
            this.userId = userId;
            this.role = role;
        }

        public String getUsername() { return username; }
        public byte[] getSalt()     { return salt.clone(); }
        public byte[] getHash()     { return hash.clone(); }
        public int getUserId()      { return userId; }
        public Role getRole()       { return role; }
    }
}
