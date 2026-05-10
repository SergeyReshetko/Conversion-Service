package com.conversionservice;

import com.conversionservice.service.FileConversionService;
import com.conversionservice.service.MinioService;
import com.core.events.MetadataRequestedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@EnableScheduling
@RequiredArgsConstructor
@Slf4j
public class ConversionSchedules {
    
    private final MinioService minioService;
    private final FileConversionService fileConversionService;
    
    @Value("${minio.bucket-source}")
    private String sourceBucket;
    
    @Value("${minio.bucket-target}")
    private String targetBucket;
    
    @Scheduled(fixedDelay = 120000, initialDelay = 10000)
    public void scheduleCheckAndConvert() {
        try {
            List<String> fileNames = minioService.getListFiles(sourceBucket, "");
            
            MetadataRequestedEvent event = new MetadataRequestedEvent();
            event.setSourceBucket(sourceBucket);
            event.setTargetBucket(targetBucket);
            
            for (String fileName : fileNames) {
                if (!fileName.toLowerCase().endsWith(".pdf")) {
                    log.info("Converting next file: {}", fileName);
                    event.setSourceObjectName(fileName);
                    fileConversionService.conversion(event);
                } else {
                    log.info("Skipping already PDF file: {}", fileName);
                }
            }
        } catch (Exception e) {
            log.error("Error in scheduled conversion", e);
        }
    }
}
