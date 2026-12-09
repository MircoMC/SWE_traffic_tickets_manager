package fines.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fines.login.CredentialsStore;
import fines.login.Identity;
import fines.login.LoginGateway;
import fines.login.PasswordHasher;
import fines.login.Role;
import fines.testutil.DbTestSupport;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Integration tests of JdbcCredentialsStore (private and office accounts) on the PostgreSQL test database. */
class JdbcCredentialsStoreTest {

    private JdbcCredentialsStore store;

    @BeforeEach
    void setUp() {
        store = new JdbcCredentialsStore(DbTestSupport.freshDatabase());
    }

    private static boolean matches(CredentialsStore.Entry e, String password) {
        return PasswordHasher.verify(password.toCharArray(), e.getSalt(), e.getHash());
    }

    @Test
    void thePrivateAccountIsACitizenAndTheHashMatchesThePassword() {
        CredentialsStore.Entry e = store.find("RSSMRA80A01H501U").get();
        assertEquals(1, e.getUserId());
        assertEquals(Role.CITIZEN, e.getRole());
        assertTrue(matches(e, "pwdMario1!"));
        assertFalse(matches(e, "wrong"));
    }

    @Test
    void unknownAndNullUsersAreEmpty() {
        assertEquals(Optional.empty(), store.find("NOBODY"));
        assertEquals(Optional.empty(), store.find(null));
    }

    @Test
    void everyPersonHasAPrivateAccount() {
        for (String taxCode : new String[] {"RSSMRA80A01H501U", "GNNVLD90B02F205Z", "MRTGPP65M10H501Q", "NREANN75C41F205T"}) {
            assertTrue(store.find(taxCode).isPresent(), taxCode);
        }
    }

    @Test
    void officeAccountsCarryTheRoleOfTheOffice() {
        assertEquals(Role.POLICE_OFFICER, store.findOffice("GNNVLD90B02F205Z", "POL-4581").get().getRole());
        assertEquals(Role.JUDGE, store.findOffice("MRTGPP65M10H501Q", "JDG-3001").get().getRole());
        assertEquals(Role.ADMINISTRATOR, store.findOffice("NREANN75C41F205T", "ADM-2001").get().getRole());
    }

    @Test
    void anOfficeAccountReturnsTheIdOfThePerson() {
        assertEquals(5, store.findOffice("GNNVLD90B02F205Z", "POL-4581").get().getUserId());
    }

    @Test
    void theOfficePasswordIsDifferentFromThePrivateOne() {
        CredentialsStore.Entry office = store.findOffice("GNNVLD90B02F205Z", "POL-4581").get();
        assertTrue(matches(office, "pwdValerioOffice5!"));
        assertFalse(matches(office, "pwdValerio5!"));
    }

    @Test
    void aWrongOfficeCodeOrAPrivateOnlyPersonIsEmpty() {
        assertEquals(Optional.empty(), store.findOffice("GNNVLD90B02F205Z", "POL-0000"));
        assertEquals(Optional.empty(), store.findOffice("RSSMRA80A01H501U", "POL-4581"));
        assertEquals(Optional.empty(), store.findOffice(null, "POL-4581"));
        assertEquals(Optional.empty(), store.findOffice("GNNVLD90B02F205Z", null));
    }

    @Test
    void theLoginGatewayWorksOnTheDatabase() {
        LoginGateway gateway = new LoginGateway(store);
        Identity citizen = gateway.authenticate("RSSMRA80A01H501U", "pwdMario1!".toCharArray()).get();
        assertEquals(Role.CITIZEN, citizen.getRole());
        Identity judge = gateway.authenticateOffice("MRTGPP65M10H501Q", "JDG-3001",
            "pwdGiuseppeOffice7!".toCharArray()).get();
        assertEquals(Role.JUDGE, judge.getRole());
        assertFalse(gateway.authenticate("RSSMRA80A01H501U", "wrong".toCharArray()).isPresent());
    }
}
