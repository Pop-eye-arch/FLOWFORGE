
package com.flowforge.flowforge.service;

import com.flowforge.flowforge.model.SystemRole;
import com.flowforge.flowforge.model.User;
import com.flowforge.flowforge.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import com.flowforge.flowforge.exception.UserAlreadyExistsException;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User findByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));
    }

    @Transactional
    public User registerUser(
            String username,
            String email,
            String rawPassword) {


        if (userRepository.findByUsername(username).isPresent()) {
            throw new UserAlreadyExistsException(
                    "Username is already taken");
        }

        if (userRepository.findByEmail(email).isPresent()) {
            throw new UserAlreadyExistsException(
                    "Email is already registered");
        }

        String hashedPassword = passwordEncoder.encode(rawPassword);

        User user = new User(
                username,
                email,
                hashedPassword,
                SystemRole.DEVELOPER
        );

        return userRepository.save(user);
    }
}