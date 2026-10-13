package com.flowforge.flowforge.repository;

import com.flowforge.flowforge.model.Branch;
import com.flowforge.flowforge.model.BranchStatus;
import com.flowforge.flowforge.model.CheckResult;
import com.flowforge.flowforge.model.MergeCheck;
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
class MergeCheckRepositoryTest {

    @Autowired
    private MergeCheckRepository mergeCheckRepository;

    @Autowired
    private PullRequestRepository pullRequestRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RepoRepository repoRepository;

    @Autowired
    private BranchRepository branchRepository;

    private PullRequest testPullRequest;

    @BeforeEach
    void setUp() {
        User user = userRepository.save(new User(
                "ci_runner",
                "ci@example.com",
                "pwdHash",
                SystemRole.DEVELOPER
        ));
        Repo repo = repoRepository.save(new Repo(
                "ci-repo",
                "CI repo",
                "https://git.example/ci",
                "main",
                user
        ));
        Branch source = branchRepository.save(new Branch("ci-test", BranchStatus.ACTIVE, repo, user));
        Branch target = branchRepository.save(new Branch("main", BranchStatus.PROTECTED, repo, user));

        testPullRequest = pullRequestRepository.save(new PullRequest(
                "Run CI checks",
                "Verify automated test suite",
                repo,
                source,
                target,
                user,
                PullRequestStatus.OPEN
        ));
    }

    @Test
    void shouldSaveAndFindMergeCheck() {
        // Arrange
        MergeCheck check = new MergeCheck(
                testPullRequest,
                CheckResult.PASSED,
                "All 42 automated tests passed successfully."
        );

        // Act
        MergeCheck saved = mergeCheckRepository.save(check);
        MergeCheck found = mergeCheckRepository.findById(saved.getMergeCheckId()).orElse(null);

        // Assert
        assertThat(found).isNotNull();
        assertThat(found.getPullRequest().getPullRequestId()).isEqualTo(testPullRequest.getPullRequestId());
        assertThat(found.getResult()).isEqualTo(CheckResult.PASSED);
        assertThat(found.getDetails()).isEqualTo("All 42 automated tests passed successfully.");
        assertThat(found.getCheckedAt()).isNotNull();
    }

    @Test
    void shouldSupportDifferentCheckResults() {
        // Arrange
        MergeCheck failedCheck = new MergeCheck(testPullRequest, CheckResult.FAILED, "Build failure");
        MergeCheck pendingCheck = new MergeCheck(testPullRequest, CheckResult.PENDING, "Running tests");

        // Act
        MergeCheck savedFailed = mergeCheckRepository.saveAndFlush(failedCheck);
        MergeCheck savedPending = mergeCheckRepository.saveAndFlush(pendingCheck);

        // Assert
        assertThat(savedFailed.getResult()).isEqualTo(CheckResult.FAILED);
        assertThat(savedPending.getResult()).isEqualTo(CheckResult.PENDING);
    }

    @Test
    void shouldRejectMergeCheckWithoutPullRequest() {
        // Arrange
        MergeCheck orphanCheck = new MergeCheck(null, CheckResult.PASSED, "No PR");

        // Act & Assert
        assertThrows(
                DataIntegrityViolationException.class,
                () -> mergeCheckRepository.saveAndFlush(orphanCheck)
        );
    }

    @Test
    void shouldRejectMergeCheckWithoutResult() {
        // Arrange
        MergeCheck invalidCheck = new MergeCheck(testPullRequest, null, "Missing result");

        // Act & Assert
        assertThrows(
                DataIntegrityViolationException.class,
                () -> mergeCheckRepository.saveAndFlush(invalidCheck)
        );
    }
}
