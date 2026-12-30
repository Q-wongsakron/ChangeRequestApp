# API Specification (Swagger-style Table)

## DBD Change Request Management System

| รายการ | ค่า |
|---|---|
| Base URL | `https://<host>` (ใต้ path ตามตาราง) |
| Authentication | `Authorization: Bearer <JWT>` ได้จาก `POST /auth/login` |
| Content-Type | `application/json` (ยกเว้น upload = `multipart/form-data`, export = ไฟล์) |
| รูปแบบ Error | `{ "message": "..." }` |

**สัญลักษณ์**
- 🔓 = ไม่ต้องล็อกอิน · 🔐 = ต้องล็อกอิน · `ADMIN` ฯลฯ = ต้องมีบทบาทนั้น · **owner/canView** = ผู้ร้องขอ/ผู้ที่ดูคำร้องได้ (ตรวจรายคำร้อง)
- **Params** = path/query · **Body** = request body (ชื่อ DTO) · **200** = response (ชื่อ DTO/ไฟล์)
- Error ร่วมทุกเส้น: **400** ข้อมูลผิด/ธุรกิจ · **401** ไม่ล็อกอิน · **403** ไม่มีสิทธิ์ · **404** ไม่พบ · **409** ชนกัน

---

### 🔑 Auth
| Method | Endpoint | Summary | Auth | Params | Body | 200 |
|---|---|---|---|---|---|---|
| POST | `/auth/register` | สมัคร/สร้างผู้ใช้ (bootstrap คนแรกตั้ง ADMIN ได้) | 🔓 | — | `RegisterRequest` | `{ message }` |
| POST | `/auth/login` | เข้าสู่ระบบ | 🔓 | — | `LoginRequest` | `{ token }` |

