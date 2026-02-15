package com.yiread.biz.document.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
@Schema(name = "ListResp", description = "文档列表响应")
public class ListResp {
    @Schema(description = "文档列表")
    List<InfoResp> documents;
}
