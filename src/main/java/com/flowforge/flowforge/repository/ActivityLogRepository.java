
package com.flowforge.flowforge.repository;

import com.flowforge.flowforge.model.ActivityLog;
import com.flowforge.flowforge.model.Repo;
import com.flowforge.flowforge.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ActivityLogRepository
        extends JpaRepository<ActivityLog, Long> {

    List<ActivityLog> findTop15ByOrderByCreatedAtDesc();
    List<ActivityLog> findByRepoOrderByCreatedAtDesc(Repo repo);
    List<ActivityLog> findByUserOrderByCreatedAtDesc(User user);

}