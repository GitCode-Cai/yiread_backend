package com.yiread.biz.conversation.biz;

import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import com.yiread.biz.conversation.dao.ConversationDAO;
import com.yiread.biz.conversation.domain.*;
import com.yiread.biz.document.biz.DocumentManager;
import com.yiread.infra.ai.AiOutput;
import com.yiread.infra.ai.AiProxy;
import com.yiread.infra.ai.LlmType;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.ai.chat.memory.repository.jdbc.JdbcChatMemoryRepository;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;

import java.util.*;

@Slf4j
@Component
public class ConversationManager {
    private final ConversationDAO conversationDAO;
    private final MessageManager messageManager;
    private final DocumentManager documentManager;
    private final AiProxy aiProxy;
    private final JdbcChatMemoryRepository chatMemoryRepository;

    public ConversationManager(ConversationDAO conversationDAO,
                               MessageManager messageManager,
                               DocumentManager documentManager,
                               AiProxy aiProxy,
                               JdbcChatMemoryRepository chatMemoryRepository) {
        this.conversationDAO = conversationDAO;
        this.messageManager = messageManager;
        this.documentManager = documentManager;
        this.aiProxy = aiProxy;
        this.chatMemoryRepository = chatMemoryRepository;
    }

    
    public List<ConversationBO> listConversationsAndCleanup(String userId, long userDocId, ConversationStatus status, String statusLabel) {
        
        this.documentManager.checkUserDocumentBelongsToUser(userId, userDocId);

        
        List<ConversationDO> conversationDOs = this.conversationDAO.findAllByUserDocIdAndStatusOrderByIdDesc(userDocId, status);
        
        List<Long> conversationIds = conversationDOs.stream()
                .map(ConversationDO::getId)
                .toList();
        
        if (conversationIds.isEmpty()) {
            return Collections.emptyList();
        }

        
        Map<Long, List<MessageBO>> conversationMessageMap = this.messageManager.listMessagesGroupedByConversationIds(conversationIds);
        
        Set<Long> nonEmptyConversationIds = new HashSet<>(conversationMessageMap.keySet());

        
        List<ConversationDO> emptyConversations = conversationDOs.stream()
                .filter(c -> !nonEmptyConversationIds.contains(c.getId()))
                .toList();
        
        if (!emptyConversations.isEmpty()) {
            emptyConversations.forEach(c -> c.setStatus(ConversationStatus.DELETED));
            this.conversationDAO.saveAll(emptyConversations);
            log.info("Soft-deleted {} empty {} conversations for userDocId={}", emptyConversations.size(), statusLabel, userDocId);
        }

        
        return conversationDOs.stream()
                .filter(c -> nonEmptyConversationIds.contains(c.getId()))
                .map(c -> new ConversationBO(
                        c.getId(),
                        userDocId,
                        c.getTitle(),
                        conversationMessageMap.getOrDefault(c.getId(), new ArrayList<>()))
                )
                .toList();
    }

    
    public ConversationBO getConversationOrThrow(String userId, long cId) {
        ConversationDO conversation = this.conversationDAO.findById(cId).orElseThrow(() -> new YiReadException(ErrCodes.CONVERSATION_NOT_FOUND, cId));
        if (conversation == null) {
            throw new YiReadException(ErrCodes.CONVERSATION_NOT_FOUND, cId);
        }
        if (!Objects.equals(conversation.getUserId(), userId)) {
            throw new YiReadException(ErrCodes.CONVERSATION_USER_NOT_MATCH, cId);
        }
        if (conversation.getStatus() == ConversationStatus.DELETED) {
            throw new YiReadException(ErrCodes.CONVERSATION_NOT_FOUND, cId);
        }

        List<MessageBO> messages = this.messageManager.listMessages(cId);

        return new ConversationBO(cId, conversation.getUserDocId(), conversation.getTitle(), messages);
    }

    
    public ConversationBO getConversationAndMessagesOrThrow(String userId, long cId) {
        return this.getConversationOrThrow(userId, cId);
    }

    
    public long createConversation(String userId, long userDocId) {
        this.documentManager.checkUserDocumentBelongsToUser(userId, userDocId);

        ConversationDO conversationDO = new ConversationDO();
        conversationDO.setStatus(ConversationStatus.ACTIVE);
        conversationDO.setUserId(userId);
        conversationDO.setUserDocId(userDocId);
        this.conversationDAO.save(conversationDO);

        return conversationDO.getId();
    }

    
    public void deleteConversation(String userId, long cId) {
        ConversationDO conversation = this.conversationDAO.findById(cId).orElseThrow(() -> new YiReadException(ErrCodes.CONVERSATION_NOT_FOUND, cId));
        if (conversation == null) {
            return;
        }
        if (!Objects.equals(conversation.getUserId(), userId)) {
            throw new YiReadException(ErrCodes.CONVERSATION_USER_NOT_MATCH, cId);
        }
        if (conversation.getStatus() == ConversationStatus.DELETED) {
            return;
        }

        conversation.setStatus(ConversationStatus.DELETED);
        this.conversationDAO.save(conversation);
        this.chatMemoryRepository.deleteByConversationId(String.valueOf(cId));
    }

    
    public void archiveConversation(String userId, long cId) {
        ConversationDO conversation = this.conversationDAO.findById(cId).orElseThrow(() -> new YiReadException(ErrCodes.CONVERSATION_NOT_FOUND, cId));
        if (conversation == null) {
            return;
        }
        if (!Objects.equals(conversation.getUserId(), userId)) {
            throw new YiReadException(ErrCodes.CONVERSATION_USER_NOT_MATCH, cId);
        }
        if (conversation.getStatus() == ConversationStatus.ARCHIVED) {
            return;
        }

        conversation.setStatus(ConversationStatus.ARCHIVED);
        this.conversationDAO.save(conversation);
    }

    
    public void restoreConversation(String userId, long cId) {
        ConversationDO conversation = this.conversationDAO.findById(cId).orElseThrow(() -> new YiReadException(ErrCodes.CONVERSATION_NOT_FOUND, cId));
        if (conversation == null) {
            return;
        }
        if (!Objects.equals(conversation.getUserId(), userId)) {
            throw new YiReadException(ErrCodes.CONVERSATION_USER_NOT_MATCH, cId);
        }
        if (conversation.getStatus() != ConversationStatus.ARCHIVED) {
            return;
        }

        conversation.setStatus(ConversationStatus.ACTIVE);
        this.conversationDAO.save(conversation);
    }

    
    public void updateTitle(String userId, long cId, String title) {
        ConversationDO conversation = this.conversationDAO.findById(cId)
                .orElseThrow(() -> new YiReadException(ErrCodes.CONVERSATION_NOT_FOUND, cId));
        if (!Objects.equals(conversation.getUserId(), userId)) {
            throw new YiReadException(ErrCodes.CONVERSATION_USER_NOT_MATCH, cId);
        }
        if (conversation.getStatus() == ConversationStatus.DELETED) {
            throw new YiReadException(ErrCodes.CONVERSATION_NOT_FOUND, cId);
        }

        String normalizedTitle = StringUtils.trimToNull(title);
        if (normalizedTitle == null) {
            throw new YiReadException(ErrCodes.ILLEGAL_ARGUMENT, "title cannot be empty");
        }

        conversation.setTitle(normalizedTitle);
        this.conversationDAO.save(conversation);
    }


