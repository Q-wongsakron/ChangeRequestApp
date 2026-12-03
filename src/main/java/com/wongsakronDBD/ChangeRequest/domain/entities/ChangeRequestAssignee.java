package com.wongsakronDBD.ChangeRequest.domain.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "change_request_assignee")
public class ChangeRequestAssignee {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "assignee_id", updatable = false, nullable = false)
    private UUID assigneeId;


    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "change_request_id", nullable = false)
    private ChangeRequest changeRequest;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id",nullable = false)
    private User user;

    // หน้าที่/บทบาทในคำร้องนี้ (ฟอร์มหน้า 3: "หน้าที่")
    @Column(name = "duty", length = 255)
    private String duty;

    @Column(name = "assigned_by", nullable = false)
    private String assignedBy;

    @Column(name = "assigned_at", nullable = false, updatable = false)
    private LocalDateTime assignedAt;

    @PrePersist
    protected void onCreate(){
        if (this.assignedAt == null) this.assignedAt = LocalDateTime.now();
    }
}
