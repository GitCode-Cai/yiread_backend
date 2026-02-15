package com.yiread.biz.document.infra;

import org.springframework.stereotype.Component;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.util.UUID;

@Component
public class DocumentParseWorkerIdProvider {
    private final String workerId;

    public DocumentParseWorkerIdProvider() {
        this.workerId = buildWorkerId();
    }

    public String workerId() {
        return this.workerId;
    }

    /**
     * 构建workerId
     * 用来给文件解释重试任务生成一个短一点的UUID(12位)(考虑后续优化复用)
     *
     * @return workerId
     */
    private String buildWorkerId() {
        UUID uuid = UUID.randomUUID();
        ByteBuffer buffer = ByteBuffer.allocate(16);
        buffer.putLong(uuid.getMostSignificantBits());
        buffer.putLong(uuid.getLeastSignificantBits());
        String base36 = new BigInteger(1, buffer.array()).toString(36);
        String padded = String.format("%12s", base36).replace(' ', '0');
        return padded.length() > 12 ? padded.substring(padded.length() - 12) : padded;
    }
}
