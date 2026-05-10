package com.conversionservice.service.convectors;

import com.conversionservice.exception.ConversionIOException;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.charset.StandardCharsets;

@Component
@Slf4j
public class ConverterTxtToPdf {
    
    public File convertTxtToPdf(File txtFile, File pdfFile) throws Exception {
        
        if (!txtFile.exists() || !txtFile.canRead()) {
            throw new ConversionIOException("Cannot read text file: " + txtFile.getAbsolutePath());
        }
        
        try (PDDocument doc = new PDDocument()) {
            PDType0Font font = loadFontWithCyrillicSupport(doc);
            
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            
            float fontSize = 12;
            float leading = fontSize * 1.5f;
            float margin = 50;
            float yPosition = page.getMediaBox().getHeight() - margin;
            
            PDPageContentStream content = new PDPageContentStream(doc, page);
            content.beginText();
            content.setFont(font, fontSize);
            content.setLeading(leading);
            content.newLineAtOffset(margin, yPosition);
            
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(new FileInputStream(txtFile), StandardCharsets.UTF_8))) {
                
                String line;
                while ((line = reader.readLine()) != null) {
                    content.showText(line);
                    content.newLine();
                    yPosition -= leading;
                    
                    if (yPosition < margin && reader.ready()) {
                        content.endText();
                        content.close();
                        
                        page = new PDPage(PDRectangle.A4);
                        doc.addPage(page);
                        yPosition = page.getMediaBox().getHeight() - margin;
                        
                        content = new PDPageContentStream(doc, page);
                        content.beginText();
                        content.setFont(font, fontSize);
                        content.setLeading(leading);
                        content.newLineAtOffset(margin, yPosition);
                    }
                }
            }
            
            content.endText();
            content.close();
            
            doc.save(pdfFile);
            log.info("File .txt to PDF saved to: {}", pdfFile.getAbsolutePath());
        }
        
        return pdfFile;
    }
    
    private PDType0Font loadFontWithCyrillicSupport(PDDocument doc) throws Exception {

        String[] possibleFontPaths = {
                "C:/Windows/Fonts/arial.ttf",
                "C:/Windows/Fonts/times.ttf",
                "C:/Windows/Fonts/calibri.ttf",
                "C:/Windows/Fonts/verdana.ttf",
                "C:/Windows/Fonts/arialuni.ttf",
                "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf",
                "/System/Library/Fonts/Helvetica.ttc"
        };
        
        for (String fontPath : possibleFontPaths) {
            File fontFile = new File(fontPath);
            if (fontFile.exists() && fontFile.canRead()) {
                log.info("Loading font from: {}", fontPath);
                return PDType0Font.load(doc, fontFile);
            }
        }
        
        try {
            java.io.InputStream fontStream = getClass().getResourceAsStream("/fonts/arial.ttf");
            if (fontStream != null) {
                log.info("Loading font from classpath");
                return PDType0Font.load(doc, fontStream);
            }
        } catch (Exception e) {
            log.warn("Could not load font from classpath: {}", e.getMessage());
        }
        
        log.warn("No Cyrillic font found. Russian text will be replaced with '?'");

        return PDType0Font.load(doc, new FileInputStream(new File("C:/Windows/Fonts/arial.ttf")));
    }
}