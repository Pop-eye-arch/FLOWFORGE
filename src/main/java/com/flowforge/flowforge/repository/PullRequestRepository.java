
package com.flowforge.flowforge.repository;

import com.flowforge.flowforge.model.PullRequest;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PullRequestRepository
        extends JpaRepository<PullRequest, Long> {

}