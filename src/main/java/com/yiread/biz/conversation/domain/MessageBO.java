package com.yiread.biz.conversation.domain;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@AllArgsConstructor
public class MessageBO {
    private long id;
    private long cid;
    private MessageRoleType role;
    private String text;
    private List<String> quoteList;
    private MessageAttachmentDO attachment;
    private List<MessageCitationRefDO> citations;
    private MessagePinStatus pinStatus;
    private Instant timePinned;
}
