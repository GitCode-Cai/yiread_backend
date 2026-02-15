package com.yiread.biz.conversation.domain;

import com.yiread.base.infra.dao.EnumInt;

public enum MessageRoleType implements EnumInt<MessageRoleType> {
    SYSTEM,
    ASSISTANT,
    USER,
}