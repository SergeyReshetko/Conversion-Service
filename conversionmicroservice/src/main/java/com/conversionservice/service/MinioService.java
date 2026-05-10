package com.conversionservice.service;

import io.minio.*;
import io.minio.errors.MinioException;
import io.minio.messages.Item;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@RequiredArgsConstructor
@Service
public class MinioService {
    
    private final MinioClient minioClient;
    
    public List<String> getListFiles(String bucketName, String prefix) throws MinioException {
        List<String> objectNames = new ArrayList<>();
        
        if (bucketExists(bucketName)) {
            Iterable<Result<Item>> results = minioClient.listObjects(
                    ListObjectsArgs.builder()
                            .bucket(bucketName)
                            .prefix(prefix)
                            .recursive(true)
                            .build()
            );
            for (Result<Item> result : results) {
                Item item = result.get();
                if (!item.isDir()) {
                    objectNames.add(item.objectName());
                }
            }
        }
        
        return  objectNames;
    }
    
    public void downloadFile(
            String bucket,
            String objectName,
            String destPath
    ) throws IOException, MinioException {
        try (InputStream stream = minioClient.getObject(
                GetObjectArgs.builder().bucket(bucket).object(objectName).build())) {
            Path dest = Path.of(destPath, objectName);
            Files.createDirectories(dest.getParent());
            Files.copy(stream, dest, StandardCopyOption.REPLACE_EXISTING);
        }
    }
    
    public void uploadFile(String bucket, String objectName, File file, String contentType) {
        try {
            log.info("Uploading file {} to bucket {} file {} type {}", objectName, bucket,  file, contentType);
            minioClient.uploadObject(
                    UploadObjectArgs.builder()
                            .bucket(bucket)
                            .object(objectName)
                            .filename(file.getAbsolutePath())
                            .contentType(contentType)
                            .build()
            );
        } catch (MinioException e) {
            log.error("Error uploading file {} to bucket {} file {} type {}", objectName, bucket,  file, contentType, e);
        }
        log.info("File uploaded successfully");
    }
    
    public boolean bucketExists(String bucket) {
        try {
            boolean exists = minioClient.bucketExists(
                    BucketExistsArgs.builder().bucket(bucket).build()
            );
            log.debug("Bucket '{}' exists: {}", bucket, exists);
            return exists;  // Возвращаем true если бакет существует
        } catch (MinioException e) {
            log.error("Error checking bucket existence: {}", bucket, e);
            return false;  // При ошибке возвращаем false
        } catch (Exception e) {
            log.error("Unexpected error checking bucket: {}", bucket, e);
            return false;
        }
    }
}
