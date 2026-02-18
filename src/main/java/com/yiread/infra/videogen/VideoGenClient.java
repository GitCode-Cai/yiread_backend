package com.yiread.infra.videogen;

import com.alibaba.fastjson.JSON;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Slf4j
@Component
public class VideoGenClient {
    private final String videoGenStartUrl;
    private final String videoGenStatusUrl;
    private final String videoGenDownloadUrl;
    private final String videoGenStopUrl;
    private final RestTemplate restTemplate;

    public VideoGenClient(@Value("${videogen.host}") String host, @Value("${videogen.port}") int port, RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
        this.videoGenStartUrl = "http://" + host + ":" + port + "/start";
        this.videoGenStatusUrl = "http://" + host + ":" + port + "/status?videoId={videoId}";
        this.videoGenDownloadUrl = "http://" + host + ":" + port + "/download?videoId={videoId}";
        this.videoGenStopUrl = "http://" + host + ":" + port + "/stop?videoId={videoId}";
    }

    public void start(long videoId, String text) {
        log.info("start video. videoId: {}, text: {}", videoId, text);
        this.restTemplate.postForObject(this.videoGenStartUrl, JSON.toJSONString(Map.of(
                "videoId", videoId,
                "text", text
        )), byte[].class);
    }

    public VideoGenProgress status(long videoId) {
        log.info("get video status, videoId: {}", videoId);
        var result = this.restTemplate.getForObject(this.videoGenStatusUrl, Map.class, videoId);
        log.info("get video status, videoId: {} {}", videoId, result);
        return new VideoGenProgress(
                (Boolean) result.get("done"),
                (String) result.get("progress")
        );
    }

    public record VideoGenProgress(
            boolean done,
            String progress
    ) {
    }

    public byte[] download(long videoId) {
        log.info("download video. videoId: {}", videoId);
        return this.restTemplate.getForObject(this.videoGenDownloadUrl, byte[].class, videoId);
    }

    public void stop(long videoId) {
        log.info("stop video. videoId: {}", videoId);
        this.restTemplate.getForObject(this.videoGenStopUrl, String.class, videoId);
    }
}
