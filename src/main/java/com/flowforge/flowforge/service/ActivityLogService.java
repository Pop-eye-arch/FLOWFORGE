package com.flowforge.flowforge.service;

import com.flowforge.flowforge.model.ActivityLog;
import com.flowforge.flowforge.model.Repo;
import com.flowforge.flowforge.model.User;
import com.flowforge.flowforge.repository.ActivityLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ActivityLogService {

    private final ActivityLogRepository activityLogRepository;

    public ActivityLogService(ActivityLogRepository activityLogRepository) {
        this.activityLogRepository = activityLogRepository;
    }

    @Transactional
    public ActivityLog log(User user, Repo repo, String action, String details) {
        ActivityLog log = new ActivityLog(user, repo, action, details);
        return activityLogRepository.save(log);
    }

    public List<ActivityLog> getRecentActivities() {
        return activityLogRepository.findTop15ByOrderByCreatedAtDesc();
    }

    public List<ActivityLog> getRepoActivities(Repo repo) {
        return activityLogRepository.findByRepoOrderByCreatedAtDesc(repo);
    }
}
