package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.SystemOwnerAssignment;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SystemOwnerAssignmentRepository extends JpaRepository<SystemOwnerAssignment, UUID> {

    List<SystemOwnerAssignment> findBySystemSystemId(UUID systemId);

    List<SystemOwnerAssignment> findByUserId(UUID userId);

    boolean existsByUserIdAndSystemSystemIdAndOwnershipType(UUID userId, UUID systemId, ChangeCategory ownershipType);

    /** มี System Owner ที่ผูกกับ (ระบบ + สาย) นี้หรือไม่ */
    boolean existsBySystemSystemIdAndOwnershipType(UUID systemId, ChangeCategory ownershipType);

    boolean existsByUserIdAndSystemSystemId(UUID userId, UUID systemId);

    void deleteBySystemSystemId(UUID systemId);

    List<SystemOwnerAssignment> findBySystemSystemIdIn(List<UUID> systemIds);
}
