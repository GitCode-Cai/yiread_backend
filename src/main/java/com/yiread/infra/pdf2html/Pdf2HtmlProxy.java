package com.yiread.infra.pdf2html;

import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Slf4j
@Component
public class Pdf2HtmlProxy {
    private final URI converterUri;
    private final RestTemplate restTemplate;

    public Pdf2HtmlProxy(@Value("${pdf2html.host}") String host, @Value("${pdf2html.port}") String port, RestTemplate restTemplate) {
        this.converterUri = URI.create("http://" + host + ":" + port + "/conv");
        this.restTemplate = restTemplate;
    }

    public Map<String, byte[]> convert(String urlPrefix, byte[] pdfBytes) throws IOException, InterruptedException {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("url", urlPrefix);
        body.add("file", new ByteArrayResource(pdfBytes) {
            @Override
            public String getFilename() {
                return "file.pdf";
            }
        });

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        // 发送请求并保存响应
        log.info("pdf2html request: curl -X POST {}", converterUri);
        byte[] response = this.restTemplate.postForObject(converterUri, new HttpEntity<>(body, headers), byte[].class);
        if (response == null) {
            throw new YiReadException(ErrCodes.GLOBAL_PDF2HTML_SERVER_FAIL, "response is null");
        }

        // 在内存中解压
        Map<String, byte[]> result = new HashMap<>();

        try (ByteArrayInputStream bais = new ByteArrayInputStream(response);
             ZipInputStream zis = new ZipInputStream(bais)) {

            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }

                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                byte[] buffer = new byte[1024];
                int len;
                while ((len = zis.read(buffer)) != -1) {
                    baos.write(buffer, 0, len);
                }

                result.put(entry.getName(), baos.toByteArray());
                log.info("pdf2html entry: {}", entry.getName());
            }
        }

        return result;
    }
}
