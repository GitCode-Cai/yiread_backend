package com.yiread.biz.document.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "UploadEndReq", description = "结束上传请求")
public class UploadEndReq {
    @Schema(description = "PDF哈希")
    private String pdfHash;
}
