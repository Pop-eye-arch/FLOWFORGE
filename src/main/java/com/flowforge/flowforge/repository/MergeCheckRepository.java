
package com.flowforge.flowforge.repository;

import com.flowforge.flowforge.model.MergeCheck;
import com.flowforge.flowforge.model.PullRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MergeCheckRepository
        extends JpaRepository<MergeCheck, Long> {

    List<MergeCheck> findByPullRequestOrderByCheckedAtDesc(PullRequest pullRequest);

}