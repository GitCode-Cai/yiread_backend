package com.yiread.biz.friend.domain;

import com.yiread.base.infra.dao.EnumInt;
import com.yiread.base.infra.dao.EnumIntAttributeConverter;
import jakarta.persistence.Converter;

public enum FriendApplyStatus implements EnumInt<FriendApplyStatus> {
    PENDING(0),
    ACCEPTED(1),
    REJECTED(2),
    ; //
    private final int value;

    FriendApplyStatus(int value) {
        this.value = value;
    }

    @Override
    public int intValue() {
        return this.value;
    }

    @Converter(autoApply = true)
    public static class _Converter extends EnumIntAttributeConverter<FriendApplyStatus> {
        public _Converter() {
            super(FriendApplyStatus.class);
        }
    }
}
