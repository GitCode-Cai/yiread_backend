package com.yiread.biz.video.domain;

import com.yiread.base.infra.dao.EnumInt;
import com.yiread.base.infra.dao.EnumIntAttributeConverter;
import jakarta.persistence.Converter;
import lombok.Getter;

@Getter
public enum VideoStatus implements EnumInt<VideoStatus> {
    DELETED(-1),
    WAITING(1),
    PROCESSING(2),
    DONE(3),
    CANCELED(-2),

    PLAYER(9999), // 可播放状态，与前端的约定用于标识卡片类型，不是实际的数据库状态

    ; //

    private final int value;

    VideoStatus(int value) {
        this.value = value;
    }

    @Converter(autoApply = true)
    public static class _Converter extends EnumIntAttributeConverter<VideoStatus> {
        public _Converter() {
            super(VideoStatus.class);
        }
    }
}
