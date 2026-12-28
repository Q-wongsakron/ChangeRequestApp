package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.UserSignatureService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

import javax.imageio.ImageIO;

@Service
public class UserSignatureServiceImpl implements UserSignatureService {

    private static final Logger log = LoggerFactory.getLogger(UserSignatureServiceImpl.class);
    private static final Set<String> ALLOWED = Set.of("png", "jpg", "jpeg");

    private final UserRepository userRepository;
    private final String uploadDir;
    private final long maxSizeBytes;

    public UserSignatureServiceImpl(UserRepository userRepository,
                                    @Value("${app.upload-dir:uploads/}") String uploadDir,
                                    @Value("${app.signature.max-size-bytes:2097152}") long maxSizeBytes) {
        this.userRepository = userRepository;
        this.uploadDir = uploadDir;
        this.maxSizeBytes = maxSizeBytes;
    }

    @Override
    @Transactional
    public String save(User user, MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("กรุณาเลือกไฟล์ลายเซ็น");
        }
        if (file.getSize() > maxSizeBytes) {
            throw new IllegalArgumentException("ไฟล์ลายเซ็นใหญ่เกินไป (สูงสุด " + (maxSizeBytes / 1024 / 1024) + " MB)");
        }
        String ext = extOf(file.getOriginalFilename());
        if (!ALLOWED.contains(ext)) {
            throw new IllegalArgumentException("รองรับเฉพาะไฟล์ PNG/JPG เท่านั้น");
        }

        // ประมวลผลลบพื้นหลังที่ไม่ใช่สีขาว (เงา/กระดาษสี) ออกเป็น PNG โปร่งใสก่อนจัดเก็บ
        byte[] processed;
        try (java.io.InputStream in = file.getInputStream()) {
            processed = removeBackground(in.readAllBytes());
        }
        if (processed == null) {
            throw new IllegalArgumentException("ไม่สามารถอ่านไฟล์รูปภาพลายเซ็นได้");
        }

        Path dir = Paths.get(uploadDir, "signatures");
        Files.createDirectories(dir);

        // ลบไฟล์เดิม (ถ้ามีคนละนามสกุล)
        deleteFileQuietly(user.getSignaturePath());

        // จัดเก็บเป็น PNG (มี alpha channel) เสมอ — ใช้ไฟล์ที่ลบพื้นหลังแล้วเท่านั้น
        String name = user.getId() + ".png";
        Path target = dir.resolve(name).normalize();
        Files.write(target, processed);

