package com.yiread.infra.ai;

import lombok.Getter;

@Getter
public enum LlmType {
    GEMINI_25_PRO("google/gemini-2.5-pro"),
    GEMINI_25_FLASH("google/gemini-2.5-flash"),
    GEMINI_31_PRO_PREVIEW("google/gemini-3.1-pro-preview"),
    CLAUDE_35_SONNET("anthropic/claude-3.5-sonnet");

    private final String modelName;

    LlmType(String modelName) {
        this.modelName = modelName;
    }

}
