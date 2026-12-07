import java.sql.*;
import java.util.List;

public class PaymentDAO {
    private static final String SELECT =
            "SELECT p.*, b.booking_code, cu.name AS customer_name FROM payments p "
          + "JOIN event_bookings b ON b.id=p.booking_id JOIN customers cu ON cu.id=b.customer_id ";

    private static Payment map(ResultSet r) throws SQLException {
        return new Payment(r.getInt("id"), r.getString("receipt_no"), r.getInt("booking_id"), r.getString("booking_code"),
                r.getString("customer_name"), r.getLong("amount"), r.getString("type"), r.getString("method"), r.getString("paid_on"));
    }
    /** Inserts a payment and assigns its receipt number. Call inside a transaction. */
    public int insert(Connection c, int bookingId, long amount, String type, String method, String paidOn) throws SQLException {
        int id = DatabaseConnection.insert(c, "INSERT INTO payments(receipt_no,booking_id,amount,type,method,paid_on) VALUES(?,?,?,?,?,?)",
                "PENDING", bookingId, amount, type, method, paidOn);
        DatabaseConnection.update(c, "UPDATE payments SET receipt_no=? WHERE id=?", String.format("RCPT-%06d", id), id);
        return id;
    }
    public Payment findById(Connection c, int id) throws SQLException {
        return DatabaseConnection.one(c, PaymentDAO::map, SELECT + "WHERE p.id=?", id);
    }
    public Payment findByReceipt(Connection c, String receipt) throws SQLException {
        return DatabaseConnection.one(c, PaymentDAO::map, SELECT + "WHERE p.receipt_no=? COLLATE NOCASE", receipt);
    }
    public List<Payment> findByBooking(Connection c, int bookingId) throws SQLException {
        return DatabaseConnection.query(c, PaymentDAO::map, SELECT + "WHERE p.booking_id=? ORDER BY p.id", bookingId);
    }
    public List<Payment> findAll(Connection c) throws SQLException {
        return DatabaseConnection.query(c, PaymentDAO::map, SELECT + "ORDER BY p.id");
    }
    public long totalReceived(Connection c, boolean cancelledOnly) throws SQLException {
        return DatabaseConnection.scalar(c,
                "SELECT COALESCE(SUM(p.amount),0) FROM payments p JOIN event_bookings b ON b.id=p.booking_id "
              + "WHERE (?=0 OR b.status='CANCELLED')", cancelledOnly ? 1 : 0);
    }
}
