package com.yiread.biz.video.dao;

import com.yiread.biz.video.domain.VideoDO;
import org.springframework.data.repository.Repository;

import java.util.List;

public interface VideoDAO extends Repository<VideoDO, Long> {

    VideoDO findById(long id);

    List<VideoDO> findAllByIdIn(List<Long> ids);

    void save(VideoDO video);
}
