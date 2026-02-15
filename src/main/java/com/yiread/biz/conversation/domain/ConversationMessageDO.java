package com.yiread.biz.conversation.domain;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;
import java.util.List;

@Data
@Entity
@Table(name = "t_conversation_message")
public class ConversationMessageDO {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;
    @Column(insertable = false, updatable = false)
    @Generated(event = EventType.INSERT)
    private Instant timeCreated;
    @Column(insertable = false, updatable = false)
    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    private Instant timeModified;

    @Column(nullable = false)
    private long conversationId;
    @Column(nullable = false)
    private MessageRoleType role;
    @Column(nullable = false)
    private String text;
    @Column(nullable = false)
    private MessageAttachmentDO attachment;
    @Column
    private List<MessageQuoteDO> quoteList;
    @Column
    private List<MessageCitationRefDO> citations;

    @Column(nullable = false)
    private MessagePinStatus pinStatus;
    @Column
    private Instant timePinned;
}
