
package com.flowforge.flowforge.repository;

import com.flowforge.flowforge.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository
        extends JpaRepository<Notification, Long> {

}