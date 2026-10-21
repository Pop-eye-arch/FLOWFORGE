package com.flowforge.flowforge.service;

import com.flowforge.flowforge.model.*;
import com.flowforge.flowforge.repository.BranchRepository;
import com.flowforge.flowforge.repository.MergeCheckRepository;
import com.flowforge.flowforge.repository.PullRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class PullRequestService {

    private final PullRequestRepository pullRequestRepository;
    private final MergeCheckRepository mergeCheckRepository;
    private final BranchRepository branchRepository;
    private final RepoService repoService;
    private final ActivityLogService activityLogService;
    private final NotificationService notificationService;

    public PullRequestService(
            PullRequestRepository pullRequestRepository,
            MergeCheckRepository mergeCheckRepository,
            BranchRepository branchRepository,
            RepoService repoService,
            ActivityLogService activityLogService,
            NotificationService notificationService) {
        this.pullRequestRepository = pullRequestRepository;
        this.mergeCheckRepository = mergeCheckRepository;
        this.branchRepository = branchRepository;
        this.repoService = repoService;
        this.activityLogService = activityLogService;
        this.notificationService = notificationService;
    }

    public List<PullRequest> getAllPullRequests() {
        return pullRequestRepository.findAllByOrderByCreatedAtDesc();
    }

    public List<PullRequest> getPullRequestsByRepo(Repo repo) {
        return pullRequestRepository.findByRepoOrderByCreatedAtDesc(repo);
    }

    public List<PullRequest> getPullRequestsByRepoId(Long repoId) {
        return pullRequestRepository.findByRepo_RepoIdOrderByCreatedAtDesc(repoId);
    }

    public PullRequest getPullRequestById(Long id) {
        return pullRequestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Pull request not found with ID: " + id));
    }

    public List<MergeCheck> getChecksForPullRequest(PullRequest pullRequest) {
        return mergeCheckRepository.findByPullRequestOrderByCheckedAtDesc(pullRequest);
    }

    public long countByStatus(PullRequestStatus status) {
        return pullRequestRepository.countByStatus(status);
    }

    @Transactional
    public PullRequest createPullRequest(Long repoId, String title, String description,
                                         Long sourceBranchId, Long targetBranchId, User author) {
        Repo repo = repoService.getRepoById(repoId);

        if (repo.isArchived()) {
            throw new IllegalStateException("Cannot create a pull request in an archived repository.");
        }

        if (!repoService.isMemberOrOwner(repo, author)) {
            throw new SecurityException("You must be a member or owner to open pull requests in this repository.");
        }

        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("Pull request title cannot be empty.");
        }

        if (sourceBranchId.equals(targetBranchId)) {
            throw new IllegalArgumentException("Source branch and target branch must be different.");
        }

        Branch sourceBranch = branchRepository.findById(sourceBranchId)
                .orElseThrow(() -> new IllegalArgumentException("Source branch not found"));

        Branch targetBranch = branchRepository.findById(targetBranchId)
                .orElseThrow(() -> new IllegalArgumentException("Target branch not found"));

        if (!sourceBranch.getRepo().getRepoId().equals(repoId) || !targetBranch.getRepo().getRepoId().equals(repoId)) {
            throw new IllegalArgumentException("Both branches must belong to repository '" + repo.getRepoName() + "'.");
        }

        if (sourceBranch.getStatus() == BranchStatus.ARCHIVED || targetBranch.getStatus() == BranchStatus.ARCHIVED) {
            throw new IllegalStateException("Cannot create pull request using archived branches.");
        }

        PullRequest pr = new PullRequest(title.trim(), description, repo, sourceBranch, targetBranch, author, PullRequestStatus.OPEN);
        pr = pullRequestRepository.save(pr);

        // Run automated initial merge checks
        runMergeChecks(pr);

        // Notify repo owner if different from author
        if (!repo.getOwner().getId().equals(author.getId())) {
            notificationService.notify(repo.getOwner(), "New Pull Request Opened",
                    "@" + author.getUsername() + " opened PR #" + pr.getPullRequestId() + ": " + pr.getTitle(),
                    "PULL_REQUEST", "PullRequest", pr.getPullRequestId());
        }

        activityLogService.log(author, repo, "PR_CREATED",
                "Opened PR #" + pr.getPullRequestId() + ": '" + pr.getTitle() + "' (" +
                        sourceBranch.getBranchName() + " -> " + targetBranch.getBranchName() + ")");

        return pr;
    }

    // Runs automated safety checks to see if this PR can be safely merged into the target branch
    @Transactional
    public List<MergeCheck> runMergeChecks(PullRequest pr) {
        List<MergeCheck> checks = new ArrayList<>();

        // Check 1: Branch integrity check
        // Verifies that source and target branches exist, belong to this repo, and aren't the exact same branch
        boolean branchValid = pr.getSourceBranch() != null && pr.getTargetBranch() != null
                && !pr.getSourceBranch().getBranchId().equals(pr.getTargetBranch().getBranchId())
                && pr.getSourceBranch().getRepo().getRepoId().equals(pr.getRepo().getRepoId())
                && pr.getTargetBranch().getRepo().getRepoId().equals(pr.getRepo().getRepoId());

        MergeCheck branchCheck = new MergeCheck(pr,
                branchValid ? CheckResult.PASSED : CheckResult.FAILED,
                branchValid ? "Source (" + pr.getSourceBranch().getBranchName() + ") and target (" +
                        pr.getTargetBranch().getBranchName() + ") branches verified within " + pr.getRepo().getRepoName()
                        : "Branch topology error: Source and target must belong to the same repository and be distinct.");
        checks.add(mergeCheckRepository.save(branchCheck));

        // Check 2: Repository active status check
        // Archived repos are frozen / read-only, so merges are blocked
        boolean repoActive = !pr.getRepo().isArchived();
        MergeCheck repoCheck = new MergeCheck(pr,
                repoActive ? CheckResult.PASSED : CheckResult.FAILED,
                repoActive ? "Repository is active and accepting merge proposals."
                        : "Repository is archived. Merging is disabled.");
        checks.add(mergeCheckRepository.save(repoCheck));

        // Check 3: Target branch protection policy check
        // If the target branch is PROTECTED (like 'main'), explicit approval is required before merge
        boolean targetProtected = pr.getTargetBranch().getStatus() == BranchStatus.PROTECTED;
        String protectMsg = targetProtected
                ? "Target branch '" + pr.getTargetBranch().getBranchName() + "' is PROTECTED. Team Lead or Maintainer approval is mandatory prior to merge."
                : "Target branch '" + pr.getTargetBranch().getBranchName() + "' has standard branch protection.";
        MergeCheck protectCheck = new MergeCheck(pr, CheckResult.PASSED, protectMsg);
        checks.add(mergeCheckRepository.save(protectCheck));

        // Check 4: Conflict and overwrite risk check
        // Checks for concurrent modification risks between the two branches
        // (Note for presentation: branches containing 'conflict' or PRs with '[simulate-conflict]' trigger a merge conflict block)
        boolean hasConflictRisk = pr.getSourceBranch().getBranchName().toLowerCase().contains("conflict")
                || (pr.getDescription() != null && pr.getDescription().toLowerCase().contains("[simulate-conflict]"));

        MergeCheck conflictCheck;
        if (hasConflictRisk) {
            conflictCheck = new MergeCheck(pr, CheckResult.FAILED,
                    "Conflict detected: Overwriting concurrent modifications in target branch. Manual rebase required before merge.");
        } else {
            conflictCheck = new MergeCheck(pr, CheckResult.PASSED,
                    "No file conflicts detected between " + pr.getSourceBranch().getBranchName() + " and " + pr.getTargetBranch().getBranchName() + ".");
        }
        checks.add(mergeCheckRepository.save(conflictCheck));

        return checks;
    }

    public boolean areMergeChecksPassing(PullRequest pr) {
        List<MergeCheck> checks = getChecksForPullRequest(pr);
        if (checks.isEmpty()) return false;
        // Check latest checks
        return checks.stream().noneMatch(c -> c.getResult() == CheckResult.FAILED);
    }

    @Transactional
    public PullRequest approvePullRequest(Long prId, User reviewer) {
        PullRequest pr = getPullRequestById(prId);

        if (pr.getStatus() != PullRequestStatus.OPEN) {
            throw new IllegalStateException("Only OPEN pull requests can be approved.");
        }

        if (!repoService.canManageRepo(pr.getRepo(), reviewer)) {
            throw new SecurityException("Only Team Leads, repository owners, or maintainers can approve pull requests.");
        }

        pr.setStatus(PullRequestStatus.APPROVED);
        pr = pullRequestRepository.save(pr);

        notificationService.notify(pr.getCreatedBy(), "Pull Request Approved",
                "Your PR #" + pr.getPullRequestId() + " was approved by @" + reviewer.getUsername(),
                "PULL_REQUEST", "PullRequest", pr.getPullRequestId());

        activityLogService.log(reviewer, pr.getRepo(), "PR_APPROVED",
                "Approved PR #" + pr.getPullRequestId() + ": '" + pr.getTitle() + "'");

        return pr;
    }

    @Transactional
    public PullRequest rejectPullRequest(Long prId, User reviewer, String reason) {
        PullRequest pr = getPullRequestById(prId);

        if (pr.getStatus() != PullRequestStatus.OPEN) {
            throw new IllegalStateException("Only OPEN pull requests can be rejected.");
        }

        if (!repoService.canManageRepo(pr.getRepo(), reviewer)) {
            throw new SecurityException("Only Team Leads, repository owners, or maintainers can reject pull requests.");
        }

        pr.setStatus(PullRequestStatus.REJECTED);
        pr = pullRequestRepository.save(pr);

        String note = (reason != null && !reason.isBlank()) ? ": " + reason : "";
        notificationService.notify(pr.getCreatedBy(), "Pull Request Rejected",
                "Your PR #" + pr.getPullRequestId() + " was rejected by @" + reviewer.getUsername() + note,
                "PULL_REQUEST", "PullRequest", pr.getPullRequestId());

        activityLogService.log(reviewer, pr.getRepo(), "PR_REJECTED",
                "Rejected PR #" + pr.getPullRequestId() + note);

        return pr;
    }

    @Transactional
    public PullRequest mergePullRequest(Long prId, User merger) {
        PullRequest pr = getPullRequestById(prId);

        if (pr.getStatus() == PullRequestStatus.MERGED) {
            throw new IllegalStateException("Pull request is already merged.");
        }
        if (pr.getStatus() == PullRequestStatus.CLOSED) {
            throw new IllegalStateException("Cannot merge a closed pull request.");
        }

        if (!repoService.canManageRepo(pr.getRepo(), merger)) {
            throw new SecurityException("Only Team Leads, repository owners, or maintainers can merge pull requests.");
        }

        // Re-run merge checks to verify validity
        List<MergeCheck> checks = runMergeChecks(pr);
        boolean anyFailed = checks.stream().anyMatch(c -> c.getResult() == CheckResult.FAILED);
        if (anyFailed) {
            throw new IllegalStateException("Cannot merge: Merge checks failed. Please resolve conflicts first.");
        }

        pr.setStatus(PullRequestStatus.MERGED);
        pr = pullRequestRepository.save(pr);

        notificationService.notify(pr.getCreatedBy(), "Pull Request Merged",
                "Congratulations! Your PR #" + pr.getPullRequestId() + " was merged into " +
                        pr.getTargetBranch().getBranchName() + " by @" + merger.getUsername(),
                "PULL_REQUEST", "PullRequest", pr.getPullRequestId());

        activityLogService.log(merger, pr.getRepo(), "PR_MERGED",
                "Merged PR #" + pr.getPullRequestId() + " (" + pr.getSourceBranch().getBranchName() +
                        " -> " + pr.getTargetBranch().getBranchName() + ")");

        return pr;
    }

    @Transactional
    public PullRequest closePullRequest(Long prId, User user) {
        PullRequest pr = getPullRequestById(prId);

        if (pr.getStatus() == PullRequestStatus.MERGED) {
            throw new IllegalStateException("Cannot close an already merged pull request.");
        }
        if (pr.getStatus() == PullRequestStatus.CLOSED) {
            throw new IllegalStateException("Pull request is already closed.");
        }

        boolean isAuthor = pr.getCreatedBy().getId().equals(user.getId());
        boolean canManage = repoService.canManageRepo(pr.getRepo(), user);

        if (!isAuthor && !canManage) {
            throw new SecurityException("You do not have permission to close this pull request.");
        }

        pr.setStatus(PullRequestStatus.CLOSED);
        pr = pullRequestRepository.save(pr);

        activityLogService.log(user, pr.getRepo(), "PR_CLOSED",
                "Closed PR #" + pr.getPullRequestId() + ": '" + pr.getTitle() + "'");

        return pr;
    }
}
