package com.yiread.biz.conversation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import org.apache.commons.lang3.StringUtils;
import java.util.List;

@Data
@Schema(name = "ExplainReq", description = "讲解请求")
public class ExplainReq {
    @NotEmpty
    @Schema(description = "对话ID（混淆后）")
    private String cid;
    @Min(0)
    @Max(2)
    @Schema(description = "讲解模式：0-标准，1-入门，2-专家", allowableValues = {"0", "1", "2"})
    private int mode;
    @Schema(description = "文本内容（可选）")
    private String text;
    @Schema(description = "图片URL列表（可选）")
    private List<String> images;

    @AssertTrue(message = "text or image is required")
    public boolean validateTextOrImage() {
        return StringUtils.isNotEmpty(text) 
            || (images != null && !images.isEmpty());
    }
}
