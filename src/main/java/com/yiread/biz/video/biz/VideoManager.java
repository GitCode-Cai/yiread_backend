package com.yiread.biz.video.biz;

import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import com.yiread.biz.conversation.biz.MessageManager;
import com.yiread.biz.conversation.domain.ConversationMessageDO;
import com.yiread.biz.video.dao.VideoDAO;
import com.yiread.biz.video.domain.VideoDO;
import com.yiread.biz.video.domain.VideoStatus;
import com.yiread.biz.video.infra.VideoGeneratorProcess;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

@Component
@AllArgsConstructor
public class VideoManager {
    private final VideoDAO videoDAO;
    private final MessageManager messageManager;
    private final Map<Long, VideoGeneratorProcess> processes = new ConcurrentHashMap<>();

    public VideoDO getVideoOrThrow(String userId, long videoId) {
        VideoDO video = this.videoDAO.findById(videoId);
        if (video == null) {
            throw new YiReadException(ErrCodes.VIDEO_NOT_FOUND, videoId);
        }
        if (!Objects.equals(video.getUserId(), userId)) {
            throw new YiReadException(ErrCodes.VIDEO_UID_MISMATCH, videoId, video.getUserId(), userId);
        }

        return video;
    }

    public VideoDO create(String userId, long cId, String text, List<String> images, ConversationMessageDO videoStartMessage) {
        VideoDO video = new VideoDO();
        video.setStatus(VideoStatus.WAITING);
        video.setUserId(userId);
        video.setConversationId(cId);
        video.setProgress("正在生成讲解视频...");
        video.setUrl("");
        this.videoDAO.save(video);
        long videoId = video.getId();

        VideoGeneratorProcess process = new VideoGeneratorProcess();
        process.start(videoId, text, images, output -> {
            if (!output.isDone()) {
                video.setProgress(output.getProgress());
                this.videoDAO.save(video);

                videoStartMessage.getAttachment().setVideoProgress(output.getProgress());
                this.messageManager.updateMessage(videoStartMessage);
            } else {
                video.setStatus(VideoStatus.DONE);
                video.setProgress(output.getProgress());
                video.setUrl("https://yiread.oss-cn-shanghai.aliyuncs.com/etc/demo.mp4");
                this.videoDAO.save(video);

                videoStartMessage.setText("视频已生成");
                videoStartMessage.getAttachment().setVideoStatus(video.getStatus());
                videoStartMessage.getAttachment().setVideoProgress(video.getProgress());
                videoStartMessage.getAttachment().setVideoUrl(video.getUrl());
                this.messageManager.updateMessage(videoStartMessage);

                this.messageManager.appendAssisantMessage(cId, "视频已生成", null, videoStartMessage.getAttachment());
            }
        });
        this.processes.put(videoId, process);

        return video;
    }

    public List<VideoDO> status(String userId, List<Long> videoIds) {
        // TODO 改成批量
        return videoIds.stream().map(id -> this.getVideoOrThrow(userId, id)).toList();
    }

    public void cancel(String userId, long videoId) {
        VideoDO video = this.getVideoOrThrow(userId, videoId);
        if (video.getStatus() == VideoStatus.CANCELED) {
            return;
        }

        VideoGeneratorProcess process = this.processes.get(videoId);
        if (process != null) {
            process.terminate();
        }

        video.setStatus(VideoStatus.CANCELED);
        this.videoDAO.save(video);
    }
}
