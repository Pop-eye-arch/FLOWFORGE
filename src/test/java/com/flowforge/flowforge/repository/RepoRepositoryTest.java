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
class RepoRepositoryTest {

    @Autowired
    private RepoRepository repoRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BranchRepository branchRepository;

    private User testOwner;

    @BeforeEach
    void setUp() {
        testOwner = userRepository.save(new User(
                "repo_owner",
                "owner@example.com",
                "hash123",
                SystemRole.DEVELOPER
        ));
    }

    @Test
    void shouldSaveAndFindRepoById() {
        // Arrange
        Repo repo = new Repo(
                "flowforge-core",
                "Core FlowForge repository",
                "https://git.flowforge.com/core",
                "main",
                testOwner
        );

        // Act
        Repo savedRepo = repoRepository.save(repo);
        Repo foundRepo = repoRepository.findById(savedRepo.getRepoId()).orElse(null);

        // Assert
        assertThat(foundRepo).isNotNull();
        assertThat(foundRepo.getRepoName()).isEqualTo("flowforge-core");
        assertThat(foundRepo.getRepoDescription()).isEqualTo("Core FlowForge repository");
        assertThat(foundRepo.getRepoUrl()).isEqualTo("https://git.flowforge.com/core");
        assertThat(foundRepo.getDefaultBranch()).isEqualTo("main");
        assertThat(foundRepo.getOwner().getId()).isEqualTo(testOwner.getId());
        assertThat(foundRepo.getCreatedAt()).isNotNull();
        assertThat(foundRepo.isArchived()).isFalse();
    }

    @Test
    void shouldFindReposByOwner() {
        // Arrange
        User anotherOwner = userRepository.save(new User(
                "second_owner",
                "second@example.com",
                "hash456",
                SystemRole.TEAM_LEAD
        ));

        Repo repo1 = new Repo("repo-alpha", "Alpha", "https://git.example/alpha", "main", testOwner);
        Repo repo2 = new Repo("repo-beta", "Beta", "https://git.example/beta", "main", testOwner);
        Repo repo3 = new Repo("repo-gamma", "Gamma", "https://git.example/gamma", "main", anotherOwner);

        repoRepository.save(repo1);
        repoRepository.save(repo2);
        repoRepository.save(repo3);

        // Act
        List<Repo> ownerRepos = repoRepository.findByOwner(testOwner);
        List<Repo> secondOwnerRepos = repoRepository.findByOwner(anotherOwner);

        // Assert
        assertThat(ownerRepos).hasSize(2)
                .extracting(Repo::getRepoName)
                .containsExactlyInAnyOrder("repo-alpha", "repo-beta");
        assertThat(secondOwnerRepos).hasSize(1)
                .extracting(Repo::getRepoName)
                .containsExactly("repo-gamma");
    }

    @Test
    void shouldReturnEmptyListWhenOwnerHasNoRepos() {
        // Arrange
        User userWithoutRepos = userRepository.save(new User(
                "solitary_user",
                "solitary@example.com",
                "hash789",
                SystemRole.DEVELOPER
        ));

        // Act
        List<Repo> result = repoRepository.findByOwner(userWithoutRepos);

        // Assert
        assertThat(result).isEmpty();
    }

    @Test
    void shouldCascadeSaveBranchesWhenAddedToRepo() {
        // Arrange
        Repo repo = new Repo("cascade-repo", "Testing cascade", "https://git.example/cascade", "main", testOwner);
        Branch branch1 = new Branch("dev", BranchStatus.ACTIVE, repo, testOwner);
        Branch branch2 = new Branch("feature-auth", BranchStatus.ACTIVE, repo, testOwner);

        repo.addBranch(branch1);
        repo.addBranch(branch2);

        // Act
        Repo savedRepo = repoRepository.saveAndFlush(repo);

        // Assert
        List<Branch> persistedBranches = branchRepository.findByRepo_RepoId(savedRepo.getRepoId());
        assertThat(persistedBranches).hasSize(2)
                .extracting(Branch::getBranchName)
                .containsExactlyInAnyOrder("dev", "feature-auth");
    }

    @Test
    void shouldRejectRepoWithoutOwner() {
        // Arrange
        Repo orphanRepo = new Repo("orphan-repo", "No owner", "https://git.example/orphan", "main", null);

        // Act & Assert
        assertThrows(
                DataIntegrityViolationException.class,
                () -> repoRepository.saveAndFlush(orphanRepo)
        );
    }

    @Test
    void shouldRejectRepoWithoutRepoName() {
        // Arrange
        Repo invalidRepo = new Repo(null, "No name", "https://git.example/noname", "main", testOwner);

        // Act & Assert
        assertThrows(
                DataIntegrityViolationException.class,
                () -> repoRepository.saveAndFlush(invalidRepo)
        );
    }
}
