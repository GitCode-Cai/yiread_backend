package com.yiread.biz.note.biz;

import com.alibaba.fastjson.JSONObject;
import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import com.yiread.base.infra.domain.CommonStatus;
import com.yiread.biz.note.domain.NoteDO;
import com.yiread.biz.note.dao.NoteDAO;
import com.yiread.biz.document.biz.DocumentManager;
import com.yiread.infra.storage.StorageProxy;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

@Slf4j
@Component
public class NoteManager {
    private static final String DELETED_PREFIX = "d]";

    @Resource
    private NoteDAO noteDAO;
    @Resource
    private DocumentManager documentManager;
    @Resource
    private StorageProxy storageProxy;

    private String normalizeContent(String content) {
        return content == null ? "" : content;
    }

    private NoteDO getNoteOrThrow(String userId, long noteId) {
        NoteDO note = this.noteDAO.findById(noteId).orElseThrow(() -> new YiReadException(ErrCodes.NOTE_NOT_EXIST, noteId));

        // 校验文档归属，确保当前用户可操作该便签
        if (!Objects.equals(note.getUserId(), userId)) {
            throw new YiReadException(ErrCodes.NOTE_UID_MISMATCH, noteId, note.getUserId(), userId);
        }

        return note;
    }

    /**
     * 列出文档下的所有便签
     */
    public List<NoteDO> listNotes(String userId, long userDocId) {
        // 校验当前客户与传入的客户文档关系
        this.documentManager.checkUserDocumentBelongsToUser(userId, userDocId);

        return this.noteDAO.findAllByUserDocIdAndStatusOrderByIdDesc(userDocId, CommonStatus.NORMAL);
    }

    /**
     * 创建便签
     */
    public long createNote(String userId, long userDocId, String anchorId, JSONObject anchor, String content, String color) {
        // 校验当前客户与传入的客户文档关系
        this.documentManager.checkUserDocumentBelongsToUser(userId, userDocId);

        // 校验当前锚点是否存在，没有则创建
        NoteDO note = this.noteDAO.findByUserDocIdAndAnchorId(userDocId, anchorId).orElse(null);
        if (note != null) {
            return note.getId();
        }

        note = new NoteDO();
        note.setUserId(userId);
        note.setUserDocId(userDocId);
        note.setStatus(CommonStatus.NORMAL);
        note.setAnchorId(anchorId);
        note.setAnchor(anchor);
        note.setContent(this.normalizeContent(content));
        note.setColor(color);
        this.noteDAO.save(note);

        return note.getId();
    }

    /**
     * 修改便签
     */
    public void updateNote(String userId, long noteId, String content, JSONObject anchor, String color) {
        NoteDO note = this.getNoteOrThrow(userId, noteId);
        note.setContent(this.normalizeContent(content));
        if (anchor != null) {
            note.setAnchor(anchor);
        }
        if (color != null) {
            note.setColor(color);
        }
        this.noteDAO.save(note);
    }

    /**
     * 删除便签
     */
    public void deleteNote(String userId, long noteId) {
        NoteDO note = this.getNoteOrThrow(userId, noteId);

        // 幂等
        if (note.getStatus() == CommonStatus.DELETED) {
            return;
        }

        // 校验文档归属，确保当前用户可操作该便签
        if (!Objects.equals(note.getUserId(), userId)) {
            throw new YiReadException(ErrCodes.NOTE_UID_MISMATCH, noteId, note.getUserId(), userId);
        }

        note.setStatus(CommonStatus.DELETED);
        note.setAnchorId(DELETED_PREFIX + System.currentTimeMillis() + "-" + note.getAnchorId());
        this.noteDAO.save(note);
    }
}
