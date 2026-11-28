package customer.login;

import org.mindrot.jbcrypt.BCrypt;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.Optional;

public class JdbcUserDAO implements UserDAO {

    private final DataSource dataSource;

    public JdbcUserDAO(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public boolean isActive(int id) {
        try (var connection = dataSource.getConnection();
             var query = connection.prepareStatement("SELECT 1 FROM accounts WHERE user_id = ? AND active = TRUE AND deleted_at IS NULL")) {
            query.setInt(1, id);
            try (var rows = query.executeQuery()) {
                return rows.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not verify account status.", e);
        }
    }

    @Override
    public Optional<User> authenticate(String username, String password) {
        String sql = """
                SELECT user_id, username, role, name, address, password
                FROM accounts
                WHERE username = ? AND active = TRUE AND deleted_at IS NULL
                """;

        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement(sql)) {

            statement.setString(1, username);

            try (var rows = statement.executeQuery()) {
                if (!rows.next()) {
                    return Optional.empty();
                }

                if (!BCrypt.checkpw(password, rows.getString("password"))) {
                    return Optional.empty();
                }

                return Optional.of(new AuthenticatedUser(
                        rows.getInt("user_id"),
                        rows.getString("username"),
                        rows.getString("role"), rows.getString("name"), rows.getString("address")
                ));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not connect to or query the database.", e);
        }
    }

    @Override
    public boolean registerCustomer(String name, String username, String phone, String address, String password) {
        String sql = """
                INSERT INTO accounts (name, username, phone_number, address, password, role)
                VALUES (?, ?, ?, ?, ?, 'CUSTOMER')
                """;
        String hash = BCrypt.hashpw(password, BCrypt.gensalt(12));
        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            statement.setString(2, username);
            statement.setString(3, phone);
            statement.setString(4, address);
            statement.setString(5, hash);
            statement.executeUpdate();
            return true;
        } catch (SQLException e) {
            if (e.getErrorCode() == 1062) {
                return false;
            }
            throw new IllegalStateException("Could not save the account.", e);
        }
    }

    private static class AuthenticatedUser extends User {
        private AuthenticatedUser(int id, String username, String role, String name, String address) {
            super(id, username, role, name, address);
        }
    }
}