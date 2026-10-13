package com.flowforge.flowforge.repository;

import com.flowforge.flowforge.model.Notification;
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
class NotificationRepositoryTest {

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private UserRepository userRepository;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = userRepository.save(new User(
                "notify_user",
                "notify@example.com",
                "pwdHash",
                SystemRole.DEVELOPER
        ));
    }

    @Test
    void shouldSaveAndFindNotification() {
        // Arrange
        Notification notification = new Notification(
                testUser,
                "New Pull Request Assigned",
                "You have been assigned to review PR #12.",
                "PR_REVIEW"
        );

        // Act
        Notification saved = notificationRepository.save(notification);
        Notification found = notificationRepository.findById(saved.getNotificationId()).orElse(null);

        // Assert
        assertThat(found).isNotNull();
        assertThat(found.getUser().getId()).isEqualTo(testUser.getId());
        assertThat(found.getTitle()).isEqualTo("New Pull Request Assigned");
        assertThat(found.getMessage()).isEqualTo("You have been assigned to review PR #12.");
        assertThat(found.getNotificationType()).isEqualTo("PR_REVIEW");
        assertThat(found.isRead()).isFalse();
        assertThat(found.getReadAt()).isNull();
        assertThat(found.getCreatedAt()).isNotNull();
    }

    @Test
    void shouldUpdateReadStatusAndPopulateReadAt() {
        // Arrange
        Notification notification = new Notification(
                testUser,
                "Merge Check Passed",
                "Checks for PR #15 succeeded.",
                "MERGE_CHECK"
        );
        Notification saved = notificationRepository.saveAndFlush(notification);
        assertThat(saved.isRead()).isFalse();
        assertThat(saved.getReadAt()).isNull();

        // Act: mark as read
        saved.setRead(true);
        Notification updated = notificationRepository.saveAndFlush(saved);

        // Assert
        assertThat(updated.isRead()).isTrue();
        assertThat(updated.getReadAt()).isNotNull();
    }

    @Test
    void shouldClearReadAtWhenMarkedUnread() {
        // Arrange
        Notification notification = new Notification(
                testUser,
                "Branch Deleted",
                "Branch feature-x was deleted.",
                "BRANCH"
        );
        notification.setRead(true);
        Notification saved = notificationRepository.saveAndFlush(notification);
        assertThat(saved.getReadAt()).isNotNull();

        // Act: revert to unread
        saved.setRead(false);
        Notification updated = notificationRepository.saveAndFlush(saved);

        // Assert
        assertThat(updated.isRead()).isFalse();
        assertThat(updated.getReadAt()).isNull();
    }

    @Test
    void shouldPersistRelatedEntityMetadata() {
        // Arrange
        Notification notification = new Notification(
                testUser,
                "Pull Request Merged",
                "PR #99 was merged into main.",
                "PULL_REQUEST"
        );
        notification.setRelatedEntityType("PULL_REQUEST");
        notification.setRelatedEntityId(99L);

        // Act
        Notification saved = notificationRepository.saveAndFlush(notification);
        Notification found = notificationRepository.findById(saved.getNotificationId()).orElse(null);

        // Assert
        assertThat(found).isNotNull();
        assertThat(found.getRelatedEntityType()).isEqualTo("PULL_REQUEST");
        assertThat(found.getRelatedEntityId()).isEqualTo(99L);
    }

    @Test
    void shouldRejectNotificationWithoutUser() {
        // Arrange
        Notification invalid = new Notification(
                null,
                "No recipient",
                "Orphan notification",
                "SYSTEM"
        );

        // Act & Assert
        assertThrows(
                DataIntegrityViolationException.class,
                () -> notificationRepository.saveAndFlush(invalid)
        );
    }

    @Test
    void shouldRejectNotificationWithoutTitle() {
        // Arrange
        Notification invalid = new Notification(
                testUser,
                null,
                "No title provided",
                "SYSTEM"
        );

        // Act & Assert
        assertThrows(
                DataIntegrityViolationException.class,
                () -> notificationRepository.saveAndFlush(invalid)
        );
    }
}
