package com.yiread.biz.conversation.domain;

import com.yiread.infra.ai.LlmType;
import org.apache.commons.lang3.StringUtils;

import java.util.Locale;

public enum ChatMode {
    FAST,
    THINK,
    PRO;

    public static ChatMode fromNullable(String value) {
        if (StringUtils.isBlank(value)) {
            return FAST;
        }
        return switch (value.trim().toLowerCase(Locale.ROOT)) {
            case "fast" -> FAST;
            case "think" -> THINK;
            case "pro" -> PRO;
            default -> throw new IllegalArgumentException("Invalid chatMode");
        };
    }

    public static boolean isValidOrBlank(String value) {
        if (StringUtils.isBlank(value)) {
            return true;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        return "fast".equals(normalized)
                || "think".equals(normalized)
                || "pro".equals(normalized);
    }

    public LlmType toLlmType() {
        return switch (this) {
            case FAST -> LlmType.GEMINI_25_FLASH;
            case THINK -> LlmType.GEMINI_25_PRO;
            case PRO -> LlmType.GEMINI_31_PRO_PREVIEW;
        };
    }
}
