package com.wongsakronDBD.ChangeRequest.domain.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "systems")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SystemsOwn {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "system_id", nullable = false, unique = true)
    private UUID systemId;


    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    // true = อยู่ใน scope, false = อยู่นอก scope (null = ไม่ระบุ ถือว่าใน scope)
    @Column(name = "in_scope")
    private Boolean inScope;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "system_owner_id")
    private User systemOwn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_owner_id")
    private User serviceOwn;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
