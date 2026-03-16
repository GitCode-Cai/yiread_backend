package com.yiread.biz.document.dao;

import com.yiread.biz.document.domain.UserDocumentDO;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserDocumentDAO extends CrudRepository<UserDocumentDO, Long> {
    Optional<UserDocumentDO> findByUserIdAndGlobalDocId(String userId, long globalDocId);

    List<UserDocumentDO> findAllByUserIdAndStatusNotOrderByTimeCreatedDesc(String userId, int status);

    List<UserDocumentDO> findAllByUserIdInAndStatusNot(Collection<String> userIds, int status);

    List<UserDocumentDO> findAllByGlobalDocIdAndUserIdInAndStatusNot(long globalDocId, Collection<String> userIds, int status);

    @Modifying
    @Transactional
    @Query("update UserDocumentDO u set u.status = :status where u.globalDocId = :globalDocId and u.status != -1")
    void updateAllStatusByGlobalDocId(long globalDocId, int status);

    @Modifying
    @Transactional
    @Query("update UserDocumentDO u set u.docUrl = :docUrl, u.coverUrl = :coverUrl where u.globalDocId = :globalDocId")
    void updateAllParsedDataByGlobalDocId(long globalDocId, String docUrl, String coverUrl);

    @Modifying
    @Transactional
    @Query("delete from UserDocumentDO u where u.status = :status and u.timeModified < :before")
    int deleteAllByStatusAndTimeModifiedBefore(int status, Instant before);

    @Modifying
    @Transactional
    @Query("delete from UserDocumentDO u where u.globalDocId = :globalDocId")
    void deleteAllByGlobalDocId(long globalDocId);
}
