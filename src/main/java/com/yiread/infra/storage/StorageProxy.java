package com.yiread.infra.storage;

import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.ObjectCannedACL;
import software.amazon.awssdk.services.s3.model.PutObjectAclRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Duration;

@Component
@Slf4j
public class StorageProxy {
    private final String storageCdnPrefix;
    private final String storageBucket;
    private final S3Presigner s3Presigner;
    private final S3Client s3Client;

    public StorageProxy(@Value("${storage.cdn.prefix}") String storageCdnPrefix,@Value("${storage.bucket}") String storageBucket, S3Presigner s3Presigner, S3Client s3Client) {
        this.storageCdnPrefix = storageCdnPrefix;
        this.storageBucket = storageBucket;
        this.s3Presigner = s3Presigner;
        this.s3Client = s3Client;
    }

    
    public String buildFileUploadUrl(String storagePath) {
        try {
            return this.s3Presigner.presignPutObject(PutObjectPresignRequest.builder()
                            .putObjectRequest(PutObjectRequest.builder()
                                    .bucket(this.storageBucket)
                                    .key(storagePath)
                                    .build())
                            .signatureDuration(Duration.ofMinutes(3))
                            .build())
                    .url()
                    .toString();
        } catch (Exception ex) {
            log.error("build file upload url fail. storagePath: {}", storagePath, ex);
            throw new YiReadException(ErrCodes.STORAGE_WRITE_ERROR);
        }
    }

    
    public String uploadFile(String storagePath, byte[] bytes, String contentType) {
        try {
            PutObjectRequest request = PutObjectRequest.builder()
                    .bucket(this.storageBucket)
                    .key(storagePath)
                    .acl(ObjectCannedACL.PUBLIC_READ)
                    .contentType(contentType)
                    .build();
            this.s3Client.putObject(request, RequestBody.fromBytes(bytes));

            return this.storageCdnPrefix + storagePath;
        } catch (Exception ex) {
            log.error("upload file fail. storagePath: {}", storagePath, ex);
            throw new YiReadException(ErrCodes.STORAGE_WRITE_ERROR);
        }
    }

    
    public String uploadFile(String storagePath, File file, String contentType) {
        try {
            PutObjectRequest request = PutObjectRequest.builder()
                    .bucket(this.storageBucket)
                    .key(storagePath)
                    .acl(ObjectCannedACL.PUBLIC_READ)
                    .contentType(contentType)
                    .contentDisposition("inline")
                    .build();
            this.s3Client.putObject(request, file.toPath());

            return this.storageCdnPrefix + storagePath;
        } catch (Exception ex) {
            log.error("upload file fail. storagePath: {}", storagePath, ex);
            throw new YiReadException(ErrCodes.STORAGE_WRITE_ERROR);
        }
    }

    
    public String buildFileDownloadUrl(String storagePath) {
        return this.storageCdnPrefix + storagePath;
    }

    
    public InputStream downloadFile(String fullUrl) {
        HttpURLConnection connection;
        int statusCode;
        InputStream is;
        try {
            connection = (HttpURLConnection) new URI(fullUrl).toURL().openConnection();

            ((HttpsURLConnection) connection).setSSLSocketFactory(
                    createTrustAllSSLContext().getSocketFactory()
            );
            ((HttpsURLConnection) connection).setHostnameVerifier(
                    (hostname, session) -> true
            );

            statusCode = connection.getResponseCode();
            is = connection.getInputStream();
        } catch (Exception ex) {
            throw new YiReadException(ErrCodes.GLOBAL_DOCUMENT_DOWNLOAD_FAIL, fullUrl, ex);
        }

        
        if (statusCode != HttpURLConnection.HTTP_OK) {
            log.info("download file fail... [{}] {}", statusCode, fullUrl);
            throw new YiReadException(ErrCodes.GLOBAL_DOCUMENT_DOWNLOAD_FAIL, fullUrl);
        }

        
        return new BufferedInputStream(is);
    }

    private SSLContext createTrustAllSSLContext() throws Exception {
        SSLContext sslContext = SSLContext.getInstance("TLSv1.2");
        sslContext.init(null, new TrustManager[]{
                new X509TrustManager() {
                    @Override
                    public X509Certificate[] getAcceptedIssuers() {
                        return new X509Certificate[0];
                    }

                    @Override
                    public void checkClientTrusted(X509Certificate[] certs, String authType) {
                        
                    }

                    @Override
                    public void checkServerTrusted(X509Certificate[] certs, String authType) {
                        
                    }
                }
        }, new SecureRandom());
        return sslContext;
    }

    
    public void setFileToPublicRead(String storagePath) {
        try {
            this.s3Client.putObjectAcl(PutObjectAclRequest.builder()
                    .bucket(this.storageBucket)
                    .key(storagePath)
                    .acl(ObjectCannedACL.PUBLIC_READ)
                    .build());
        } catch (Exception ex) {
            log.error("set file to public-read fail. storagePath: {}", storagePath, ex);
            throw new YiReadException(ErrCodes.STORAGE_WRITE_ERROR);
        }
    }
}
