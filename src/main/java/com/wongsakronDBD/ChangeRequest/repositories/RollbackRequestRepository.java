package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.RollbackRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface RollbackRequestRepository extends JpaRepository<RollbackRequest, UUID> {

    List<RollbackRequest> findByChangeRequest(ChangeRequest changeRequest);

    List<RollbackRequest> findByChangeRequestChangeId(UUID changeId);

    // ออกเลขรันรหัส Rollback แบบ atomic จาก sequence (กันรหัสชนกันเมื่อสร้างพร้อมกัน)
    @Query(value = "select nextval('rollback_request_code_seq')", nativeQuery = true)
    Long nextRollbackCodeSequence();

    // จำนวน rollback ของชุดคำร้องที่กำหนด (สำหรับรายงานย้อนหลัง)
    long countByChangeRequestChangeIdIn(Collection<UUID> changeIds);

    // จำนวน rollback แยกตามชื่อระบบ — คืน [systemName, count]
    @Query("select cr.system.name, count(rb) from RollbackRequest rb join rb.changeRequest cr "
            + "where cr.changeId in :ids group by cr.system.name order by count(rb) desc")
    List<Object[]> countBySystemForChangeIds(@Param("ids") Collection<UUID> ids);

}
