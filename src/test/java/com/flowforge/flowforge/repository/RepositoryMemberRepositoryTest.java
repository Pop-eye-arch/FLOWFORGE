package com.flowforge.flowforge.repository;

import com.flowforge.flowforge.model.Repo;
import com.flowforge.flowforge.model.RepositoryMember;
import com.flowforge.flowforge.model.RepositoryRole;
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
class RepositoryMemberRepositoryTest {

    @Autowired
    private RepositoryMemberRepository memberRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RepoRepository repoRepository;

    private User testUser;
    private Repo testRepo;

    @BeforeEach
    void setUp() {
        testUser = userRepository.save(new User(
                "member_user",
                "member@example.com",
                "pwdHash",
                SystemRole.DEVELOPER
        ));
        testRepo = repoRepository.save(new Repo(
                "project-repo",
                "Project repo",
                "https://git.example/project",
                "main",
                testUser
        ));
    }

    @Test
    void shouldSaveAndFindRepositoryMember() {
        // Arrange
        RepositoryMember member = new RepositoryMember(testUser, testRepo, RepositoryRole.MAINTAINER);

        // Act
        RepositoryMember saved = memberRepository.save(member);
        RepositoryMember found = memberRepository.findById(saved.getId()).orElse(null);

        // Assert
        assertThat(found).isNotNull();
        assertThat(found.getUser().getId()).isEqualTo(testUser.getId());
        assertThat(found.getRepo().getRepoId()).isEqualTo(testRepo.getRepoId());
        assertThat(found.getRole()).isEqualTo(RepositoryRole.MAINTAINER);
    }

    @Test
    void shouldRejectDuplicateUserAndRepoMembership() {
        // Arrange
        RepositoryMember firstMembership = new RepositoryMember(testUser, testRepo, RepositoryRole.CONTRIBUTOR);
        memberRepository.saveAndFlush(firstMembership);

        RepositoryMember duplicateMembership = new RepositoryMember(testUser, testRepo, RepositoryRole.MAINTAINER);

        // Act & Assert
        assertThrows(
                DataIntegrityViolationException.class,
                () -> memberRepository.saveAndFlush(duplicateMembership)
        );
    }

    @Test
    void shouldAllowSameUserInMultipleRepos() {
        // Arrange
        Repo secondRepo = repoRepository.save(new Repo(
                "second-project",
                "Second project",
                "https://git.example/project2",
                "main",
                testUser
        ));

        RepositoryMember memberInRepo1 = new RepositoryMember(testUser, testRepo, RepositoryRole.CONTRIBUTOR);
        RepositoryMember memberInRepo2 = new RepositoryMember(testUser, secondRepo, RepositoryRole.MAINTAINER);

        // Act
        RepositoryMember saved1 = memberRepository.saveAndFlush(memberInRepo1);
        RepositoryMember saved2 = memberRepository.saveAndFlush(memberInRepo2);

        // Assert
        assertThat(saved1.getId()).isNotNull();
        assertThat(saved2.getId()).isNotNull();
        assertThat(saved1.getId()).isNotEqualTo(saved2.getId());
    }

    @Test
    void shouldRejectMemberWithoutUser() {
        // Arrange
        RepositoryMember invalidMember = new RepositoryMember(null, testRepo, RepositoryRole.CONTRIBUTOR);

        // Act & Assert
        assertThrows(
                DataIntegrityViolationException.class,
                () -> memberRepository.saveAndFlush(invalidMember)
        );
    }

    @Test
    void shouldRejectMemberWithoutRepo() {
        // Arrange
        RepositoryMember invalidMember = new RepositoryMember(testUser, null, RepositoryRole.CONTRIBUTOR);

        // Act & Assert
        assertThrows(
                DataIntegrityViolationException.class,
                () -> memberRepository.saveAndFlush(invalidMember)
        );
    }
}