### 📝 Change Requests
| Method | Endpoint | Summary | Auth | Params | Body | 200 |
|---|---|---|---|---|---|---|
| POST | `/change-requests` | สร้างฉบับร่าง | 🔐 | — | `ChangeRequestCreateDto` | `ChangeRequestResponseDto` |
| GET | `/change-requests` | รายการของผู้ร้องขอ | 🔐 | `status,page,size` | — | `Page<ChangeRequestResponseDto>` |
| GET | `/change-requests/{id}` | รายละเอียดคำร้อง | canView | — | — | `ChangeRequestResponseDto` |
| PUT | `/change-requests/{id}` | แก้ไขข้อมูล | owner/ADMIN | — | `ChangeRequestUpdateDto` | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/submit` | ส่งคำร้อง | owner | — | `ChangeRequestSubmitDto` | `ChangeRequestResponseDto` |
| GET | `/change-requests/my-tasks` | งานที่ต้องทำ | 🔐 | — | — | `List<ChangeRequestResponseDto>` |
| GET | `/change-requests/tracking` | ติดตามการดำเนินงาน | 🔐 | — | — | `List<TrackingItemDto>` |
| POST | `/change-requests/{id}/initial-decision` | พิจารณารับคำร้อง | SYSTEM_OWNER, CHANGE_MANAGER | — | `InitialDecisionDto` | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/classify` | จัดประเภท/จัดระดับ | SYSTEM_OWNER, CHANGE_MANAGER | — | `ChangeRequestClassifyDto` | `ChangeRequestResponseDto` |
| GET | `/change-requests/{id}/system-analysis` | ดูผลวิเคราะห์ + ผู้รับผิดชอบ | canView | — | — | `ImpactAnalysisResponseDto` |
| POST | `/change-requests/{id}/system-analysis` | วิเคราะห์ผลกระทบ + มอบหมาย | SYSTEM_OWNER, CHANGE_MANAGER | — | `ImpactAnalysisDto` | `ImpactAnalysisResponseDto` |
| GET | `/change-requests/{id}/impact-analysis` | (alias ของ system-analysis) | canView | — | — | `ImpactAnalysisResponseDto` |
| POST | `/change-requests/{id}/review` | ทบทวนผลวิเคราะห์ (CM) | CHANGE_MANAGER, ADMIN | — | `ReviewImpactAnalysisDto` | `ImpactAnalysisResponseDto` |
| GET | `/change-requests/{id}/meeting` | ดูข้อมูลประชุม CAB | canView | — | — | `ChangeMeetingResponseDto` |
| POST | `/change-requests/{id}/meeting` | นัดประชุม CAB | canEdit | — | `ChangeMeetingDto` | `ChangeMeetingResponseDto` |
| POST | `/change-requests/{id}/assign` | มอบหมายผู้รับผิดชอบ | SYSTEM_OWNER, CHANGE_MANAGER, ADMIN | — | `AssignAssigneeDto` | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/decide` | อนุมัติ/ไม่อนุมัติ | SERVICE_OWNER, CAB, SYSTEM_OWNER, CHANGE_MANAGER | — | `ApprovalDecisionDto` | `ApprovalResponseDto` |
| GET | `/change-requests/{id}/approvals` | ประวัติการอนุมัติ | canView | — | — | `List<ApprovalResponseDto>` |
| POST | `/change-requests/{id}/execution-result` | บันทึกผลการดำเนินงาน/ทดสอบ | ASSIGNEE, CHANGE_MANAGER | — | `ExecutionResultDto` | `ExecutionResultResponseDto` |
| GET | `/change-requests/{id}/execution-result` | ดูผลการดำเนินงาน | canView | — | — | `List<ExecutionResultResponseDto>` |
| GET | `/change-requests/{id}/execution-results` | (alias) | canView | — | — | `List<ExecutionResultResponseDto>` |
| POST | `/change-requests/{id}/close` | ปิดคำร้อง | ASSIGNEE, ADMIN | — | `ChangeRequestCloseDto` | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/monitoring-log` | บันทึกการเฝ้าระวัง | SYSTEM_OWNER, ASSIGNEE, CHANGE_MANAGER | — | `MonitoringLogDto` | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/monitoring-issue` | บันทึกปัญหาที่พบ | SYSTEM_OWNER, CHANGE_MANAGER | — | `MonitoringLogDto` | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/retry` | ลองดำเนินการใหม่ | ASSIGNEE, SYSTEM_OWNER, CHANGE_MANAGER | — | — | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/cancel` | ยกเลิกคำร้อง | owner/ADMIN | — | — | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/acknowledge` | ลงนามรับทราบผลการปิด | SERVICE_OWNER, SYSTEM_OWNER | — | — | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/resubmit` | ส่งใหม่หลังถูกปฏิเสธ | owner | — | `ChangeRequestSubmitDto` | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/clone` | โคลนเป็นคำร้องใหม่ | canView | — | — | `ChangeRequestResponseDto` |
| GET | `/change-requests/{id}/status-history` | ประวัติการเปลี่ยนสถานะ | canView | — | — | `List<StatusHistoryResponseDto>` |

