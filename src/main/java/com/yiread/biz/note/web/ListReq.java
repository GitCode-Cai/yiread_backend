package com.yiread.biz.note.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(name = "ListReq", description = "笔记列表请求")
public class ListReq {
    @NotEmpty
    @Schema(description = "文档ID（混淆后）")
    private String docId;
}
