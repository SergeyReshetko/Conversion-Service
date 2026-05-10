package com.conversionservice.service.convectors;

import com.conversionservice.exception.ConversionIOException;
import com.conversionservice.service.PdfConverterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.FilenameUtils;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

@Component
@Slf4j
@RequiredArgsConstructor
public class ConverterZipToPdf {
    
    private static final long MAX_FILE_SIZE = 100 * 1024 * 1024;
    private static final int BUFFER_SIZE = 8192;
    
    private final PdfConverterService pdfConverterService;
    
    public File convertZipToPdf(File zipFile, String outputZipPath) throws IOException {
        
        if (zipFile.length() > MAX_FILE_SIZE) {
            throw new IOException(String.format(
                    "File size %d MB exceeds maximum allowed %d MB",
                    zipFile.length() / (1024 * 1024),
                    MAX_FILE_SIZE / (1024 * 1024)
            ));
        }
        
        Path tempDir = Files.createTempDirectory("zip_conversion_");
        Path extractedDir = tempDir.resolve("extracted");
        Path convertedDir = tempDir.resolve("converted");
        
        Files.createDirectories(extractedDir);
        Files.createDirectories(convertedDir);
        
        try {
            log.info("Unzipping file: {}", zipFile.getName());
            unzipFile(zipFile, extractedDir.toFile());
            
            log.info("Converting files from ZIP...");
            convertDirectoryRecursively(extractedDir.toFile(), convertedDir.toFile());
            
            log.info("Packing converted files to ZIP...");
            try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(outputZipPath))) {
                packDirectoryToZip(convertedDir.toFile(), zos, "");
            }
            
