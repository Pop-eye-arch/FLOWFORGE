
package com.flowforge.flowforge.repository;

import com.flowforge.flowforge.model.Repo;
import com.flowforge.flowforge.model.User;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RepoRepository extends JpaRepository<Repo, Long> {
    List<Repo> findByOwner(User owner);
}