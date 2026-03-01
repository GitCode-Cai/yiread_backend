package com.yiread.biz.friend.dao;

import com.yiread.biz.friend.domain.FriendRelationDO;
import org.springframework.data.repository.Repository;

import java.util.List;

public interface FriendRelationDAO extends Repository<FriendRelationDO, Long> {
    boolean existsByUserAIdAndUserBId(String userAId, String userBId);

    List<FriendRelationDO> findAllByUserAIdOrUserBIdOrderByIdDesc(String userAId, String userBId);

    void save(FriendRelationDO friendRelationDO);

    void saveAndFlush(FriendRelationDO friendRelationDO);
}
