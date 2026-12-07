import java.sql.*;
import java.util.List;

public class CustomerDAO {
    private static Customer map(ResultSet r) throws SQLException {
        return new Customer(r.getInt("id"), r.getString("name"), r.getString("phone"), r.getString("email"), r.getString("address"));
    }
    public int insert(Connection c, Customer x) throws SQLException {
        return DatabaseConnection.insert(c, "INSERT INTO customers(name,phone,email,address) VALUES(?,?,?,?)",
                x.name(), x.phone(), x.email(), x.address());
    }
    public int update(Connection c, Customer x) throws SQLException {
        return DatabaseConnection.update(c, "UPDATE customers SET name=?,phone=?,email=?,address=? WHERE id=?",
                x.name(), x.phone(), x.email(), x.address(), x.id());
    }
    public Customer findById(Connection c, int id) throws SQLException {
        return DatabaseConnection.one(c, CustomerDAO::map, "SELECT * FROM customers WHERE id=?", id);
    }
    public Customer findByPhone(Connection c, String phone) throws SQLException {
        return DatabaseConnection.one(c, CustomerDAO::map, "SELECT * FROM customers WHERE phone=?", phone);
    }
    public List<Customer> findAll(Connection c) throws SQLException {
        return DatabaseConnection.query(c, CustomerDAO::map, "SELECT * FROM customers ORDER BY id");
    }
}
