
package com.flowforge.flowforge.repository;

import com.flowforge.flowforge.model.SystemRole;
import com.flowforge.flowforge.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.beans.factory.annotation.Autowired;


import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;


    @Test
    void shouldRejectDuplicateEmailAtDatabaseLevel() {
        User firstUser = new User(
                "firstuser",
                "duplicate@example.com",
                "hash-one",
                SystemRole.DEVELOPER
        );

        userRepository.saveAndFlush(firstUser);

        User secondUser = new User(
                "seconduser",
                "duplicate@example.com",
                "hash-two",
                SystemRole.DEVELOPER
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> userRepository.saveAndFlush(secondUser)
        );
    }

    @Test
    void shouldSaveAndFindUserByEmail() {
        User user = new User(
                "testuser",
                "testuser@example.com",
                "test-hash",
                SystemRole.DEVELOPER
        );

        userRepository.save(user);

        User foundUser = userRepository
                .findByEmail("testuser@example.com")
                .orElse(null);

        assertThat(foundUser).isNotNull();
        assertThat(foundUser.getUsername()).isEqualTo("testuser");
        assertThat(foundUser.getEmail())
                .isEqualTo("testuser@example.com");
    }

    @Test
    void shouldSaveAndFindUserByUsername() {
        User user = new User(
                "alice",
                "alice@example.com",
                "hash123",
                SystemRole.DEVELOPER
        );

        userRepository.save(user);

        User foundUser = userRepository
                .findByUsername("alice")
                .orElse(null);

        assertThat(foundUser).isNotNull();
        assertThat(foundUser.getUsername()).isEqualTo("alice");
        assertThat(foundUser.getEmail()).isEqualTo("alice@example.com");
    }

    @Test
    void shouldRejectDuplicateUsernameAtDatabaseLevel() {
        User firstUser = new User(
                "duplicateuser",
                "first@example.com",
                "hash-one",
                SystemRole.DEVELOPER
        );

        userRepository.saveAndFlush(firstUser);

        User secondUser = new User(
                "duplicateuser",
                "second@example.com",
                "hash-two",
                SystemRole.DEVELOPER
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> userRepository.saveAndFlush(secondUser)
        );
    }

    @Test
    void shouldPopulateCreatedAtOnPersist() {
        User user = new User(
                "bob",
                "bob@example.com",
                "hash456",
                SystemRole.DEVELOPER
        );

        User savedUser = userRepository.saveAndFlush(user);

        assertThat(savedUser.getCreatedAt()).isNotNull();
    }

    @Test
    void shouldReturnEmptyOptionalWhenUserDoesNotExist() {
        assertThat(userRepository.findByUsername("nonexistent")).isEmpty();
        assertThat(userRepository.findByEmail("nonexistent@example.com")).isEmpty();
    }
}