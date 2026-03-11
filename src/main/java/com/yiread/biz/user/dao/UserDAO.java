package com.yiread.biz.user.dao;


import com.yiread.biz.user.domain.UserDO;
import org.springframework.data.repository.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserDAO extends Repository<UserDO, String> {
    Optional<UserDO> findById(String id);

    List<UserDO> findAllByIdIn(Collection<String> ids);

    Optional<UserDO> findByInviteCode(String inviteCode);

    void saveAndFlush(UserDO userDO);
}
