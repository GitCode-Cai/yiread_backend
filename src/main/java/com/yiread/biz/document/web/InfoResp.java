package com.yiread.biz.document.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(name = "InfoResp", description = "文档信息响应")
public class InfoResp {
    /**
     * 文档id
     */
    @Schema(description = "文档ID（混淆后）")
    private String id;
    /**
     * 文档状态
     */
    @Schema(description = "文档状态")
    private String status;
    /**
     * 文档标题
     */
    @Schema(description = "文档标题")
    private String title;
    /**
     * 封面url
     */
    @Schema(description = "封面URL")
    private String coverUrl;
    /**
     * 文档下载 url
     */
    @Schema(description = "文档下载URL")
    private String downloadUrl;
}
