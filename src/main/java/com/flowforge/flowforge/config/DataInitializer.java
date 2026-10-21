package com.flowforge.flowforge.config;

import com.flowforge.flowforge.model.*;
import com.flowforge.flowforge.repository.UserRepository;
import com.flowforge.flowforge.service.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RepoService repoService;
    private final BranchService branchService;
    private final PullRequestService pullRequestService;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;

    public DataInitializer(UserRepository userRepository,
                           PasswordEncoder passwordEncoder,
                           RepoService repoService,
                           BranchService branchService,
                           PullRequestService pullRequestService,
                           NotificationService notificationService,
                           ActivityLogService activityLogService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.repoService = repoService;
        this.branchService = branchService;
        this.pullRequestService = pullRequestService;
        this.notificationService = notificationService;
        this.activityLogService = activityLogService;
    }

    @Override
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }

        // 1. Seed demo Team Lead
        User teamLead = new User(
                "teamlead",
                "lead@flowforge.dev",
                passwordEncoder.encode("Password123!"),
                SystemRole.TEAM_LEAD
        );
        teamLead = userRepository.save(teamLead);

        // 2. Seed demo Developer
        User developer = new User(
                "developer",
                "dev@flowforge.dev",
                passwordEncoder.encode("Password123!"),
                SystemRole.DEVELOPER
        );
        developer = userRepository.save(developer);

        // 3. Seed demo repository
        Repo repo = repoService.createRepo(
                "FLOWFORGE-Core",
                "University project collaboration & merge-check system",
                "https://github.com/flowforge/flowforge-core.git",
                "main",
                teamLead
        );

        // 4. Add developer as contributor
        repoService.addMember(repo.getRepoId(), developer.getUsername(), RepositoryRole.CONTRIBUTOR, teamLead);

        // 5. Create demo branches
        Branch featureBranch = branchService.createBranch(
                repo.getRepoId(),
                "feature/login-flow",
                BranchStatus.ACTIVE,
                developer
        );

        Branch validationBranch = branchService.createBranch(
                repo.getRepoId(),
                "feature/branch-validation",
                BranchStatus.ACTIVE,
                developer
        );

        // 6. Create demo Pull Request
        Branch targetBranch = branchService.getBranchesByRepo(repo).stream()
                .filter(b -> b.getBranchName().equals(repo.getDefaultBranch()))
                .findFirst()
                .orElse(featureBranch);

        PullRequest pr = pullRequestService.createPullRequest(
                repo.getRepoId(),
                "Implement Session Authentication and Login Flow",
                "Adds BCrypt authentication, session interceptor, and secure login/registration workflows.",
                featureBranch.getBranchId(),
                targetBranch.getBranchId(),
                developer
        );

        // 7. Seed welcome notifications
        notificationService.notify(developer,
                "Welcome to FlowForge!",
                "You have been added to 'FLOWFORGE-Core' as a Contributor.",
                "INFO", "Repo", repo.getRepoId());

        notificationService.notify(teamLead,
                "System Initialized",
                "FlowForge demo environment initialized with sample repos and PRs.",
                "SYSTEM", null, null);
    }
}
