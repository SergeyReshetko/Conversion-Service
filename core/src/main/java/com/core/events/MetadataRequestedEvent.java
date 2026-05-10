package com.core.events;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class MetadataRequestedEvent {
    private String sourceBucket;
    private String sourceObjectName;
    private String targetBucket;
    private String targetObjectName;
    private String originalFile;
    private String originalBucket;
    private String conversionStatus;
    private String errorMessage;
}