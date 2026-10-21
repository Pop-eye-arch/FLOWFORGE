
package com.flowforge.flowforge.repository;

import com.flowforge.flowforge.model.PullRequest;
import com.flowforge.flowforge.model.PullRequestStatus;
import com.flowforge.flowforge.model.Repo;
import com.flowforge.flowforge.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PullRequestRepository
        extends JpaRepository<PullRequest, Long> {

    List<PullRequest> findByRepoOrderByCreatedAtDesc(Repo repo);
    List<PullRequest> findByRepo_RepoIdOrderByCreatedAtDesc(Long repoId);
    List<PullRequest> findAllByOrderByCreatedAtDesc();
    List<PullRequest> findByStatusOrderByCreatedAtDesc(PullRequestStatus status);
    List<PullRequest> findByCreatedByOrderByCreatedAtDesc(User createdBy);
    long countByStatus(PullRequestStatus status);

}