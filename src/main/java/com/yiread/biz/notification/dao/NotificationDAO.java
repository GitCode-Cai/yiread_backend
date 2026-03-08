package com.yiread.biz.notification.dao;

import com.yiread.biz.notification.domain.NotificationDO;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface NotificationDAO extends JpaRepository<NotificationDO, Long> {
    List<NotificationDO> findAllByToUserIdOrderByIdDesc(String toUserId);

    // 统计未读数
    long countByToUserIdAndReadFalse(String toUserId);

    // 一键全部已读
    @Modifying
    @Transactional
    @Query("UPDATE NotificationDO n SET n.read = true WHERE n.toUserId = :toUserId AND n.read = false")
    void markAllAsRead(@Param("toUserId") String toUserId);

    // 单条已读（带 toUserId 防止越权）
    @Modifying
    @Transactional
    @Query("UPDATE NotificationDO n SET n.read = true WHERE n.id = :id AND n.toUserId = :toUserId AND n.read = false")
    int markOneAsRead(@Param("id") long id, @Param("toUserId") String toUserId);
}
