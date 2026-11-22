package com.flowforge.flowforge.service;

import com.flowforge.flowforge.model.*;
import com.flowforge.flowforge.repository.BranchRepository;
import com.flowforge.flowforge.repository.RepoRepository;
import com.flowforge.flowforge.repository.RepositoryMemberRepository;
import com.flowforge.flowforge.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
public class RepoService {

    private final RepoRepository repoRepository;
    private final RepositoryMemberRepository memberRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final ActivityLogService activityLogService;
    private final NotificationService notificationService;

    public RepoService(
            RepoRepository repoRepository,
            RepositoryMemberRepository memberRepository,
            BranchRepository branchRepository,
            UserRepository userRepository,
            ActivityLogService activityLogService,
            NotificationService notificationService) {
        this.repoRepository = repoRepository;
        this.memberRepository = memberRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
        this.activityLogService = activityLogService;
        this.notificationService = notificationService;
    }

    public List<Repo> getAllRepos() {
        return repoRepository.findAll();
    }

    public List<Repo> getAccessibleRepos(User user) {
        if (user.getRole() == SystemRole.TEAM_LEAD) {
            return repoRepository.findAll();
        }
        return repoRepository.findAccessibleRepos(user);
    }

    public Repo getRepoById(Long repoId) {
        return repoRepository.findById(repoId)
                .orElseThrow(() -> new RuntimeException("Repository not found with ID: " + repoId));
    }

    // Creates a new repository, assigns ownership, and sets up the default branch
    @Transactional
    public Repo createRepo(String repoName, String description, String repoUrl, String defaultBranchName, User owner) {
        // Validation: repo name and URL are mandatory
        if (repoName == null || repoName.trim().isEmpty()) {
            throw new IllegalArgumentException("Repository name cannot be empty");
        }
        if (repoUrl == null || repoUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("Repository URL cannot be empty");
        }
        // If no default branch is provided, fall back to "main"
        if (defaultBranchName == null || defaultBranchName.trim().isEmpty()) {
            defaultBranchName = "main";
        }

        // 1. Create and save the repository record
        Repo repo = new Repo(repoName.trim(), description, repoUrl.trim(), defaultBranchName.trim(), owner);
        repo = repoRepository.save(repo);

        // 2. Add the creator as an OWNER in the repository_members table
        RepositoryMember ownerMember = new RepositoryMember(owner, repo, RepositoryRole.OWNER);
        memberRepository.save(ownerMember);

        // 3. Automatically create the default branch (e.g. "main") and mark it PROTECTED
        Branch defaultBranch = new Branch(defaultBranchName.trim(), BranchStatus.PROTECTED, repo, owner);
        defaultBranch = branchRepository.save(defaultBranch);
        repo.addBranch(defaultBranch);

        // 4. Log this event so it appears in the activity feed
        activityLogService.log(owner, repo, "REPO_CREATED", "Created repository '" + repo.getRepoName() + "' with default branch '" + defaultBranchName + "'");

        return repo;
    }

    @Transactional
    public void archiveRepo(Long repoId, User currentUser) {
        Repo repo = getRepoById(repoId);
        assertCanManage(repo, currentUser, "archive");
        repo.setArchived(true);
        repoRepository.save(repo);
        activityLogService.log(currentUser, repo, "REPO_ARCHIVED", "Archived repository '" + repo.getRepoName() + "'");
    }

    @Transactional
    public void unarchiveRepo(Long repoId, User currentUser) {
        Repo repo = getRepoById(repoId);
        assertCanManage(repo, currentUser, "unarchive");
        repo.setArchived(false);
        repoRepository.save(repo);
        activityLogService.log(currentUser, repo, "REPO_UNARCHIVED", "Unarchived repository '" + repo.getRepoName() + "'");
    }

    public List<RepositoryMember> getMembers(Repo repo) {
        return memberRepository.findByRepo(repo);
    }

    public List<User> getEligibleUsers(Repo repo) {
        if (repo == null) return Collections.emptyList();
        List<User> allUsers = userRepository.findAll();
        Set<Long> excludedUserIds = new HashSet<>();
        if (repo.getOwner() != null && repo.getOwner().getId() != null) {
            excludedUserIds.add(repo.getOwner().getId());
        }
        List<RepositoryMember> members = memberRepository.findByRepo(repo);
        if (members != null) {
            for (RepositoryMember m : members) {
                if (m.getUser() != null && m.getUser().getId() != null) {
                    excludedUserIds.add(m.getUser().getId());
                }
            }
        }
        return allUsers.stream()
                .filter(u -> u.getId() != null && !excludedUserIds.contains(u.getId()))
                .toList();
    }

