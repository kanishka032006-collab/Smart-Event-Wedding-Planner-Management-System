import java.sql.*;
import java.util.List;

public class ServiceDAO {
    private static Service map(ResultSet r) throws SQLException {
        return new Service(r.getInt("id"), r.getString("name"), r.getString("category"), r.getLong("price"));
    }
    public int insert(Connection c, Service s) throws SQLException {
        return DatabaseConnection.insert(c, "INSERT INTO services(name,category,price) VALUES(?,?,?)", s.name(), s.category(), s.price());
    }
    public int update(Connection c, Service s) throws SQLException {
        return DatabaseConnection.update(c, "UPDATE services SET name=?,category=?,price=? WHERE id=?", s.name(), s.category(), s.price(), s.id());
    }
    public int delete(Connection c, int id) throws SQLException {
        return DatabaseConnection.update(c, "DELETE FROM services WHERE id=?", id);
    }
    public Service findById(Connection c, int id) throws SQLException {
        return DatabaseConnection.one(c, ServiceDAO::map, "SELECT * FROM services WHERE id=?", id);
    }
    public List<Service> findAll(Connection c) throws SQLException {
        return DatabaseConnection.query(c, ServiceDAO::map, "SELECT * FROM services ORDER BY id");
    }
    public long count(Connection c) throws SQLException {
        return DatabaseConnection.scalar(c, "SELECT COUNT(*) FROM services");
    }
    /** Rows of {service name, category, number of bookings, units, value}. Cancelled bookings are excluded. */
    public List<Object[]> popular(Connection c) throws SQLException {
        return DatabaseConnection.query(c,
                r -> new Object[]{r.getString(1), r.getString(2), r.getInt(3), r.getInt(4), r.getLong(5)},
                "SELECT s.name, s.category, COUNT(*), SUM(bs.quantity), SUM(bs.quantity*bs.unit_price) "
              + "FROM booking_services bs JOIN services s ON s.id=bs.service_id "
              + "JOIN event_bookings b ON b.id=bs.booking_id WHERE b.status<>'CANCELLED' "
              + "GROUP BY s.id, s.name, s.category ORDER BY COUNT(*) DESC, SUM(bs.quantity) DESC, s.name");
    }
}
