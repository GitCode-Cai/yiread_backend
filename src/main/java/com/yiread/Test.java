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

        // Replace with your actual keys, region, and endpoint
        String accessKey = "DO801PFLE28UTQC8NYXX";
        String secretKey = "zZ+jU+b3wuHKJqXVfysDeoGreegz7SEJukQt90/t7Ak";
        String region = "lon1"; //use your specific region
        String endpoint = "https://lon1.digitaloceanspaces.com"; //change region

//        S3Client s3 = S3Client.builder()
//                .region(Region.US_EAST_1) // Use the region variable
//                .credentialsProvider(StaticCredentialsProvider.create(
//                        AwsBasicCredentials.create(accessKey, secretKey)))
//                .endpointOverride(URI.create(endpoint))
//                .forcePathStyle(false)
//                .build();
//
////        // Example: List buckets
////        var buckets = s3.listBuckets();
////        System.out.println("Buckets: " + buckets.buckets());
//
//        // Example: Upload object
//        s3.putObject(PutObjectRequest.builder()
//                        .bucket("yiread") //add your bucket name
//                        .key("test.txt")
//                        .acl("public-read") // optional: set file visibility
//                        .build(),
//                RequestBody.fromString("Hello, DigitalOcean Spaces!")
//        );


        S3Presigner p = S3Presigner.builder()
                .region(Region.US_EAST_1) // Use the region variable
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey, secretKey)))
                .endpointOverride(URI.create(endpoint))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(false)
                        .build())
                .build();
        String url = p.presignPutObject(PutObjectPresignRequest.builder()
                        .putObjectRequest(PutObjectRequest.builder()
                                .bucket("yiread") //add your bucket name
                                .key("test.txt")
//                                .acl("public-read") // optional: set file visibility
                                .build())
                        .signatureDuration(Duration.ofMinutes(30))
                        .build())
                .url()
                .toString();
        System.out.println("curl -X PUT -T a.pdf \"" + url + "\"");
    }
}
