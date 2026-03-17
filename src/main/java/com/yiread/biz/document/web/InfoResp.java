package com.yiread.biz.document.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(name = "InfoResp", description = "文档信息响应")
public class InfoResp {
    
    @Schema(description = "文档ID（混淆后）")
    private String id;
    
    @Schema(description = "文档状态")
    private String status;
    
    @Schema(description = "文档标题")
    private String title;
    
    @Schema(description = "封面URL")
    private String coverUrl;
    
    @Schema(description = "文档下载URL（HTML）")
    private String downloadUrl;

    
    @Schema(description = "原始PDF直接访问URL")
    private String pdfUrl;
}