### 🟨 Major workflow (`/change-requests/{id}/major` — เฉพาะ MAJOR)
| Method | Endpoint | Summary | Auth | Params | Body | 200 |
|---|---|---|---|---|---|---|
| GET | `.../major` | สถานะของ Major | canView | — | — | `MajorStateDto` |
| POST | `.../major/meeting` | กำหนด/เชิญประชุม CAB | canEdit | — | `MajorMeetingDto` | `ChangeRequestResponseDto` |
| POST | `.../major/analysis` | วิเคราะห์ผลกระทบ | canEdit | — | `MajorAnalysisDto` | `ChangeRequestResponseDto` |
| POST | `.../major/minutes` | บันทึกการประชุม/มติ | canEdit | — | `MajorMinutesDto` | `ChangeRequestResponseDto` |
| POST | `.../major/plan` | แผนดำเนินงาน + แผนกู้คืน | canEdit | — | `MajorPlanDto` | `ChangeRequestResponseDto` |
| POST | `.../major/submit-review` | ส่งให้ CAB พิจารณา | canEdit | — | — | `ChangeRequestResponseDto` |
| POST | `.../major/cab-decision` | มติ CAB (รายคน) | CAB | — | `MajorDecisionDto` | `ChangeRequestResponseDto` |
| POST | `.../major/result` | ผลการดำเนินการ | ASSIGNEE | — | `MajorResultDto` | `ChangeRequestResponseDto` |
| POST | `.../major/revise` | ปรับแผนใหม่หลังกู้คืน | canEdit | — | — | `ChangeRequestResponseDto` |
| POST | `.../major/close` | ปิดงานหลังเฝ้าระวัง | canEdit | — | `MajorCloseDto` | `ChangeRequestResponseDto` |
| POST | `.../major/cab-ack` | CAB ลงนามรับทราบ | CAB | — | `MajorCloseDto` (optional) | `ChangeRequestResponseDto` |
| POST | `.../major/cancel` | ยกเลิกก่อน IMPLEMENTING | CHANGE_MANAGER, owner | — | `MajorCancelDto` | `ChangeRequestResponseDto` |

### 🟥 Emergency workflow (`/change-requests/{id}/emergency` — เฉพาะ EMERGENCY)
| Method | Endpoint | Summary | Auth | Params | Body | 200 |
|---|---|---|---|---|---|---|
| GET | `.../emergency` | สถานะ/ตัวนับเวลา/แผน | canView | — | — | `EmergencyStateDto` |
| POST | `.../emergency/declare` | ประกาศ Emergency + assign | canEdit | — | `EmergencyDeclareDto` | `ChangeRequestResponseDto` |
| POST | `.../emergency/start-plan` | เริ่มจัดทำแผน | canEdit | — | — | `ChangeRequestResponseDto` |
| POST | `.../emergency/plan` | บันทึกแผน | canEdit | — | `EmergencyPlanDto` | `ChangeRequestResponseDto` |
| POST | `.../emergency/start-implement` | เริ่มดำเนินการ | canEdit | — | — | `ChangeRequestResponseDto` |
| POST | `.../emergency/begin-implement` | เริ่มลงมือ | canEdit | — | — | `ChangeRequestResponseDto` |
| POST | `.../emergency/result` | ผลการดำเนินการ | ASSIGNEE | — | `EmergencyResultDto` | `ChangeRequestResponseDto` |
| POST | `.../emergency/revise` | ปรับแผน | canEdit | — | — | `ChangeRequestResponseDto` |
| POST | `.../emergency/close` | ปิดหลังเฝ้าระวัง | canEdit | — | `EmergencyReviewDto` | `ChangeRequestResponseDto` |
| POST | `.../emergency/impact` | บันทึกผลกระทบ | canEdit | — | `EmergencyReviewDto` | `ChangeRequestResponseDto` |
| POST | `.../emergency/approve` | อนุมัติ (อาจย้อนหลัง) | SERVICE_OWNER | — | `EmergencyApproveDto` | `ChangeRequestResponseDto` |
| POST | `.../emergency/sv-ack` | Service Owner ลงนามรับทราบ | SERVICE_OWNER | — | `EmergencyReviewDto` | `ChangeRequestResponseDto` |
| POST | `.../emergency/so-review` | System Owner ทบทวน | SYSTEM_OWNER | — | `EmergencyReviewDto` | `ChangeRequestResponseDto` |
| POST | `.../emergency/cm-report` | Change Manager รายงาน | CHANGE_MANAGER | — | `EmergencyReviewDto` | `ChangeRequestResponseDto` |
| POST | `.../emergency/cancel` | ยกเลิก | owner | — | `EmergencyCancelDto` | `ChangeRequestResponseDto` |

