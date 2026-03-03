package com.yiread.biz.user.dao;

import com.yiread.biz.user.domain.UserStudyVisibilityDO;
import com.yiread.biz.user.domain.UserStudyVisibilityId;
import org.springframework.data.repository.Repository;

import java.util.Collection;
import java.util.List;

public interface UserStudyVisibilityDAO extends Repository<UserStudyVisibilityDO, UserStudyVisibilityId> {

    List<UserStudyVisibilityDO> findAllByUserIdInAndPeriodIn(Collection<String> userIds, Collection<String> periods);

}
