package com.yiread.biz.conversation.domain;

import com.yiread.base.infra.dao.JsonStored;
import com.yiread.base.infra.dao.JsonStoredAttributeConverter;
import com.yiread.biz.video.domain.VideoStatus;
import jakarta.persistence.Converter;
import lombok.Data;

import java.util.List;

@Data
public class MessageAttachmentDO implements JsonStored<MessageAttachmentDO> {
    private List<String> imageUrls;
    private Long videoId;
    private VideoStatus videoStatus;
    private String videoProgress;
    private String videoUrl;

    @Converter(autoApply = true)
    public static class _Converter extends JsonStoredAttributeConverter<MessageAttachmentDO> {
        public _Converter() {
            super(MessageAttachmentDO.class);
        }
    }
}
