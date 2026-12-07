import java.sql.*;
import java.util.List;

public class VenueDAO {
    private static Venue map(ResultSet r) throws SQLException {
        return new Venue(r.getInt("id"), r.getString("name"), r.getString("location"), r.getInt("capacity"), r.getLong("charge"));
    }
    public int insert(Connection c, Venue v) throws SQLException {
        return DatabaseConnection.insert(c, "INSERT INTO venues(name,location,capacity,charge) VALUES(?,?,?,?)",
                v.name(), v.location(), v.capacity(), v.charge());
    }
    public int update(Connection c, Venue v) throws SQLException {
        return DatabaseConnection.update(c, "UPDATE venues SET name=?,location=?,capacity=?,charge=? WHERE id=?",
                v.name(), v.location(), v.capacity(), v.charge(), v.id());
    }
    public int delete(Connection c, int id) throws SQLException {
        return DatabaseConnection.update(c, "DELETE FROM venues WHERE id=?", id);
    }
    public Venue findById(Connection c, int id) throws SQLException {
        return DatabaseConnection.one(c, VenueDAO::map, "SELECT * FROM venues WHERE id=?", id);
    }
    public List<Venue> findAll(Connection c) throws SQLException {
        return DatabaseConnection.query(c, VenueDAO::map, "SELECT * FROM venues ORDER BY id");
    }
    public List<Venue> findAvailable(Connection c, String date) throws SQLException {
        return DatabaseConnection.query(c, VenueDAO::map,
                "SELECT * FROM venues WHERE id NOT IN (SELECT venue_id FROM event_bookings WHERE event_date=? AND status<>'CANCELLED') ORDER BY id", date);
    }
    /** @param ignoreBookingId booking to leave out of the check (0 for none) */
    public boolean isBooked(Connection c, int venueId, String date, int ignoreBookingId) throws SQLException {
        return DatabaseConnection.scalar(c,
                "SELECT COUNT(*) FROM event_bookings WHERE venue_id=? AND event_date=? AND status<>'CANCELLED' AND id<>?",
                venueId, date, ignoreBookingId) > 0;
    }
}
