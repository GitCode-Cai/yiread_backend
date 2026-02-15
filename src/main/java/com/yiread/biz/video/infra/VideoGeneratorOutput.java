package com.yiread.biz.video.infra;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class VideoGeneratorOutput {
    private boolean done;
    private String progress;
    private String file;
}
