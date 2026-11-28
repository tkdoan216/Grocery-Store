package customer.login;

import java.util.Optional;

public interface UserDAO {
    Optional<User> authenticate(String username, String password);

    boolean registerCustomer(String name, String username, String phone, String address, String password);
}