package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.slf4j.Logger;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * กลไกวางรูปลายเซ็นผู้ใช้ทับบนฟอร์ม (ใช้ร่วมกันระหว่าง ISMS-3FM-011 และ ISMS-3FM-012)
 * - รูปวางกึ่งกลางเหนือเส้นลงชื่อ ไม่มีชื่อซ้ำหลังเส้น
 * - ลบพื้นหลังสีขาวออก (โปร่งใส)
 */
final class PdfSignatureSupport {

    private PdfSignatureSupport() {
    }

    /** โหลดรูปลายเซ็นของผู้ใช้ (คืน null ถ้าไม่มี/อ่านไม่ได้) — กัน path traversal ใต้ uploadDir */
    static PDImageXObject loadSignature(PDDocument doc, User user, String uploadDir, Logger log) {
        if (user == null) {
            return null;
        }
        String path = user.getSignaturePath();
        if (path == null || path.isBlank()) {
            return null;
        }
        try {
            Path base = Paths.get(uploadDir).toAbsolutePath().normalize();
            Path raw = Paths.get(path);
            Path p = raw.isAbsolute() ? raw.normalize()
                    : Paths.get("").toAbsolutePath().resolve(raw).normalize();
            if (!p.startsWith(base) || !java.nio.file.Files.exists(p)) {
                return null;
            }
            BufferedImage src = ImageIO.read(new ByteArrayInputStream(java.nio.file.Files.readAllBytes(p)));
            if (src == null) {
                return null;
            }
            BufferedImage argb = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
            for (int yy = 0; yy < src.getHeight(); yy++) {
                for (int xx = 0; xx < src.getWidth(); xx++) {
                    int rgba = src.getRGB(xx, yy);
                    int a = (rgba >>> 24) & 0xFF;
                    int r = (rgba >> 16) & 0xFF;
                    int g = (rgba >> 8) & 0xFF;
                    int b = rgba & 0xFF;
                    if (a != 0 && r >= 240 && g >= 240 && b >= 240) {
                        a = 0;
                    }
                    argb.setRGB(xx, yy, (a << 24) | (r << 16) | (g << 8) | b);
                }
            }
            return LosslessFactory.createFromImage(doc, argb);
        } catch (Exception ex) {
            log.warn("โหลดลายเซ็นไม่สำเร็จ ({}): {}", user.getUsername(), ex.getMessage());
            return null;
        }
    }

    /**
     * วาดรูปลายเซ็นกึ่งกลางเหนือเส้นลงชื่อ
     *
     * @param lineLeft        x ด้านซ้ายของเส้นลงชื่อ
     * @param lineWidth       ความกว้างของเส้น
     * @param baselineFromTop ระยะ baseline จากขอบบน (พิกัดเดียวกับ layout ของฟอร์ม)
     * @param pageHeight      ความสูงหน้ากระดาษ
     */
    static boolean drawSignature(PDDocument doc, PDPage page, float lineLeft, float lineWidth,
                              float baselineFromTop, float pageHeight, User user,
                              String uploadDir, Logger log) {
        PDImageXObject img = loadSignature(doc, user, uploadDir, log);
        if (img == null || img.getWidth() <= 0 || img.getHeight() <= 0) {
            return false;
        }
        float wLine = lineWidth > 0 ? lineWidth : 150f;
        float maxH = 30f;
        float maxW = Math.min(wLine, 160f);
        float ratio = (float) img.getWidth() / img.getHeight();
        float h = maxH;
        float w = h * ratio;
        if (w > maxW) {
            w = maxW;
            h = w / ratio;
        }
        float x = lineLeft + (wLine - w) / 2f;
        float y = pageHeight - baselineFromTop + 1f;
        try (PDPageContentStream cs = new PDPageContentStream(doc, page,
                PDPageContentStream.AppendMode.APPEND, true, true)) {
            cs.drawImage(img, x, y, w, h);
            return true;
        } catch (Exception ex) {
            log.warn("วาดลายเซ็นไม่สำเร็จ ({}): {}", user != null ? user.getUsername() : "-", ex.getMessage());
            return false;
        }
    }
}
