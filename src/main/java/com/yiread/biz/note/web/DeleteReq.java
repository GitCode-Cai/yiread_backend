package com.yiread.biz.note.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(name = "DeleteReq", description = "删除笔记请求")
public class DeleteReq {
    @NotEmpty
    @Schema(description = "笔记ID（混淆后）")
    private String noteId;
}
