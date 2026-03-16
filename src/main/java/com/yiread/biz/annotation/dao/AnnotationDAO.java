package com.yiread.biz.annotation.dao;

import com.yiread.base.infra.domain.CommonStatus;
import com.yiread.biz.annotation.domain.AnnotationDO;
import org.springframework.data.repository.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AnnotationDAO extends Repository<AnnotationDO, Long> {

    Optional<AnnotationDO> findById(long id);

    List<AnnotationDO> findAllByUserDocIdInAndStatusOrderByIdDesc(Collection<Long> userDocIds, CommonStatus status);

    void save(AnnotationDO annotationDO);
}