### 🟦 Standard record (`/change-requests/{id}/standard-record` — เฉพาะ STANDARD)
| Method | Endpoint | Summary | Auth | Params | Body | 200 |
|---|---|---|---|---|---|---|
| GET | `.../standard-record` | ดูแบบบันทึก ISMS-3FM-012 | canView | — | — | `StandardChangeRecordDto` |
| PUT | `.../standard-record` | บันทึก/แก้ไขแบบบันทึก | owner | — | `StandardChangeRecordDto` | `StandardChangeRecordDto` |
| POST | `.../standard-record/submit` | ส่งให้ผู้ดูแลระบบรับทราบ | owner | — | — | `StandardChangeRecordDto` |
| POST | `.../standard-record/acknowledge` | ผู้ดูแลระบบ/CM รับทราบ | SYSTEM_OWNER, CHANGE_MANAGER | — | — | `StandardChangeRecordDto` |

### 📎 Attachments
| Method | Endpoint | Summary | Auth | Params | Body | 200 |
|---|---|---|---|---|---|---|
| POST | `/attachments` | อัปโหลดไฟล์แนบ | 🔐 | — | `multipart`: `ownerType, ownerId, category, file` | `AttachmentResponseDto` |
| GET | `/attachments/by-change-request/{id}` | ไฟล์ของคำร้อง | canView | — | — | `List<AttachmentResponseDto>` |
| GET | `/attachments/by-rollback-request/{id}` | ไฟล์ของ rollback | canView | — | — | `List<AttachmentResponseDto>` |
| GET | `/attachments/{id}/download` | ดาวน์โหลดไฟล์ | canView | — | — | ไฟล์ (`application/octet-stream`) |
| GET | `/attachments/{id}/view` | เปิดดู inline | canView | — | — | ไฟล์ (image/pdf) |
| PUT | `/attachments/{id}` | แก้ meta (หมวด/ชื่อ) | canEdit | — | `AttachmentUpdateDto` | `AttachmentResponseDto` |
| DELETE | `/attachments/{id}` | ลบไฟล์ | canEdit | — | — | `204 No Content` |

### ↩️ Rollback requests
| Method | Endpoint | Summary | Auth | Params | Body | 200 |
|---|---|---|---|---|---|---|
| POST | `/rollback-requests` | ขอ Rollback | ASSIGNEE, SYSTEM_OWNER, CHANGE_MANAGER | — | `RollbackRequestDto` | `RollbackRequestResponseDto` |
| PUT | `/rollback-requests/{id}/status` | อัปเดตสถานะ rollback | ASSIGNEE, SYSTEM_OWNER, CHANGE_MANAGER | `status, resultNote` | — | `RollbackRequestResponseDto` |
| GET | `/rollback-requests/by-change-request/{changeRequestId}` | ดูของคำร้อง | canView | — | — | `List<RollbackRequestResponseDto>` |

### 🔔 Notifications
| Method | Endpoint | Summary | Auth | Params | Body | 200 |
|---|---|---|---|---|---|---|
| GET | `/notifications` | รายการแจ้งเตือน | 🔐 | `page,size` | — | `Page<NotificationResponseDto>` |
| GET | `/notifications/unread-count` | จำนวนที่ยังไม่อ่าน | 🔐 | — | — | `{ count }` |
| PUT | `/notifications/{id}/read` | ทำเป็นอ่านแล้ว | 🔐 | — | — | `NotificationResponseDto` |
| PUT | `/notifications/read-all` | อ่านทั้งหมด | 🔐 | — | — | `204 No Content` |
| GET | `/admin/notifications` | ดูค่าช่องทางแจ้งเตือน | ADMIN | — | — | `List<NotificationSettingDto>` |
| PUT | `/admin/notifications/{channel}` | ตั้งค่าช่องทาง + เปิด/ปิด | ADMIN | `channel`=EMAIL/LINE/TELEGRAM/DISCORD | `NotificationSettingDto` | `NotificationSettingDto` |
| POST | `/admin/notifications/{channel}/test` | ทดสอบส่ง | ADMIN | `to` | — | `{ ok, message }` |

