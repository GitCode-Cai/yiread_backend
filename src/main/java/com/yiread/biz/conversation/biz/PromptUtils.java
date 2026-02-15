package com.yiread.biz.conversation.biz;

import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import com.yiread.biz.conversation.domain.PromptType;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;

public class PromptUtils {

    public static String getPrompt(PromptType promptType) {
        try {
            String fileName = promptType.name().toLowerCase() + ".txt";
            ClassPathResource resource = new ClassPathResource("/prompt/" + fileName);
            return new String(resource.getInputStream().readAllBytes());
        }catch (Exception ex) {
            throw new YiReadException(ErrCodes.PROMPT_NOT_FOUND, promptType);
        }
    }

}
