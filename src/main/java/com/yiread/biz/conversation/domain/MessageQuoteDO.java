package com.yiread.biz.conversation.domain;

import com.yiread.base.infra.dao.JsonStored;
import com.yiread.base.infra.dao.JsonStoredArrayAttributeConverter;
import jakarta.persistence.Converter;
import lombok.Data;

@Data
public class MessageQuoteDO implements JsonStored<MessageQuoteDO> {
    private String quote;

    @Converter(autoApply = true)
    public static class _Converter extends JsonStoredArrayAttributeConverter<MessageQuoteDO> {
        public _Converter() {
            super(MessageQuoteDO.class);
        }
    }
}
