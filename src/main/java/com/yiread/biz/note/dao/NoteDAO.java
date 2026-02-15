package com.yiread.biz.note.dao;

import com.yiread.base.infra.domain.CommonStatus;
import com.yiread.biz.note.domain.NoteDO;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface NoteDAO extends Repository<NoteDO, Long> {

    Optional<NoteDO> findById(long id);

    List<NoteDO> findAllByUserDocIdAndStatusOrderByIdDesc(long userDocId, CommonStatus commonStatus);

    Optional<NoteDO> findByUserDocIdAndAnchorId(long userDocId, String anchor);

    void save(NoteDO noteDO);
}
