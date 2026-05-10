package com.conversionservice.service;

import com.core.events.MetadataRequestedEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class FileConversionService {
    
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final Environment environment;
    private final PdfConverterService pdfConverterService;
    private final MinioService minioService;
    private final ObjectMapper objectMapper;
    
    @Value("${conversion.temp-dir}")
    private String baseConversionDir;
    
    @Transactional
    public void conversion(MetadataRequestedEvent event) throws Exception {
        Path tempDir;
        String sourceBucket = event.getSourceBucket();
        String sourceObject = event.getSourceObjectName();
        String bucketToSave = event.getTargetBucket();
        
        String targetFileName = event.getTargetObjectName();
        if (targetFileName == null) {
            if (sourceObject.toLowerCase().endsWith(".zip")) {
                targetFileName = sourceObject.replaceAll("\\.zip$", "_converted.zip");
            } else {
                targetFileName = sourceObject.replaceAll("\\.[^.]*$", "") + ".pdf";
            }
        }
        String uniqueId = UUID.randomUUID().toString();
        tempDir = Paths.get(baseConversionDir, uniqueId);
        Files.createDirectories(tempDir);
        
        Path tempInputDir = tempDir.resolve("input");
        Path tempOutputDir = tempDir.resolve("output");
        
        try {
            Files.createDirectories(tempInputDir);
            Files.createDirectories(tempOutputDir);
            
            log.info("Created temp directories: input={}, output={}", tempInputDir, tempOutputDir);
        } catch (IOException e) {
            log.error("Permission denied to create directories in: {}", tempDir, e);
        }
        
        try {
            File tempInputFile = tempInputDir.resolve(sourceObject).toFile();
            
            minioService.downloadFile(sourceBucket, sourceObject, tempInputFile.getParent());
            
            File tempOutputFile = tempOutputDir.resolve(targetFileName).toFile();
            File resultFile = pdfConverterService.convertToPdf(tempInputFile, tempOutputFile.getAbsolutePath());
            
            String contentType = resultFile.getName().toLowerCase().endsWith(".pdf")
                                         ? "application/pdf"
                                         : "application/octet-stream";
            
            minioService.uploadFile(bucketToSave, targetFileName, resultFile, contentType);
            
            MetadataRequestedEvent metadataEvent = new MetadataRequestedEvent();
            metadataEvent.setSourceBucket(bucketToSave);
            metadataEvent.setSourceObjectName(targetFileName);
            metadataEvent.setOriginalFile(sourceObject);
            metadataEvent.setOriginalBucket(sourceBucket);
            metadataEvent.setConversionStatus("SUCCESS");
            
            kafkaTemplate.send(
                    environment.getProperty("conversion.pdf.topic", "conversion-pdf-topic"),
                    metadataEvent
            );
            
        } catch (Exception e) {
            MetadataRequestedEvent errorEvent = new MetadataRequestedEvent();
            errorEvent.setSourceBucket(sourceBucket);
            errorEvent.setSourceObjectName(sourceObject);
            errorEvent.setConversionStatus("FAILED");
            errorEvent.setErrorMessage(e.getMessage());
            
            String errorJson = objectMapper.writeValueAsString(errorEvent);
            kafkaTemplate.send("file-conversion-errors", errorJson);
        } finally {
            if (Files.exists(tempDir)) {
                deleteDirectoryRecursively(tempDir.toFile());
                log.info("Deleted temp directory: {}", tempDir);
            }
        }
    }
    
    private void deleteDirectoryRecursively(File dir) {
        try {
            if (dir.exists()) {
                File[] files = dir.listFiles();
                if (files != null) {
                    for (File file : files) {
                        if (file.isDirectory()) {
                            deleteDirectoryRecursively(file);
                        } else {
                            Files.delete(file.toPath());
                        }
                    }
                }
                Files.delete(dir.toPath());
            }
        } catch (IOException e) {
            log.error("Error while deleting directory: {}", dir, e);
        }
    }
}
