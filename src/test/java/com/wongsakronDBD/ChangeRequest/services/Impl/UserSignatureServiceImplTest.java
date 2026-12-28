package com.wongsakronDBD.ChangeRequest.services.Impl;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ทดสอบการลบพื้นหลังรูปลายเซ็น (ข้อ 4) — พื้นหลังไม่ขาว/มีเงา/กระดาษสี ต้องกลายเป็นโปร่งใส
 * ส่วนเส้นหมึกต้องคงอยู่ (ทึบ)
 */
class UserSignatureServiceImplTest {

    @Test
    void removeBackground_returnsNullForNonImage() throws Exception {
        assertThat(UserSignatureServiceImpl.removeBackground("not-an-image".getBytes())).isNull();
    }

    @Test
    void removeBackground_turnsCardboardBackgroundTransparentAndKeepsInk() throws Exception {
        BufferedImage src = new BufferedImage(300, 120, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = src.createGraphics();
        g.setColor(new Color(240, 234, 214)); // กระดาษสีครีม (ไม่ขาวสนิท)
        g.fillRect(0, 0, 300, 120);
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(4f));
        g.drawLine(30, 80, 270, 40); // เส้นหมึก
        g.dispose();

        byte[] outBytes = UserSignatureServiceImpl.removeBackground(toPng(src));
        assertThat(outBytes).isNotNull();
        BufferedImage out = ImageIO.read(new ByteArrayInputStream(outBytes));

        assertThat(out.getWidth()).isEqualTo(300);
        assertThat(out.getHeight()).isEqualTo(120);
        // มุมบนซ้าย (พื้นหลังครีม) ต้องโปร่งใส
        assertThat(alpha(out.getRGB(2, 2))).isEqualTo(0);
        // ต้องเหลือพิกเซลเส้นหมึกทึบจำนวนหนึ่ง
        assertThat(countOpaque(out)).isGreaterThan(50);
    }

    @Test
    void removeBackground_handlesGradientShadow() throws Exception {
        BufferedImage src = new BufferedImage(320, 160, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = src.createGraphics();
        for (int x = 0; x < 320; x++) {
            int v = 255 - (x * 120 / 320); // ไล่เงาจากขาวไปเทา
            g.setColor(new Color(v, v, v));
            g.drawLine(x, 0, x, 160);
        }
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(5f));
        g.drawArc(40, 40, 240, 80, 0, 180);
        g.dispose();

        BufferedImage out = ImageIO.read(new ByteArrayInputStream(UserSignatureServiceImpl.removeBackground(toPng(src))));
        // พื้นหลังทั้งด้านสว่างและด้านเงา ต้องโปร่งใสทั้งคู่
        assertThat(alpha(out.getRGB(5, 5))).isEqualTo(0);
        assertThat(alpha(out.getRGB(310, 5))).isEqualTo(0);
        assertThat(countOpaque(out)).isGreaterThan(50);
    }

    @Test
    void removeBackground_processesMockSamples() throws Exception {
        Path dir = Paths.get("mockSignature");
        Assumptions.assumeTrue(Files.isDirectory(dir), "no mockSignature dir");
        Path outDir = Paths.get("target", "sigtest");
        Files.createDirectories(outDir);
        List<Path> files;
        try (Stream<Path> s = Files.list(dir)) {
            files = s.filter(Files::isRegularFile).toList();
        }
        for (Path p : files) {
            byte[] in = Files.readAllBytes(p);
            byte[] outBytes = UserSignatureServiceImpl.removeBackground(in);
            assertThat(outBytes).as("processed %s", p.getFileName()).isNotNull();
            BufferedImage inImg = ImageIO.read(new ByteArrayInputStream(in));
            BufferedImage out = ImageIO.read(new ByteArrayInputStream(outBytes));
            assertThat(out.getWidth()).isEqualTo(inImg.getWidth());
            assertThat(out.getHeight()).isEqualTo(inImg.getHeight());
            Files.write(outDir.resolve(p.getFileName().toString().replaceAll("\\.[^.]+$", "") + "-out.png"), outBytes);
        }
    }

    private static byte[] toPng(BufferedImage img) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", bos);
        return bos.toByteArray();
    }

    private static int alpha(int argb) {
        return (argb >>> 24) & 0xFF;
    }

    private static long countOpaque(BufferedImage img) {
        long n = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                if (alpha(img.getRGB(x, y)) == 255) {
                    n++;
                }
            }
        }
        return n;
    }
}
