package com.yiread;

import com.yiread.biz.conversation.biz.ChatManager;
import com.yiread.biz.conversation.domain.ChatMode;
import com.yiread.biz.conversation.domain.ExplainMode;
import com.yiread.biz.document.biz.DocumentManager;
import com.yiread.biz.document.dao.GlobalDocumentDAO;
import com.yiread.infra.storage.StorageProxy;
import jakarta.annotation.Resource;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

@RestController
public class TestController {
    @Resource
    private DocumentManager documentManager;
    @Resource
    private GlobalDocumentDAO globalDocumentDAO;
    @Resource
    private ChatManager chatManager;
    @Resource
    private StorageProxy storageProxy;

    @RequestMapping("/end")
    public String end(String hash) {
        String userId = this.globalDocumentDAO.findByHash(hash).orElseThrow().getUploadUserId();
        this.documentManager.endUploadGlobalDocument(userId, hash);
        return "ok";
    }

    @RequestMapping("/explain")
    public String explain() {
        this.chatManager.explain("484f25ad-2dc7-45e4-809b-23b20a471e82", 1448,
                "The remainder of the paper will introduce necessary background, give aconceptual overview of the key results, and oﬀer a comparison to related prior work. Concretely,Section 2 provides an overview of the necessary background and results from quantum complexitytheory used in this work. Section 3 describes our ﬁrst main series of results: exact and approximate",
                null, ExplainMode.STANDARD, ChatMode.FAST);
        return "ok";
    }

    @RequestMapping("/storage")
    public void storage() throws IOException {
        System.out.println(this.storageProxy.buildFileUploadUrl("etc/test.txt"));
        this.storageProxy.uploadFile("etc/test.txt", "hello world".getBytes(StandardCharsets.UTF_8), "text/plain");
        this.storageProxy.uploadFile("etc/test.png", new File("/Users/ng/Downloads/pika.png"), "image/png");
        this.storageProxy.uploadFile("etc/test.png", new File("/Users/ng/Downloads/pika." + MediaType.IMAGE_PNG.getSubtype()), MediaType.IMAGE_PNG.toString());
        this.storageProxy.uploadFile("test/conversation/398/45/5a4b6e4d-160a-44d5-b691-6fab9cdd651c", new File("/Users/ng/Downloads/pika.png"), MediaType.IMAGE_PNG.toString());
        byte[] bytes = this.storageProxy.downloadFile(this.storageProxy.buildFileDownloadUrl("etc/test.txt")).readAllBytes();
        System.out.println(new String(bytes, StandardCharsets.UTF_8));
    }
}
