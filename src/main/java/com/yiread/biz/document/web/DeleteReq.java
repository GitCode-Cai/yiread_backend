package com.yiread.biz.document.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(name = "DeleteReq", description = "删除文档请求")
public class DeleteReq {
    @NotEmpty
    @Schema(description = "文档ID（混淆后）")
    private String id;
}
