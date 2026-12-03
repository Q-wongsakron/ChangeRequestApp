package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.MajorPlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MajorPlanRepository extends JpaRepository<MajorPlan, UUID> {

    List<MajorPlan> findByChangeRequestChangeIdOrderByRoundAsc(UUID changeRequestId);

    Optional<MajorPlan> findFirstByChangeRequestChangeIdOrderByRoundDesc(UUID changeRequestId);

    void deleteByChangeRequestChangeId(UUID changeRequestId);
}
