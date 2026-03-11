package com.yiread.biz.annotation.domain;

import com.yiread.base.infra.dao.EnumInt;
import com.yiread.base.infra.dao.EnumIntAttributeConverter;
import jakarta.persistence.Converter;

public enum AnnotationType implements EnumInt<AnnotationType> {
    HIGHLIGHT(0),
    UNDERLINE(1),
    LINE(2),
    RECTANGLE(3),

    ;//
    private final int value;

    AnnotationType(int value) {
        this.value = value;
    }

    @Override
    public int intValue() {
        return this.value;
    }

    @Converter(autoApply = true)
    public static class _Converter extends EnumIntAttributeConverter<AnnotationType> {
        public _Converter() {
            super(AnnotationType.class);
        }
    }
}
