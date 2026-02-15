package com.yiread.biz.note.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(name = "CreateResp", description = "创建笔记响应")
public class CreateResp {
    @NotEmpty
    @Schema(description = "笔记ID（混淆后）")
    private String noteId;
}
