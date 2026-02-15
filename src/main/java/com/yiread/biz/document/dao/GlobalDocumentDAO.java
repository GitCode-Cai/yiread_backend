package com.yiread.biz.document.dao;

import com.yiread.biz.document.domain.GlobalDocumentDO;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface GlobalDocumentDAO extends CrudRepository<GlobalDocumentDO, Long> {
    Optional<GlobalDocumentDO> findByHash(String pdfHash);

    List<GlobalDocumentDO> findAllByStatusAndTimeModifiedBefore(int status, Instant before);

    @Query("""
            select g from GlobalDocumentDO g
            where g.status = :status
              and (
                (g.lastParseAt is null and g.timeModified < :fallbackBefore)
                or (g.lastParseAt is not null and g.lastParseAt < :before)
              )
            """)
    List<GlobalDocumentDO> findParseRetryCandidates(int status, Instant before, Instant fallbackBefore);

    @Modifying
    @Transactional
    @Query("""
            update GlobalDocumentDO g
            set g.parseWorkerId = :workerId,
                g.lastParseAt = :now
            where g.id = :id
              and g.status = :status
              and (g.parseWorkerId is null or g.parseWorkerId = '')
            """)
    int lockForParse(long id, int status, Instant lockBefore, Instant now, String workerId);
}
