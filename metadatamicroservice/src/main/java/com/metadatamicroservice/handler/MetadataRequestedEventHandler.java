package com.metadatamicroservice.handler;

import com.core.events.MetadataRequestedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class MetadataRequestedEventHandler {
    
    @KafkaListener(
            topics = "conversion-pdf-topic",
            containerFactory = "kafkaListenerContainerFactory"
    )
    @SuppressWarnings("unused")
    public void handleMetadataRequestedEvent(@Payload MetadataRequestedEvent metadataRequestedEvent) {
        log.info("Received metadata requested event: {}", metadataRequestedEvent.getSourceObjectName());
    }
}