### 👤 Users & Signature
| Method | Endpoint | Summary | Auth | Params | Body | 200 |
|---|---|---|---|---|---|---|
| GET | `/users/me` | โปรไฟล์ตัวเอง | 🔐 | — | — | `UserResponseDto` |
| PUT | `/users/me` | แก้โปรไฟล์ตัวเอง | 🔐 | — | `UserUpdateDto` | `UserResponseDto` |
| POST | `/users/me/signature` | อัปโหลดลายเซ็น | 🔐 | — | `multipart`: `file` | `{ hasSignature }` |
| GET | `/users/me/signature` | ดูลายเซ็นตัวเอง | 🔐 | — | — | รูป (`image/png`) |
| DELETE | `/users/me/signature` | ลบลายเซ็น | 🔐 | — | — | `200` |
| GET | `/users` | รายชื่อผู้ใช้ | ADMIN, SYSTEM_OWNER, SERVICE_OWNER, CHANGE_MANAGER, CAB | `role,q,page,size` | — | `Page<UserResponseDto>` |
| POST | `/users` | สร้างผู้ใช้ | ADMIN | — | `RegisterRequest` | `UserResponseDto` |
| PUT | `/users/{id}` | แก้ไขผู้ใช้ทุกฟิลด์ | ADMIN | — | `UserUpdateDto` | `UserResponseDto` |
| PUT | `/users/{id}/status` | เปิด/ปิดบัญชี | ADMIN | `active` | — | `UserResponseDto` |
| PUT | `/users/{id}/password` | ตั้ง/รีเซ็ตรหัสผ่าน | ADMIN | — | `{ password }` | `204 No Content` |
| DELETE | `/users/{id}` | ลบผู้ใช้ | ADMIN | — | — | `204 No Content` |

### 🖥️ Systems & System Owner Assignment
| Method | Endpoint | Summary | Auth | Params | Body | 200 |
|---|---|---|---|---|---|---|
| GET | `/systems` | รายการระบบ | 🔐 | — | — | `List<SystemsOwnResponseDto>` |
| POST | `/systems` | สร้างระบบ | ADMIN, CHANGE_MANAGER | — | `SystemsOwnCreateDto` | `SystemsOwnResponseDto` |
| PUT | `/systems/{id}` | แก้ไขระบบ | ADMIN, CHANGE_MANAGER | — | `SystemsOwnCreateDto` | `SystemsOwnResponseDto` |
| GET | `/system-owner-assignments` | ผู้ดูแลระบบตาม system | ADMIN | `systemId` | — | `List<SystemOwnerAssignmentResponseDto>` |
| GET | `/system-owner-assignments/all` | ทั้งหมด | ADMIN | — | — | `List<SystemOwnerAssignmentResponseDto>` |
| GET | `/system-owner-assignments/me` | ของตัวเอง | 🔐 | — | — | `List<SystemOwnerAssignmentResponseDto>` |
| POST | `/system-owner-assignments` | เพิ่มผู้ดูแลระบบ | ADMIN | — | `SystemOwnerAssignmentRequestDto` | `SystemOwnerAssignmentResponseDto` |
| DELETE | `/system-owner-assignments/{id}` | ลบ | ADMIN | — | — | `200` |

