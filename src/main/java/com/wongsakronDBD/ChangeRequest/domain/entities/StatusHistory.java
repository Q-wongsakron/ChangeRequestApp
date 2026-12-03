package com.wongsakronDBD.ChangeRequest.domain.entities;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@Table(name = "status_history")
public class StatusHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "status_history_id", updatable = false, nullable = false)
    private UUID statusHistoryId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "change_request_id", nullable = false)
    private ChangeRequest changeRequest;

    @Column(name = "old_status")
    @Enumerated(EnumType.STRING)
    private ChangeStatus oldStatus;

    @Column(name = "new_status")
    @Enumerated(EnumType.STRING)
    private ChangeStatus newStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by", nullable = false)
    private User changedBy;

    @Column(name = "note", columnDefinition = "TEXT")
    private String note;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private LocalDateTime changedAt;

    @PrePersist
    protected void OnCreate () {
        if (this.changedAt == null) {
            this.changedAt = LocalDateTime.now();
        }
    }
}
