package com.flowforge.flowforge.service;

import com.flowforge.flowforge.model.Branch;
import com.flowforge.flowforge.model.BranchStatus;
import com.flowforge.flowforge.model.Repo;
import com.flowforge.flowforge.model.User;
import com.flowforge.flowforge.repository.BranchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class BranchService {

    private final BranchRepository branchRepository;
    private final RepoService repoService;
    private final ActivityLogService activityLogService;

    public BranchService(BranchRepository branchRepository,
                         RepoService repoService,
                         ActivityLogService activityLogService) {
        this.branchRepository = branchRepository;
        this.repoService = repoService;
        this.activityLogService = activityLogService;
    }

    public List<Branch> getBranchesByRepo(Repo repo) {
        return branchRepository.findByRepo(repo);
    }

    public List<Branch> getBranchesByRepoId(Long repoId) {
        return branchRepository.findByRepo_RepoId(repoId);
    }

    public Branch getBranchById(Long branchId) {
        return branchRepository.findById(branchId)
                .orElseThrow(() -> new RuntimeException("Branch not found with ID: " + branchId));
    }

    // Creates a new branch in a repository after checking permissions and naming rules
    @Transactional
    public Branch createBranch(Long repoId, String branchName, BranchStatus status, User user) {
        Repo repo = repoService.getRepoById(repoId);

        // Rule 1: Cannot create branches if the repo has been archived
        if (repo.isArchived()) {
            throw new IllegalStateException("Cannot create branch in an archived repository.");
        }

        // Rule 2: User must be an owner, member, or Team Lead
        if (!repoService.isMemberOrOwner(repo, user)) {
            throw new SecurityException("You do not have access to create branches in this repository.");
        }

        if (branchName == null || branchName.trim().isEmpty()) {
            throw new IllegalArgumentException("Branch name cannot be empty.");
        }

        branchName = branchName.trim();

        // Rule 3: Enforce valid git branch naming convention (no spaces, special chars)
        if (!branchName.matches("^[a-zA-Z0-9/_.-]+$")) {
            throw new IllegalArgumentException("Invalid branch name. Use alphanumeric characters, slashes, dashes, or dots.");
        }

        // Rule 4: Prevent duplicate branch names in the same repo
        if (branchRepository.existsByRepoAndBranchName(repo, branchName)) {
            throw new IllegalArgumentException("A branch named '" + branchName + "' already exists in this repository.");
        }

        if (status == null) {
            status = BranchStatus.ACTIVE;
        }

        // Rule 5: Only managers can directly mark a branch as PROTECTED upon creation
        if (status == BranchStatus.PROTECTED && !repoService.canManageRepo(repo, user)) {
            status = BranchStatus.ACTIVE;
        }

        // Save the branch and record it in the activity feed
        Branch branch = new Branch(branchName, status, repo, user);
        branch = branchRepository.save(branch);

        activityLogService.log(user, repo, "BRANCH_CREATED", "Created branch '" + branchName + "' (" + status + ")");

        return branch;
    }

    // Toggles a branch between ACTIVE and PROTECTED status
    @Transactional
    public Branch toggleProtection(Long branchId, User user) {
        Branch branch = getBranchById(branchId);
        Repo repo = branch.getRepo();

        // Only managers (Team Lead or Owner/Maintainer) can change branch protection
        if (!repoService.canManageRepo(repo, user)) {
            throw new SecurityException("Only the repository owner or maintainers can change branch protection.");
        }

        // Flip status: ACTIVE <-> PROTECTED
        BranchStatus newStatus = (branch.getStatus() == BranchStatus.PROTECTED) ? BranchStatus.ACTIVE : BranchStatus.PROTECTED;
        branch.setStatus(newStatus);
        branch = branchRepository.save(branch);

        activityLogService.log(user, repo, "BRANCH_PROTECTION_UPDATED",
                "Branch '" + branch.getBranchName() + "' protection set to " + newStatus);

        return branch;
    }
}
