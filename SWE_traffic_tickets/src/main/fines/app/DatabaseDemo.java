package fines.app;

import fines.domain.Cancellation;
import fines.domain.Fine;
import fines.domain.FineService;
import fines.history.CitizenSession;
import fines.history.FullFineHistory;
import fines.history.LoginProxy;
import fines.history.OfficeSession;
import fines.login.LoginGateway;
import fines.notifications.UserNotifier;
import fines.payments.PaymentService;
import fines.persistence.ConnectionProvider;
import fines.persistence.JdbcCredentialsStore;
import fines.persistence.JdbcFineDAO;
import fines.persistence.JdbcFineEventLog;
import fines.persistence.JdbcPlateRegistry;
import fines.persistence.JdbcSpeedCameraMap;
import fines.persistence.ScriptRunner;
import fines.speedcamera.CachedSpeedCameraMap;
import fines.speedcamera.Measurement;
import fines.speedcamera.Period;
import fines.speedcamera.SpeedCameraServices;
import fines.speedcamera.SpeedCheck;
import java.nio.file.Paths;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
/**
 * Demo on a PostgreSQL database through JDBC.
 * Usage: DatabaseDemo [jdbcUrl user password]
 *  - default: jdbc:postgresql://localhost:5432/fines postgres postgres
 *  - create the database first: createdb fines, then psql -d fines -f db/schema.sql -f db/data.sql
 *    (or add -Dfines.init=true to load the two scripts from here; it ERASES the tables first)
 * It can be run many times: every run creates new fines, the seed data is only read.
 */
public class DatabaseDemo {

    public static void main(String[] args) throws Exception {
        String url = args.length > 0 ? args[0] : "jdbc:postgresql://localhost:5432/fines";
        String user = args.length > 1 ? args[1] : "postgres";
        String password = args.length > 2 ? args[2] : "postgres";

        ConnectionProvider db = ConnectionProvider.of(url, user, password);
        if (Boolean.getBoolean("fines.init")) {
            ScriptRunner.run(db, Paths.get("db", "schema.sql"));
            ScriptRunner.run(db, Paths.get("db", "data.sql"));
        }
        Clock clock = Clock.systemUTC();
        JdbcFineDAO dao = new JdbcFineDAO(db);

        FineService services = new FineService(dao, new JdbcPlateRegistry(db, clock), new PaymentService(), clock);
        services.addObserver(new JdbcFineEventLog(db, clock));
        services.addObserver(new UserNotifier());

        CachedSpeedCameraMap map = new CachedSpeedCameraMap(new JdbcSpeedCameraMap(db, clock), clock);
        SpeedCheck check = new SpeedCheck(map, services::createFine);
        LoginProxy login = new LoginProxy(new LoginGateway(new JdbcCredentialsStore(db)),
                                          new FullFineHistory(dao), services, new SpeedCameraServices(map, clock));

        CitizenSession mario = login.openSession("RSSMRA80A01H501U", "pwdMario1!".toCharArray());
        print("Fines of Mario (from the database)", mario.getMyFines());

        // limit and position come from the configuration history in the database; the owner from the plate history
        UUID newFine = check.evaluate(new Measurement("AVX-001", "AB123CD", 92, clock.instant()))
            .orElseThrow(IllegalStateException::new);
        System.out.println("\nNew fine " + newFine + " for plate AB123CD, Mario pays it:");
        mario.pay(newFine);

        UUID other = check.evaluate(new Measurement("AVX-003", "EF456GH", 130, clock.instant()))
            .orElseThrow(IllegalStateException::new);
        OfficeSession judge = login.openOfficeSession("MRTGPP65M10H501Q", "JDG-3001", "pwdGiuseppeOffice7!".toCharArray());
        Cancellation cancellation = judge.getCancellation().orElseThrow(IllegalStateException::new);
        cancellation.cancel(other, "Detection error");
        System.out.println("Fine " + other + " cancelled by the judge");

        OfficeSession admin = login.openOfficeSession("NREANN75C41F205T", "ADM-2001", "pwdAnnaOffice8!".toCharArray());
        System.out.println("\nConfiguration history of AVX-001:");
        for (Period p : admin.getSpeedCameraManagement().orElseThrow(IllegalStateException::new).history("AVX-001")) {
            System.out.println("  from " + p.getFrom() + ": limit " + p.getConfiguration().getLimit()
                + " km/h, " + p.getConfiguration().getLocation().getAddress());
        }

        services.awaitNotifications();   // notifications are asynchronous: wait before exiting
        login.awaitAlerts();
        print("\nFines of Mario now", mario.getMyFines());
    }

    private static void print(String title, List<Fine> fines) {
        System.out.println(title + ":");
        for (Fine f : fines) {
            System.out.println("  fine " + f.getId() + " plate " + f.getPlate()
                + " " + f.getState().getState() + " " + f.getAmountCents() / 100 + " EUR");
        }
    }
}
