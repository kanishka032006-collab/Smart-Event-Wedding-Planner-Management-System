import java.sql.*;
import java.util.List;

public class BookingDAO {
    private static final String SELECT =
            "SELECT b.*, cu.name AS customer_name, e.name AS event_name, e.type AS event_type, v.name AS venue_name, "
          + "(SELECT COALESCE(SUM(amount),0) FROM payments p WHERE p.booking_id=b.id) AS paid "
          + "FROM event_bookings b JOIN customers cu ON cu.id=b.customer_id "
          + "JOIN events e ON e.id=b.event_id JOIN venues v ON v.id=b.venue_id ";

    private static Booking map(ResultSet r) throws SQLException {
        return new Booking(r.getInt("id"), r.getString("booking_code"), r.getInt("customer_id"), r.getString("customer_name"),
                r.getInt("event_id"), r.getString("event_name"), r.getString("event_type"), r.getInt("venue_id"),
                r.getString("venue_name"), r.getString("event_date"), r.getInt("guests"), r.getLong("venue_charge"),
                r.getLong("services_total"), r.getDouble("discount_pct"), r.getLong("total"), r.getLong("budget"),
                r.getString("status"), r.getLong("paid"));
    }

    /** Inserts the booking row and assigns its unique code, e.g. BK-20270115-0001. Call inside a transaction. */
    public int insert(Connection c, int customerId, int eventId, int venueId, String date, int guests,
                      long venueCharge, long servicesTotal, double pct, long total, long budget) throws SQLException {
        int id = DatabaseConnection.insert(c,
                "INSERT INTO event_bookings(booking_code,customer_id,event_id,venue_id,event_date,guests,venue_charge,"
              + "services_total,discount_pct,total,budget) VALUES(?,?,?,?,?,?,?,?,?,?,?)",
                "PENDING", customerId, eventId, venueId, date, guests, venueCharge, servicesTotal, pct, total, budget);
        String code = String.format("BK-%s-%04d", date.replace("-", ""), id);
        DatabaseConnection.update(c, "UPDATE event_bookings SET booking_code=? WHERE id=?", code, id);
        return id;
    }
    public void addItem(Connection c, int bookingId, Booking.Item i) throws SQLException {
        DatabaseConnection.update(c, "INSERT INTO booking_services(booking_id,service_id,quantity,unit_price) VALUES(?,?,?,?)",
                bookingId, i.serviceId(), i.quantity(), i.unitPrice());
    }
    public List<Booking.Item> items(Connection c, int bookingId) throws SQLException {
        return DatabaseConnection.query(c,
                r -> new Booking.Item(r.getInt(1), r.getString(2), r.getInt(3), r.getLong(4)),
                "SELECT s.id, s.name, bs.quantity, bs.unit_price FROM booking_services bs "
              + "JOIN services s ON s.id=bs.service_id WHERE bs.booking_id=? ORDER BY s.id", bookingId);
    }
    public Booking findById(Connection c, int id) throws SQLException {
        return DatabaseConnection.one(c, BookingDAO::map, SELECT + "WHERE b.id=?", id);
    }
    public Booking findByCode(Connection c, String code) throws SQLException {
        return DatabaseConnection.one(c, BookingDAO::map, SELECT + "WHERE b.booking_code=? COLLATE NOCASE", code);
    }
    public Booking findActiveByEvent(Connection c, int eventId) throws SQLException {
        return DatabaseConnection.one(c, BookingDAO::map, SELECT + "WHERE b.event_id=? AND b.status<>'CANCELLED'", eventId);
    }
    public List<Booking> findAll(Connection c) throws SQLException {
        return DatabaseConnection.query(c, BookingDAO::map, SELECT + "ORDER BY b.event_date, b.id");
    }
    public List<Booking> findByCustomer(Connection c, int customerId) throws SQLException {
        return DatabaseConnection.query(c, BookingDAO::map, SELECT + "WHERE b.customer_id=? ORDER BY b.event_date", customerId);
    }
    public List<Booking> findByVenue(Connection c, int venueId) throws SQLException {
        return DatabaseConnection.query(c, BookingDAO::map, SELECT + "WHERE b.venue_id=? ORDER BY b.event_date", venueId);
    }
    public List<Booking> findUpcoming(Connection c, String today) throws SQLException {
        return DatabaseConnection.query(c, BookingDAO::map, SELECT + "WHERE b.status='BOOKED' AND b.event_date>=? ORDER BY b.event_date", today);
    }
    public List<Booking> findCompleted(Connection c, String today) throws SQLException {
        return DatabaseConnection.query(c, BookingDAO::map,
                SELECT + "WHERE b.status='COMPLETED' OR (b.status='BOOKED' AND b.event_date<?) ORDER BY b.event_date", today);
    }
    public void updateAmounts(Connection c, int id, double pct, long total, long budget) throws SQLException {
        DatabaseConnection.update(c, "UPDATE event_bookings SET discount_pct=?, total=?, budget=? WHERE id=?", pct, total, budget, id);
    }
    public void updateDate(Connection c, int id, String date) throws SQLException {
        DatabaseConnection.update(c, "UPDATE event_bookings SET event_date=? WHERE id=?", date, id);
    }
    public void updateStatus(Connection c, int id, String status) throws SQLException {
        DatabaseConnection.update(c, "UPDATE event_bookings SET status=? WHERE id=?", status, id);
    }
    public long count(Connection c, String column, int id) throws SQLException {
        String sql = switch (column) {
            case "event" -> "SELECT COUNT(*) FROM event_bookings WHERE event_id=?";
            case "venue" -> "SELECT COUNT(*) FROM event_bookings WHERE venue_id=?";
            case "service" -> "SELECT COUNT(*) FROM booking_services WHERE service_id=?";
            default -> throw new IllegalArgumentException(column);
        };
        return DatabaseConnection.scalar(c, sql, id);
    }
}
