package com.wongsakronDBD.ChangeRequest.domain.dtos;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

/**
 * กลุ่มผลลัพธ์ของหน้ารายงานย้อนหลัง (accordion header) — มีจำนวน CR ในกลุ่ม
 */
@Getter
@Setter
@AllArgsConstructor
public class AuditGroupDto {
    private String key;
    private String label;
    private long count;
}
