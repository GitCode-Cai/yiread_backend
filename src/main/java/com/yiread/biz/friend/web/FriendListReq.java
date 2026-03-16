package com.yiread.biz.friend.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "FriendListReq", description = "好友列表请求")
public class FriendListReq {
    @Schema(description = "文档ID（混淆后）；传入时仅返回共同拥有该书的好友")
    private String docId;
}
