package com.yiread.biz.user.dao;

import com.yiread.biz.user.domain.UserStudyDailyDO;
import com.yiread.biz.user.domain.UserStudyDailyId;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface UserStudyDailyDAO extends Repository<UserStudyDailyDO, UserStudyDailyId> {

    Optional<UserStudyDailyDO> findByUserIdAndStudyDate(String userId, LocalDate studyDate);

    @Query("SELECT s.userId, SUM(s.studySeconds) FROM UserStudyDailyDO s " +
            "WHERE s.userId IN :userIds AND s.studyDate >= :startDate " +
            "GROUP BY s.userId")
    List<Object[]> sumStudySecondsSince(@Param("userIds") List<String> userIds,
                                        @Param("startDate") LocalDate startDate);

    @Query("SELECT s.userId, SUM(s.studySeconds) FROM UserStudyDailyDO s " +
            "WHERE s.userId IN :userIds GROUP BY s.userId")
    List<Object[]> sumAllStudySeconds(@Param("userIds") List<String> userIds);

    void saveAndFlush(UserStudyDailyDO dailyDO);
}
