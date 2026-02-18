package com.yiread.biz.video.infra;

import com.yiread.infra.videogen.VideoGenClient;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;

import java.util.Map;
import java.util.Timer;
import java.util.TimerTask;
import java.util.function.Consumer;

@Slf4j
public class VideoGeneratorProcess {
    private final VideoGenClient videoGenClient;
    private final long videoId;
    private final Timer timer;

    public VideoGeneratorProcess(VideoGenClient videoGenClient, long videoId) {
        this.videoGenClient = videoGenClient;
        this.videoId = videoId;
        this.timer = new Timer("t-videogen-" + videoId, true);
    }

    public void start(String text, Consumer<VideoGeneratorOutput> processor) {
        this.videoGenClient.start(videoId, text);

        Map<String, String> mdcContext = MDC.getCopyOfContextMap();
        this.timer.schedule(new TimerTask() {
            @Override
            public void run() {
                MDC.setContextMap(mdcContext);

                VideoGenClient.VideoGenProgress status = videoGenClient.status(videoId);
                if (status.done()) {
                    processor.accept(new VideoGeneratorOutput(true, status.progress(), videoGenClient.download(videoId)));
                    timer.cancel();
                } else {
                    processor.accept(new VideoGeneratorOutput(false, status.progress(), null));
                }

                MDC.clear();
            }
        }, 0, 10000);
    }

    public void terminate() {
        this.videoGenClient.stop(videoId);
        this.timer.cancel();
    }

    public record VideoGeneratorOutput(
            boolean done,
            String progress,
            byte[] videoBytes) {
    }
}
