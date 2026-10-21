
package com.flowforge.flowforge.repository;

import com.flowforge.flowforge.model.Repo;
import com.flowforge.flowforge.model.User;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface RepoRepository extends JpaRepository<Repo, Long> {
    List<Repo> findByOwner(User owner);
    List<Repo> findByArchived(boolean archived);

    @Query("SELECT DISTINCT r FROM Repo r LEFT JOIN RepositoryMember rm ON rm.repo = r WHERE r.owner = :user OR rm.user = :user")
    List<Repo> findAccessibleRepos(@Param("user") User user);
}