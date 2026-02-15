package com.yiread.infra.ai;

public record AiOutput(
        String text,
        int tokenCount,
        String reasoning
) {
}