            log.info("ZIP conversion completed successfully: {}", outputZipPath);
            return new File(outputZipPath);
        } catch (IOException e) {
            log.error("Failed to convert ZIP file: {}", zipFile.getName(), e);
            throw new IOException("ZIP conversion failed: " + e.getMessage(), e);
        } finally {
            deleteDirectory(tempDir.toFile());
        }
    }
    
    private void unzipFile(File zipFile, File targetDir) throws IOException {
        log.info("Starting to unzip file: {}", zipFile.getAbsolutePath());
        log.info("Target directory: {}", targetDir.getAbsolutePath());
        log.info("ZIP file size: {} bytes", zipFile.length());
        
        if (!zipFile.exists() || !zipFile.canRead()) {
            throw new IOException("ZIP файл недоступен: " + zipFile.getAbsolutePath());
        }
        
        if (zipFile.length() == 0) {
            throw new IOException("ZIP файл пуст: " + zipFile.getAbsolutePath());
        }
        
        String[] charsets = {"UTF-8", "CP866", "windows-1251", "IBM866", "KOI8-R"};
        IOException lastException = null;
        
        for (String charsetName : charsets) {
            log.info("Trying to read ZIP with charset: {}", charsetName);
            
            int entryCount = 0;
            
            try (FileInputStream fis = new FileInputStream(zipFile);
                 BufferedInputStream bis = new BufferedInputStream(fis);
                 ZipInputStream zis = new ZipInputStream(bis, Charset.forName(charsetName))) {
                
                ZipEntry entry;
                while ((entry = zis.getNextEntry()) != null) {
                    log.info("Found entry: {}", entry.getName());
                    entryCount++;
                    
                    String entryName = sanitizeEntryName(entry.getName());
                    
                    log.debug("Processing entry #{}: name='{}', isDirectory={}, size={}",
                            entryCount, entryName, entry.isDirectory(), entry.getSize());
                    
                    File outFile = new File(targetDir, entryName);
                    
                    if (entry.isDirectory()) {
                        Files.createDirectories(outFile.toPath());
                        log.debug("Created directory: {}", outFile.getAbsolutePath());
                    } else {
                        File parentDir = outFile.getParentFile();
                        if (parentDir != null && !parentDir.exists()) {
                            Files.createDirectories(parentDir.toPath());
                        }
                        
                        try (FileOutputStream fos = new FileOutputStream(outFile)) {
                            byte[] buffer = new byte[BUFFER_SIZE];
                            int len;
                            long totalBytes = 0;
                            while ((len = zis.read(buffer)) > 0) {
                                fos.write(buffer, 0, len);
                                totalBytes += len;
                            }
                            log.debug("Wrote {} bytes to file: {}", totalBytes, outFile.getName());
                        }
                    }
                    zis.closeEntry();
                }
                
                log.info("✅ Successfully unzipped {} entries with charset: {}", entryCount, charsetName);
            } catch (IOException e) {
                lastException = e;
                log.warn("❌ Failed to read ZIP with charset {}: {}", charsetName, e.getMessage());
            }
        }
        if (lastException != null) {
            throw new ConversionIOException("Failed to unzip file with any charset. Last error: " +
                                                    lastException.getMessage());
        }
    }
    
    private String sanitizeEntryName(String entryName) {
        if (entryName == null || entryName.isEmpty()) {
            return "unnamed_file";
        }
        
        String sanitized = entryName
                                   .replace('\\', '_')
                                   .replace('/', '_')
                                   .replace(':', '_')
                                   .replace('*', '_')
                                   .replace('?', '_')
                                   .replace('"', '_')
                                   .replace('<', '_')
                                   .replace('>', '_')
                                   .replace('|', '_');
        
        sanitized = sanitized.replaceAll("[\\x00-\\x1F\\x7F]", "_");
        
        sanitized = sanitized.trim();
        
        if (sanitized.isEmpty()) {
            sanitized = "unnamed_file";
        }
        
        return sanitized;
    }
    
    private void convertDirectoryRecursively(File sourceDir, File targetDir) throws IOException {
        File[] files = sourceDir.listFiles();
        if (files == null) return;
        
        for (File file : files) {
            if (file.isDirectory()) {
                File newTargetDir = new File(targetDir, file.getName());
                Files.createDirectories(newTargetDir.toPath());
                convertDirectoryRecursively(file, newTargetDir);
            } else {
                convertSingleFile(file, targetDir);
            }
        }
    }
    
    private void convertSingleFile(File sourceFile, File targetRoot) throws IOException {
        String fileName = sourceFile.getName();
        String outputFileName = FilenameUtils.removeExtension(fileName) + ".pdf";
        File outputFile = new File(targetRoot, outputFileName);
        
        Files.createDirectories(outputFile.getParentFile().toPath());
        
        try {
            log.debug("Converting: {} -> {}", fileName, outputFileName);
            pdfConverterService.convertToPdf(sourceFile, outputFile.getAbsolutePath());
        } catch (UnsupportedOperationException e) {
            log.warn("Skipping unsupported file: {} - {}", fileName, e.getMessage());
            createSkipNotice(outputFile, fileName, e.getMessage());
        } catch (Exception e) {
            log.error("Error converting file: {}", fileName, e);
            createErrorNotice(outputFile, fileName, e.getMessage());
        }
    }
    
    private void createSkipNotice(File pdfFile, String originalFileName, String message) throws IOException {
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            
            try (PDPageContentStream content = new PDPageContentStream(doc, page)) {
                content.beginText();
                content.setFont(PDType1Font.HELVETICA, 12);
                content.setLeading(15f);
                content.newLineAtOffset(50, 750);
                
                content.showText("File skipped during conversion: " + originalFileName);
                content.newLine();
                content.showText("Reason: " + message);
                content.newLine();
                content.showText("Original file type is not supported for PDF conversion.");
                
                content.endText();
            }
            doc.save(pdfFile);
        }
        log.info("Created skip notice PDF: {}", pdfFile.getName());
    }
    
    private void createErrorNotice(File pdfFile, String originalFileName, String error) throws IOException {
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            
            try (PDPageContentStream content = new PDPageContentStream(doc, page)) {
                content.beginText();
                content.setFont(PDType1Font.HELVETICA, 12);
                content.setLeading(15f);
                content.newLineAtOffset(50, 750);
                
                content.showText("Error converting file: " + originalFileName);
                content.newLine();
                content.showText("Error details: " + error);
                content.newLine();
                content.showText("Please check the original file format.");
                
                content.endText();
            }
            doc.save(pdfFile);
        }
        log.info("Created error notice PDF: {}", pdfFile.getName());
    }
    
    private void packDirectoryToZip(File dir, ZipOutputStream zos, String parentPath) throws IOException {
        File[] files = dir.listFiles();
        if (files == null) return;
        
        for (File file : files) {
            String entryName = parentPath + file.getName();
            if (file.isDirectory()) {
                zos.putNextEntry(new ZipEntry(entryName + "/"));
                zos.closeEntry();
                packDirectoryToZip(file, zos, entryName + "/");
            } else {
                zos.putNextEntry(new ZipEntry(entryName));
                try (FileInputStream fis = new FileInputStream(file)) {
                    byte[] buffer = new byte[BUFFER_SIZE];
                    int len;
                    while ((len = fis.read(buffer)) > 0) {
                        zos.write(buffer, 0, len);
                    }
                }
                zos.closeEntry();
            }
        }
    }
    
    private void deleteDirectory(File dir) throws IOException {
        File[] files = dir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isDirectory()) {
                    deleteDirectory(file);
                } else {
                    Files.delete(file.toPath());
                }
            }
        }
        Files.delete(dir.toPath());
        log.debug("Deleted directory: {}", dir.getAbsolutePath());
    }
}
