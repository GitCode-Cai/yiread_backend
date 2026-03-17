package com.yiread.biz.conversation.domain;

import com.yiread.base.infra.dao.EnumInt;
import com.yiread.base.infra.dao.EnumIntAttributeConverter;
import jakarta.persistence.Converter;

public enum ConversationStatus implements EnumInt<ConversationStatus> {
    DELETED(-1),    
    ACTIVE(0),      
    ARCHIVED(1),    
    ; 
    private final int value;

    ConversationStatus(int value) {
        this.value = value;
    }

    @Override
    public int intValue() {
        return this.value;
    }

    @Converter(autoApply = true)
    public static class _Converter extends EnumIntAttributeConverter<ConversationStatus> {
        public _Converter() {
            super(ConversationStatus.class);
        }
    }
}

