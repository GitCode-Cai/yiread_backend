package com.yiread.biz.annotation.dao;

import com.yiread.base.infra.domain.CommonStatus;
import com.yiread.biz.annotation.domain.AnnotationDO;
import org.springframework.data.repository.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AnnotationDAO extends Repository<AnnotationDO, Long> {

    Optional<AnnotationDO> findById(long id);

    List<AnnotationDO> findAllByUserDocIdAndStatusOrderByIdDesc(long userDocId, CommonStatus status);

    List<AnnotationDO> findAllByIdIn(Collection<Long> ids);

    List<AnnotationDO> findAllByUserDocIdInAndStatusAndSelectedTextIsNotNull(Collection<Long> userDocIds, CommonStatus status);

    void save(AnnotationDO annotationDO);
}
