package com.yiread.biz.user.dao;

import com.yiread.biz.user.domain.UserStudyVisibilityDO;
import org.springframework.data.repository.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserStudyVisibilityDAO extends Repository<UserStudyVisibilityDO, Long> {

    List<UserStudyVisibilityDO> findAllByUserIdInAndStatScopeIn(Collection<String> userIds, Collection<String> statScopes);

    Optional<UserStudyVisibilityDO> findByUserIdAndStatScope(String userId, String statScope);

    UserStudyVisibilityDO saveAndFlush(UserStudyVisibilityDO visibilityDO);

}
