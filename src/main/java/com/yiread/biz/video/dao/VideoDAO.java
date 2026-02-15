package com.yiread.biz.video.dao;

import com.yiread.biz.video.domain.VideoDO;
import org.springframework.data.repository.Repository;

public interface VideoDAO extends Repository<VideoDO, Long> {

    VideoDO findById(long id);

    void save(VideoDO video);
}
