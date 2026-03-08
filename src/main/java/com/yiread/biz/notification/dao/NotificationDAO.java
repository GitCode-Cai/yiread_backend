package com.yiread.biz.notification.dao;

import com.yiread.biz.notification.domain.NotificationDO;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationDAO extends JpaRepository<NotificationDO, Long> {
    List<NotificationDO> findAllByToUserIdOrderByIdDesc(String toUserId);
}
