package com.wongsakronDBD.ChangeRequest.config;

import org.springframework.beans.TypeMismatchException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @Value("${spring.servlet.multipart.max-file-size:25MB}")
    private String maxFileSize;

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        Map<String, String> error = new HashMap<>();
        error.put("message", "ไฟล์มีขนาดใหญ่เกินกำหนด (สูงสุด " + maxFileSize + ")");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    /** ข้อมูลชนกัน (unique/foreign key/check constraint) → 409 */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> handleDataIntegrity(DataIntegrityViolationException ex) {
        Map<String, String> error = new HashMap<>();
        error.put("message", "ข้อมูลซ้ำหรือไม่ตรงเงื่อนไขของฐานข้อมูล กรุณาตรวจสอบอีกครั้ง");
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error);
    }

    /** มีผู้ใช้อื่นแก้ไขข้อมูลเดียวกันไปแล้ว (optimistic lock) → 409 */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<Map<String, String>> handleOptimisticLock(ObjectOptimisticLockingFailureException ex) {
        Map<String, String> error = new HashMap<>();
        error.put("message", "ข้อมูลถูกแก้ไขโดยผู้ใช้อื่น กรุณารีเฟรชแล้วลองใหม่");
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidationErrors(MethodArgumentNotValidException ex) {
        // ถ้าเป็น "รูปแบบผิด" (เช่น วันที่/ตัวเลข) → คืนข้อความเดียวที่เป็นมิตร ไม่โชว์ข้อความดิบของ Spring
        boolean typeMismatch = ex.getBindingResult().getFieldErrors().stream()
                .anyMatch(e -> "typeMismatch".equals(e.getCode()));
        if (typeMismatch) {
            log.warn("Bad request input (type mismatch): {}", ex.getMessage());
            Map<String, String> error = new HashMap<>();
            error.put("message", "ข้อมูลที่ส่งมาไม่ถูกต้อง — กรุณาตรวจสอบรูปแบบ (เช่น วันที่ต้องเป็น YYYY-MM-DD) แล้วลองใหม่อีกครั้ง");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
        }
        Map<String, String> errors = new HashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.put(error.getField(), error.getDefaultMessage());
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errors);
    }

    /**
     * ค่าที่ส่งมามี "รูปแบบผิด" เช่น วันที่ไม่ใช่ YYYY-MM-DD, ตัวเลขผิดรูปแบบ
     * — คืนข้อความที่เป็นมิตรแทนข้อความดิบของ Spring (ไม่พ่น stack trace ของผู้ใช้)
     */
    @ExceptionHandler({BindException.class, TypeMismatchException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<Map<String, String>> handleBadInput(Exception ex) {
        log.warn("Bad request input: {}", ex.getMessage());
        Map<String, String> error = new HashMap<>();
        error.put("message", "ข้อมูลที่ส่งมาไม่ถูกต้อง — กรุณาตรวจสอบรูปแบบ (เช่น วันที่ต้องเป็น YYYY-MM-DD) แล้วลองใหม่อีกครั้ง");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    /** body เป็น JSON ที่ผิดรูปแบบ/อ่านไม่ได้ → 400 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> handleNotReadable(HttpMessageNotReadableException ex) {
        log.warn("Unreadable request body: {}", ex.getMessage());
        Map<String, String> error = new HashMap<>();
        error.put("message", "ข้อมูลที่ส่งมาไม่ถูกต้อง (รูปแบบไม่ครบถ้วนหรือผิดชนิด)");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> handleIllegalState(IllegalStateException ex){
        // ข้อผิดพลาดเชิงธุรกิจ (คาดหมายได้) — log แบบสั้น ไม่พ่น stack trace
        log.warn("IllegalStateException: {}", ex.getMessage());
        Map<String, String> error = new HashMap<>();
        error.put("message",ex.getMessage());

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, String>> handleRuntimeException(RuntimeException ex){
        // ส่วนใหญ่เป็นข้อความเชิงธุรกิจ (เช่น "ไม่พบคำร้อง") — log สั้น ไม่พ่น stack
        log.warn("RuntimeException: {}", ex.getMessage());
        Map<String, String> error = new HashMap<>();
        error.put("message",ex.getMessage());

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleIllegalArgument(IllegalArgumentException ex){
        log.warn("IllegalArgumentException: {}", ex.getMessage());
        Map<String, String> error = new HashMap<>();
        error.put("message",ex.getMessage());

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, String>> handleAccessDenied(AccessDeniedException ex) {
        Map<String, String> error = new HashMap<>();
        error.put("message", ex.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(error);
    }

    /** External notification channel: email (SMTP) failures -> 502 with a clear message (not 404). */
    @ExceptionHandler(org.springframework.mail.MailException.class)
    public ResponseEntity<Map<String, String>> handleMail(org.springframework.mail.MailException ex) {
        log.warn("Mail send failed: {}", ex.getMessage());
        Map<String, String> error = new HashMap<>();
        error.put("message", "ส่งอีเมลไม่สำเร็จ: " + ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(error);
    }

    /** External notification channel: LINE/Telegram/Discord (HTTP) failures -> 502 with a clear message. */
    @ExceptionHandler(org.springframework.web.client.RestClientException.class)
    public ResponseEntity<Map<String, String>> handleRestClient(org.springframework.web.client.RestClientException ex) {
        log.warn("Notification HTTP send failed: {}", ex.getMessage());
        Map<String, String> error = new HashMap<>();
        error.put("message", "ส่งการแจ้งเตือนไม่สำเร็จ: " + ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(error);
    }
}
