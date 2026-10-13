
package com.flowforge.flowforge.repository;

import com.flowforge.flowforge.model.RepositoryMember;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositoryMemberRepository
        extends JpaRepository<RepositoryMember, Long> {

}