    public String generateTitle(String userId, long cId, String userMessageText, String assistantMessageText) {
        try {
            ConversationDO conversation = this.conversationDAO.findById(cId).orElse(null);
            if (conversation == null) {
                return null;
            }
            if (!Objects.equals(conversation.getUserId(), userId)) {
                return null;
            }
            if (StringUtils.isNotBlank(conversation.getTitle())) {
                return conversation.getTitle();
            }

            
            String systemPrompt = PromptUtils.getPrompt(PromptType.TITLE);
            List<Message> messages = List.of(
                    new SystemMessage(systemPrompt),
                    new UserMessage("用户问题:\n" + userMessageText + "\n\n助手回答:\n" + assistantMessageText)
            );
            
            AiOutput output = this.aiProxy.callAiAndWait(LlmType.GEMINI_25_FLASH, messages);
            String title = output == null ? null : output.text();
            if (StringUtils.isBlank(title)) {
                return null;
            }
            title = title.trim();

            
            ConversationDO latest = this.conversationDAO.findById(cId).orElse(null);
            if (latest == null) {
                return null;
            }
            if (StringUtils.isNotBlank(latest.getTitle())) {
                return latest.getTitle();
            }
            latest.setTitle(title);
            this.conversationDAO.save(latest);
            return title;
        } catch (Exception ex) {
            log.error("Generate conversation title failed for conversation {}", cId, ex);
            return null;
        }
    }

    public void increaseConversationTokenUsed(long cId, int tokenUsed) {
        if (tokenUsed <= 0) {
            return;
        }
        try {
            this.conversationDAO.incrementTokenUsedById(cId, tokenUsed);
        } catch (Exception ex) {
            log.error("Increase conversation token used failed, cId={}, tokenUsed={}", cId, tokenUsed, ex);
        }
    }

}
