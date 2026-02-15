package com.yiread.infra.ai;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.model.StreamingChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

@Component
public class OpenRouterStreamingChatModel implements StreamingChatModel, ChatModel {
    public static final String META_REASONING = "yiread_reasoning";
    public static final String META_TOKEN_USED = "yiread_token_used";

    private final AiProxy aiProxy;

    public OpenRouterStreamingChatModel(AiProxy aiProxy) {
        this.aiProxy = aiProxy;
    }

    @NonNull
    @Override
    public ChatResponse call(Prompt prompt) {
        LlmType llmType = resolveLlmType(prompt.getOptions());
        List<Message> messages = prompt.getInstructions();
        AiOutput output = this.aiProxy.callAiAndWait(llmType, messages);
        return toChatResponse(output);
    }

    @NonNull
    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
        LlmType llmType = resolveLlmType(prompt.getOptions());
        List<Message> messages = prompt.getInstructions();
        return this.aiProxy.callAiStream(llmType, messages)
                .map(this::toChatResponse);
    }

    private ChatResponse toChatResponse(AiOutput aiOutput) {
        AssistantMessage assistantMessage = AssistantMessage.builder()
                .content(aiOutput.text())
                .properties(Map.of(
                        META_REASONING, aiOutput.reasoning(),
                        META_TOKEN_USED, aiOutput.tokenCount()
                ))
                .toolCalls(List.of())
                .media(List.of())
                .build();
        Generation generation = new Generation(assistantMessage);
        return new ChatResponse(List.of(generation));
    }

    private LlmType resolveLlmType(ChatOptions options) {
        if (options instanceof YiReadChatOptions yiReadChatOptions) {
            LlmType llmType = yiReadChatOptions.getLlmType();
            if (llmType != null) {
                return llmType;
            }
        }
        return LlmType.GEMINI_25_PRO;
    }
}
