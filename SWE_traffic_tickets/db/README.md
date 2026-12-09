# Database (PostgreSQL)

## Create the database
```
createdb fines
psql -d fines -f db/schema.sql -f db/data.sql
```
`schema.sql` starts with `DROP TABLE IF EXISTS`: running it again resets the database.

## Run the demo
```
mvn compile exec:java -Dexec.args="jdbc:postgresql://localhost:5432/fines postgres <password>"
```
Without arguments it uses `jdbc:postgresql://localhost:5432/fines`, user `postgres`, password `postgres`.
With `-Dfines.init=true` the demo also loads the two scripts (it erases the tables first).

## Run the integration tests
The tests of the `Jdbc*` classes need a PostgreSQL database dedicated to them. Create it once:
```
createdb fines_test
mvn test
```
Before every test `DbTestSupport` runs `schema.sql` and `data.sql` on it, so each test starts from the same data.
Defaults: `jdbc:postgresql://localhost:5432/fines_test`, user `postgres`, password `postgres`; change them with
`-Dfines.test.db.url=... -Dfines.test.db.user=... -Dfines.test.db.password=...`.
The database name must contain `test` (the scripts erase the tables, so a real database is refused).
If PostgreSQL is not reachable, the integration tests are skipped and the other tests run as usual.

Tables: `users`, `credentials` (private account), `office_accounts` (police officer, administrator, judge),
`speed_cameras` + `speed_camera_configurations` (limit and position history), `plate_ownerships` (plate history),
`fines` (with a snapshot of limit and position), `fine_events` (event log).

Clear-text passwords are NOT stored anywhere in the database: only salt + PBKDF2 hash.
The passwords below are for the demo only.

## Private accounts (username = tax code)

| Username (tax code) | Name | Password |
|---|---|---|
| RSSMRA80A01H501U | Mario Rossi | pwdMario1! |
| LBRGLA85C15F205W | Gianluca Bianchi | pwdGianluca2! |
| MNCFLV92D20H501X | Flavia Mancini | pwdFlavia3! |
| VRDVNT78E10L219Y | Vincenzo Verde | pwdVincenzo4! |
| GNNVLD90B02F205Z | Valerio Gialli | pwdValerio5! |
| SNTLRA88P45F205K | Laura Santoro | pwdLaura6! |
| MRTGPP65M10H501Q | Giuseppe Martini | pwdGiuseppe7! |
| NREANN75C41F205T | Anna Neri | pwdAnna8! |

## Office accounts (tax code + office code + password)

| Tax code | Office code | Role | Password |
|---|---|---|---|
| GNNVLD90B02F205Z | POL-4581 | POLICE_OFFICER | pwdValerioOffice5! |
| SNTLRA88P45F205K | POL-7720 | POLICE_OFFICER | pwdLauraOffice6! |
| MRTGPP65M10H501Q | JDG-3001 | JUDGE | pwdGiuseppeOffice7! |
| NREANN75C41F205T | ADM-2001 | ADMINISTRATOR | pwdAnnaOffice8! |
