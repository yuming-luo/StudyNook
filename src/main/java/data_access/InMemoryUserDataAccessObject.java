package data_access;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import entity.User;
import use_case.signup.SignupUserDataAccessInterface;
import use_case.login.LoginUserDataAccessInterface;
import use_case.change_password.ChangePasswordUserDataAccessInterface;

public class InMemoryUserDataAccessObject
        implements SignupUserDataAccessInterface,
        LoginUserDataAccessInterface,
        ChangePasswordUserDataAccessInterface {

    private final Map<String, User> users = new HashMap<>();
    private final Map<String, UUID> userIds = new HashMap<>();

    public boolean existsByName(String username) {
        return users.containsKey(username);
    }

    @Override
    public synchronized boolean register(User user) {
        if (existsByName(user.getUsername())) {
            return false;
        }
        save(user);
        return true;
    }

    public void save(User user) {
        users.put(user.getUsername(), user);
        userIds.computeIfAbsent(
                user.getUsername(),
                username -> UUID.randomUUID()
        );
    }
    /** Returns the local account names for in-memory Friends tests. */
    public List<String> getUsernames() {
        return List.copyOf(users.keySet());
    }

    public User get(String username) {
        return users.get(username);
    }

    @Override
    public Result changePassword(UUID userId, String newPassword) {
        if (userId == null) {
            return Result.USER_NOT_FOUND;
        }

        String username = userIds.entrySet().stream()
                .filter(entry -> userId.equals(entry.getValue()))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(null);
        User user = users.get(username);
        if (user == null) {
            return Result.USER_NOT_FOUND;
        }

        if (user.getPassword().equals(newPassword)) {
            return Result.SAME_PASSWORD;
        }

        users.put(username, new User(username, newPassword));

        return Result.SUCCESS;
    }

    @Override
    public UUID authenticate(String username, String password) {
        User user = users.get(username);

        if (user == null || !user.getPassword().equals(password)) {
            return null;
        }

        return userIds.get(username);
    }
}
