import java.sql.*;
import java.util.*;

/** Opens SQLite connections, creates the schema, runs transactions and wraps PreparedStatement use. */
public class DatabaseConnection {
    private final String url;

    public DatabaseConnection(String file) { this.url = "jdbc:sqlite:" + file; }

    public interface Work<T> { T run(Connection c) throws SQLException; }
    public interface RowMapper<T> { T map(ResultSet rs) throws SQLException; }

    public Connection open() throws SQLException {
        Connection c = DriverManager.getConnection(url);
        try (PreparedStatement fk = c.prepareStatement("PRAGMA foreign_keys = ON");
             PreparedStatement wait = c.prepareStatement("PRAGMA busy_timeout = 5000")) {
            fk.execute();
            wait.execute();
        }
        return c;
    }

    /** Read-only or single-statement work. */
    public <T> T with(Work<T> work) {
        try (Connection c = open()) {
            return work.run(c);
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    /** All statements succeed together or are rolled back together. */
    public <T> T transaction(Work<T> work) {
        try (Connection c = open()) {
            c.setAutoCommit(false);
            try {
                T result = work.run(c);
                c.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    private static RuntimeException translate(SQLException e) {
        String m = String.valueOf(e.getMessage());
        if (m.contains("UNIQUE constraint")) return new ValidationException("Duplicate record: that entry already exists (or the venue/event is already booked).");
        if (m.contains("FOREIGN KEY constraint")) return new ValidationException("This record is linked to other records, or refers to an ID that does not exist.");
        if (m.contains("CHECK constraint")) return new ValidationException("A value is outside the allowed range.");
        return new RuntimeException("Database error: " + m, e);
    }

    private static PreparedStatement prepare(Connection c, String sql, Object... params) throws SQLException {
        PreparedStatement ps = c.prepareStatement(sql);
        for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
        return ps;
    }

    public static <T> List<T> query(Connection c, RowMapper<T> mapper, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = prepare(c, sql, params); ResultSet rs = ps.executeQuery()) {
            List<T> list = new ArrayList<>();
            while (rs.next()) list.add(mapper.map(rs));
            return list;
        }
    }

    public static <T> T one(Connection c, RowMapper<T> mapper, String sql, Object... params) throws SQLException {
        List<T> list = query(c, mapper, sql, params);
        return list.isEmpty() ? null : list.get(0);
    }

    public static long scalar(Connection c, String sql, Object... params) throws SQLException {
        Long v = one(c, rs -> rs.getLong(1), sql, params);
        return v == null ? 0 : v;
    }

    public static int update(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = prepare(c, sql, params)) {
            return ps.executeUpdate();
        }
    }

    /** Runs an INSERT and returns the new row id. */
    public static int insert(Connection c, String sql, Object... params) throws SQLException {
        update(c, sql, params);
        return (int) scalar(c, "SELECT last_insert_rowid()");
    }

    /** Escapes LIKE wildcards so searches treat them as ordinary text. Use with ESCAPE '!'. */
    public static String like(String text) {
        return "%" + text.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    // All money columns are INTEGER paise (1/100 rupee) to avoid floating point errors.
    static final String[] SCHEMA = {
        """
        CREATE TABLE IF NOT EXISTS customers (
            id      INTEGER PRIMARY KEY AUTOINCREMENT,
            name    TEXT NOT NULL,
            phone   TEXT NOT NULL UNIQUE,
            email   TEXT NOT NULL DEFAULT '',
            address TEXT NOT NULL DEFAULT ''
        )""",
        """
        CREATE TABLE IF NOT EXISTS events (
            id         INTEGER PRIMARY KEY AUTOINCREMENT,
            name       TEXT NOT NULL COLLATE NOCASE,
            type       TEXT NOT NULL CHECK (type IN ('WEDDING','BIRTHDAY','CORPORATE','OTHER')),
            event_date TEXT NOT NULL,
            location   TEXT NOT NULL,
            UNIQUE (name, event_date)
        )""",
        """
        CREATE TABLE IF NOT EXISTS venues (
            id       INTEGER PRIMARY KEY AUTOINCREMENT,
            name     TEXT NOT NULL COLLATE NOCASE,
            location TEXT NOT NULL COLLATE NOCASE,
            capacity INTEGER NOT NULL CHECK (capacity > 0),
            charge   INTEGER NOT NULL CHECK (charge >= 0),
            UNIQUE (name, location)
        )""",
        """
        CREATE TABLE IF NOT EXISTS services (
            id       INTEGER PRIMARY KEY AUTOINCREMENT,
            name     TEXT NOT NULL UNIQUE COLLATE NOCASE,
            category TEXT NOT NULL,
            price    INTEGER NOT NULL CHECK (price >= 0)
        )""",
        """
        CREATE TABLE IF NOT EXISTS event_bookings (
            id             INTEGER PRIMARY KEY AUTOINCREMENT,
            booking_code   TEXT NOT NULL UNIQUE,
            customer_id    INTEGER NOT NULL REFERENCES customers(id),
            event_id       INTEGER NOT NULL REFERENCES events(id),
            venue_id       INTEGER NOT NULL REFERENCES venues(id),
            event_date     TEXT NOT NULL,
            guests         INTEGER NOT NULL CHECK (guests > 0),
            venue_charge   INTEGER NOT NULL CHECK (venue_charge >= 0),
            services_total INTEGER NOT NULL CHECK (services_total >= 0),
            discount_pct   REAL NOT NULL DEFAULT 0 CHECK (discount_pct BETWEEN 0 AND 100),
            total          INTEGER NOT NULL CHECK (total >= 0),
            budget         INTEGER NOT NULL CHECK (budget >= 0),
            status         TEXT NOT NULL DEFAULT 'BOOKED' CHECK (status IN ('BOOKED','COMPLETED','CANCELLED'))
        )""",
        // Database-level guarantees: one active booking per venue per date, and per event.
        "CREATE UNIQUE INDEX IF NOT EXISTS ux_venue_date ON event_bookings(venue_id, event_date) WHERE status <> 'CANCELLED'",
        "CREATE UNIQUE INDEX IF NOT EXISTS ux_event_active ON event_bookings(event_id) WHERE status <> 'CANCELLED'",
        """
        CREATE TABLE IF NOT EXISTS booking_services (
            booking_id INTEGER NOT NULL REFERENCES event_bookings(id) ON DELETE CASCADE,
            service_id INTEGER NOT NULL REFERENCES services(id),
            quantity   INTEGER NOT NULL CHECK (quantity > 0),
            unit_price INTEGER NOT NULL CHECK (unit_price >= 0),
            PRIMARY KEY (booking_id, service_id)
        )""",
        """
        CREATE TABLE IF NOT EXISTS payments (
            id         INTEGER PRIMARY KEY AUTOINCREMENT,
            receipt_no TEXT NOT NULL UNIQUE,
            booking_id INTEGER NOT NULL REFERENCES event_bookings(id),
            amount     INTEGER NOT NULL CHECK (amount > 0),
            type       TEXT NOT NULL CHECK (type IN ('ADVANCE','INSTALLMENT','FINAL')),
            method     TEXT NOT NULL,
            paid_on    TEXT NOT NULL
        )"""
    };

    /** Creates event_planner.db and all tables on first run. */
    public void initialize() {
        transaction(c -> {
            for (String sql : SCHEMA) update(c, sql);
            return null;
        });
    }
}
