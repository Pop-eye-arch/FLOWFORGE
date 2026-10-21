
package com.flowforge.flowforge.repository;

import com.flowforge.flowforge.model.Repo;
import com.flowforge.flowforge.model.RepositoryMember;
import com.flowforge.flowforge.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RepositoryMemberRepository
        extends JpaRepository<RepositoryMember, Long> {

    List<RepositoryMember> findByRepo(Repo repo);
    List<RepositoryMember> findByUser(User user);
    Optional<RepositoryMember> findByRepoAndUser(Repo repo, User user);
    boolean existsByRepoAndUser(Repo repo, User user);
    void deleteByRepoAndUser(Repo repo, User user);

}