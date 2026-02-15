package com.yiread.biz.document.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(name = "UploadStartReq", description = "开始上传请求")
public class UploadStartReq {
    @NotEmpty
    @Schema(description = "PDF哈希")
    private String pdfHash;
    @NotEmpty
    @Schema(description = "文档标题")
    private String title;
}
