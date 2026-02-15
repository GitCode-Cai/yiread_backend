package com.yiread.biz.document.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(name = "RenameReq", description = "文档重命名请求")
public class RenameReq {
    @NotEmpty
    @Schema(description = "文档ID（混淆后）")
    private String id;
    @NotEmpty
    @Size(min = 1, max = 100)
    @Schema(description = "新标题")
    private String title;
}
