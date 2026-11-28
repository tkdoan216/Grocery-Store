package grocerystore.controller;

import grocerystore.model.user.User;
import grocerystore.dao.UserDAO;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

public class LoginController {
    private final UserDAO userDAO;

    public LoginController(UserDAO userDAO) {
        this.userDAO = userDAO;
    }

    public Optional<User> logIn(String username, String password) {
        validateCredentials(username, password);
        return userDAO.authenticate(username.strip(), password);
    }

    public boolean register(String name, String username, String phone, String address, String password) {
        validateCredentials(username, password);
        if (name == null || name.isBlank() || name.strip().length() > 100
                || username.strip().length() > 50
                || phone == null || !phone.matches("[0-9]{9,11}")
                || address == null || address.isBlank() || address.strip().length() > 255
                || password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Check your name, username, phone, address and password. Use at least 8 characters for your password.");
        }
        return userDAO.insert(name.strip(), username.strip(), phone, address.strip(), password);
    }

    private void validateCredentials(String username, String password) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Please enter your username.");
        }

        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Please enter your password.");
        }
    }
}