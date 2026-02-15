package com.yiread.infra.ai;

import lombok.Getter;
import org.springframework.ai.chat.prompt.ChatOptions;

@Getter
public class YiReadChatOptions implements ChatOptions {
    private final LlmType llmType;

    public YiReadChatOptions(LlmType llmType) {
        this.llmType = llmType;
    }

    @Override
    public String getModel() {
        return null;
    }

    @Override
    public Double getFrequencyPenalty() {
        return null;
    }

    @Override
    public Integer getMaxTokens() {
        return null;
    }

    @Override
    public Double getPresencePenalty() {
        return null;
    }

    @Override
    public java.util.List<String> getStopSequences() {
        return null;
    }

    @Override
    public Double getTemperature() {
        return null;
    }

    @Override
    public Integer getTopK() {
        return null;
    }

    @Override
    public Double getTopP() {
        return null;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends ChatOptions> T copy() {
        return (T) new YiReadChatOptions(this.llmType);
    }
}
