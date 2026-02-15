package com.yiread.biz.video.infra;

import com.alibaba.fastjson.JSON;
import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import lombok.extern.slf4j.Slf4j;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.util.List;
import java.util.function.Consumer;

@Slf4j
public class VideoGeneratorProcess {
    private static final String[] COMMAND = {"java", "-jar", "placeholder.jar"};

    private Process process;
    private Thread processThread;

    public void start(long videoId, String text, List<String> images, Consumer<VideoGeneratorOutput> processor) {
        if (true) {
            // mock
            this.processThread = new Thread(() -> {
                try {
                    for (int i = 0; i < 100; i++) {
                        Thread.sleep(1000);
                        log.info("video generator progress " + i + "%");
                        processor.accept(new VideoGeneratorOutput(false, i + "%", null));
                    }
                    Thread.sleep(1000);
                    log.info("video generator done");
                    processor.accept(new VideoGeneratorOutput(true, "讲解视频生成成功", null));
                } catch (Exception ex) {
                    log.error("video generator error", ex);
                }
            }, "t-video-generator-" + videoId);
            this.processThread.start();
            return;
        }

        if (this.processThread != null) {
            throw new IllegalStateException("process is running");
        }

        this.processThread = new Thread(() -> {
            try {
                String[] command = new String[COMMAND.length + 1];
                System.arraycopy(COMMAND, 0, command, 0, COMMAND.length);
                command[COMMAND.length] = String.valueOf(videoId);

                this.process = Runtime.getRuntime().exec(command);
                var stdout = new BufferedReader(new InputStreamReader(this.process.getInputStream()));

                while (true) {
                    String line = stdout.readLine();
                    VideoGeneratorOutput output = JSON.parseObject(line, VideoGeneratorOutput.class);
                    processor.accept(output);
                }
            } catch (Exception ex) {
                log.error("video generator error", ex);
            }
        }, "t-video-generator-" + videoId);
    }

    public void terminate() {
        if (this.processThread == null) {
            return;
        }

        this.process.destroy();
    }
}
