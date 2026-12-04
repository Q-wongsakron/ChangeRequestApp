package com.wongsakronDBD.ChangeRequest.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * สร้าง/seed PostgreSQL sequence สำหรับเลขรันของรหัสคำร้อง (change_code)
 * เพื่อให้การออกเลขเป็นแบบ atomic (กันรหัสชนกันเมื่อมีการส่งคำร้องพร้อมกัน)
 *
 * - ถ้า sequence ยังไม่มี: สร้างใหม่
 * - seed ให้เริ่มต่อจากเลขรหัสเดิมสูงสุดที่มีอยู่ (กันชนกับข้อมูลเดิม)
 */
@Component
@Order(1)
public class ChangeCodeSequenceInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ChangeCodeSequenceInitializer.class);

    private final JdbcTemplate jdbcTemplate;

    public ChangeCodeSequenceInitializer(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        ensure("change_request_code_seq", "change_requests", "change_code");
        ensure("rollback_request_code_seq", "rollback_requests", "rollback_code");
    }

    private void ensure(String sequence, String table, String column) {
        try {
            jdbcTemplate.execute("CREATE SEQUENCE IF NOT EXISTS " + sequence);
            // seed ให้ nextval เริ่มที่ max+1 (ถ้าไม่มีข้อมูลเลย ให้เริ่มที่ 1)
            jdbcTemplate.execute("SELECT setval('" + sequence + "', GREATEST(COALESCE(("
                    + "SELECT MAX(CAST(SUBSTRING(" + column + " FROM '([0-9]+)$') AS integer)) FROM " + table
                    + "), 1), 1))");
            log.info("เตรียม sequence {} สำหรับออกเลขรหัสเรียบร้อย", sequence);
        } catch (Exception ex) {
            // ตารางอาจยังไม่มีในรอบแรก — ปล่อยผ่านได้ (จะ seed อีกครั้งเมื่อสตาร์ทครั้งถัดไป)
            log.warn("ข้ามการเตรียม sequence {} : {}", sequence, ex.getMessage());
        }
    }
}
