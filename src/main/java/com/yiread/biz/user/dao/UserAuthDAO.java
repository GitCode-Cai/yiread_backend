package com.yiread.biz.user.dao;

import com.yiread.biz.user.domain.UserAuthDO;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.Repository;

import java.util.Optional;

public interface UserAuthDAO extends Repository<UserAuthDO, Long> {

    Optional<UserAuthDO> findByOuterId(String outerId);

    void saveAndFlush(UserAuthDO userAuthDO);
}
