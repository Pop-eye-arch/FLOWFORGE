
package com.flowforge.flowforge.repository;

import com.flowforge.flowforge.model.ActivityLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActivityLogRepository
        extends JpaRepository<ActivityLog, Long> {

}