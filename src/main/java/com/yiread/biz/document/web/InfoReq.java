package com.yiread.biz.document.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(name = "InfoReq", description = "文档信息请求")
public class InfoReq {
    @NotEmpty
    @Schema(description = "文档ID（混淆后）")
    private String id;
}
