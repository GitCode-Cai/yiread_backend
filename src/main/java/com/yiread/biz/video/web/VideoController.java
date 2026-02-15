package com.yiread.biz.video.web;

import com.yiread.base.result.IdObfuscateUtils;
import com.yiread.base.result.Result;
import com.yiread.base.web.RequestInfo;
import com.yiread.biz.video.biz.VideoManager;
import com.yiread.biz.video.domain.VideoDO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(value = "/video", consumes = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "video", description = "视频生成接口")
@AllArgsConstructor
public class VideoController {
    private final VideoManager videoManager;

    @PostMapping("/status")
    @Operation(summary = "查询视频状态", description = "批量查询视频生成状态")
    public Result<StatusResp> status(@RequestBody @Valid StatusReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        List<Long> videoIds = req.getVideoIds().stream().map(IdObfuscateUtils::parseVideoId).toList();

        List<VideoDO> videos = this.videoManager.status(userId, videoIds);

        return Result.success(new StatusResp(videos.stream()
                .map(v -> new StatusResp.VideoStatusDTO(
                        IdObfuscateUtils.obfuscateVideoId(v.getId()),
                        v.getStatus().name(),
                        v.getProgress(),
                        v.getUrl()))
                .toList()));
    }

    @PostMapping("/cancel")
    @Operation(summary = "取消视频任务", description = "取消视频生成任务")
    public Result<Void> cancel(@RequestBody @Valid CancelReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long videoId = IdObfuscateUtils.parseVideoId(req.getVideoId());

        this.videoManager.cancel(userId, videoId);
        return Result.success();
    }
}
