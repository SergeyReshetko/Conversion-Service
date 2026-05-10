package com.conversionservice.service;

import com.conversionservice.service.convectors.ConverterImageToPdf;
import com.conversionservice.service.convectors.ConverterTxtToPdf;
import com.conversionservice.service.convectors.ConverterZipToPdf;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;

@Service
@Slf4j
public class PdfConverterService {
    
    public File convertToPdf(File inputFile, String outputPdfPath) throws Exception {
        String fileName = inputFile.getName().toLowerCase();
        
        if (!inputFile.exists()) {
            throw new IOException("Input file does not exist: " + inputFile.getAbsolutePath());
        }
        
        if (inputFile.length() == 0) {
            throw new IOException("Input file is empty: " + fileName);
        }
        
        if (fileName.endsWith(".zip")) {
            return new ConverterZipToPdf(this).convertZipToPdf(inputFile, outputPdfPath);
        } else if (fileName.endsWith(".txt")) {
            return new ConverterTxtToPdf().convertTxtToPdf(inputFile, new File(outputPdfPath));
        } else if (fileName.endsWith(".png") || fileName.endsWith(".jpg") || fileName.endsWith(".jpeg")) {
            return new ConverterImageToPdf().convertImageToPdf(inputFile, new File(outputPdfPath));
        } else {
            String message = String.format("Unsupported file type: %s (supported: .txt, .jpg, .png, .zip)", fileName);
            log.error(message);
            throw new UnsupportedOperationException(message);
        }
    }
}
