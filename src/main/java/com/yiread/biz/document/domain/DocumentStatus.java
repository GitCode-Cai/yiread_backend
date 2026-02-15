package com.yiread.biz.document.domain;

import com.yiread.base.infra.dao.EnumInt;
import com.yiread.base.infra.dao.EnumIntAttributeConverter;
import jakarta.persistence.Converter;

public enum DocumentStatus implements EnumInt<DocumentStatus> {
    DELETED(-1),
    NORMAL(0),
    UPLOADING(1),
    PARSING(2),
    PARSE_FAILED(3),
    ; //
    private final int value;

    DocumentStatus(int value) {
        this.value = value;
    }

    @Override
    public int intValue() {
        return this.value;
    }

    @Converter(autoApply = true)
    public static class _Converter extends EnumIntAttributeConverter<DocumentStatus> {
        public _Converter() {
            super(DocumentStatus.class);
        }
    }
}
