package com.yiread.biz.note.dao;

import com.yiread.biz.note.domain.NoteVideoDO;
import org.springframework.data.repository.Repository;

import java.util.List;

public interface NoteVideoDAO extends Repository<NoteVideoDO, Long> {

    List<NoteVideoDO> findAllByNoteIdIn(List<Long> noteIds);

    void deleteAllByNoteId(long noteId);

    void deleteAllByNoteIdIn(List<Long> noteIds);

    void save(NoteVideoDO noteVideo);
}
