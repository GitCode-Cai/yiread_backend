package com.yiread.biz.conversation.biz;

import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import com.yiread.biz.conversation.dao.ConversationDAO;
import com.yiread.biz.conversation.dao.ConversationMessageDAO;
import com.yiread.biz.conversation.domain.*;
import com.yiread.biz.document.domain.Chunk;
import com.yiread.biz.video.domain.VideoDO;
import com.yiread.infra.storage.StorageProxy;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.content.Media;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Component
public class MessageManager {
    private static final Pattern CITATION_TAG_PATTERN = Pattern.compile("⟦(\\d+)⟧");

    private final ConversationDAO conversationDAO;
    private final ConversationMessageDAO conversationMessageDAO;
    private final StorageProxy storageProxy;

    public MessageManager(ConversationDAO conversationDAO, ConversationMessageDAO conversationMessageDAO, StorageProxy storageProxy) {
        this.conversationDAO = conversationDAO;
        this.conversationMessageDAO = conversationMessageDAO;
        this.storageProxy = storageProxy;
    }

    public List<MessageBO> listMessages(long cId) {
        return this.conversationMessageDAO.findAllByConversationId(cId).stream()
                .map(this::toMessageBO)
                .toList();
    }

    public Map<Long, List<MessageBO>> listMessagesGroupedByConversationIds(List<Long> cIds) {
        if (cIds == null || cIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return this.conversationMessageDAO.findAllByConversationIdIn(cIds).stream()
                .map(this::toMessageBO)
                .collect(Collectors.groupingBy(MessageBO::getCid));
    }

    public List<MessageBO> listPinnedMessages(String userId, long cId) {
        this.checkConversationBelongsToUser(userId, cId);

        return this.conversationMessageDAO.findAllByConversationIdAndAndPinStatusOrderByTimePinnedDesc(cId, MessagePinStatus.PINNED).stream()
                .map(this::toMessageBO)
                .toList();
    }

    public void pinMessage(String userId, long messageId) {
        ConversationMessageDO message = this.conversationMessageDAO.findById(messageId)
                .orElseThrow(() -> new YiReadException(ErrCodes.MESSAGE_NOT_FOUND, messageId));
        if (message.getRole() != MessageRoleType.ASSISTANT) {
            throw new YiReadException(ErrCodes.MESSAGE_ROLE_MISMATCH, messageId, message.getRole());
        }

        this.checkConversationBelongsToUser(userId, message.getConversationId());

        message.setPinStatus(MessagePinStatus.PINNED);
        message.setTimePinned(Instant.now());
        this.conversationMessageDAO.save(message);
    }

    public void unpinMessage(String userId, long messageId) {
        ConversationMessageDO message = this.conversationMessageDAO.findById(messageId).orElse(null);
        if (message == null) {
            log.info("Message {} not found, idempotent success", messageId);
            return;
        }

        this.checkConversationBelongsToUser(userId, message.getConversationId());

        message.setPinStatus(MessagePinStatus.NORMAL);
        message.setTimePinned(null);
        this.conversationMessageDAO.save(message);
    }

    public void appendUserMessage(String userId, long cId, long userDocId, UserMessage userMessage, List<String> userQuoteList) {
        ConversationMessageDO userMessageDO = new ConversationMessageDO();
        userMessageDO.setConversationId(cId);
        userMessageDO.setRole(MessageRoleType.USER);
        userMessageDO.setText(userMessage.getText());
        userMessageDO.setQuoteList(this.toMessageQuoteList(userQuoteList));
        userMessageDO.setAttachment(this.buildConversationMessageAttachment(userId, userDocId, cId, userMessage));

        this.conversationMessageDAO.save(userMessageDO);
    }

    public ConversationMessageDO appendAssisantMessage(long cId, String assistantText, List<Chunk> ragContext, MessageAttachmentDO attachment) {
        List<MessageCitationRefDO> ragRefs = this.parseRagRefs(assistantText, ragContext);
        ConversationMessageDO assistantMessageDO = new ConversationMessageDO();
        assistantMessageDO.setConversationId(cId);
        assistantMessageDO.setRole(MessageRoleType.ASSISTANT);
        assistantMessageDO.setText(assistantText);
        assistantMessageDO.setCitations(ragRefs);
        assistantMessageDO.setAttachment(attachment);

        this.conversationMessageDAO.save(assistantMessageDO);
        return assistantMessageDO;
    }

    public long saveVideoStartMessages(String userId, long cId, long userDocId, UserMessage userMessage, VideoDO video) {
        ConversationMessageDO userMessageDO = new ConversationMessageDO();
        userMessageDO.setConversationId(cId);
        userMessageDO.setRole(MessageRoleType.USER);
        userMessageDO.setText(userMessage.getText());
        userMessageDO.setQuoteList(Collections.emptyList());
        userMessageDO.setAttachment(this.buildConversationMessageAttachment(userId, userDocId, cId, userMessage));

        ConversationMessageDO assistantMessageDO = new ConversationMessageDO();
        assistantMessageDO.setConversationId(cId);
        assistantMessageDO.setRole(MessageRoleType.ASSISTANT);
        assistantMessageDO.setText(video.getProgress());
        assistantMessageDO.setAttachment(new MessageAttachmentDO() {{
            setVideoId(video.getId());
        }});
        assistantMessageDO.setCitations(Collections.emptyList());

        this.conversationMessageDAO.saveAll(List.of(userMessageDO, assistantMessageDO));
        return assistantMessageDO.getId();
    }

    public void updateMessage(ConversationMessageDO message) {
        this.conversationMessageDAO.save(message);
    }

    public void updateVideoMessage(long messagId, VideoDO video) {
        ConversationMessageDO videoStartMessage = this.conversationMessageDAO.findById(messagId).orElseThrow(() -> new YiReadException(ErrCodes.MESSAGE_NOT_FOUND, messagId));
        videoStartMessage.getAttachment().setVideoStatus(video.getStatus());
        videoStartMessage.getAttachment().setVideoProgress(video.getProgress());
        videoStartMessage.getAttachment().setVideoUrl(video.getUrl());
        this.conversationMessageDAO.save(videoStartMessage);
    }

    public void saveVideoFinishMessage(long cId, VideoDO video) {
        ConversationMessageDO assistantMessageDO = new ConversationMessageDO();
        assistantMessageDO.setConversationId(cId);
        assistantMessageDO.setRole(MessageRoleType.ASSISTANT);
        assistantMessageDO.setText("视频已生成");
        assistantMessageDO.setAttachment(new MessageAttachmentDO() {{
            setVideoId(video.getId());
            setVideoStatus(video.getStatus());
            setVideoProgress(video.getProgress());
            setVideoUrl(video.getUrl());
        }});
        assistantMessageDO.setCitations(Collections.emptyList());

        this.conversationMessageDAO.save(assistantMessageDO);
    }


    public List<MessageCitationRefDO> parseRagRefs(String answer, List<Chunk> ragContext) {
        if (answer == null || answer.isEmpty() || ragContext == null || ragContext.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Integer> tags = new TreeSet<>();
        Matcher matcher = CITATION_TAG_PATTERN.matcher(answer);
        while (matcher.find()) {
            try {
                tags.add(Integer.parseInt(matcher.group(1)));
            } catch (Exception ex) {
                log.error("parse citation tag failed {}", answer, ex);
            }
        }

        return tags.stream()
                .filter(tagId -> tagId > 0 && tagId <= ragContext.size())
                .map(tagId -> {
                    MessageCitationRefDO ragRefDO = new MessageCitationRefDO();
                    ragRefDO.setTagId(tagId);
                    ragRefDO.setPage(ragContext.get(tagId - 1).page());
                    ragRefDO.setText(ragContext.get(tagId - 1).text());
                    return ragRefDO;
                })
                .toList();
    }

    private MessageBO toMessageBO(ConversationMessageDO m) {
        return new MessageBO(
                m.getId(),
                m.getConversationId(),
                m.getRole(),
                m.getText(),
                this.toQuoteTextList(m.getQuoteList()),
                ObjectUtils.defaultIfNull(m.getAttachment(), new MessageAttachmentDO()),
                ObjectUtils.defaultIfNull(m.getCitations(), Collections.emptyList()),
                m.getPinStatus(),
                m.getTimePinned());
    }

    private MessageAttachmentDO buildConversationMessageAttachment(String userId, long userDocId, long cId, UserMessage userMessage) {
        List<String> imageUrls = new ArrayList<>();
        for (Media media : userMessage.getMedia()) {
            String storagePath = "conversation/" + userId + "/" + userDocId + "/" + cId + "/" + UUID.randomUUID() + "." + media.getMimeType().getSubtype();
            String imageUrl = this.storageProxy.uploadFile(storagePath, media.getDataAsByteArray(), media.getMimeType().toString());
            imageUrls.add(imageUrl);
        }

        return new MessageAttachmentDO() {{
            setImageUrls(imageUrls);
        }};
    }

    private List<MessageQuoteDO> toMessageQuoteList(List<String> quoteList) {
        if (quoteList == null || quoteList.isEmpty()) {
            return Collections.emptyList();
        }
        return quoteList.stream()
                .filter(StringUtils::isNotBlank)
                .map(String::trim)
                .map(text -> {
                    MessageQuoteDO quoteDO = new MessageQuoteDO();
                    quoteDO.setQuote(text);
                    return quoteDO;
                })
                .toList();
    }

    private List<String> toQuoteTextList(List<MessageQuoteDO> quoteList) {
        if (quoteList == null || quoteList.isEmpty()) {
            return Collections.emptyList();
        }
        return quoteList.stream()
                .map(MessageQuoteDO::getQuote)
                .filter(StringUtils::isNotBlank)
                .toList();
    }

    private void checkConversationBelongsToUser(String userId, long cId) {
        ConversationDO conversation = this.conversationDAO.findById(cId)
                .orElseThrow(() -> new YiReadException(ErrCodes.CONVERSATION_NOT_FOUND, cId));
        if (!Objects.equals(conversation.getUserId(), userId)) {
            throw new YiReadException(ErrCodes.CONVERSATION_USER_NOT_MATCH, cId);
        }
        if (conversation.getStatus() == ConversationStatus.DELETED) {
            throw new YiReadException(ErrCodes.CONVERSATION_NOT_FOUND, cId);
        }
    }
}
