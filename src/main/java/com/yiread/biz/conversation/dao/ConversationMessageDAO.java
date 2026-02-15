package com.yiread.biz.conversation.dao;

import com.yiread.biz.conversation.domain.ConversationMessageDO;
import com.yiread.biz.conversation.domain.MessagePinStatus;
import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface ConversationMessageDAO extends CrudRepository<ConversationMessageDO, Long> {

    List<ConversationMessageDO> findAllByConversationId(long conversationId);

    List<ConversationMessageDO> findAllByConversationIdIn(List<Long> conversationIds);

    /**
     * 查询某对话下的所有置顶消息，按置顶时间倒序
     */
    List<ConversationMessageDO> findAllByConversationIdAndAndPinStatusOrderByTimePinnedDesc(long conversationId, MessagePinStatus pinStatus);
}
