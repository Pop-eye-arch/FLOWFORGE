package com.flowforge.flowforge.service;

import com.flowforge.flowforge.model.*;
import com.flowforge.flowforge.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RepoServiceTest {

    private RepoRepository repoRepository;
    private RepositoryMemberRepository memberRepository;
    private UserRepository userRepository;
    private ActivityLogService activityLogService;
    private NotificationService notificationService;
    private RepoService repoService;

    @BeforeEach
    void setUp() {
        repoRepository = mock(RepoRepository.class);
        memberRepository = mock(RepositoryMemberRepository.class);
        BranchRepository branchRepository = mock(BranchRepository.class);
        userRepository = mock(UserRepository.class);
        activityLogService = mock(ActivityLogService.class);
        notificationService = mock(NotificationService.class);
        repoService = new RepoService(repoRepository, memberRepository, branchRepository,
                userRepository, activityLogService, notificationService);
    }

    private User user(String username, SystemRole role, long id) {
        User user = mock(User.class);
        when(user.getUsername()).thenReturn(username);
        when(user.getRole()).thenReturn(role);
        when(user.getId()).thenReturn(id);
        return user;
    }

    private Repo repo(User owner) {
        Repo repo = mock(Repo.class);
        when(repo.getRepoId()).thenReturn(10L);
        when(repo.getRepoName()).thenReturn("flowforge");
        when(repo.getOwner()).thenReturn(owner);
        return repo;
    }

    @Test
    void addMemberCreatesMembershipForTeamLead() {
        User teamLead = user("lead", SystemRole.TEAM_LEAD, 1L);
        User developer = user("developer", SystemRole.DEVELOPER, 2L);
        Repo repo = repo(teamLead);
        when(repoRepository.findById(10L)).thenReturn(Optional.of(repo));
        when(userRepository.findByUsername("developer")).thenReturn(Optional.of(developer));
        when(memberRepository.findByRepoAndUser(repo, developer)).thenReturn(Optional.empty());
        when(memberRepository.save(any(RepositoryMember.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RepositoryMember member = repoService.addMember(10L, "developer",
                RepositoryRole.MAINTAINER, teamLead);

        assertEquals(developer, member.getUser());
        assertEquals(RepositoryRole.MAINTAINER, member.getRole());
        verify(memberRepository).save(any(RepositoryMember.class));
    }

    @Test
    void addMemberRejectsDuplicateMembership() {
        User teamLead = user("lead", SystemRole.TEAM_LEAD, 1L);
        User developer = user("developer", SystemRole.DEVELOPER, 2L);
        Repo repo = repo(teamLead);
        RepositoryMember existing = new RepositoryMember(developer, repo, RepositoryRole.CONTRIBUTOR);
        when(repoRepository.findById(10L)).thenReturn(Optional.of(repo));
        when(userRepository.findByUsername("developer")).thenReturn(Optional.of(developer));
        when(memberRepository.findByRepoAndUser(repo, developer)).thenReturn(Optional.of(existing));

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> repoService.addMember(10L, "developer", RepositoryRole.MAINTAINER, teamLead));

        assertTrue(exception.getMessage().contains("already a member"));
        verify(memberRepository, never()).save(any(RepositoryMember.class));
    }

    @Test
    void addMemberRejectsUnauthorizedDeveloper() {
        User teamLead = user("lead", SystemRole.TEAM_LEAD, 1L);
        User developer = user("developer", SystemRole.DEVELOPER, 2L);
        Repo repo = repo(teamLead);
        when(repoRepository.findById(10L)).thenReturn(Optional.of(repo));

        assertThrows(SecurityException.class,
                () -> repoService.addMember(10L, "someone", RepositoryRole.CONTRIBUTOR, developer));
    }

    @Test
    void updateMemberRoleChangesExistingMember() {
        User teamLead = user("lead", SystemRole.TEAM_LEAD, 1L);
        User developer = user("developer", SystemRole.DEVELOPER, 2L);
        Repo repo = repo(teamLead);
        RepositoryMember member = mock(RepositoryMember.class);
        when(member.getRepo()).thenReturn(repo);
        when(member.getUser()).thenReturn(developer);
        when(memberRepository.findById(20L)).thenReturn(Optional.of(member));
        when(repoRepository.findById(10L)).thenReturn(Optional.of(repo));
        when(memberRepository.save(member)).thenReturn(member);

        RepositoryMember updated = repoService.updateMemberRole(10L, 20L,
                RepositoryRole.MAINTAINER, teamLead);

        assertEquals(member, updated);
        verify(member).setRole(RepositoryRole.MAINTAINER);
    }

    @Test
    void removeMemberRemovesExistingMember() {
        User teamLead = user("lead", SystemRole.TEAM_LEAD, 1L);
        User developer = user("developer", SystemRole.DEVELOPER, 2L);
        Repo repo = repo(teamLead);
        RepositoryMember member = mock(RepositoryMember.class);
        when(member.getRepo()).thenReturn(repo);
        when(member.getUser()).thenReturn(developer);
        when(memberRepository.findById(20L)).thenReturn(Optional.of(member));
        when(repoRepository.findById(10L)).thenReturn(Optional.of(repo));

        repoService.removeMember(10L, 20L, teamLead);

        verify(memberRepository).delete(member);
    }

    @Test
    void ownerCannotBeRemovedOrDemoted() {
        User owner = user("owner", SystemRole.TEAM_LEAD, 1L);
        Repo repo = repo(owner);
        RepositoryMember ownerMember = mock(RepositoryMember.class);
        when(ownerMember.getRepo()).thenReturn(repo);
        when(ownerMember.getUser()).thenReturn(owner);
        when(repoRepository.findById(10L)).thenReturn(Optional.of(repo));
        when(memberRepository.findById(20L)).thenReturn(Optional.of(ownerMember));

        assertThrows(IllegalArgumentException.class,
                () -> repoService.removeMember(10L, 20L, owner));
        assertThrows(IllegalArgumentException.class,
                () -> repoService.updateMemberRole(10L, 20L, RepositoryRole.CONTRIBUTOR, owner));
        verify(memberRepository, never()).delete(any(RepositoryMember.class));
    }

    @Test
    void getEligibleUsersExcludesOwnerAndExistingMembers() {
        User owner = user("owner", SystemRole.TEAM_LEAD, 1L);
        User member = user("member", SystemRole.DEVELOPER, 2L);
        User eligible = user("eligible", SystemRole.DEVELOPER, 3L);
        Repo repo = repo(owner);

        when(userRepository.findAll()).thenReturn(java.util.List.of(owner, member, eligible));
        RepositoryMember repoMember = mock(RepositoryMember.class);
        when(repoMember.getUser()).thenReturn(member);
        when(memberRepository.findByRepo(repo)).thenReturn(java.util.List.of(repoMember));

        java.util.List<User> result = repoService.getEligibleUsers(repo);

        assertEquals(1, result.size());
        assertEquals("eligible", result.get(0).getUsername());
    }
}
