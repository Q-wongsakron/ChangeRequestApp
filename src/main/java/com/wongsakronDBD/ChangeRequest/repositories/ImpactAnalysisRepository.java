package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.ImpactAnalyses;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ImpactAnalysisRepository extends JpaRepository<ImpactAnalyses, UUID> {
    Optional<ImpactAnalyses> findByChangeRequest(ChangeRequest changeRequest);

    Optional<ImpactAnalyses> findByChangeRequestChangeId(UUID changeId);

    // คำร้องที่ผู้ใช้เคยวิเคราะห์ / เคยลงนามทบทวน (สำหรับหน้าติดตามการดำเนินงาน)
    List<ImpactAnalyses> findByAnalyzedById(UUID analyzedById);

    List<ImpactAnalyses> findByReviewedById(UUID reviewedById);

}
