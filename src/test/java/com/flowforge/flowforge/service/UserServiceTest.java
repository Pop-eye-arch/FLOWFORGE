
package com.flowforge.flowforge.service;

import com.flowforge.flowforge.exception.UserAlreadyExistsException;
import com.flowforge.flowforge.model.User;
import com.flowforge.flowforge.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UserServiceTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private UserService userService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = new BCryptPasswordEncoder();
        userService = new UserService(userRepository, passwordEncoder);
    }

    @Test
    void registerUserShouldSaveHashedPassword() {
        when(userRepository.findByUsername("sharon"))
                .thenReturn(Optional.empty());

        when(userRepository.findByEmail("sharon@example.com"))
                .thenReturn(Optional.empty());

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        User savedUser = userService.registerUser(
                "sharon",
                "sharon@example.com",
                "MyTestPassword123!"
        );



        assertNotNull(savedUser);
        assertEquals("sharon", savedUser.getUsername());
        assertNotEquals("MyTestPassword123!", savedUser.getPasswordHash());
        assertTrue(passwordEncoder.matches(
                "MyTestPassword123!",
                savedUser.getPasswordHash()
        ));

        verify(userRepository).save(any(User.class));
    }

    @Test
    void registerUserShouldRejectDuplicateUsername() {
        User existingUser = new User(
                "sharon",
                "existing@example.com",
                "existingHash",
                com.flowforge.flowforge.model.SystemRole.DEVELOPER
        );

        when(userRepository.findByUsername("sharon"))
                .thenReturn(Optional.of(existingUser));

        assertThrows(
                UserAlreadyExistsException.class,
                () -> userService.registerUser(
                        "sharon",
                        "new@example.com",
                        "SomePassword123!"
                )
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void registerUserShouldRejectDuplicateEmail() {
        // Arrange
        when(userRepository.findByUsername("newUser"))
                .thenReturn(Optional.empty());

        User userWithSameEmail = new User(
                "existingUser",
                "taken@example.com",
                "hash123",
                com.flowforge.flowforge.model.SystemRole.DEVELOPER
        );
        when(userRepository.findByEmail("taken@example.com"))
                .thenReturn(Optional.of(userWithSameEmail));

        // Act & Assert
        UserAlreadyExistsException exception = assertThrows(
                UserAlreadyExistsException.class,
                () -> userService.registerUser(
                        "newUser",
                        "taken@example.com",
                        "SecretPassword123!"
                )
        );

        assertEquals("Email is already registered", exception.getMessage());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void registerUserShouldAssignDeveloperRoleByDefault() {
        // Arrange
        when(userRepository.findByUsername("developerUser"))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmail("dev@example.com"))
                .thenReturn(Optional.empty());
        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        User savedUser = userService.registerUser(
                "developerUser",
                "dev@example.com",
                "Password123!"
        );

        // Assert
        assertNotNull(savedUser);
        assertEquals(com.flowforge.flowforge.model.SystemRole.DEVELOPER, savedUser.getRole());
    }

    @Test
    void findByUsernameShouldReturnUserWhenFound() {
        // Arrange
        User user = new User(
                "sharon",
                "sharon@example.com",
                "hash",
                com.flowforge.flowforge.model.SystemRole.DEVELOPER
        );
        when(userRepository.findByUsername("sharon"))
                .thenReturn(Optional.of(user));

        // Act
        User found = userService.findByUsername("sharon");

        // Assert
        assertNotNull(found);
        assertEquals("sharon", found.getUsername());
        assertEquals("sharon@example.com", found.getEmail());
    }

    @Test
    void findByUsernameShouldThrowExceptionWhenNotFound() {
        // Arrange
        when(userRepository.findByUsername("missingUser"))
                .thenReturn(Optional.empty());

        // Act & Assert
        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> userService.findByUsername("missingUser")
        );

        assertEquals("User not found", exception.getMessage());
    }
}