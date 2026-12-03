package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.EmergencyPlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EmergencyPlanRepository extends JpaRepository<EmergencyPlan, UUID> {

    List<EmergencyPlan> findByChangeRequestChangeIdOrderByRoundAsc(UUID changeRequestId);

    Optional<EmergencyPlan> findFirstByChangeRequestChangeIdOrderByRoundDesc(UUID changeRequestId);

    void deleteByChangeRequestChangeId(UUID changeRequestId);
}
