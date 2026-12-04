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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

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

        Path dir = Paths.get(uploadDir, "signatures");
        Files.createDirectories(dir);

        // ลบไฟล์เดิม (ถ้ามีคนละนามสกุล)
        deleteFileQuietly(user.getSignaturePath());

        String name = user.getId() + "." + ext;
        Path target = dir.resolve(name).normalize();
        try (java.io.InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }

        user.setSignaturePath(Paths.get(uploadDir, "signatures", name).toString());
        user.setSignatureUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
        return user.getSignaturePath();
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
