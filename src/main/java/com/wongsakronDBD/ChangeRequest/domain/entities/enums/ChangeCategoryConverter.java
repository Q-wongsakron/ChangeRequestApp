package com.wongsakronDBD.ChangeRequest.domain.entities.enums;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * แปลงค่า ChangeCategory ระหว่าง DB ↔ enum
 * - รองรับข้อมูลเก่าที่ยังเก็บเป็น "SOFTWARE" (ก่อนเปลี่ยนชื่อเป็น APPLICATION) เพื่อไม่ให้ระบบพัง
 * - ค่าที่ไม่รู้จัก → null (กัน error "No enum constant")
 */
@Converter(autoApply = true)
public class ChangeCategoryConverter implements AttributeConverter<ChangeCategory, String> {

    @Override
    public String convertToDatabaseColumn(ChangeCategory attribute) {
        return attribute == null ? null : attribute.name();
    }

    @Override
    public ChangeCategory convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isBlank()) {
            return null;
        }
        String v = dbData.trim().toUpperCase();
        if ("SOFTWARE".equals(v)) {
            return ChangeCategory.APPLICATION; // legacy value
        }
        try {
            return ChangeCategory.valueOf(v);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
