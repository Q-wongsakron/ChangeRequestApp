package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.SystemRequestApprover;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SystemRequestApproverRepository extends JpaRepository<SystemRequestApprover, UUID> {

    List<SystemRequestApprover> findBySystemSystemId(UUID systemId);

    List<SystemRequestApprover> findByUserId(UUID userId);

    boolean existsByUserIdAndSystemSystemId(UUID userId, UUID systemId);

    boolean existsBySystemSystemId(UUID systemId);
}
