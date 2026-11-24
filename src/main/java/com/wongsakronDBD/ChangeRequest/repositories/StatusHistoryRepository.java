package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.StatusHistory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface StatusHistoryRepository extends JpaRepository<StatusHistory, UUID> {
    List<StatusHistory> findByChangeRequestOrderByChangedAtAsc(ChangeRequest changeRequest);

    List<StatusHistory> findByChangeRequestChangeIdAfterOrderByChangedAtAsc(UUID changeId);

    // วันที่ปิดล่าสุดของแต่ละคำร้อง (ใช้กับหน้ารายงานย้อนหลัง) — คืน [changeId, max(changedAt)]
    @Query("select sh.changeRequest.changeId, max(sh.changedAt) from StatusHistory sh " +
            "where sh.changeRequest.changeId in :ids and sh.newStatus in :closedStatuses " +
            "group by sh.changeRequest.changeId")
    List<Object[]> findClosedAtByChangeIds(@Param("ids") Collection<UUID> ids,
                                           @Param("closedStatuses") Collection<ChangeStatus> closedStatuses);
}