    // Adds a user to the repository team with a specific role (CONTRIBUTOR or MAINTAINER)
    @Transactional
    public RepositoryMember addMember(Long repoId, String username, RepositoryRole role, User currentUser) {
        Repo repo = getRepoById(repoId);
        assertCanManageMembers(repo, currentUser);

        if (username == null || username.trim().isEmpty()) {
            throw new IllegalArgumentException("Username cannot be empty.");
        }
        validateMemberRole(role);

        String normalizedUsername = username.trim();

        User userToAdd = userRepository.findByUsername(normalizedUsername)
                .orElseThrow(() -> new IllegalArgumentException("User '" + normalizedUsername + "' not found"));

        // The owner is already permanently in the repo
        if (repo.getOwner().getId().equals(userToAdd.getId())) {
            throw new IllegalArgumentException("The owner is already a permanent member with OWNER role.");
        }

        Optional<RepositoryMember> existing = memberRepository.findByRepoAndUser(repo, userToAdd);
        if (existing.isPresent()) {
            throw new IllegalArgumentException("User @" + normalizedUsername + " is already a member of this repository.");
        }
        RepositoryMember member = memberRepository.save(new RepositoryMember(userToAdd, repo, role));

        // Send a notification to the added user
        notificationService.notify(userToAdd, "Added to Repository",
                "You were added as " + role + " to " + repo.getRepoName(),
                "MEMBERSHIP", "Repo", repo.getRepoId());

        // Log this action for the audit feed
        activityLogService.log(currentUser, repo, "MEMBER_ADDED",
                "Added user @" + userToAdd.getUsername() + " as " + role);

        return member;
    }

    @Transactional
    public void removeMember(Long repoId, Long memberId, User currentUser) {
        Repo repo = getRepoById(repoId);
        assertCanManageMembers(repo, currentUser);

        if (memberId == null) {
            throw new IllegalArgumentException("Membership ID cannot be empty.");
        }

        RepositoryMember member = memberRepository.findById(memberId)
                .orElseThrow(() -> new IllegalArgumentException("Membership not found"));

        if (!member.getRepo().getRepoId().equals(repoId)) {
            throw new IllegalArgumentException("Member does not belong to this repository");
        }

        if (member.getUser().getId().equals(repo.getOwner().getId())) {
            throw new IllegalArgumentException("Cannot remove the repository owner.");
        }

        memberRepository.delete(member);
        activityLogService.log(currentUser, repo, "MEMBER_REMOVED",
                "Removed user @" + member.getUser().getUsername() + " from repository");
    }

    @Transactional
    public RepositoryMember updateMemberRole(Long repoId, Long memberId, RepositoryRole role, User currentUser) {
        Repo repo = getRepoById(repoId);
        assertCanManageMembers(repo, currentUser);
        validateMemberRole(role);

        if (memberId == null) {
            throw new IllegalArgumentException("Membership ID cannot be empty.");
        }

        RepositoryMember member = memberRepository.findById(memberId)
                .orElseThrow(() -> new IllegalArgumentException("Membership not found"));
        if (!member.getRepo().getRepoId().equals(repoId)) {
            throw new IllegalArgumentException("Member does not belong to this repository");
        }
        if (member.getUser().getId().equals(repo.getOwner().getId())) {
            throw new IllegalArgumentException("Cannot change the repository owner's role.");
        }

        member.setRole(role);
        member = memberRepository.save(member);
        notificationService.notify(member.getUser(), "Repository Role Updated",
                "Your role in " + repo.getRepoName() + " was changed to " + role,
                "MEMBERSHIP", "Repo", repo.getRepoId());
        activityLogService.log(currentUser, repo, "MEMBER_ROLE_UPDATED",
                "Changed @" + member.getUser().getUsername() + " role to " + role);
        return member;
    }

    private void assertCanManageMembers(Repo repo, User user) {
        if (user == null || user.getRole() != SystemRole.TEAM_LEAD) {
            throw new SecurityException("Only a TEAM_LEAD may manage repository members.");
        }
    }

    private void validateMemberRole(RepositoryRole role) {
        if (role != RepositoryRole.CONTRIBUTOR && role != RepositoryRole.MAINTAINER) {
            throw new IllegalArgumentException("Repository role must be CONTRIBUTOR or MAINTAINER.");
        }
    }

    public boolean canManageRepo(Repo repo, User user) {
        if (user == null || repo == null) return false;
        if (user.getRole() == SystemRole.TEAM_LEAD) return true;
        if (repo.getOwner() != null && repo.getOwner().getId().equals(user.getId())) return true;
        return memberRepository.findByRepoAndUser(repo, user)
                .map(m -> m.getRole() == RepositoryRole.OWNER || m.getRole() == RepositoryRole.MAINTAINER)
                .orElse(false);
    }

    public boolean isMemberOrOwner(Repo repo, User user) {
        if (user == null || repo == null) return false;
        if (user.getRole() == SystemRole.TEAM_LEAD) return true;
        if (repo.getOwner() != null && repo.getOwner().getId().equals(user.getId())) return true;
        return memberRepository.existsByRepoAndUser(repo, user);
    }

    private void assertCanManage(Repo repo, User user, String action) {
        if (!canManageRepo(repo, user)) {
            throw new SecurityException("You do not have permission to " + action + " repository '" + repo.getRepoName() + "'.");
        }
    }
}
