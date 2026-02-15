package com.yiread.biz.document.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(name = "UploadCancelReq", description = "取消上传请求")
public class UploadCancelReq {
    @NotEmpty
    @Schema(description = "文档ID（混淆后）")
    private String id;
}
