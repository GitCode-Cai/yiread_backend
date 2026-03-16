package com.yiread.biz.document.dao;

import com.yiread.biz.document.domain.PdfParagraphDO;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface PdfParagraphDAO extends CrudRepository<PdfParagraphDO, Long> {

    List<PdfParagraphDO> findAllByGlobalDocIdOrderByPageIndexAscParagraphIndexAsc(long globalDocId);

    @Modifying
    @Transactional
    void deleteAllByGlobalDocId(long globalDocId);
}
