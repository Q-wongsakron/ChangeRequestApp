package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.ExecutionResults;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ExecutionResultRepository extends JpaRepository<ExecutionResults, UUID> {

    List<ExecutionResults> findByChangeRequest(ChangeRequest changeRequest);

    List<ExecutionResults> findByChangeRequestChangeId(UUID changeId);

    // คำร้องที่ผู้ใช้เคยบันทึกผลการดำเนินงาน (สำหรับหน้าติดตามการดำเนินงาน)
    List<ExecutionResults> findByExecutedById(UUID executedById);
}
