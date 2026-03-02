package com.yiread.biz.user.domain;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserStudyDailyId implements Serializable {
    private String userId;
    private LocalDate studyDate;
}
