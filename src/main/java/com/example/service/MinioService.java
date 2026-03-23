package com.example.service;

import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;

@Service
public class MinioService {

    private final MinioClient minioClient;
    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(MinioService.class);

    @Value("${minio.bucket:profiles}")
    private String bucket;

    @Value("${minio.public-host}")
    private String publicHost;

    public MinioService(@Value("${minio.url}") String url,
            @Value("${minio.access-key}") String accessKey,
            @Value("${minio.secret-key}") String secretKey,
            @Value("${minio.region:us-east-005}") String region) {
        this.minioClient = MinioClient.builder()
                .endpoint(url)
                .credentials(accessKey, secretKey)
                .region(region)
                .build();
    }

    @PostConstruct
    public void init() {
        try {
            boolean found = minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
            if (!found) {
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
                logger.info("Bucket {} created successfully in Backblaze", bucket);
            }
            // Removed setPublicReadPolicy since Backblaze B2 handles this differently and
            // it might throw an error.
            // Please ensure your B2 bucket "Echoubucket" is set to "Public" in the
            // Backblaze dashboard.
        } catch (Exception e) {
            logger.error("Error initializing S3/B2 bucket. Please ensure bucket exists.", e);
        }
    }

    public String uploadImage(String fileName, byte[] imageBytes) throws Exception {
        minioClient.putObject(
                PutObjectArgs.builder()
                        .bucket(bucket)
                        .object(fileName)
                        .stream(new ByteArrayInputStream(imageBytes), imageBytes.length, -1)
                        .contentType("image/jpeg")
                        .build());
        return fileName;
    }

    public byte[] getObject(String bucketName, String objectName) throws Exception {
        try (var in = minioClient.getObject(
                GetObjectArgs.builder().bucket(bucketName).object(objectName).build())) {
            return in.readAllBytes();
        }
    }

    public String getPublicUrl(String objectName) {
        // Backblaze public URL format:
        // https://f003.backblazeb2.com/file/Echoubucket/filename.jpg
        // Since we configured
        // minio.public-host=https://f003.backblazeb2.com/file/Echoubucket
        return publicHost.endsWith("/")
                ? publicHost + objectName
                : publicHost + "/" + objectName;
    }

    public String getBucket() {
        return bucket;
    }
}