package com.yiread.biz.user.dao;

import com.yiread.biz.user.domain.UserTokenQuotaDO;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.Repository;

import java.time.Instant;
import java.util.Optional;

public interface UserTokenQuotaDAO extends Repository<UserTokenQuotaDO, Long> {
    @Query("""
             SELECT u FROM UserTokenQuotaDO u WHERE u.userId = :userId
             AND :now BETWEEN u.periodStart AND u.periodEnd
            """)
    Optional<UserTokenQuotaDO> findByUserIdAndPeriod(String userId, Instant now);

    void saveAndFlush(UserTokenQuotaDO userTokenQuotaDO);
}
