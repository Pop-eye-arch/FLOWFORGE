package com.flowforge.flowforge.repository;

import com.flowforge.flowforge.model.ActivityLog;
import com.flowforge.flowforge.model.Repo;
import com.flowforge.flowforge.model.SystemRole;
import com.flowforge.flowforge.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest
class ActivityLogRepositoryTest {

    @Autowired
    private ActivityLogRepository activityLogRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RepoRepository repoRepository;

    private User testUser;
    private Repo testRepo;

    @BeforeEach
    void setUp() {
        testUser = userRepository.save(new User(
                "actor_user",
                "actor@example.com",
                "pwdHash",
                SystemRole.DEVELOPER
        ));
        testRepo = repoRepository.save(new Repo(
                "audit-repo",
                "Audit repo",
                "https://git.example/audit",
                "main",
                testUser
        ));
    }

    @Test
    void shouldSaveAndFindActivityLogWithRepo() {
        // Arrange
        ActivityLog log = new ActivityLog(
                testUser,
                testRepo,
                "BRANCH_CREATED",
                "Created feature branch feature-payments"
        );

        // Act
        ActivityLog saved = activityLogRepository.save(log);
        ActivityLog found = activityLogRepository.findById(saved.getActivityLogId()).orElse(null);

        // Assert
        assertThat(found).isNotNull();
        assertThat(found.getUser().getId()).isEqualTo(testUser.getId());
        assertThat(found.getRepo().getRepoId()).isEqualTo(testRepo.getRepoId());
        assertThat(found.getAction()).isEqualTo("BRANCH_CREATED");
        assertThat(found.getDetails()).isEqualTo("Created feature branch feature-payments");
        assertThat(found.getCreatedAt()).isNotNull();
    }

    @Test
    void shouldSaveActivityLogWithNullRepo() {
        // Arrange: Actions like user login or profile update do not reference a specific repository
        ActivityLog userActionLog = new ActivityLog(
                testUser,
                null,
                "USER_LOGIN",
                "User logged in from web portal"
        );

        // Act
        ActivityLog saved = activityLogRepository.saveAndFlush(userActionLog);
        ActivityLog found = activityLogRepository.findById(saved.getActivityLogId()).orElse(null);

        // Assert
        assertThat(found).isNotNull();
        assertThat(found.getRepo()).isNull();
        assertThat(found.getAction()).isEqualTo("USER_LOGIN");
        assertThat(found.getUser().getId()).isEqualTo(testUser.getId());
    }

    @Test
    void shouldRejectActivityLogWithoutUser() {
        // Arrange
        ActivityLog invalidLog = new ActivityLog(null, testRepo, "REPO_UPDATED", "Updated description");

        // Act & Assert
        assertThrows(
                DataIntegrityViolationException.class,
                () -> activityLogRepository.saveAndFlush(invalidLog)
        );
    }

    @Test
    void shouldRejectActivityLogWithoutAction() {
        // Arrange
        ActivityLog invalidLog = new ActivityLog(testUser, testRepo, null, "No action provided");

        // Act & Assert
        assertThrows(
                DataIntegrityViolationException.class,
                () -> activityLogRepository.saveAndFlush(invalidLog)
        );
    }
}
