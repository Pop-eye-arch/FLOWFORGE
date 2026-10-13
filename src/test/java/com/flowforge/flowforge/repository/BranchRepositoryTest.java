package com.flowforge.flowforge.repository;

import com.flowforge.flowforge.model.Branch;
import com.flowforge.flowforge.model.BranchStatus;
import com.flowforge.flowforge.model.Repo;
import com.flowforge.flowforge.model.SystemRole;
import com.flowforge.flowforge.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest
class BranchRepositoryTest {

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private RepoRepository repoRepository;

    @Autowired
    private UserRepository userRepository;

    private User testUser;
    private Repo testRepo;

    @BeforeEach
    void setUp() {
        testUser = userRepository.save(new User(
                "branch_user",
                "branchuser@example.com",
                "pwdHash",
                SystemRole.DEVELOPER
        ));
        testRepo = repoRepository.save(new Repo(
                "main-repo",
                "Main repository",
                "https://git.example/main",
                "main",
                testUser
        ));
    }

    @Test
    void shouldSaveAndFindBranchById() {
        // Arrange
        Branch branch = new Branch("feature-login", BranchStatus.ACTIVE, testRepo, testUser);

        // Act
        Branch saved = branchRepository.save(branch);
        Branch found = branchRepository.findById(saved.getBranchId()).orElse(null);

        // Assert
        assertThat(found).isNotNull();
        assertThat(found.getBranchName()).isEqualTo("feature-login");
        assertThat(found.getStatus()).isEqualTo(BranchStatus.ACTIVE);
        assertThat(found.getRepo().getRepoId()).isEqualTo(testRepo.getRepoId());
        assertThat(found.getCreatedBy().getId()).isEqualTo(testUser.getId());
        assertThat(found.getCreatedAt()).isNotNull();
    }

    @Test
    void shouldFindBranchesByRepoId() {
        // Arrange
        Repo secondRepo = repoRepository.save(new Repo(
                "other-repo",
                "Other repository",
                "https://git.example/other",
                "main",
                testUser
        ));

        branchRepository.save(new Branch("main", BranchStatus.PROTECTED, testRepo, testUser));
        branchRepository.save(new Branch("dev", BranchStatus.ACTIVE, testRepo, testUser));
        branchRepository.save(new Branch("release", BranchStatus.ACTIVE, secondRepo, testUser));

        // Act
        List<Branch> branchesForTestRepo = branchRepository.findByRepo_RepoId(testRepo.getRepoId());
        List<Branch> branchesForSecondRepo = branchRepository.findByRepo_RepoId(secondRepo.getRepoId());

        // Assert
        assertThat(branchesForTestRepo).hasSize(2)
                .extracting(Branch::getBranchName)
                .containsExactlyInAnyOrder("main", "dev");
        assertThat(branchesForSecondRepo).hasSize(1)
                .extracting(Branch::getBranchName)
                .containsExactly("release");
    }

    @Test
    void shouldRejectBranchWithoutRepo() {
        // Arrange
        Branch branch = new Branch("orphan-branch", BranchStatus.ACTIVE, null, testUser);

        // Act & Assert
        assertThrows(
                DataIntegrityViolationException.class,
                () -> branchRepository.saveAndFlush(branch)
        );
    }

    @Test
    void shouldRejectBranchWithoutCreatedBy() {
        // Arrange
        Branch branch = new Branch("creator-less-branch", BranchStatus.ACTIVE, testRepo, null);

        // Act & Assert
        assertThrows(
                DataIntegrityViolationException.class,
                () -> branchRepository.saveAndFlush(branch)
        );
    }

    @Test
    void shouldPersistCustomBranchStatus() {
        // Arrange
        Branch protectedBranch = new Branch("stable", BranchStatus.PROTECTED, testRepo, testUser);

        // Act
        Branch saved = branchRepository.saveAndFlush(protectedBranch);

        // Assert
        assertThat(saved.getStatus()).isEqualTo(BranchStatus.PROTECTED);
    }
}
