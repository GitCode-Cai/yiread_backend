package com.yiread.base.infra.domain;

import com.yiread.base.infra.dao.EnumInt;
import com.yiread.base.infra.dao.EnumIntAttributeConverter;
import jakarta.persistence.Converter;

public enum CommonStatus implements EnumInt<CommonStatus> {
    NORMAL(0),
    DELETED(-1),

    ;//
    private final int value;

    CommonStatus(int value) {
        this.value = value;
    }

    @Override
    public int intValue() {
        return this.value;
    }

    @Converter(autoApply = true)
    public static class _Converter extends EnumIntAttributeConverter<CommonStatus> {
        public _Converter() {
            super(CommonStatus.class);
        }
    }
}
