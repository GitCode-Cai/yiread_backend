package com.yiread.biz.conversation.dao;

import com.yiread.biz.conversation.domain.ConversationMessageDO;
import com.yiread.biz.conversation.domain.MessagePinStatus;
import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface ConversationMessageDAO extends CrudRepository<ConversationMessageDO, Long> {

    List<ConversationMessageDO> findAllByConversationId(long conversationId);

    List<ConversationMessageDO> findAllByConversationIdIn(List<Long> conversationIds);

    
    List<ConversationMessageDO> findAllByConversationIdAndAndPinStatusOrderByTimePinnedDesc(long conversationId, MessagePinStatus pinStatus);
}
