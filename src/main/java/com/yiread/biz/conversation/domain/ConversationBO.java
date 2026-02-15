package com.yiread.biz.conversation.domain;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class ConversationBO {
    private long id;
    private long userDocId;
    private String title;
    private List<MessageBO> messages;
}
