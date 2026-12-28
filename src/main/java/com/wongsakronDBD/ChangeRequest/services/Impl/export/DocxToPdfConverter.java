package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * แปลงไฟล์ .docx → .pdf ด้วย LibreOffice headless (soffice)
 * เพื่อให้ PDF หน้าตาเหมือน DOCX เป๊ะ เพราะแปลงจากไฟล์เดียวกัน (ไม่ใช่ renderer คนละชุด)
 */
@Component
public class DocxToPdfConverter {

    private static final long TIMEOUT_SECONDS = 180;

    public byte[] convert(byte[] docx, String baseName) {
        Path dir = null;
        try {
            dir = Files.createTempDirectory("cr-pdf-");
            String safe = (baseName == null || baseName.isBlank())
                    ? "report"
                    : baseName.replaceAll("[\\\\/:*?\"<>|]", "_");
            Path input = dir.resolve(safe + ".docx");
            Files.write(input, docx);

            // แยก user profile ต่อการเรียก กัน LibreOffice ชนกันเมื่อแปลงพร้อมกัน
            Path profile = dir.resolve("lo-profile");
            Files.createDirectories(profile);

            ProcessBuilder pb = new ProcessBuilder(
                    "soffice", "--headless", "--norestore", "--nolockcheck", "--nodefault",
                    "-env:UserInstallation=" + profile.toUri(),
                    "--convert-to", "pdf:writer_pdf_Export",
                    "--outdir", dir.toString(),
                    input.toString());
            pb.redirectErrorStream(true);
            Process process = pb.start();
            String log;
            try (InputStream in = process.getInputStream()) {
                log = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
            if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new IllegalStateException("แปลง PDF หมดเวลา (LibreOffice ไม่ตอบสนองภายใน " + TIMEOUT_SECONDS + " วินาที)");
            }
            Path pdf = dir.resolve(safe + ".pdf");
            if (!Files.exists(pdf)) {
                throw new IllegalStateException("แปลง PDF ไม่สำเร็จ: " + log);
            }
            return Files.readAllBytes(pdf);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("แปลง PDF ถูกขัดจังหวะ", e);
        } catch (IOException e) {
            throw new IllegalStateException("แปลง PDF ไม่สำเร็จ (เรียก LibreOffice ไม่ได้): " + e.getMessage(), e);
        } finally {
            deleteQuietly(dir);
        }
    }

    private void deleteQuietly(Path dir) {
        if (dir == null) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                    // ไม่สนใจไฟล์temp ลบไม่ได้
                }
            });
        } catch (IOException ignored) {
            // ไม่สนใจ
        }
    }
}
