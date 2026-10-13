package com.flowforge.flowforge.repository;

import com.flowforge.flowforge.model.Branch;
import com.flowforge.flowforge.model.BranchStatus;
import com.flowforge.flowforge.model.PullRequest;
import com.flowforge.flowforge.model.PullRequestStatus;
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
class PullRequestRepositoryTest {

    @Autowired
    private PullRequestRepository pullRequestRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RepoRepository repoRepository;

    @Autowired
    private BranchRepository branchRepository;

    private User testUser;
    private Repo testRepo;
    private Branch sourceBranch;
    private Branch targetBranch;

    @BeforeEach
    void setUp() {
        testUser = userRepository.save(new User(
                "pr_author",
                "pr_author@example.com",
                "pwdHash",
                SystemRole.DEVELOPER
        ));
        testRepo = repoRepository.save(new Repo(
                "pr-repo",
                "Pull request repo",
                "https://git.example/pr",
                "main",
                testUser
        ));
        sourceBranch = branchRepository.save(new Branch("feature-auth", BranchStatus.ACTIVE, testRepo, testUser));
        targetBranch = branchRepository.save(new Branch("main", BranchStatus.PROTECTED, testRepo, testUser));
    }

    @Test
    void shouldSaveAndFindPullRequest() {
        // Arrange
        PullRequest pullRequest = new PullRequest(
                "Add user authentication",
                "Implements login and registration workflows",
                testRepo,
                sourceBranch,
                targetBranch,
                testUser,
                PullRequestStatus.OPEN
        );

        // Act
        PullRequest saved = pullRequestRepository.save(pullRequest);
        PullRequest found = pullRequestRepository.findById(saved.getPullRequestId()).orElse(null);

        // Assert
        assertThat(found).isNotNull();
        assertThat(found.getTitle()).isEqualTo("Add user authentication");
        assertThat(found.getDescription()).isEqualTo("Implements login and registration workflows");
        assertThat(found.getRepo().getRepoId()).isEqualTo(testRepo.getRepoId());
        assertThat(found.getSourceBranch().getBranchId()).isEqualTo(sourceBranch.getBranchId());
        assertThat(found.getTargetBranch().getBranchId()).isEqualTo(targetBranch.getBranchId());
        assertThat(found.getCreatedBy().getId()).isEqualTo(testUser.getId());
        assertThat(found.getStatus()).isEqualTo(PullRequestStatus.OPEN);
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getUpdatedAt()).isNotNull();
    }

    @Test
    void shouldPersistStatusChanges() {
        // Arrange
        PullRequest pullRequest = new PullRequest(
                "Merge branch dev",
                "Fast forward merge",
                testRepo,
                sourceBranch,
                targetBranch,
                testUser,
                PullRequestStatus.OPEN
        );
        PullRequest saved = pullRequestRepository.saveAndFlush(pullRequest);

        // Act
        saved.setStatus(PullRequestStatus.MERGED);
        PullRequest updated = pullRequestRepository.saveAndFlush(saved);

        // Assert
        assertThat(updated.getStatus()).isEqualTo(PullRequestStatus.MERGED);
    }

    @Test
    void shouldRejectPullRequestWithoutRepo() {
        // Arrange
        PullRequest invalidPr = new PullRequest(
                "Orphan PR",
                "Missing repo",
                null,
                sourceBranch,
                targetBranch,
                testUser,
                PullRequestStatus.OPEN
        );

        // Act & Assert
        assertThrows(
                DataIntegrityViolationException.class,
                () -> pullRequestRepository.saveAndFlush(invalidPr)
        );
    }

    @Test
    void shouldRejectPullRequestWithoutSourceBranch() {
        // Arrange
        PullRequest invalidPr = new PullRequest(
                "No source",
                "Missing source",
                testRepo,
                null,
                targetBranch,
                testUser,
                PullRequestStatus.OPEN
        );

        // Act & Assert
        assertThrows(
                DataIntegrityViolationException.class,
                () -> pullRequestRepository.saveAndFlush(invalidPr)
        );
    }

    @Test
    void shouldRejectPullRequestWithoutTargetBranch() {
        // Arrange
        PullRequest invalidPr = new PullRequest(
                "No target",
                "Missing target",
                testRepo,
                sourceBranch,
                null,
                testUser,
                PullRequestStatus.OPEN
        );

        // Act & Assert
        assertThrows(
                DataIntegrityViolationException.class,
                () -> pullRequestRepository.saveAndFlush(invalidPr)
        );
    }

    @Test
    void shouldRejectPullRequestWithoutCreatedBy() {
        // Arrange
        PullRequest invalidPr = new PullRequest(
                "No author",
                "Missing creator",
                testRepo,
                sourceBranch,
                targetBranch,
                null,
                PullRequestStatus.OPEN
        );

        // Act & Assert
        assertThrows(
                DataIntegrityViolationException.class,
                () -> pullRequestRepository.saveAndFlush(invalidPr)
        );
    }
}
