package com.yiread.biz.video.biz;

import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import com.yiread.biz.conversation.biz.MessageManager;
import com.yiread.biz.conversation.domain.ConversationMessageDO;
import com.yiread.biz.conversation.domain.MessageAttachmentDO;
import com.yiread.biz.video.dao.VideoDAO;
import com.yiread.biz.video.domain.VideoDO;
import com.yiread.biz.video.domain.VideoStatus;
import com.yiread.biz.video.infra.VideoGeneratorProcess;
import com.yiread.infra.storage.StorageProxy;
import com.yiread.infra.videogen.VideoGenClient;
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
    private final VideoGenClient videoGenClient;
    private final StorageProxy storageProxy;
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

    public VideoDO create(String userId, long cId, String text, ConversationMessageDO videoStartMessage) {
        VideoDO video = new VideoDO();
        video.setStatus(VideoStatus.WAITING);
        video.setUserId(userId);
        video.setConversationId(cId);
        video.setProgress("正在生成讲解视频...");
        video.setUrl("");
        this.videoDAO.save(video);
        long videoId = video.getId();
        String storagePath = "videos/" + userId + "/" + cId + "/" + videoId + ".mp4";

        VideoGeneratorProcess process = new VideoGeneratorProcess(this.videoGenClient, videoId);
        String[] prevProgress = {null};
        process.start(text, output -> {
            if (!output.done()) {
                if (!Objects.equals(prevProgress[0], output.progress())) {
                    video.setProgress(output.progress());
                    this.videoDAO.save(video);

                    videoStartMessage.setAttachment(new MessageAttachmentDO());
                    videoStartMessage.getAttachment().setVideoId(videoId);
                    videoStartMessage.getAttachment().setVideoStatus(VideoStatus.PROCESSING);
                    videoStartMessage.getAttachment().setVideoProgress(output.progress());
                    this.messageManager.updateMessage(videoStartMessage);

                    prevProgress[0] = output.progress();
                }
            } else if (output.error()) {
                video.setStatus(VideoStatus.CANCELED);
                this.videoDAO.save(video);

                video.setStatus(VideoStatus.CANCELED);
                video.setProgress(output.progress());
                this.videoDAO.save(video);

                videoStartMessage.setText("视频生成失败");
                videoStartMessage.getAttachment().setVideoStatus(video.getStatus());
                videoStartMessage.getAttachment().setVideoProgress(video.getProgress());
                videoStartMessage.getAttachment().setVideoUrl(video.getUrl());
                this.messageManager.updateMessage(videoStartMessage);
            } else {
                String videoUrl = this.storageProxy.uploadFile(storagePath, output.videoBytes(), "video/mp4");

                video.setStatus(VideoStatus.DONE);
                video.setProgress(output.progress());
                video.setUrl(videoUrl);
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
