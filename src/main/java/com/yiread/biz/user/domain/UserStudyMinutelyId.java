package com.yiread.biz.user.domain;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserStudyMinutelyId implements Serializable {
    private String userId;
    private LocalDateTime bucketMinute;
}
