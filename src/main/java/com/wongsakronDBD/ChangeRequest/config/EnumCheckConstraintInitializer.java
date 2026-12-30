package com.wongsakronDBD.ChangeRequest.config;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ApprovalDecision;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentType;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeType;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ImpactLevel;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.RollbackStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.TestResult;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * ปัญหาที่พบ: Hibernate (ddl-auto=update) สร้าง CHECK constraint ของคอลัมน์ enum ไว้ตอนที่ enum ยังมีค่าน้อย
 * และจะ "ไม่อัปเดต" constraint เดิมให้เมื่อ enum มีค่าเพิ่มภายหลัง ทำให้ insert/update ค่าใหม่ (เช่น CANCELLED,
 * EXECUTION_FAILED) ล้มเหลวด้วย error "violates check constraint"
 *
 * ตัวนี้จะ drop + recreate CHECK constraint ของทุก enum column ให้ตรงกับค่าใน enum ปัจจุบันทุกครั้งที่สตาร์ท
 * (ตั้งค่า app.schema.fix-enum-constraints=false เพื่อปิด)
 */
@Component
public class EnumCheckConstraintInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(EnumCheckConstraintInitializer.class);

    private final JdbcTemplate jdbcTemplate;
    private final boolean enabled;

    public EnumCheckConstraintInitializer(JdbcTemplate jdbcTemplate,
                                          @Value("${app.schema.fix-enum-constraints:true}") boolean enabled) {
        this.jdbcTemplate = jdbcTemplate;
        this.enabled = enabled;
    }

    /** table -> (column -> enum class) — ชื่อ constraint ที่ Hibernate สร้างคือ <table>_<column>_check */
    private Map<String, Map<String, Class<? extends Enum<?>>>> specs() {
        Map<String, Map<String, Class<? extends Enum<?>>>> specs = new LinkedHashMap<>();

        Map<String, Class<? extends Enum<?>>> cr = new LinkedHashMap<>();
        cr.put("status", ChangeStatus.class);
        cr.put("change_type", ChangeType.class);
        cr.put("change_category", ChangeCategory.class);
        cr.put("initial_decision", com.wongsakronDBD.ChangeRequest.domain.entities.enums.InitialDecision.class);
        cr.put("rejected_stage", com.wongsakronDBD.ChangeRequest.domain.entities.enums.RejectedStage.class);
        cr.put("impact_level", ImpactLevel.class);
        cr.put("urgency_level", UrgencyLevel.class);
        cr.put("requester_urgency", UrgencyLevel.class);
        cr.put("change_code_prefix", com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCodePrefix.class);
        specs.put("change_requests", cr);

        Map<String, Class<? extends Enum<?>>> sh = new LinkedHashMap<>();
        sh.put("old_status", ChangeStatus.class);
        sh.put("new_status", ChangeStatus.class);
        specs.put("status_history", sh);

        Map<String, Class<? extends Enum<?>>> att = new LinkedHashMap<>();
        att.put("category", AttachmentCategory.class);
        att.put("owner_type", AttachmentType.class);
        specs.put("attachments", att);

        specs.put("approvals", Map.of("approval_decision", ApprovalDecision.class));

        Map<String, Class<? extends Enum<?>>> ex = new LinkedHashMap<>();
        ex.put("test_by_owner_test_result", TestResult.class);
        ex.put("test_by_user_test_result", TestResult.class);
        ex.put("test_security_test_result", TestResult.class);
        specs.put("execution_results", ex);

        specs.put("rollback_requests", Map.of("status", RollbackStatus.class));
        specs.put("user_roles", Map.of("role", Role.class));
        specs.put("system_owner_assignment", Map.of("ownership_type", ChangeCategory.class));

        Map<String, Class<? extends Enum<?>>> scr = new LinkedHashMap<>();
        scr.put("record_status", com.wongsakronDBD.ChangeRequest.domain.entities.enums.StandardRecordStatus.class);
        scr.put("test_result", TestResult.class);
        scr.put("rollback_test_result", TestResult.class);
        scr.put("ack_status", com.wongsakronDBD.ChangeRequest.domain.entities.enums.StandardAckStatus.class);
        specs.put("standard_change_records", scr);

        return specs;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        backfillLegacyEnumValues();
        specs().forEach((table, columns) -> columns.forEach((column, enumType) -> fix(table, column, enumType)));
    }

    /**
     * migrate ค่า enum เดิมที่ถูกเปลี่ยนชื่อ ก่อนสร้าง CHECK constraint ใหม่
     * ปัจจุบัน: TestResult (PASS -> PASSED, FAIL -> FAILED, CONDITIONAL_PASS -> PASSED_WITH_CONDITIONS)
     * (ถ้าไม่ migrate ก่อน การ ADD CONSTRAINT จะล้มเพราะข้อมูลเดิมไม่ผ่าน check แล้ว constraint จะถูกทิ้งไป)
     */
    private void backfillLegacyEnumValues() {
        String[][] legacy = {
                {"execution_results", "test_by_owner_test_result"},
                {"execution_results", "test_by_user_test_result"},
                {"execution_results", "test_security_test_result"},
        };
        for (String[] tc : legacy) {
            try {
                jdbcTemplate.execute("UPDATE " + tc[0] + " SET " + tc[1] + " = CASE " + tc[1]
                        + " WHEN 'PASS' THEN 'PASSED' WHEN 'FAIL' THEN 'FAILED'"
                        + " WHEN 'CONDITIONAL_PASS' THEN 'PASSED_WITH_CONDITIONS' ELSE " + tc[1] + " END"
                        + " WHERE " + tc[1] + " IN ('PASS','FAIL','CONDITIONAL_PASS')");
            } catch (Exception ex) {
                log.warn("ข้ามการ migrate ค่า enum เดิมของ {}.{} : {}", tc[0], tc[1], ex.getMessage());
            }
        }
        // ChangeCategory: SOFTWARE (ค่าเดิม) -> APPLICATION (ค่าใหม่)
        migrateValue("change_requests", "change_category", "SOFTWARE", "APPLICATION");
        migrateValue("system_owner_assignment", "ownership_type", "SOFTWARE", "APPLICATION");
    }

    private void migrateValue(String table, String column, String from, String to) {
        try {
            int n = jdbcTemplate.update("UPDATE " + table + " SET " + column + " = ? WHERE " + column + " = ?", to, from);
            if (n > 0) {
                log.info("migrate {}.{} : {} -> {} ({} แถว)", table, column, from, to, n);
            }
        } catch (Exception ex) {
            log.warn("ข้ามการ migrate {}.{} : {}", table, column, ex.getMessage());
        }
    }

    private void fix(String table, String column, Class<? extends Enum<?>> enumType) {
        String constraintName = table + "_" + column + "_check";
        List<String> values = Arrays.stream(enumType.getEnumConstants())
                .map(Enum::name)
                .map(v -> "'" + v + "'")
                .collect(Collectors.toList());

        // เก็บนิยาม constraint เดิมไว้ (ถ้ามี) เพื่อกู้คืนกรณี ADD ใหม่ล้มเหลว — กันตารางหลุดการตรวจสอบ
        String oldDef = null;
        try {
            oldDef = jdbcTemplate.queryForObject(
                    "SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE conname = ? LIMIT 1",
                    String.class, constraintName);
        } catch (Exception ignored) {
            // ยังไม่มี constraint เดิม
        }

        try {
            jdbcTemplate.execute("ALTER TABLE " + table + " DROP CONSTRAINT IF EXISTS " + constraintName);
            jdbcTemplate.execute("ALTER TABLE " + table + " ADD CONSTRAINT " + constraintName
                    + " CHECK (" + column + " IN (" + String.join(", ", values) + "))");
            log.info("อัปเดต constraint {} ให้ตรงกับ {} ({} ค่า)", constraintName, enumType.getSimpleName(), values.size());
        } catch (Exception ex) {
            // ตารางอาจยังไม่มี หรือสร้าง constraint ไม่ได้ (เช่น เป็นเจ้าของไม่ตรง) — ไม่ให้ล้มการสตาร์ท
            log.warn("ข้ามการอัปเดต constraint {} : {}", constraintName, ex.getMessage());
            if (oldDef != null) {
                try {
                    jdbcTemplate.execute("ALTER TABLE " + table + " ADD CONSTRAINT " + constraintName + " " + oldDef);
                    log.warn("คืน constraint เดิม {} แล้ว", constraintName);
                } catch (Exception ex2) {
                    log.warn("คืน constraint เดิม {} ไม่สำเร็จ: {}", constraintName, ex2.getMessage());
                }
            }
        }
    }
}