        user.setSignaturePath(Paths.get(uploadDir, "signatures", name).toString());
        user.setSignatureUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
        return user.getSignaturePath();
    }

    /**
     * ลบพื้นหลังที่ไม่ใช่สีขาวออกจากรูปลายเซ็น แล้วคืน PNG ที่มี alpha channel
     * (พื้นหลัง = โปร่งใส, เส้นหมึก = ทึบ) ใช้ adaptive thresholding แบบ local mean (Bradley)
     * เพื่อรองรับแสง/เงา/กระดาษสีที่ไม่สม่ำเสมอ (ไม่ใช่ threshold ค่าคงที่)
     *
     * @return bytes ของ PNG โปร่งใส หรือ null ถ้าอ่านรูปไม่ได้
     */
    static byte[] removeBackground(byte[] input) throws IOException {
        BufferedImage src = ImageIO.read(new ByteArrayInputStream(input));
        if (src == null) {
            return null;
        }
        int w = src.getWidth();
        int h = src.getHeight();
        int[] gray = new int[w * h];
        boolean[] srcTransparent = new boolean[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int rgb = src.getRGB(x, y);
                int a = (rgb >>> 24) & 0xFF;
                int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
                if (a == 0) {
                    srcTransparent[y * w + x] = true;
                    gray[y * w + x] = 255; // จุดที่โปร่งใสอยู่แล้ว มองเป็นพื้นหลังขาว
                } else {
                    gray[y * w + x] = (r * 299 + g * 587 + b * 114) / 1000; // luminance (Rec.601)
                }
            }
        }

        // integral image สำหรับหาค่าเฉลี่ยเฉพาะที่แบบ O(1)
        long[] integral = new long[(w + 1) * (h + 1)];
        for (int y = 0; y < h; y++) {
            long rowSum = 0;
            for (int x = 0; x < w; x++) {
                rowSum += gray[y * w + x];
                integral[(y + 1) * (w + 1) + (x + 1)] = integral[y * (w + 1) + (x + 1)] + rowSum;
            }
        }

        int half = Math.max(4, Math.min(w, h) / 24);
        double t = 0.15; // Bradley: พิกเซลเข้มกว่าค่าเฉลี่ยเฉพาะที่ ×(1-t) = เส้นหมึก

        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int inkCount = 0;
        for (int y = 0; y < h; y++) {
            int y1 = Math.max(0, y - half), y2 = Math.min(h - 1, y + half);
            for (int x = 0; x < w; x++) {
                int x1 = Math.max(0, x - half), x2 = Math.min(w - 1, x + half);
                long sum = integral[(y2 + 1) * (w + 1) + (x2 + 1)]
                        - integral[y1 * (w + 1) + (x2 + 1)]
                        - integral[(y2 + 1) * (w + 1) + x1]
                        + integral[y1 * (w + 1) + x1];
                int count = (x2 - x1 + 1) * (y2 - y1 + 1);
                double localMean = (double) sum / count;
                if (!srcTransparent[y * w + x] && gray[y * w + x] < localMean * (1.0 - t)) {
                    inkCount++;
                    int rgb = src.getRGB(x, y);
                    out.setRGB(x, y, 0xFF000000 | (rgb & 0x00FFFFFF)); // เส้นหมึกทึบ (คงสีเดิม)
                } else {
                    out.setRGB(x, y, 0x00000000); // พื้นหลังโปร่งใส
                }
            }
        }

        // กันกรณี adaptive เข้มเกินจนเส้นหายหมด (< 0.5% ของพิกเซล) → fallback ด้วย Otsu (global)
        if (inkCount < (w * h) / 200) {
            int otsu = otsuThreshold(gray);
            out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    if (!srcTransparent[y * w + x] && gray[y * w + x] < otsu) {
                        int rgb = src.getRGB(x, y);
                        out.setRGB(x, y, 0xFF000000 | (rgb & 0x00FFFFFF));
                    } else {
                        out.setRGB(x, y, 0x00000000);
                    }
                }
            }
        }

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        ImageIO.write(out, "png", bos);
        return bos.toByteArray();
    }

    /** หาค่า threshold แบบ Otsu (global) สำหรับใช้เป็น fallback */
    private static int otsuThreshold(int[] gray) {
        int[] hist = new int[256];
        for (int v : gray) {
            hist[Math.min(255, Math.max(0, v))]++;
        }
        int total = gray.length;
        long sumAll = 0;
        for (int i = 0; i < 256; i++) {
            sumAll += (long) i * hist[i];
        }
        long sumB = 0;
        int wB = 0;
        double maxVar = -1;
        int threshold = 128;
        for (int i = 0; i < 256; i++) {
            wB += hist[i];
            if (wB == 0) {
                continue;
            }
            int wF = total - wB;
            if (wF == 0) {
                break;
            }
            sumB += (long) i * hist[i];
            double mB = (double) sumB / wB;
            double mF = (double) (sumAll - sumB) / wF;
            double between = (double) wB * wF * (mB - mF) * (mB - mF);
            if (between > maxVar) {
                maxVar = between;
                threshold = i;
            }
        }
        return threshold;
    }

    @Override
    public Optional<byte[]> get(User user) {
        if (user == null || user.getSignaturePath() == null || user.getSignaturePath().isBlank()) {
            return Optional.empty();
        }
        try {
            Path base = Paths.get(uploadDir).toAbsolutePath().normalize();
            Path raw = Paths.get(user.getSignaturePath());
            Path p = raw.isAbsolute() ? raw.normalize() : Paths.get("").toAbsolutePath().resolve(raw).normalize();
            if (!p.startsWith(base) || !Files.exists(p)) {
                return Optional.empty();
            }
            return Optional.of(Files.readAllBytes(p));
        } catch (Exception ex) {
            log.error("อ่านไฟล์ลายเซ็นไม่สำเร็จ: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    @Override
    @Transactional
    public void delete(User user) {
        deleteFileQuietly(user.getSignaturePath());
        user.setSignaturePath(null);
        user.setSignatureUpdatedAt(null);
        userRepository.save(user);
    }

    private void deleteFileQuietly(String path) {
        if (path == null || path.isBlank()) {
            return;
        }
        try {
            Path p = Paths.get(path).toAbsolutePath().normalize();
            Files.deleteIfExists(p);
        } catch (Exception ignored) {
            // ignore
        }
    }

    private String extOf(String name) {
        if (name == null) {
            return "";
        }
        int i = name.lastIndexOf('.');
        return i >= 0 ? name.substring(i + 1).toLowerCase() : "";
    }
}