### 📊 Audit & Reports
| Method | Endpoint | Summary | Auth | Params | Body | 200 |
|---|---|---|---|---|---|---|
| GET | `/change-requests/audit` | รายการรายงานย้อนหลัง | SYSTEM_OWNER, CHANGE_MANAGER, SERVICE_OWNER, ASSIGNEE, ADMIN | `AuditFilterDto`+`page,size` | — | `Page<AuditItemDto>` |
| GET | `/change-requests/audit/groups` | จัดกลุ่ม | เดียวกัน | `AuditFilterDto`+`groupBy` | — | `List<AuditGroupDto>` |
| GET | `/change-requests/audit/summary` | สรุปภาพรวม | เดียวกัน | `AuditFilterDto` | — | `AuditSummaryDto` |
| GET | `/change-requests/audit/{id}` | ภาพรวมคำร้อง (timeline) | เดียวกัน | — | — | `AuditPreviewDto` |
| GET | `/change-requests/audit/export/pdf` | ส่งออกรายงาน PDF | เดียวกัน | `AuditFilterDto` + `includeToc,includeWatermark,includeRequesters,includeAssignees,includeHeatmap,includePrevCompare,includeLogo,includeQr` | — | ไฟล์ PDF |
| GET | `/change-requests/audit/export/excel` | ส่งออกรายงาน Excel | เดียวกัน | (เหมือน pdf) | — | ไฟล์ XLSX |
| GET | `/api/change-requests/{id}/export/pdf` | PDF ฟอร์ม ISMS-3FM-011 | canView | — | — | ไฟล์ PDF |
| GET | `/api/change-requests/{id}/export/standard-pdf` | PDF ฟอร์ม ISMS-3FM-012 | canView | — | — | ไฟล์ PDF |

### 🧭 Pages (Thymeleaf)
| Method | Endpoint | Summary |
|---|---|---|
| GET | `/` | redirect → `/dashboard` |
| GET | `/login`, `/dashboard`, `/requests`, `/requests/new`, `/requests/{id}`, `/requests/{id}/print` | หน้าจอหลัก |
| GET | `/tasks`, `/tracking`, `/audit`, `/admin`, `/profile` | หน้าจอตามบทบาท |

---

## Schemas (ย่อ)
| Schema | ฟิลด์สำคัญ |
|---|---|
| `LoginRequest` | username, password |
| `RegisterRequest` | username, password, fullName, email, roles[], lineUserId |
| `UserResponseDto` | id, username, fullName, email, position, department, phone, lineUserId(masked), roles[], active |
| `ChangeRequestResponseDto` | changeId, changeCode, changeType, changeCategory, status, urgency, impactLevel, requesterName, systemName, assignees[], acknowledgedBy*, + can* flags ทั้งหมด |
| `InitialDecisionDto` | decision(APPROVED/REJECTED), note |
| `ChangeRequestClassifyDto` | impactLevel, changeType, urgency |
| `ImpactAnalysisDto` | affectSystems, risks, mitigationMeasures, hasChangePlan, hasBackupPlan, hasRollBackPlan, chanePlanDetail, rollbackPlanDetail, backupDetail, otherDetail, assignees[{assigneeId,duty}], keepStatus |
| `AssignAssigneeDto` | assigneeId[], assignees[{assigneeId,duty}] |
| `ApprovalDecisionDto` | decision, reason |
| `ExecutionResultDto` | success, failureReason, rollbackPerformed, rollbackNotes, executionDate, testByOwner*/testByUser*/testSecurity*(performed,testResult,testerName,testDate,condition), notes, keepStatus |
| `ChangeRequestCloseDto` | impactFound, giveUp, immediate, note |
| `RollbackRequestDto` | changeId, reason, schedule, responsiblePerson, procedureSteps, requiredResource |
| `NotificationSettingDto` | channel, enabled, config{} |
| `AuditFilterDto` | from, to, systemIds[], statuses[], changeCategories[], urgencies[], impactLevels[], q |
| `AuditSummaryDto` | total, draft, inProgress, closedSuccess, closedFailed, rejected, cancelled, prevTotal, prevFrom, prevTo |

> Enums: `Role` (REQUESTER, SYSTEM_OWNER, CHANGE_MANAGER, SERVICE_OWNER, CAB, ASSIGNEE, ADMIN) · `ChangeType` (STANDARD, MINOR, MAJOR, EMERGENCY) · `ChangeStatus` (ดูรายการเต็มใน `System-Specification.md`) · `UrgencyLevel` (URGENT, NON_URGENT) · `ImpactLevel` (HIGH, MEDIUM)
