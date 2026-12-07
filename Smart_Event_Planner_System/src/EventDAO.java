import java.sql.*;
import java.util.List;

public class EventDAO {
    private static Event map(ResultSet r) throws SQLException {
        return new Event(r.getInt("id"), r.getString("name"), r.getString("type"), r.getString("event_date"), r.getString("location"));
    }
    public int insert(Connection c, Event e) throws SQLException {
        return DatabaseConnection.insert(c, "INSERT INTO events(name,type,event_date,location) VALUES(?,?,?,?)",
                e.name(), e.type(), e.date(), e.location());
    }
    public int update(Connection c, Event e) throws SQLException {
        return DatabaseConnection.update(c, "UPDATE events SET name=?,type=?,event_date=?,location=? WHERE id=?",
                e.name(), e.type(), e.date(), e.location(), e.id());
    }
    public int delete(Connection c, int id) throws SQLException {
        return DatabaseConnection.update(c, "DELETE FROM events WHERE id=?", id);
    }
    public Event findById(Connection c, int id) throws SQLException {
        return DatabaseConnection.one(c, EventDAO::map, "SELECT * FROM events WHERE id=?", id);
    }
    public List<Event> findByName(Connection c, String name) throws SQLException {
        return DatabaseConnection.query(c, EventDAO::map,
                "SELECT * FROM events WHERE name LIKE ? ESCAPE '!' ORDER BY event_date", DatabaseConnection.like(name));
    }
    public List<Event> findAll(Connection c) throws SQLException {
        return DatabaseConnection.query(c, EventDAO::map, "SELECT * FROM events ORDER BY event_date, id");
    }
}
