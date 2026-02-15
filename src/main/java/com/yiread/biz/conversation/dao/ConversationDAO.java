package com.yiread.biz.conversation.dao;

import com.yiread.biz.conversation.domain.ConversationDO;
import com.yiread.biz.conversation.domain.ConversationStatus;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.repository.CrudRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface ConversationDAO extends CrudRepository<ConversationDO, Long> {

    List<ConversationDO> findAllByUserDocIdAndStatusOrderByIdDesc(long userDocId, ConversationStatus status);

    @Modifying
    @Transactional
    @Query(value = "UPDATE t_conversation SET token_used = token_used + :tokenUsed WHERE id = :id", nativeQuery = true)
    int incrementTokenUsedById(@Param("id") long id, @Param("tokenUsed") int tokenUsed);
}
