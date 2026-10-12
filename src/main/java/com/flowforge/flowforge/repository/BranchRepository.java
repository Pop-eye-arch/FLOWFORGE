
package com.flowforge.flowforge.repository;

import com.flowforge.flowforge.model.Branch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BranchRepository extends JpaRepository<Branch, Long> {

    List<Branch> findByRepo_RepoId(Long repoId);

}