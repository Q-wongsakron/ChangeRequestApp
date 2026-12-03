package com.wongsakronDBD.ChangeRequest.domain.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/**
 * การจัดประชุมสรุปผลการเปลี่ยนแปลง (หน้า 3 ส่วนบนของแบบฟอร์ม ISMS-3FM-011)
 * ความสัมพันธ์ 1:1 กับ ChangeRequest
 */
@Entity
@Table(name = "change_meetings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ChangeMeeting {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "meeting_id", updatable = false, nullable = false)
    private UUID meetingId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "change_request_id", nullable = false, unique = true)
    private ChangeRequest changeRequest;

    @Column(name = "meeting_date")
    private LocalDate meetingDate;

    @Column(name = "meeting_time")
    private LocalTime meetingTime;

    @Column(name = "location", length = 255)
    private String location;

    @Column(name = "other", columnDefinition = "TEXT")
    private String otherNote;

    // ===== ฟิลด์เฉพาะ Major Change (ISMS-3FM-011) — เพิ่มแบบ nullable ไม่กระทบ Minor/Standard =====
    // รายชื่อผู้เข้าประชุม CAB ที่เลือกเชิญ (คั่นด้วย ,) — เก็บเป็นข้อความตามข้อกำหนด
    @Column(name = "cab_attendees", columnDefinition = "TEXT")
    private String cabAttendees;

    @Column(name = "agenda", columnDefinition = "TEXT")
    private String agenda;

    // รายงานการประชุม
    @Column(name = "minutes", columnDefinition = "TEXT")
    private String minutes;

    // มติที่ประชุม
    @Column(name = "resolution", columnDefinition = "TEXT")
    private String resolution;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
