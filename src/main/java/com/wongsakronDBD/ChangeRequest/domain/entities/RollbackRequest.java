package com.wongsakronDBD.ChangeRequest.domain.entities;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.RollbackStatus;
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
@Table(name = "rollback_requests")
public class RollbackRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "rollback_id", nullable = false, updatable = false)
    private UUID rollbackId;

    @Column(name = "rollback_code")
    private String rollbackCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "change_request_id", nullable = false)
    private ChangeRequest changeRequest;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requested_by", nullable = false)
    private User requestedBy;

    @Column(name = "reason", columnDefinition = "TEXT", nullable = false)
    private String reason;

    @Column(name = "schedule", columnDefinition = "TEXT")
    private String schedule;

    @Column(name = "responsible_person", columnDefinition = "TEXT")
    private String responsiblePerson;

    @Column(name = "procedure_steps", columnDefinition = "TEXT")
    private String procedureSteps;

    @Column(name = "required_resources", columnDefinition = "TEXT")
    private String requiredResources;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private RollbackStatus status;

    // ----- ผลการดำเนินการกู้คืน -----
    @Column(name = "result_note", columnDefinition = "TEXT")
    private String resultNote;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "result_recorded_by")
    private User resultRecordedBy;

    @Column(name = "result_recorded_at")
    private LocalDateTime resultRecordedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = RollbackStatus.REQUESTED;
        }
    }

}
