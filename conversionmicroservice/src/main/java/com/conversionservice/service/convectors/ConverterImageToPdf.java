package com.conversionservice.service.convectors;

import com.conversionservice.exception.ConversionIOException;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

@Component
@Slf4j
public class ConverterImageToPdf {
    
    public File convertImageToPdf(File imageFile, File pdfFile) throws IOException {
        
        if (!imageFile.exists() || !imageFile.canRead()) {
            throw new ConversionIOException("Cannot read image file: " + imageFile.getAbsolutePath());
        }
        
        try (PDDocument document = new PDDocument()) {
            BufferedImage bufferedImage = ImageIO.read(imageFile);
            
            if (bufferedImage == null) {
                throw new ConversionIOException("Unsupported or corrupted image format: " + imageFile.getName());
            }
            
            log.info("Image loaded: {}x{} pixels", bufferedImage.getWidth(), bufferedImage.getHeight());
            
            PDRectangle pageSize = PDRectangle.A4;
            float pageWidth = pageSize.getWidth();
            float pageHeight = pageSize.getHeight();
            
            float imageWidth = bufferedImage.getWidth();
            float imageHeight = bufferedImage.getHeight();
            
            float scale = Math.min(pageWidth / imageWidth, pageHeight / imageHeight);
            float scaledWidth = imageWidth * scale;
            float scaledHeight = imageHeight * scale;
            
            float x = (pageWidth - scaledWidth) / 2;
            float y = (pageHeight - scaledHeight) / 2;
            
            PDPage page = new PDPage(pageSize);
            document.addPage(page);
            
            PDImageXObject pdImage = PDImageXObject.createFromFileByExtension(imageFile, document);
            
            try (PDPageContentStream contentStream = new PDPageContentStream(document, page)) {
                contentStream.drawImage(pdImage, x, y, scaledWidth, scaledHeight);
            }
            
            document.save(pdfFile);
            log.info("Image to PDF saved to: {}", pdfFile.getAbsolutePath());
            
        } catch (IOException e) {
            log.error("Error converting image to PDF: {}", imageFile.getName(), e);
        }
        return pdfFile;
    }
}
