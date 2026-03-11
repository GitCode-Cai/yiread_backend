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
     * 文档下载 url（HTML 转换版本，兼容旧版）
     */
    @Schema(description = "文档下载URL（HTML）")
    private String downloadUrl;

    /**
     * 原始 PDF 的直接访问 URL，用于 EmbedPDF 客户端渲染
     */
    @Schema(description = "原始PDF直接访问URL")
    private String pdfUrl;
}
