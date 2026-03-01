package com.yiread.biz.friend.dao;

import com.yiread.biz.friend.domain.FriendApplyDO;
import com.yiread.biz.friend.domain.FriendApplyStatus;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface FriendApplyDAO extends Repository<FriendApplyDO, Long> {
    Optional<FriendApplyDO> findById(long id);

    Optional<FriendApplyDO> findByFromUserIdAndToUserId(String fromUserId, String toUserId);

    List<FriendApplyDO> findAllByToUserIdAndStatusOrderByIdDesc(String toUserId, FriendApplyStatus status);

    void save(FriendApplyDO friendApplyDO);

    void saveAndFlush(FriendApplyDO friendApplyDO);
}
