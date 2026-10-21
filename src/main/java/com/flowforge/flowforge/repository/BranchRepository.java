
package com.flowforge.flowforge.repository;

import com.flowforge.flowforge.model.Branch;
import com.flowforge.flowforge.model.Repo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BranchRepository extends JpaRepository<Branch, Long> {

    List<Branch> findByRepo_RepoId(Long repoId);
    List<Branch> findByRepo(Repo repo);
    Optional<Branch> findByRepoAndBranchName(Repo repo, String branchName);
    boolean existsByRepoAndBranchName(Repo repo, String branchName);

}