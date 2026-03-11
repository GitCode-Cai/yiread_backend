package com.yiread.base.err;

public enum ErrCodes implements ErrCode {
    UNKNOWN(""),
    ILLEGAL_ARGUMENT("%s", ShowErrMsgToUser.YES),

    PROMPT_NOT_FOUND("%s"),

    GLOBAL_DOCUMENT_NOT_FOUND("全局文档 %s 不存在"),
    GLOBAL_DOCUMENT_UID_MISMATCH("全局文档 %s 的用户 id 不匹配。期望 %s 实际 %s"),
    GLOBAL_DOCUMENT_NOT_READY("全局文档 %s 状态不正确: %s"),
    GLOBAL_DOCUMENT_STORAGE_FAIL("存储全局文档 %s 失败 %s"),
    GLOBAL_DOCUMENT_DOWNLOAD_FAIL("全局文档下载 %s 失败"),
    GLOBAL_DOCUMENT_PARSE_FAIL("解析全局文档 %s 失败 %s"),
    GLOBAL_DOCUMENT_COVER_FAIL("上传全局文档封面 %s 失败 %s"),
    GLOBAL_PDF2HTML_SERVER_FAIL("pdf2html status %d"),

    RAG_SAVE_VECTOR_FAIL(""),
    RAG_SEARCH_VECTOR_FAIL(""),

    USER_DOCUMENT_NOT_FOUND("用户文档 %s 不存在"),
    USER_DOCUMENT_UID_MISMATCH("用户文档 %s 的用户 id 不匹配。期望 %s 实际 %s"),

    CONVERSATION_NOT_FOUND("%s"),
    CONVERSATION_USER_NOT_MATCH("%s"),

    MESSAGE_NOT_FOUND("消息 %s 不存在"),
    MESSAGE_ROLE_MISMATCH("消息 %s 的角色不匹配 %s"),

    ANNOTATION_NOT_EXIST("标注 %s 不存在"),
    ANNOTATION_UID_MISMATCH("标注 %s 的用户 id 不匹配。期望 %s 实际 %s"),

    NOTE_NOT_EXIST("便签 %s 不存在"),
    NOTE_UID_MISMATCH("便签 %s 的用户 id 不匹配。期望 %s 实际 %s"),
    NOTE_IMAGE_UPLOAD_FAIL("便签图片上传 %s 失败"),

    VIDEO_NOT_FOUND("视频 %s 不存在"),
    VIDEO_UID_MISMATCH("视频 %s 的用户 id 不匹配，期望 %s 实际 %s"),

    USER_INVITE_CODE_NOT_EXIST("邀请码 %s 不存在", ShowErrMsgToUser.YES),
    USER_STATUS_NOT_ACTIVE("您的账户已被冻结，请联系客服", ShowErrMsgToUser.YES),
    USER_NOT_EXIST("用户 %s 不存在"),
    USER_NOT_LOGIN("请先登录", ShowErrMsgToUser.YES),
    USER_TOKEN_QUOTA_NOT_FOUND("用户配额记录不存在. userId: %s, now: %s"),
    USER_TOKEN_QUOTA_EXCEED("您的额度已耗尽，请充值或联系客服", ShowErrMsgToUser.YES),
    VISIBILITY_HIDE_COOLDOWN_NOT_ELAPSED("设为公开后需等待24小时方可隐藏，请 %d 分钟后再试", ShowErrMsgToUser.YES),
    FRIEND_INVITE_TOKEN_INVALID("邀请链接无效或已过期", ShowErrMsgToUser.YES),
    FRIEND_APPLY_SELF_NOT_ALLOWED("不能添加自己为好友", ShowErrMsgToUser.YES),
    FRIEND_APPLY_NOT_FOUND("好友申请 %s 不存在"),
    FRIEND_APPLY_NO_PERMISSION("没有权限处理该好友申请", ShowErrMsgToUser.YES),
    FRIEND_APPLY_STATUS_INVALID("好友申请状态不合法: %s"),
    FRIEND_INVITER_NOT_AVAILABLE("邀请人不可用"),
    FRIEND_NOT_FRIEND("对方不是你的好友", ShowErrMsgToUser.YES),

    STORAGE_READ_ERROR("存储服务读取异常"),
    STORAGE_WRITE_ERROR("存储服务写入异常"),

    WX_LOGIN_ERROR("微信登录交互异常"),

    RAG_EMBEDDING_FAIL("文本向量化失败: %s"),
    RAG_QDRANT_UPSERT_FAIL("Qdrant 向量存储失败: %s"),
    RAG_QDRANT_SEARCH_FAIL("Qdrant 向量检索失败: %s"),
    RAG_INDEX_FAIL("文档索引失败: %s"),
    RAG_RERANK_FAIL("RAG 重排序失败: %s"),

    ; //
    private final String template;
    private final ShowErrMsgToUser showErrMsgToUser;

    ErrCodes(String template) {
        this(template, ShowErrMsgToUser.NO);
    }

    ErrCodes(String template, ShowErrMsgToUser showErrMsgToUser) {
        this.template = template;
        this.showErrMsgToUser = showErrMsgToUser;
    }

    @Override
    public String template() {
        return this.template;
    }

    @Override
    public ShowErrMsgToUser showErrMsgToUser() {
        return this.showErrMsgToUser;
    }
}
