package com.yiread.biz.user.domain;

import com.yiread.base.infra.dao.EnumInt;

public enum UserStatusType implements EnumInt<UserStatusType> {
    ACTIVE,
    FROZEN,
}
