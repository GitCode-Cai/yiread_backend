package com.yiread.biz.conversation.domain;

import com.yiread.base.infra.dao.JsonStored;
import com.yiread.base.infra.dao.JsonStoredArrayAttributeConverter;
import jakarta.persistence.Converter;
import lombok.Data;

@Data
public class MessageCitationRefDO implements JsonStored<MessageCitationRefDO> {
    private int tagId;
    private int page;
    private String text;

    @Converter(autoApply = true)
    public static class _Convertor extends JsonStoredArrayAttributeConverter<MessageCitationRefDO> {
        public _Convertor() {
            super(MessageCitationRefDO.class);
        }
    }
}
