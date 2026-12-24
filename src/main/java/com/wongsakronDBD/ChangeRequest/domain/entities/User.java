package com.wongsakronDBD.ChangeRequest.domain.entities;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "users")
@Getter
@Setter
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    
    private UUID id;

    @Column(name = "username", length = 100, nullable = false, unique = true)
    private String username;

    @Column(name = "password", length = 255, nullable = false)
    private String password;

    @Column(name = "full_name", length = 150, nullable = false)
    private String fullName;

    @Column(name = "position", length = 150)
    private String position;

    @Column(name = "department", length = 150)
    private String department;

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "email", length = 150, nullable = false, unique = true)
    private String email;

    // LINE User ID สำหรับส่งการแจ้งเตือนผ่าน LINE (เว้นว่างได้)
    @Column(name = "line_user_id", length = 100)
    private String lineUserId;

    @Column(name = "discord_user_id", length = 32)
    private String discordUserId;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    // ลายเซ็น (ไฟล์รูป PNG/JPG ที่ผู้ใช้อัปโหลด+ครอปเอง) — เก็บ path ไฟล์ใต้ upload-dir
    @Column(name = "signature_path", length = 500)
    private String signaturePath;

    @Column(name = "signature_updated_at")
    private LocalDateTime signatureUpdatedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<UserRole> roles = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}