package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * แปลงไฟล์ Word/Excel เป็น PDF ด้วย LibreOffice headless (soffice)
 * - ปิดการทำงานอัตโนมัติถ้าไม่ได้ตั้งค่า app.export.libreoffice-path
 * - คืน null เมื่อแปลงไม่ได้ (ผู้เรียกจะแทรกหน้าคั่นแจ้งแทน ไม่ทำให้ export ล้ม)
 */
@Component
public class DocumentToPdfConverter {

    private static final Logger log = LoggerFactory.getLogger(DocumentToPdfConverter.class);

    @Value("${app.export.libreoffice-path:}")
    private String sofficePath = "";

    /** @return bytes ของ PDF ที่แปลงได้ หรือ null ถ้าแปลงไม่ได้ */
    public byte[] convertToPdf(byte[] content, String fileName) {
        if (content == null || content.length == 0) {
            return null;
        }
        if (sofficePath == null || sofficePath.isBlank()) {
            log.warn("ข้ามการแปลง '{}' → PDF: ยังไม่ได้ตั้งค่า app.export.libreoffice-path", fileName);
            return null;
        }
        Path workDir = null;
        try {
            workDir = Files.createTempDirectory("doc2pdf-");
            String ext = extOf(fileName);
            String safeName = "input" + (ext.isEmpty() ? "" : "." + ext);
            Path input = workDir.resolve(safeName);
            Files.write(input, content);

            ProcessBuilder pb = new ProcessBuilder(
                    sofficePath, "--headless", "--norestore", "--convert-to", "pdf", "--outdir",
                    workDir.toString(), input.toString());
            pb.redirectErrorStream(true);
            Process p = pb.start();
            boolean done = p.waitFor(90, TimeUnit.SECONDS);
            if (!done) {
                p.destroyForcibly();
                log.error("แปลง '{}' ไม่สำเร็จ: หมดเวลา (timeout)", fileName);
                return null;
            }
            Path pdf = workDir.resolve("input.pdf");
            if (!Files.exists(pdf)) {
                log.error("แปลง '{}' ไม่สำเร็จ: ไม่พบไฟล์ PDF ผลลัพธ์ (exit={})", fileName, p.exitValue());
                return null;
            }
            return Files.readAllBytes(pdf);
        } catch (Exception ex) {
            log.error("แปลง '{}' เป็น PDF ไม่สำเร็จ: {}", fileName, ex.getMessage(), ex);
            return null;
        } finally {
            deleteQuietly(workDir);
        }
    }

    public boolean isEnabled() {
        return sofficePath != null && !sofficePath.isBlank();
    }

    private String extOf(String name) {
        if (name == null) {
            return "";
        }
        int i = name.lastIndexOf('.');
        return i >= 0 ? name.substring(i + 1).toLowerCase() : "";
    }

    private void deleteQuietly(Path dir) {
        if (dir == null) {
            return;
        }
        try (var walk = Files.walk(dir)) {
            walk.sorted((a, b) -> b.getNameCount() - a.getNameCount()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (Exception ignored) {
                    // ignore
                }
            });
        } catch (Exception ignored) {
            // ignore
        }
    }
}
