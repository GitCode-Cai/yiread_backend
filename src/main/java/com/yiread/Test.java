package com.yiread;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.ListBucketsResponse;
import software.amazon.awssdk.services.s3.model.ListDirectoryBucketsRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.net.URI;
import java.time.Duration;

public class Test {

    public static void main(String[] args) {

        
        String accessKey = "DO801PFLE28UTQC8NYXX";
        String secretKey = "zZ+jU+b3wuHKJqXVfysDeoGreegz7SEJukQt90/t7Ak";
        String region = "lon1"; 
        String endpoint = "https://lon1.digitaloceanspaces.com"; 























        S3Presigner p = S3Presigner.builder()
                .region(Region.US_EAST_1) 
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey, secretKey)))
                .endpointOverride(URI.create(endpoint))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(false)
                        .build())
                .build();
        String url = p.presignPutObject(PutObjectPresignRequest.builder()
                        .putObjectRequest(PutObjectRequest.builder()
                                .bucket("yiread") 
                                .key("test.txt")

                                .build())
                        .signatureDuration(Duration.ofMinutes(30))
                        .build())
                .url()
                .toString();
        System.out.println("curl -X PUT -T a.pdf \"" + url + "\"");
    }
}
