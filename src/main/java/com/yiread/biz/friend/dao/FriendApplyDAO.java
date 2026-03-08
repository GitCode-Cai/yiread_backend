package com.yiread.biz.friend.dao;

import com.yiread.biz.friend.domain.FriendApplyDO;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface FriendApplyDAO extends Repository<FriendApplyDO, Long> {
    Optional<FriendApplyDO> findById(long id);

    @Query("SELECT a FROM FriendApplyDO a WHERE a.id IN :ids")
    List<FriendApplyDO> findAllByIdIn(List<Long> ids);

    Optional<FriendApplyDO> findByFromUserIdAndToUserId(String fromUserId, String toUserId);

    List<FriendApplyDO> findAllByToUserIdOrderByIdDesc(String toUserId);

    List<FriendApplyDO> findAllByFromUserIdOrderByIdDesc(String fromUserId);

    void save(FriendApplyDO friendApplyDO);

    void saveAndFlush(FriendApplyDO friendApplyDO);
}
