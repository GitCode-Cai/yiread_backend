package com.yiread.biz.user.domain;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserStudyVisibilityId implements Serializable {
    private String userId;
    private String period;
}
