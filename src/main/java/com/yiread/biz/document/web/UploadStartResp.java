package com.yiread.biz.document.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(name = "UploadStartResp", description = "开始上传响应")
public class UploadStartResp {
    @Schema(description = "是否需要上传")
    private boolean transfer;
    @Schema(description = "文档ID（混淆后）")
    private String id;
    @Schema(description = "上传URL")
    private String url;
}
