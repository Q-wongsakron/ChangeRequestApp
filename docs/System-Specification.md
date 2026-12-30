# เอกสารข้อกำหนดระบบ (Software Specification)

## DBD Change Request Management System

| รายการ | รายละเอียด |
|---|---|
| เวอร์ชันเอกสาร | 1.0 |
| สถานะ | Draft |
| ชื่อระบบ | ระบบบริหารจัดการคำร้องขอเปลี่ยนแปลง (Change Request) ตามมาตรฐาน ISMS |
| เทคโนโลยีหลัก | Java 25 · Spring Boot 4.1.2 · PostgreSQL 16 · Thymeleaf · JWT · Google Cloud Run |
| วันที่จัดทำ | 08/12/2026 |

---

## 1. บทนำ

### 1.1 วัตถุประสงค์
เอกสารนี้ระบุข้อกำหนดเชิงหน้าที่และไม่ใช่เชิงหน้าที่ ตลอดจนการออกแบบสถาปัตยกรรมของระบบ Change Request Management เพื่อให้ทีมพัฒนา ผู้ทดสอบ และผู้มีส่วนได้ส่วนเสียเข้าใจขอบเขตและพฤติกรรมของระบบตรงกัน

### 1.2 ขอบเขต
ครอบคลุมการสร้าง/ส่ง/ติดตามคำร้องขอเปลี่ยนแปลง, การพิจารณา–อนุมัติ (รวม CAB), การวิเคราะห์ผลกระทบ, การมอบหมายผู้รับผิดชอบ, การดำเนินการ–ทดสอบ–กู้คืน, การเฝ้าระวังผลกระทบ, การปิดและลงนามรับทราบ, การแจ้งเตือนหลายช่องทาง, การส่งออกเอกสาร ISMS และรายงานออดิท และหน้าผู้ดูแลระบบ

ไม่ครอบคลุม: ระบบ HR/บัญชี, การเชื่อมต่อ CMDB ภายนอก, การยืนยันตัวตนกับ AD/LDAP (ปัจจุบันใช้บัญชีภายใน + JWT)

### 1.3 ผู้มีส่วนได้ส่วนเสีย
Requester · System Owner · Service Owner · Change Manager · CAB · Assignee · Administrator · ผู้ตรวจสอบภายใน (ISMS)

### 1.4 นิยามและคำย่อ
| คำ | ความหมาย |
|---|---|
| CR | Change Request (คำร้องขอเปลี่ยนแปลง) |
| CAB | Change Advisory Board |
| ISMS-3FM-011 | แบบฟอร์มคำร้องขอเปลี่ยนแปลง |
| ISMS-3FM-012 | แบบบันทึก Standard Change |
| RBAC | Role-Based Access Control |
| SLA | Service Level Agreement |

### 1.5 เอกสารอ้างอิง
ISMS-2PR-003 (Change Management Control Procedure) · ISMS-3FM-011 · ISMS-3FM-012

---

## 2. ภาพรวมระบบและสถาปัตยกรรม

ระบบเป็นเว็บแอปพลิเคชันแบบ Layered (Controller → Service → Repository) ทำงานแบบ Stateless ด้วย JWT หน้าจอเป็น Thymeleaf page shell แล้วโหลดข้อมูลผ่าน REST API ที่ป้องกันด้วยสิทธิ์

```
┌───────────────────────────────────────────────┐
│                    Browser                    │
│   Thymeleaf + TailwindCSS + Vanilla JS (JWT)  │
└───────────────────────┬───────────────────────┘
                        │  REST / Bearer JWT
┌───────────────────────▼───────────────────────┐
│               Spring Boot Application         │
│   Security (JWT + RBAC)                       │
│      └─ Controllers                           │
│           └─ Services / Workflow              │
│                ├─ Exporters (PDF / Excel)     │
│                └─ Notification Dispatch       │
│           └─ Repositories (Spring Data JPA)   │
└───────────┬───────────────────────┬───────────┘
            ▼                       ▼
   ┌─────────────────┐     ┌──────────────────────────┐
   │  PostgreSQL 16  │     │ Email / LINE / Telegram / │
   │  (Cloud SQL)    │     │ Discord (external)        │
   └─────────────────┘     └──────────────────────────┘
```

---

## 3. บทบาทและสิทธิ์ (Role Matrix)

| ความสามารถ | Requester | System Owner | Change Manager | Service Owner | CAB | Assignee | Admin |
|---|:--:|:--:|:--:|:--:|:--:|:--:|:--:|
| สร้าง/ส่ง/ยกเลิกคำร้อง | x |  |  |  |  |  | x |
| พิจารณารับ + จัดประเภท |  | x | x |  |  |  | x |
| วิเคราะห์ผลกระทบ + มอบหมาย |  | x | x |  |  |  | x |
| ทบทวนผลวิเคราะห์ |  |  | x |  |  |  | x |
| อนุมัติ (Minor) / CAB (Major) |  |  |  | x | x |  | x |
| บันทึกผลดำเนินงาน/ทดสอบ |  |  |  |  |  | x | x |
| ขอ Rollback |  | x | x | x |  | x | x |
| เฝ้าระวัง/ปิดคำร้อง |  | x |  |  |  | x | x |
| ลงนามรับทราบผลการปิด |  | x |  | x | x |  | x |
| จัดการผู้ใช้/ระบบ/ช่องทางแจ้งเตือน |  |  |  |  |  |  | x |

---

## 4. กระบวนการทำงาน (Workflow)

### 4.1 เส้นทางสถานะหลัก (Workflow Diagram)

```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> SUBMITTED : submit
    DRAFT --> IN_PROGRESS : submit (Standard pre-approved)
    SUBMITTED --> SUBMITTED : initial-decision (อนุมัติรับ)
    SUBMITTED --> REJECTED : initial-decision (ปฏิเสธ)
    SUBMITTED --> SCREENING : classify
    SCREENING --> PENDING_REVIEW : system-analysis + มอบหมาย
    PENDING_REVIEW --> PENDING_APPROVAL : review (CM)
    PENDING_APPROVAL --> APPROVED : decide (อนุมัติ)
    PENDING_APPROVAL --> REJECTED : decide (ไม่อนุมัติ)
    APPROVED --> MONITORING : execution (สำเร็จ)
    APPROVED --> CLOSED_FAILED : execution (ไม่สำเร็จ)
    APPROVED --> CLOSED_FAILED : เปิดคำร้องกู้คืน
    IN_PROGRESS --> MONITORING : execution (สำเร็จ)
    IN_PROGRESS --> CLOSED_FAILED : execution (ไม่สำเร็จ)
    MONITORING --> CLOSED_SUCCESS : close
    MONITORING --> CLOSED_FAILED : close (ยุติ)
    MONITORING --> CLOSED_FAILED : เปิดคำร้องกู้คืน
    CLOSED_FAILED --> CLOSED_FAILED : ลงนามรับทราบผล
    CLOSED_SUCCESS --> CLOSED_SUCCESS : ลงนามรับทราบผล
    DRAFT --> CANCELLED : cancel
    SUBMITTED --> CANCELLED : cancel
    note right of CLOSED_FAILED
      บันทึกผล "ไม่สำเร็จ" หรือเปิดคำร้องกู้คืน → ปิดเป็น CLOSED_FAILED
      แล้วเข้าสู่ขั้น "ลงนามรับทราบผล" (Service Owner / System Owner / Admin)
      Standard (pre-approved) ใช้การรับทราบผ่าน ISMS-3FM-012 แทน
    end note
```

### 4.2 ตารางเปลี่ยนสถานะที่สำคัญ

| จาก | การกระทำ | ไป | ผู้มีสิทธิ์หลัก |
|---|---|---|---|
| DRAFT | submit | SUBMITTED / IN_PROGRESS (Standard) | Requester |
| SUBMITTED | initial-decision | SUBMITTED (อนุมัติรับ) / REJECTED | CM / System Owner |
| SUBMITTED | classify | SCREENING | System Owner |
| SCREENING | system-analysis | PENDING_REVIEW | System Owner |
| PENDING_REVIEW | review | PENDING_APPROVAL | Change Manager |
| PENDING_APPROVAL | decide | APPROVED / REJECTED | Service Owner / CAB |
| APPROVED / IN_PROGRESS | execution-result | MONITORING (สำเร็จ) / CLOSED_FAILED (ไม่สำเร็จ) | Assignee |
| APPROVED / MONITORING | เปิดคำร้องกู้คืน | CLOSED_FAILED | Assignee / System Owner / Change Manager |
| MONITORING | close | CLOSED_SUCCESS / CLOSED_FAILED | Assignee |
| CLOSED_SUCCESS / CLOSED_FAILED | acknowledge | คงสถานะ + บันทึกผู้ลงนาม/วันที่ | Service Owner / System Owner (ระบบ+ฝ่าย) / Admin |
| IN_PROGRESS (Standard) | execution-result (ไม่สำเร็จ + กู้คืน) | IN_PROGRESS (คงเดิม) | Assignee |

### 4.3 สี่เส้นทาง (Four Flows)

- **Standard** (Pre-approved, ISMS-3FM-012) — ส่งแล้วดำเนินการได้ทันที ปิดด้วยการลงนามรับทราบ (ผู้ดูแลระบบ/System Owner) — **ไม่ใช้ส่วนเปิดคำร้องกู้คืน และ "ไม่สำเร็จ + กู้คืน" ยังกลับไปดำเนินการใหม่ (คงเดิม)**
- **Minor** — อนุมัติโดย Service Owner
- **Major** — ผ่าน CAB (นัดประชุม → วิเคราะห์ → พิจารณาแผน → เฝ้าระวัง → CAB ลงนามรับทราบ)
- **Emergency** — เร่งด่วน เป้าหมาย 12 ชั่วโมง ประกาศ Emergency, แผนย้อนหลัง, Service Owner ลงนามรับทราบ

> **กฎร่วม (ใช้กับ Minor/Major/Emergency):** เมื่อ assignee บันทึกผลว่า **"ไม่สำเร็จ"** (จะกู้คืนระบบแล้วหรือไม่ก็ตาม) หรือ **เปิดคำร้องกู้คืนระบบ** → ปิดคำร้องเป็น `CLOSED_FAILED` ทันที แล้วเข้าสู่ขั้น **"ลงนามรับทราบผล"** (Service Owner / System Owner ของระบบ+ฝ่ายนั้น / Admin) — ไม่มีเส้นทาง "กลับไปปรับแผนใหม่ (ROLLED_BACK)" จาก action บันทึกผลแล้ว

**Standard — แผนภาพสถานะ** (Pre-approved, ISMS-3FM-012)

```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> IN_PROGRESS : submit (Standard pre-approved)
    IN_PROGRESS --> IN_PROGRESS : กรอก/บันทึกแบบ ISMS-3FM-012
    IN_PROGRESS --> IN_PROGRESS : ส่งแบบให้ผู้ดูแลระบบ (record: AWAITING_ACK)
    IN_PROGRESS --> CLOSED_SUCCESS : ผู้ดูแลระบบลงนามรับทราบ
    DRAFT --> CANCELLED : cancel
    note right of IN_PROGRESS
      สถานะ CR คงเป็น IN_PROGRESS
      ขณะที่แบบบันทึก (standard_change_records)
      เดิน record_status: IN_PROGRESS → AWAITING_ACK → ACKNOWLEDGED
    end note
```

**Minor — แผนภาพสถานะ**

```mermaid
stateDiagram-v2
    [*] --> SUBMITTED
    SUBMITTED --> SUBMITTED : initial-decision (อนุมัติรับ)
    SUBMITTED --> SCREENING : classify
    SCREENING --> PENDING_REVIEW : system-analysis + มอบหมาย
    PENDING_REVIEW --> PENDING_APPROVAL : review (CM)
    PENDING_APPROVAL --> APPROVED : decide (Service Owner อนุมัติ)
    PENDING_APPROVAL --> REJECTED : ไม่อนุมัติ
    APPROVED --> MONITORING : execution สำเร็จ
    APPROVED --> CLOSED_FAILED : execution ไม่สำเร็จ
    IN_PROGRESS --> MONITORING : execution สำเร็จ
    IN_PROGRESS --> CLOSED_FAILED : execution ไม่สำเร็จ
    MONITORING --> CLOSED_SUCCESS : close (สำเร็จ)
    MONITORING --> CLOSED_FAILED : close (ยุติ)
    MONITORING --> CLOSED_FAILED : เปิดคำร้องกู้คืน
    CLOSED_SUCCESS --> CLOSED_SUCCESS : ลงนามรับทราบ
    CLOSED_FAILED --> CLOSED_FAILED : ลงนามรับทราบ
```

**Major — แผนภาพสถานะ**

```mermaid
stateDiagram-v2
    [*] --> CAB_MEETING_SCHEDULED
    CAB_MEETING_SCHEDULED --> CAB_ANALYZING : ประชุม CAB
    CAB_ANALYZING --> PLAN_PREPARATION : วิเคราะห์ + กำหนดผู้รับผิดชอบ
    PLAN_PREPARATION --> CAB_REVIEW : ส่งแผนให้ CAB พิจารณา
    CAB_REVIEW --> IMPLEMENTING : อนุมัติแผน
    CAB_REVIEW --> REJECTED : ไม่อนุมัติ
    IMPLEMENTING --> MONITORING : ดำเนินการสำเร็จ
    IMPLEMENTING --> CLOSED_FAILED : บันทึกผลไม่สำเร็จ (แม้กู้คืนแล้ว)
    IMPLEMENTING --> CLOSED_FAILED : เปิดคำร้องกู้คืน
    MONITORING --> CLOSED_FAILED : เปิดคำร้องกู้คืน
    MONITORING --> AWAITING_CAB_ACK : เฝ้าระวังครบ
    AWAITING_CAB_ACK --> CLOSED_SUCCESS : CAB ลงนามรับทราบ
    CLOSED_FAILED --> CLOSED_FAILED : ลงนามรับทราบผล
    note right of CLOSED_FAILED
      เส้นทาง ROLLED_BACK / ปรับแผนใหม่ (REVISE_PLAN)
      ถูกยกเลิกจาก action บันทึกผล — ไม่สำเร็จ = ปิดงานทันที
    end note
```

**Emergency — แผนภาพสถานะ**

```mermaid
stateDiagram-v2
    [*] --> EMERGENCY_ASSIGNED
    EMERGENCY_ASSIGNED --> PLAN_PREPARATION : ทำแผนก่อน
    EMERGENCY_ASSIGNED --> IMPLEMENTING : ลงมือก่อน (เร่งด่วน)
    PLAN_PREPARATION --> IMPLEMENTING : เริ่มดำเนินการ
    IMPLEMENTING --> MONITORING : สำเร็จ
    IMPLEMENTING --> CLOSED_FAILED : บันทึกผลไม่สำเร็จ (แม้กู้คืนแล้ว)
    IMPLEMENTING --> CLOSED_FAILED : เปิดคำร้องกู้คืน
    MONITORING --> CLOSED_FAILED : เปิดคำร้องกู้คืน
    MONITORING --> AWAITING_ACK : เฝ้าระวังครบ
    AWAITING_ACK --> CLOSED_SUCCESS : Service Owner ลงนามรับทราบ
    CLOSED_FAILED --> CLOSED_FAILED : Service Owner ลงนามรับทราบผล
    note right of CLOSED_FAILED
      เส้นทาง ROLLED_BACK / ปรับแผน ถูกยกเลิกจาก action บันทึกผล
    end note
```

### 4.6 กฎการปิดงานไม่สำเร็จ & การลงนามรับทราบ & การล็อกลายเซ็น

**ก. บันทึกผล "ไม่สำเร็จ" (Minor / Major / Emergency)**
- assignee บันทึกผลดำเนินงานว่าไม่สำเร็จ (จะกู้คืนระบบแล้วหรือไม่ก็ตาม) → ตั้งสถานะเป็น `CLOSED_FAILED`
- เข้าสู่ขั้น **"ลงนามรับทราบผล"** ทันที (แถบความคืบหน้าชี้ที่ขั้นสุดท้าย)
- *ยกเว้น Standard (pre-approved): "ไม่สำเร็จ + กู้คืน" คงสถานะ `IN_PROGRESS` (กลับไปดำเนินการใหม่) และใช้การรับทราบผ่าน ISMS-3FM-012*

**ข. เปิดคำร้องกู้คืนระบบ (Rollback Request)**
- เปิดได้ทุก flow (Minor/Major/Emergency) เมื่ออยู่ช่วงหลังอนุมัติขึ้นไป: `APPROVED`, `IN_PROGRESS`, `MONITORING`, `EXECUTION_FAILED`, `IMPLEMENTING`, `ROLLED_BACK`, `AWAITING_CAB_ACK`, `EMERGENCY_ASSIGNED`, `AWAITING_ACK`, `CLOSED_SUCCESS`
- เปิดแล้ว → ปิดคำร้องเดิมเป็น `CLOSED_FAILED` ทันที + เข้าสู่ขั้นลงนามรับทราบ
- **แนบไฟล์เอกสารกู้คืนได้** ทั้งตอนเปิดคำร้อง และภายหลัง (ปุ่ม "แนบไฟล์" ที่การ์ดคำร้องกู้คืน) — หมวด `ROLLBACK_PLAN`
- Standard (pre-approved) ไม่ใช้ส่วนนี้

**ค. ผู้มีสิทธิ์ลงนามรับทราบ:** Service Owner ของระบบ · System Owner ที่ผูก (ระบบ + ฝ่าย HARDWARE/APPLICATION) · Admin

**ง. การล็อกลายเซ็น/วันที่ (Set-once):** ช่องลายเซ็นในเอกสาร ISMS-3FM-011 ใช้ "ชื่อ/ลายเซ็น/วันที่ ของคนแรกที่บันทึกข้อมูล" ของแต่ละขั้น และหากมีการแก้ไขข้อมูลภายหลัง ผู้ลงนาม/วันที่เดิมจะไม่ถูกเปลี่ยน (รวมถึงการแก้ไขโดย Admin) — บังคับใช้กับ ผลวิเคราะห์ (System Owner), ทบทวน (Change Manager), พิจารณารับคำร้อง, ลงนามกำกับผู้อนุมัติ, ลงนามรับทราบผล, และ post-review ของ Emergency

---

### 4.4 แผนภาพผู้ใช้งาน (Use Case / Actor Diagram)

```mermaid
flowchart LR
    REQ([Requester]):::actor
    SO([System Owner]):::actor
    CM([Change Manager]):::actor
    SVO([Service Owner]):::actor
    CAB([CAB]):::actor
    ASG([Assignee]):::actor
    ADM([Admin]):::actor

    REQ --> U1([สร้าง / ส่ง / ติดตามคำร้อง])
    SO --> U2([พิจารณารับ + จัดประเภท])
    SO --> U3([วิเคราะห์ผลกระทบ + มอบหมาย])
    CM --> U4([ทบทวนผลวิเคราะห์])
    SVO --> U5([อนุมัติคำร้อง Minor])
    CAB --> U6([ประชุม / พิจารณาแผน Major])
    ASG --> U7([บันทึกผลดำเนินงาน + ทดสอบ])
    ASG --> U8([ขอ Rollback])
    SO --> U8
    SO --> U9([ลงนามรับทราบผลการปิด])
    SVO --> U9
    CAB --> U9
    ADM --> U10([จัดการผู้ใช้ / ระบบ / ช่องทางแจ้งเตือน])

    classDef actor fill:#1d4ed8,color:#fff,stroke:#1d4ed8;
    classDef uc fill:#eef3fb,color:#0f172a,stroke:#9db8e0;
    class U1,U2,U3,U4,U5,U6,U7,U8,U9,U10 uc;
```

### 4.5 แผนภาพลำดับ (Sequence Diagrams)

**4.5.1 Minor**

```mermaid
sequenceDiagram
    autonumber
    actor R as Requester
    participant UI
    participant API as ChangeRequestController
    participant S as ChangeRequestService
    participant N as NotificationService
    participant DB as PostgreSQL

    R->>UI: ส่งคำร้อง (submit)
    UI->>API: POST /change-requests/{id}/submit
    API->>S: submit(id, dto, user)
    S->>DB: CR status=SUBMITTED, initial=PENDING
    S->>N: แจ้ง System Owner
    N->>DB: insert notifications
    S-->>API: ChangeRequestResponseDto
    API-->>UI: 200 JSON

    actor SO as System Owner
    SO->>UI: จัดประเภท + วิเคราะห์ผลกระทบ + มอบหมาย
    UI->>API: POST /{id}/classify → /{id}/system-analysis
    API->>S: classify() → submitImpactAnalysis()
    S->>DB: SCREENING → PENDING_REVIEW + assignees
    S->>N: แจ้ง Change Manager
    S-->>API: DTO

    actor CM as Change Manager
    CM->>UI: ทบทวนผลวิเคราะห์
    UI->>API: POST /{id}/review
    API->>S: review()
    S->>DB: PENDING_APPROVAL
    S->>N: แจ้ง Approver (Service Owner)
    S-->>API: DTO

    actor SV as Service Owner
    SV->>UI: อนุมัติ
    UI->>API: POST /{id}/decide (APPROVED)
    API->>S: decide()
    S->>DB: APPROVED + approvals
    S->>N: แจ้ง Assignee
    S-->>API: ApprovalResponseDto

    actor ASG as Assignee
    ASG->>UI: บันทึกผลดำเนินงาน + ทดสอบ
    UI->>API: POST /{id}/execution-result
    API->>S: submitExecutionResult()
    S->>DB: MONITORING (สำเร็จ) หรือ CLOSED_FAILED (ไม่สำเร็จ) + execution_results
    S->>N: แจ้ง Service Owner
    S-->>API: DTO

    Note over ASG,SV: ไม่สำเร็จ → ปิด CLOSED_FAILED แล้วไปขั้น "ลงนามรับทราบ" ทันที (ข้ามการปิด/เฝ้าระวัง)

    ASG->>UI: ปิดคำร้อง
    UI->>API: POST /{id}/close
    API->>S: close()
    S->>DB: CLOSED_SUCCESS
    S->>N: แจ้ง Service Owner + System Owner (รอลงนาม)
    S-->>API: DTO

    SV->>UI: ลงนามรับทราบ
    UI->>API: POST /{id}/acknowledge
    API->>S: acknowledge()
    S->>DB: set acknowledged_by / acknowledged_at
    S-->>API: DTO
```

**4.5.2 Standard**

```mermaid
sequenceDiagram
    autonumber
    actor R as Requester
    actor SO as System Owner
    participant UI
    participant API as ChangeRequestController
    participant S as StandardChangeRecordService
    participant DB as PostgreSQL

    R->>UI: สร้างคำร้อง Standard (pre-approved) + submit
    UI->>API: POST /change-requests + /{id}/submit
    API->>S: สร้าง standard_change_records (operator = requester)
    S->>DB: CR status=IN_PROGRESS (ข้ามอนุมัติ) + record_status=IN_PROGRESS
    S-->>API: DTO

    R->>UI: กรอกแบบ ISMS-3FM-012 แล้วส่งให้รับทราบ
    UI->>API: PUT /standard-record → POST /standard-record/submit
    API->>S: updateRecord() → submitForAcknowledgement()
    S->>DB: record_status=AWAITING_ACK
    S->>SO: แจ้งผู้ดูแลระบบ (System Owner)
    S-->>API: StandardChangeRecordDto

    SO->>UI: ลงนามรับทราบแบบบันทึก
    UI->>API: POST /standard-record/acknowledge
    API->>S: acknowledgeRecord()
    S->>DB: CR status=CLOSED_SUCCESS + record_status=ACKNOWLEDGED
    S-->>API: StandardChangeRecordDto
```

**4.5.3 Major**

```mermaid
sequenceDiagram
    autonumber
    actor R as Requester
    actor SO as System Owner
    actor CM as Change Manager
    actor CAB
    actor ASG as Assignee
    participant UI
    participant API as ChangeRequestController
    participant S as MajorChangeService
    participant DB as PostgreSQL

    R->>UI: ส่งคำร้อง
    UI->>API: POST /{id}/submit
    API->>S: submit() → status=SUBMITTED
    SO->>UI: จัดประเภทเป็น MAJOR
    UI->>API: POST /{id}/classify (MAJOR)
    API->>S: classify()
    S->>DB: CAB_MEETING_SCHEDULED, requiresCabApproval=true
    CM->>UI: นัดประชุม CAB
    UI->>API: POST /{id}/major/meeting
    API->>S: scheduleMeeting()
    S->>DB: change_meetings + cab attendees
    CAB->>UI: วิเคราะห์ + กำหนดผู้รับผิดชอบ
    UI->>API: POST /{id}/major/analysis
    API->>S: analysis()
    S->>DB: CAB_ANALYZING → PLAN_PREPARATION + assignees
    CAB->>UI: บันทึกมติ + แผนดำเนินงาน/กู้คืน
    UI->>API: POST /major/minutes + /major/plan
    API->>S: minutes() + plan()
    S->>DB: major_plans (round)
    CAB->>UI: พิจารณาแผน (อนุมัติ)
    UI->>API: POST /major/cab-decision
    API->>S: cabDecision()
    S->>DB: IMPLEMENTING
    ASG->>UI: ดำเนินการ (+กู้คืนถ้าล้มเหลว)
    UI->>API: POST /major/result
    API->>S: result()
    S->>DB: MONITORING (สำเร็จ) / CLOSED_FAILED (ไม่สำเร็จ) + execution_results
    ASG->>UI: ปิดหลังเฝ้าระวัง
    UI->>API: POST /major/close
    API->>S: close()
    S->>DB: AWAITING_CAB_ACK
    CAB->>UI: CAB ลงนามรับทราบ
    UI->>API: POST /major/cab-ack
    API->>S: cabAck()
    S->>DB: CLOSED_SUCCESS
```

**4.5.4 Emergency**

```mermaid
sequenceDiagram
    autonumber
    actor CM as Change Manager
    actor ASG as Assignee
    actor SV as Service Owner
    participant UI
    participant API as ChangeRequestController
    participant S as EmergencyChangeService
    participant DB as PostgreSQL

    CM->>UI: ประกาศ Emergency + กำหนดผู้รับผิดชอบ
    UI->>API: POST /{id}/emergency/declare
    API->>S: declare()
    S->>DB: EMERGENCY_ASSIGNED + assignees
    S->>ASG: แจ้งผู้รับผิดชอบ (เร่งด่วน)
    ASG->>UI: เลือกเส้นทาง (ทำแผนก่อน / ลงมือก่อน)
    UI->>API: POST /emergency/start-plan หรือ /start-implement
    API->>S: startPlan() / startImplement()
    S->>DB: PLAN_PREPARATION หรือ IMPLEMENTING
    ASG->>UI: บันทึกแผน/ผลดำเนินการ (+กู้คืน)
    UI->>API: POST /emergency/plan หรือ /emergency/result
    API->>S: plan() / result()
    S->>DB: emergency_plans / execution_results + MONITORING (สำเร็จ) / CLOSED_FAILED (ไม่สำเร็จ)
    alt สำเร็จ → เฝ้าระวังแล้วปิด
        ASG->>UI: ปิดหลังเฝ้าระวัง
        UI->>API: POST /emergency/close
        API->>S: closeMonitoring()
        S->>DB: AWAITING_ACK
        SV->>UI: Service Owner ลงนามรับทราบ
        UI->>API: POST /emergency/sv-ack
        API->>S: svAck()
        S->>DB: CLOSED_SUCCESS
    else ไม่สำเร็จ → CLOSED_FAILED
        SV->>UI: Service Owner ลงนามรับทราบผล
        UI->>API: POST /{id}/acknowledge
        API->>S: acknowledge()
        S->>DB: acknowledged_by / acknowledged_at
    end
```

---

## 5. ความต้องการเชิงหน้าที่ (Functional Requirements)

| ID | ความต้องการ | รายละเอียด |
|---|---|---|
| FR-01 | จัดการคำร้อง | สร้างฉบับร่าง/แก้ไข/ส่ง/โคลน/ยกเลิก/ส่งใหม่ |
| FR-02 | พิจารณารับคำร้อง | อนุมัติ–ปฏิเสธการรับคำร้องเบื้องต้น |
| FR-03 | จัดประเภท/จัดระดับ | กำหนดชนิด (Standard/Minor/Major/Emergency), ผลกระทบ, ความเร่งด่วน |
| FR-04 | วิเคราะห์ผลกระทบ | บันทึกผลกระทบ/ความเสี่ยง/มาตรการ/แผน (Change/Backup/Rollback) |
| FR-05 | มอบหมายผู้รับผิดชอบ | เพิ่ม/ลด/แก้ไข assignee ให้ตรงกับรายการล่าสุดเสมอ |
| FR-06 | ทบทวน/อนุมัติ | Change Manager ทบทวน, Service Owner/CAB อนุมัติ |
| FR-07 | ประชุม CAB | นัดประชุม + บันทึกมติ (Major) |
| FR-08 | ดำเนินการ + ทดสอบ | บันทึกผล + ผลทดสอบ 3 ชุด (เจ้าของระบบ/ผู้ใช้/Security) + ไฟล์แนบ — **ไม่สำเร็จ → ปิดเป็น `CLOSED_FAILED` + ไปขั้นลงนามรับทราบ** |
| FR-09 | กู้คืนระบบ | เปิดคำร้องกู้คืน (RB- ไม่ซ้ำ) ได้ทุก flow หลังอนุมัติ + **แนบไฟล์เอกสารกู้คืน** — เปิดแล้วปิดคำร้องเดิมเป็น `CLOSED_FAILED` |
| FR-10 | เฝ้าระวัง + ปิด | นับวันทำการ, ปิดอัตโนมัติ, บันทึกปัญหา/ความเสี่ยง |
| FR-11 | ลงนามรับทราบ | Service Owner / System Owner (ระบบ+ฝ่าย) / Admin ลงนามปิด — **รวมกรณีปิดไม่สำเร็จ (`CLOSED_FAILED`)** |
| FR-12 | แจ้งเตือน | In-app + Email/LINE/Telegram/Discord ตามกฎต่อสถานะ |
| FR-13 | ส่งออกเอกสาร | ISMS-3FM-011 / ISMS-3FM-012 (PDF), รายงานออดิท (PDF/Excel) |
| FR-14 | แดชบอร์ด/ติดตาม | หน้า Dashboard, ติดตามการดำเนินงาน, รายงานย้อนหลัง + SLA |
| FR-15 | จัดการผู้ใช้/ระบบ | Admin CRUD + System Owner Assignment (ระบบ+ฝ่าย) |

---

## 6. โมเดลข้อมูล (Data Model)

ฐานข้อมูล: **PostgreSQL 16** · สร้างสคีมาด้วย Hibernate (`ddl-auto`) · **enum เก็บเป็น string (varchar)** · คีย์หลักเป็น `UUID`

### 6.1 แผนภาพความสัมพันธ์ (ER Diagram)

```mermaid
erDiagram
    USERS ||--o{ USER_ROLES : "has roles"
    USERS ||--o{ CHANGE_REQUESTS : "requests (requester_id)"
    USERS ||--o{ SYSTEMS : "service_owner_id / system_owner_id"
    USERS ||--o{ SYSTEM_OWNER_ASSIGNMENT : "assigned"
    SYSTEMS ||--o{ CHANGE_REQUESTS : "system_id"
    SYSTEMS ||--o{ SYSTEM_OWNER_ASSIGNMENT : "system_id"
    USERS ||--o{ NOTIFICATIONS : "receives"
    CHANGE_REQUESTS ||--o{ NOTIFICATIONS : "about"
    CHANGE_REQUESTS ||--o{ STATUS_HISTORY : "logs"
    USERS ||--o{ STATUS_HISTORY : "changed_by"
    CHANGE_REQUESTS ||--o{ APPROVALS : "has"
    USERS ||--o{ APPROVALS : "approver_id"
    CHANGE_REQUESTS ||--|| IMPACT_ANALYSES : "impact"
    CHANGE_REQUESTS ||--|| CHANGE_MEETINGS : "meeting"
    CHANGE_REQUESTS ||--o{ CHANGE_REQUEST_ASSIGNEE : "assignees"
    USERS ||--o{ CHANGE_REQUEST_ASSIGNEE : "user_id"
    CHANGE_REQUESTS ||--o{ EXECUTION_RESULTS : "executions"
    USERS ||--o{ EXECUTION_RESULTS : "executed_by"
    CHANGE_REQUESTS ||--o{ ROLLBACK_REQUESTS : "rollbacks"
    USERS ||--o{ ROLLBACK_REQUESTS : "requested_by"
    CHANGE_REQUESTS ||--o{ ATTACHMENTS : "attachments"
    ROLLBACK_REQUESTS ||--o{ ATTACHMENTS : "attachments"
    USERS ||--o{ ATTACHMENTS : "uploaded_by"
    CHANGE_REQUESTS ||--|| STANDARD_CHANGE_RECORDS : "standard"
    CHANGE_REQUESTS ||--o{ MAJOR_PLANS : "major plans"
    CHANGE_REQUESTS ||--o{ EMERGENCY_PLANS : "emergency plans"

    USERS {
        uuid id PK
        varchar username UK
        varchar password
        varchar full_name
        varchar email UK
        varchar position
        varchar department
        varchar phone
        varchar line_user_id
        boolean is_active
        varchar signature_path
        timestamp signature_updated_at
        timestamp created_at
        timestamp updated_at
    }
    USER_ROLES {
        uuid role_id PK
        uuid user_id FK
        varchar role
    }
    SYSTEMS {
        uuid system_id PK
        varchar name
        text description
        uuid system_owner_id FK
        uuid service_owner_id FK
        timestamp created_at
    }
    SYSTEM_OWNER_ASSIGNMENT {
        uuid assignment_id PK
        uuid user_id FK
        uuid system_id FK
        varchar ownership_type
        timestamp created_at
    }
    CHANGE_REQUESTS {
        uuid change_id PK
        int version
        varchar change_code UK
        varchar incident_id
        uuid requester_id FK
        uuid system_id FK
        varchar urgency_level
        date expected_completion_date
        text change_details
        text change_reason
        varchar change_type
        varchar change_category
        varchar impact_level
        boolean requires_cab_approval
        varchar status
        varchar initial_decision
        uuid initial_decided_by FK
        timestamp initial_decided_at
        varchar rejected_stage
        boolean standard_pre_approved
        uuid acknowledged_by FK
        timestamp acknowledged_at
        uuid emergency_declared_by FK
        timestamp emergency_declared_at
        uuid so_review_by FK
        uuid cm_report_by FK
        varchar external_requester
        varchar external_requester_name
        uuid sponsor_system_admin_id FK
        timestamp created_at
        timestamp updated_at
        timestamp submitted_at
    }
    STATUS_HISTORY {
        uuid status_history_id PK
        uuid change_request_id FK
        varchar old_status
        varchar new_status
        uuid changed_by FK
        text note
        timestamp changed_at
    }
    APPROVALS {
        uuid approval_id PK
        uuid change_request_id FK
        uuid approver_id FK
        varchar approval_decision
        text reason
        int round
        boolean retroactive
        timestamp decided_at
    }
    IMPACT_ANALYSES {
        uuid impact_id PK
        uuid change_request_id FK
        varchar system_category
        text affected_systems
        text risks
        text potential_impact
        text mitigation_measures
        boolean has_change_plan
        boolean has_backup_plan
        boolean has_rollback_plan
        text change_plan_detail
        text rollback_plan_detail
        text backup_detail
        text other_detail
        uuid analyzed_by FK
        timestamp analyzed_at
        uuid reviewed_by FK
        timestamp reviewed_at
        text review_note
    }
    CHANGE_MEETINGS {
        uuid meeting_id PK
        uuid change_request_id FK
        date meeting_date
        time meeting_time
        varchar location
        text other
        text cab_attendees
        text agenda
        text minutes
        text resolution
        timestamp created_at
        timestamp updated_at
    }
    CHANGE_REQUEST_ASSIGNEE {
        uuid assignee_id PK
        uuid change_request_id FK
        uuid user_id FK
        varchar duty
        varchar assigned_by
        timestamp assigned_at
    }
    EXECUTION_RESULTS {
        uuid execution_result_id PK
        uuid change_request_id FK
        uuid executed_by FK
        timestamp executed_at
        date execution_date
        boolean success
        text failure_reason
        boolean rollback_performed
        text rollback_notes
        boolean test_by_owner_performed
        varchar test_by_owner_test_result
        boolean test_by_user_performed
        varchar test_by_user_test_result
        boolean test_security_performed
        varchar test_security_test_result
        text notes
        int round
        timestamp created_at
    }
    ROLLBACK_REQUESTS {
        uuid rollback_id PK
        varchar rollback_code
        uuid change_request_id FK
        uuid requested_by FK
        text reason
        text schedule
        text responsible_person
        text procedure_steps
        text required_resources
        varchar status
        text result_note
        uuid result_recorded_by FK
        timestamp result_recorded_at
        timestamp created_at
        timestamp closed_at
    }
    ATTACHMENTS {
        uuid attachment_id PK
        varchar owner_type
        varchar category
        uuid change_request_id FK
        uuid rollback_request_id FK
        varchar file_name
        text file_path
        uuid uploaded_by FK
        timestamp uploaded_at
    }
    STANDARD_CHANGE_RECORDS {
        uuid standard_record_id PK
        uuid change_request_id FK
        varchar record_status
        uuid operator_id FK
        timestamp operator_at
        text steps
        text result_detail
        varchar test_result
        text test_fail_reason
        varchar tester_name
        boolean has_rollback
        text rollback_reason
        text rollback_steps
        text rollback_result
        varchar rollback_test_result
        varchar rollback_tester
        varchar ack_status
        uuid acknowledged_by FK
        timestamp acknowledged_at
        timestamp created_at
        timestamp updated_at
    }
    MAJOR_PLANS {
        uuid major_plan_id PK
        uuid change_request_id FK
        int round
        text change_plan_detail
        boolean has_change_plan
        text rollback_plan_detail
        boolean has_rollback_plan
        boolean has_backup_plan
        text backup_detail
        text other_detail
        uuid created_by FK
        timestamp created_at
    }
    EMERGENCY_PLANS {
        uuid emergency_plan_id PK
        uuid change_request_id FK
        int round
        text affected_systems
        text risks
        text mitigation_measures
        text change_plan_detail
        boolean has_change_plan
        text rollback_plan_detail
        boolean has_rollback_plan
        uuid created_by FK
        timestamp created_at
    }
    NOTIFICATIONS {
        uuid notification_id PK
        uuid user_id FK
        uuid change_request_id FK
        text message
        boolean is_read
        timestamp created_at
    }
    NOTIFICATION_SETTINGS {
        uuid id PK
        varchar channel UK
        boolean enabled
        text config_json
        timestamp updated_at
    }
```

### 6.2 ตารางความสัมพันธ์ (Relationships)

| จาก (parent) | ไป (child) | คีย์ | ชนิด |
|---|---|---|---|
| users | user_roles | user_id | 1 : N |
| users | change_requests | requester_id | 1 : N |
| users | systems | service_owner_id / system_owner_id | 1 : N |
| users | system_owner_assignment | user_id | 1 : N |
| systems | change_requests | system_id | 1 : N |
| systems | system_owner_assignment | system_id | 1 : N |
| change_requests | impact_analyses | change_request_id (unique) | 1 : 1 |
| change_requests | change_meetings | change_request_id (unique) | 1 : 1 |
| change_requests | standard_change_records | change_request_id (unique) | 1 : 1 |
| change_requests | status_history / approvals / change_request_assignee / execution_results / rollback_requests / major_plans / emergency_plans / attachments / notifications | change_request_id | 1 : N |
| users | notifications / approvals / status_history / execution_results / change_request_assignee / rollback_requests / attachments | user FK | 1 : N |
| rollback_requests | attachments | rollback_request_id | 1 : N |
| change_requests | change_requests (users FK อื่น ๆ) | last_edited_by, acknowledged_by, initial_decided_by, emergency_declared_by, so_review_by, cm_report_by, sponsor_system_admin_id | → users |

### 6.3 Enums หลัก

- **Role:** REQUESTER, SYSTEM_OWNER, CHANGE_MANAGER, SERVICE_OWNER, CAB, ASSIGNEE, ADMIN
- **ChangeType:** STANDARD, MINOR, MAJOR, EMERGENCY
- **ChangeStatus:** DRAFT, SUBMITTED, SCREENING, PENDING_REVIEW, PENDING_APPROVAL, APPROVED, REJECTED, IN_PROGRESS, EXECUTION_FAILED, MONITORING, CLOSED_SUCCESS, CLOSED_FAILED, CANCELLED, CAB_MEETING_SCHEDULED, CAB_ANALYZING, PLAN_PREPARATION, CAB_REVIEW, IMPLEMENTING, ROLLED_BACK, AWAITING_CAB_ACK, EMERGENCY_ASSIGNED, AWAITING_ACK
- **ChangeCategory / SystemCategory:** HARDWARE, APPLICATION
- **UrgencyLevel:** URGENT, NON_URGENT
- **ImpactLevel:** HIGH, MEDIUM
- **TestResult:** PASSED, FAILED, NOT_TESTED, PASSED_WITH_CONDITIONS
- **ApprovalDecision:** APPROVED, REJECTED
- **InitialDecision:** PENDING, APPROVED, REJECTED (ค่าเริ่มต้นของคำร้องใหม่ = PENDING; ค่า NULL ถือว่า "ผ่านแล้ว")
- **RejectedStage:** INITIAL, APPROVAL
- **RollbackStatus:** REQUESTED, IN_PROGRESS, COMPLETED, CANCELLED
- **NotificationChannel:** EMAIL, LINE, TELEGRAM, DISCORD
- **AttachmentType:** CHANGE_REQUEST, ROLLBACK_REQUEST
- **AttachmentCategory:** GENERAL, IMPACT_ANALYSIS, CHANGE_PLAN, ROLLBACK_PLAN, EXECUTION_RESULT, TEST_RESULT, MONITORING, MEETING_MINUTES, APPROVAL_LETTER
- **StandardRecordStatus:** IN_PROGRESS, AWAITING_ACK, ACKNOWLEDGED
- **StandardAckStatus:** PENDING, ACKNOWLEDGED

### 6.4 หมายเหตุ

- enum เก็บเป็น **string (varchar)** ทุกตัว (ไม่ใช้ native enum ของ DB)
- ไฟล์แนบ/ลายเซ็น เก็บเป็น **path** ใต้ upload-dir (`attachments.file_path`, `users.signature_path`) — ไม่เก็บ byte ใน DB
- ความสัมพันธ์ **1 : 1** บังคับด้วย `unique` ที่ FK (`impact_analyses`, `change_meetings`, `standard_change_records`)
- `notification_settings` เป็นตาราง standalone (1 แถวต่อ channel: EMAIL/LINE/TELEGRAM/DISCORD)
- `change_requests` อ้าง `users` หลายคอลัมน์: `requester_id, last_edited_by, acknowledged_by, initial_decided_by, emergency_declared_by, so_review_by, cm_report_by, sponsor_system_admin_id`
- รหัสธุรกิจ: `change_code` = `CR-<ปี>-<เลข>` · `rollback_code` = `RB-<ปี>-<เลข>`

---

## 7. API Specification (รายละเอียดทุกเส้น)

### 7.0 หลักการทั่วไป
- **Authentication:** แนบ header `Authorization: Bearer <JWT>` ทุกคำขอ (ยกเว้น `/auth/**`)
- **Authorization:** กำหนดด้วย `@PreAuthorize(...)` ต่อ endpoint — ถ้าไม่มีสิทธิ์จะได้ **403**
- **รูปแบบข้อผิดพลาด:** `{ "message": "ข้อความอธิบาย" }` · HTTP status: 400 (ข้อมูลผิด/ธุรกิจ), 401 (ไม่ล็อกอิน/รหัสผิด), 403 (ไม่มีสิทธิ์/บัญชีถูกปิด), 404 (ไม่พบ), 409 (ชนกัน)
- **ผลลัพธ์สำเร็จ:** ส่วนใหญ่คืน **200 OK** พร้อม DTO; บางคำสั่งคืน **204 No Content** (เช่น ลบ/มาร์คอ่านทั้งหมด)
- **`ChangeRequestResponseDto` (คืนจากคำสั่งส่วนใหญ่ของคำร้อง):**
  `changeId, changeCode, incidentId, changeDetails, changeReason, urgency, impactLevel, changeType, changeCategory, status, requiresCabApproval, requesterName, systemName, assigneeName, assignees[], assigneeDetails[]`
  `externalRequester*, sponsorSystemAdminName, sponsorSignedAt, acknowledgedByName, acknowledgedByPosition, acknowledgedAt, expectedCompletionDate, createdAt, submittedAt`
  `initialDecision, rejectedStage, initialDecisionNote, initialDecidedByName, initialDecidedAt`
  `standardPreApproved, standardRecordStatus, standardRecordFilled`
  **สิทธิ์ที่คำนวณให้ UI:** `assignedToMe, canSubmit, canEditDraft, canEditAny, canCancel, canResubmit, canClassify, canAnalyze, canReview, canApprove, canExecute, canEditExecution, canClose, canMonitorLog, canMonitorIssue, canRetry, canRollback, canAcknowledge, canInitialDecide, canClaimStandard, canEditStandard, canSubmitStandardAck, canAcknowledgeStandard`

---

### 7.1 Authentication — `/auth`
| Method | Path | สิทธิ์ | Input | Output |
|---|---|---|---|---|
| POST | `/auth/register` | สาธารณะ | `RegisterRequest { username, password(≥8), fullName, email, roles[], lineUserId? }` | `{ message }` (ถ้ามีผู้ใช้แล้ว บังคับ role = REQUESTER) |
| POST | `/auth/login` | สาธารณะ | `LoginRequest { username, password }` | `{ token }` · หรือ 401/403 |

### 7.2 Change Requests — `/change-requests`
| Method | Path | สิทธิ์ | Input | Output |
|---|---|---|---|---|
| POST | `/change-requests` | ล็อกอิน | `ChangeRequestCreateDto { changeCategory, standardPreApproved, changeDetails, changeReason, urgency, incidentId, externalRequester*, sponsorSystemAdminId }` | `ChangeRequestResponseDto` (DRAFT) |
| GET | `/change-requests/{id}` | ผู้ที่ดูได้ | path id | `ChangeRequestResponseDto` |
| GET | `/change-requests` | ล็อกอิน | `?status&page&size` | `Page<ChangeRequestResponseDto>` (ของผู้ร้องขอ) |
| GET | `/change-requests/my-tasks` | ล็อกอิน | — | `List<ChangeRequestResponseDto>` (งานที่ต้องทำ) |
| GET | `/change-requests/tracking` | ล็อกอิน | — | `List<TrackingItemDto>` |
| PUT | `/change-requests/{id}` | ผู้ร้องขอ/ADMIN | `ChangeRequestUpdateDto { changeCategory, standardPreApproved, changeDetails, changeReason, urgency, systemId, expectedCompletionDate, incidentId, externalRequester*, sponsorSystemAdminId }` | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/submit` | ผู้ร้องขอ | `ChangeRequestSubmitDto { changeCategory, standardPreApproved, changeDetails, changeReason, urgency, systemId, expectedCompletionDate, incidentId, externalRequester*, sponsorSystemAdminId }` | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/initial-decision` | SYSTEM_OWNER, CHANGE_MANAGER | `InitialDecisionDto { decision(APPROVED/REJECTED), note }` | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/classify` | SYSTEM_OWNER, CHANGE_MANAGER | `ChangeRequestClassifyDto { impactLevel, changeType, urgency }` | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/system-analysis` | SYSTEM_OWNER, CHANGE_MANAGER | `ImpactAnalysisDto { systemCategory, affectSystems, risks, mitigationMeasures, hasChangePlan, hasBackupPlan, hasRollBackPlan, chanePlanDetail, rollbackPlanDetail, backupDetail, otherDetail, assignees[{assigneeId,duty}], keepStatus }` | `ImpactAnalysisResponseDto` |
| GET | `/change-requests/{id}/system-analysis` | ผู้ที่ดูได้ | path id | `ImpactAnalysisResponseDto` |
| GET | `/change-requests/{id}/impact-analysis` | ผู้ที่ดูได้ | path id | `ImpactAnalysisResponseDto` (alias) |
| POST | `/change-requests/{id}/review` | CHANGE_MANAGER, ADMIN | `ReviewImpactAnalysisDto { reviewNote }` | `ImpactAnalysisResponseDto` |
| POST | `/change-requests/{id}/meeting` | ผู้ที่ดูได้ (แก้ได้ตามสิทธิ์) | `ChangeMeetingDto { meetingDate, meetingTime, location, otherNote }` | `ChangeMeetingResponseDto` |
| GET | `/change-requests/{id}/meeting` | ผู้ที่ดูได้ | path id | `ChangeMeetingResponseDto` |
| GET | `/change-requests/{id}/status-history` | ผู้ที่ดูได้ | path id | `List<StatusHistoryResponseDto>` |
| POST | `/change-requests/{id}/assign` | SYSTEM_OWNER, CHANGE_MANAGER, ADMIN | `AssignAssigneeDto { assigneeId[], assignees[{assigneeId,duty}] }` | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/decide` | SERVICE_OWNER, CAB, SYSTEM_OWNER, CHANGE_MANAGER | `ApprovalDecisionDto { decision, reason }` | `ApprovalResponseDto` |
| GET | `/change-requests/{id}/approvals` | ผู้ที่ดูได้ | path id | `List<ApprovalResponseDto>` |
| POST | `/change-requests/{id}/execution-result` | ASSIGNEE, CHANGE_MANAGER | `ExecutionResultDto { success, failureReason, rollbackPerformed, rollbackNotes, executionDate, testByOwner*/testByUser*/testSecurity* (performed, testResult, testerName, testDate, condition), notes, keepStatus }` | `ExecutionResultResponseDto` |
| GET | `/change-requests/{id}/execution-result` | ผู้ที่ดูได้ | path id | `List<ExecutionResultResponseDto>` |
| GET | `/change-requests/{id}/execution-results` | ผู้ที่ดูได้ | path id | `List<ExecutionResultResponseDto>` (alias) |
| POST | `/change-requests/{id}/close` | ASSIGNEE, ADMIN | `ChangeRequestCloseDto { impactFound, giveUp, immediate, note }` | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/monitoring-log` | SYSTEM_OWNER, ASSIGNEE, CHANGE_MANAGER | `MonitoringLogDto { note }` | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/monitoring-issue` | SYSTEM_OWNER, CHANGE_MANAGER | `MonitoringLogDto { note }` | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/clone` | ผู้ที่ดูได้ | path id | `ChangeRequestResponseDto` (สำเนาใหม่) |
| POST | `/change-requests/{id}/cancel` | ผู้ร้องขอ/ADMIN | path id | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/acknowledge` | SERVICE_OWNER, SYSTEM_OWNER | path id | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/retry` | ASSIGNEE, SYSTEM_OWNER, CHANGE_MANAGER | path id | `ChangeRequestResponseDto` |
| POST | `/change-requests/{id}/resubmit` | ผู้ร้องขอ | `ChangeRequestSubmitDto` | `ChangeRequestResponseDto` |

### 7.3 Major workflow — `/change-requests/{id}/major`
(เฉพาะคำร้องที่ `changeType = MAJOR`)
| Method | Path | Input | Output |
|---|---|---|---|
| GET | `/major` | path id | `MajorStateDto` |
| POST | `/major/meeting` | `MajorMeetingDto { meetingDate, meetingTime, location, cabAttendees, agenda }` | `ChangeRequestResponseDto` |
| POST | `/major/analysis` | `MajorAnalysisDto { systemCategory, affectedSystems, risks, potentialImpact, mitigationMeasures, assignees[{userId,duty}] }` | `ChangeRequestResponseDto` |
| POST | `/major/minutes` | `MajorMinutesDto { minutes, resolution }` | `ChangeRequestResponseDto` |
| POST | `/major/plan` | `MajorPlanDto { changePlanDetail, hasChangePlan, rollbackPlanDetail, hasRollbackPlan, hasBackupPlan, backupDetail, otherDetail }` | `ChangeRequestResponseDto` |
| POST | `/major/submit-review` | path id | `ChangeRequestResponseDto` |
| POST | `/major/cab-decision` | `MajorDecisionDto { decision, reason, terminate }` | `ChangeRequestResponseDto` |
| POST | `/major/result` | `MajorResultDto { success, failureReason, rollbackPerformed, rollbackNotes, executionDate, notes }` | `ChangeRequestResponseDto` |
| POST | `/major/revise` | path id | `ChangeRequestResponseDto` |
| POST | `/major/close` | `MajorCloseDto { impactFound, note, ackNote }` | `ChangeRequestResponseDto` |
| POST | `/major/cab-ack` | `MajorCloseDto (optional)` | `ChangeRequestResponseDto` |
| POST | `/major/cancel` | `MajorCancelDto { reason }` | `ChangeRequestResponseDto` |

### 7.4 Emergency workflow — `/change-requests/{id}/emergency`
(เฉพาะคำร้องที่ `changeType = EMERGENCY`)
| Method | Path | Input | Output |
|---|---|---|---|
| GET | `/emergency` | path id | `EmergencyStateDto` (สถานะ/ตัวนับเวลา/แผน/ผล/การอนุมัติ) |
| POST | `/emergency/declare` | `EmergencyDeclareDto { note, assignees[{userId,duty}] }` | `ChangeRequestResponseDto` |
| POST | `/emergency/start-plan` | path id | `ChangeRequestResponseDto` |
| POST | `/emergency/plan` | `EmergencyPlanDto { affectedSystems, risks, mitigationMeasures, changePlanDetail, hasChangePlan, rollbackPlanDetail, hasRollbackPlan }` | `ChangeRequestResponseDto` |
| POST | `/emergency/start-implement` | path id | `ChangeRequestResponseDto` |
| POST | `/emergency/begin-implement` | path id | `ChangeRequestResponseDto` |
| POST | `/emergency/result` | `EmergencyResultDto { success, failureReason, rollbackPerformed, rollbackNotes, executionDate, notes }` | `ChangeRequestResponseDto` |
| POST | `/emergency/revise` | path id | `ChangeRequestResponseDto` |
| POST | `/emergency/close` | `EmergencyReviewDto (optional)` | `ChangeRequestResponseDto` |
| POST | `/emergency/impact` | `EmergencyReviewDto` | `ChangeRequestResponseDto` |
| POST | `/emergency/approve` | `EmergencyApproveDto { decision, reason, soReviewNote }` | `ChangeRequestResponseDto` |
| POST | `/emergency/sv-ack` | `EmergencyReviewDto (optional)` | `ChangeRequestResponseDto` |
| POST | `/emergency/so-review` | `EmergencyReviewDto (optional)` | `ChangeRequestResponseDto` |
| POST | `/emergency/cm-report` | `EmergencyReviewDto (optional)` | `ChangeRequestResponseDto` |
| POST | `/emergency/cancel` | `EmergencyCancelDto { reason }` | `ChangeRequestResponseDto` |

### 7.5 Standard record — `/change-requests/{id}/standard-record`
| Method | Path | สิทธิ์ | Input | Output |
|---|---|---|---|---|
| GET | `/standard-record` | ผู้ที่ดูได้ | path id | `StandardChangeRecordDto` |
| PUT | `/standard-record` | ผู้ร้องขอ (โหมดแก้ไข) | `StandardChangeRecordDto { steps, resultDetail, testResult, testFailReason, testerName, hasRollback, rollbackReason, rollbackSteps, rollbackResult, rollbackTestResult, rollbackTestFailReason, rollbackTester }` | `StandardChangeRecordDto` |
| POST | `/standard-record/submit` | ผู้ร้องขอ | path id | `StandardChangeRecordDto` (ส่งให้รับทราบ) |
| POST | `/standard-record/acknowledge` | SYSTEM_OWNER, CHANGE_MANAGER | path id | `StandardChangeRecordDto` |

### 7.6 Attachments — `/attachments`
| Method | Path | Input | Output |
|---|---|---|---|
| POST | `/attachments` | multipart: `ownerType, ownerId, category?, file` | `AttachmentResponseDto` |
| GET | `/attachments/by-change-request/{id}` | path id | `List<AttachmentResponseDto>` |
| GET | `/attachments/by-rollback-request/{id}` | path id | `List<AttachmentResponseDto>` |
| GET | `/attachments/{id}/download` | path id | ไฟล์ (`application/octet-stream`) |
| GET | `/attachments/{id}/view` | path id | ไฟล์ inline (image/pdf) |
| PUT | `/attachments/{id}` | `AttachmentUpdateDto { category, fileName }` | `AttachmentResponseDto` |
| DELETE | `/attachments/{id}` | path id | `204 No Content` |

### 7.7 Rollback requests — `/rollback-requests`
| Method | Path | สิทธิ์ | Input | Output |
|---|---|---|---|---|
| POST | `/rollback-requests` | ASSIGNEE, SYSTEM_OWNER, CHANGE_MANAGER | `RollbackRequestDto { changeId, reason, schedule, responsiblePerson, procedureSteps, requiredResource }` | `RollbackRequestResponseDto` |
| PUT | `/rollback-requests/{id}/status` | ASSIGNEE, SYSTEM_OWNER, CHANGE_MANAGER | `?status&resultNote` | `RollbackRequestResponseDto` |
| GET | `/rollback-requests/by-change-request/{changeRequestId}` | ผู้ที่ดูได้ | path id | `List<RollbackRequestResponseDto>` |

### 7.8 Notifications
| Method | Path | สิทธิ์ | Input | Output |
|---|---|---|---|---|
| GET | `/notifications` | ล็อกอิน | `?page&size` | `Page<NotificationResponseDto>` |
| GET | `/notifications/unread-count` | ล็อกอิน | — | `{ count }` |
| PUT | `/notifications/{id}/read` | ล็อกอิน | path id | `NotificationResponseDto` |
| PUT | `/notifications/read-all` | ล็อกอิน | — | `204 No Content` |
| GET | `/admin/notifications` | ADMIN | — | `List<NotificationSettingDto>` |
| PUT | `/admin/notifications/{channel}` | ADMIN | `NotificationSettingDto { channel, enabled, config{...} }` (`channel` = EMAIL/LINE/TELEGRAM/DISCORD) | `NotificationSettingDto` |
| POST | `/admin/notifications/{channel}/test` | ADMIN | `?to` | `{ ok: true, message }` |

### 7.9 Users & Signatures — `/users`
| Method | Path | สิทธิ์ | Input | Output |
|---|---|---|---|---|
| GET | `/users/me` | ล็อกอิน | — | `UserResponseDto` |
| PUT | `/users/me` | ล็อกอิน | `UserUpdateDto { fullName, email, position, department, phone, lineUserId }` | `UserResponseDto` |
| POST | `/users/me/signature` | ล็อกอิน | multipart `file` | `{ hasSignature: true }` |
| GET | `/users/me/signature` | ล็อกอิน | — | ไบต์รูป (`image/png`) หรือ 404 |
| DELETE | `/users/me/signature` | ล็อกอิน | — | 200 |
| GET | `/users` | ADMIN, SYSTEM_OWNER, SERVICE_OWNER, CHANGE_MANAGER, CAB | `?role&q&page&size` | `Page<UserResponseDto>` (ปิดบัง LINE ID ของคนอื่นถ้าไม่ใช่ ADMIN) |
| POST | `/users` | ADMIN | `RegisterRequest { username, password, fullName, email, roles[], lineUserId? }` | `UserResponseDto` |
| PUT | `/users/{id}` | ADMIN | `UserUpdateDto { username, fullName, email, position, department, phone, lineUserId, active, roles[] }` | `UserResponseDto` |
| PUT | `/users/{id}/status` | ADMIN | `?active` | `UserResponseDto` |
| PUT | `/users/{id}/password` | ADMIN | `{ password }` | `204 No Content` |
| DELETE | `/users/{id}` | ADMIN | path id | `204 No Content` (ห้ามลบตัวเอง/ADMIN คนสุดท้าย/ที่มีข้อมูลอ้างอิง) |

### 7.10 Systems & System Owner Assignment
| Method | Path | สิทธิ์ | Input | Output |
|---|---|---|---|---|
| GET | `/systems` | ล็อกอิน | — | `List<SystemsOwnResponseDto>` |
| POST | `/systems` | ADMIN, CHANGE_MANAGER | `SystemsOwnCreateDto { name, description, systemOwnerId?, serviceOwnerId }` | `SystemsOwnResponseDto` |
| PUT | `/systems/{id}` | ADMIN, CHANGE_MANAGER | `SystemsOwnCreateDto` | `SystemsOwnResponseDto` |
| GET | `/system-owner-assignments?systemId=` | ADMIN | query systemId | `List<SystemOwnerAssignmentResponseDto>` |
| GET | `/system-owner-assignments/all` | ADMIN | — | `List<SystemOwnerAssignmentResponseDto>` |
| GET | `/system-owner-assignments/me` | ล็อกอิน | — | `List<SystemOwnerAssignmentResponseDto>` |
| POST | `/system-owner-assignments` | ADMIN | `SystemOwnerAssignmentRequestDto { userId, systemId, ownershipType(HARDWARE/APPLICATION) }` | `SystemOwnerAssignmentResponseDto` |
| DELETE | `/system-owner-assignments/{id}` | ADMIN | path id | 200 |

### 7.11 Audit & Reports
| Method | Path | สิทธิ์ | Input | Output |
|---|---|---|---|---|
| GET | `/change-requests/audit` | SYSTEM_OWNER, CM, SERVICE_OWNER, ASSIGNEE, ADMIN | `AuditFilterDto { from, to, systemIds[], statuses[], changeCategories[], urgencies[], impactLevels[], q }` + `?page&size` | `Page<AuditItemDto>` |
| GET | `/change-requests/audit/groups` | เดียวกัน | `AuditFilterDto` + `?groupBy` | `List<AuditGroupDto>` |
| GET | `/change-requests/audit/summary` | เดียวกัน | `AuditFilterDto` | `AuditSummaryDto` (รวมค่าย้อนหลัง `prevTotal/prevFrom/prevTo`) |
| GET | `/change-requests/audit/{id}` | เดียวกัน | path id | `AuditPreviewDto` (+ timeline) |
| GET | `/change-requests/audit/export/pdf` | เดียวกัน | `AuditFilterDto` + `?includeToc&includeWatermark&includeRequesters&includeAssignees&includeHeatmap&includePrevCompare&includeLogo&includeQr` | ไฟล์ PDF |
| GET | `/change-requests/audit/export/excel` | เดียวกัน | เดียวกัน | ไฟล์ XLSX |
| GET | `/api/change-requests/{id}/export/pdf` | ผู้ที่ดูได้ | path id | PDF (ISMS-3FM-011) |
| GET | `/api/change-requests/{id}/export/standard-pdf` | ผู้ที่ดูได้ | path id | PDF (ISMS-3FM-012) |

### 7.12 หน้าจอ (Thymeleaf) — `PageController`
`/` → redirect `/dashboard` · `/login` · `/dashboard` · `/requests` · `/requests/new` · `/requests/{id}` · `/requests/{id}/print` · `/tasks` · `/tracking` · `/audit` · `/admin` · `/profile`

### 7.13 Common DTOs (อ้างอิงเร็ว)
- **`AuditItemDto`** `changeId, changeCode, title, systemName, status, urgency, impactLevel, changeType, changeCategory, requesterName, assigneeNames[], createdAt, submittedAt, closedAt`
- **`AuditSummaryDto`** `total, draft, inProgress, closedSuccess, closedFailed, rejected, cancelled, prevTotal, prevFrom, prevTo`
- **`ApprovalResponseDto`** `approvalId, decision, reason, approverName, decidedAt`
- **`ExecutionResultResponseDto`** `executionResultId, success, failureReason, rollbackPerformed, rollbackNotes, executionDate, notes, executionByName, executedAt, testByOwner*/testByUser*/testSecurity*`
- **`UserResponseDto`** `id, username, fullName, email, position, department, phone, lineUserId(masked), roles[], active`
- **`NotificationResponseDto`** `notificationId, changeRequestId, changeCode, message, isRead, createdAt`
- **`TrackingItemDto`** รายการสำหรับหน้าติดตาม (code/สถานะ/บทบาทที่เกี่ยวข้อง/เวลา)
- **`AttachmentResponseDto`** `attachmentId, ownerType, category, fileName, uploadedByName, uploadedAt`

---

## 8. การแจ้งเตือน (Notification Rules)

- **In-app:** สร้างรายการแจ้งเตือนต่อผู้รับตามกฎของสถานะปลายทาง (เฉพาะกฎที่ต้อง "ลงมือทำ")
- **ช่องทางภายนอก:** Email / LINE / Telegram / Discord — เปิด/ปิดและวาง token ที่หน้าผู้ดูแลระบบ (เก็บในตาราง `notification_settings`)
- **ผู้รับถูก resolve ตามคำร้องจริง:** Requester, Assignee, System Owner (ระบบ+ฝ่าย), Service Owner, CAB (จากรายชื่อประชุม), Change Manager
- **ตัวอย่าง:** รอลงนามรับทราบ (`AWAITING_ACK`, `AWAITING_CAB_ACK`, หรือปิดงาน Minor) → แจ้ง Service Owner และ System Owner

---

## 9. การส่งออกเอกสาร (Export)

| เอกสาร | รูปแบบ | หมายเหตุ |
|---|---|---|
| ISMS-3FM-011 (Change Request) | PDF | เติมข้อมูลลงฟอร์ม + แนบไฟล์ + ลายเซ็น (PDFBox) |
| ISMS-3FM-012 (Standard Change) | PDF | แบบบันทึก Standard + ชื่อผู้ลงนามในวงเล็บ |
| รายงานออดิท | PDF | สารบัญ, กราฟแนวโน้ม (ปีที่เลือก vs ปีก่อนหน้า), heatmap, QR |
| รายงานออดิท | Excel | ตารางข้อมูลย้อนหลัง (Apache POI) |

---

## 10. ความต้องการที่ไม่ใช่เชิงหน้าที่ (NFR)

| ด้าน | ข้อกำหนด |
|---|---|
| Security | JWT, BCrypt, RBAC, Secrets ผ่าน Secret Manager, CORS เจาะจง origin |
| Performance | งานทั่วไปตอบสนอง < 2 วินาที, รองรับผู้ใช้พร้อมกันระดับหน่วยงาน |
| Reliability | ตรวจ health ตอนสตาร์ท, transition table ป้องกันสถานะเพี้ยน, มี retry/rollback |
| Usability | Responsive (มือถือ/เดสก์ท็อป), ภาษาไทย, แยกหน้าแรกตามบทบาท |
| Maintainability | แยกเลเยอร์, service ต่อโดเมน, config ผ่าน env, มี seeders สำหรับ dev |
| Auditability | เก็บ StatusHistory ทุกการเปลี่ยนสถานะ (ผู้กระทำ + เวลา) |

---

## 11. การตั้งค่า (Configuration)

ค่าตั้งต้นทั้งหมดโหลดจากไฟล์ `.env` ที่ root (`spring.config.import=optional:file:./.env[.properties]`) ครอบคลุม: ฐานข้อมูล (`DB_*`, `DB_URL`), พอร์ต (`SV_PORT`), JWT (`JWT_SECRET`), ขนาดอัปโหลด, การแจ้งเตือน LINE, การเฝ้าระวัง/ปิดอัตโนมัติ, CORS, ตัวเลือกรายงานออดิท, และพารามิเตอร์ Emergency — ดูภาคผนวกหรือ `.env.example`

---

## 12. การนำขึ้นระบบ (Deployment)

```
deploy-gcloud.ps1
  1) เปิด GCP APIs
  2) สร้าง Artifact Registry
  3) สร้าง Cloud SQL (PostgreSQL 16) + database + user
  4) สร้าง Secret Manager (db-password, jwt-secret) + IAM
  5) Build & push Docker image
  6) Deploy Cloud Run (+Cloud SQL, +Secrets, +GCS volume สำหรับ uploads)
  → คืนค่า Service URL
```

คำสั่ง: `powershell -ExecutionPolicy Bypass -File .\deploy-gcloud.ps1` (ตัวเลือก `-SkipBuild`, `-SkipDeploy`)

---

## 13. แนวทางทดสอบ (Test Strategy)

- Unit — service/workflow หลัก (Mockito), transition rules, การ resolve ผู้รับแจ้งเตือน
- Integration/API — ยิง endpoint ตาม flow จริง (auth → submit → approve → execute → close → ack)
- Manual/UI — ทดสอบตามบทบาท + responsive + การส่งออก PDF/Excel
- Data — ใช้ seeder 24 เดือนสำหรับทดสอบรายงาน/ออดิท

---

## 14. ข้อจำกัดและแผนอนาคต (Limitations & Roadmap)

- ยังไม่มี migration tool (Flyway/Liquibase) — ปัจจุบันใช้ `ddl-auto`
- การแจ้งเตือนช่องทางภายนอกเป็นแบบ synchronous (ควรพิจารณา async)
- แผนอนาคต: CI/CD, 2FA, การเชื่อมต่อ CMDB/AD, จัดการ schema ด้วย migration

---

## ภาคผนวก A — ตัวอย่างรหัส

- Change Request: `CR-<ปี>-<เลขรัน>` เช่น `CR-2026-0285`
- Rollback: `RB-<ปี>-<เลขรัน>`

## ภาคผนวก B — โครงสร้างโปรเจกต์

```
src/main/java/.../ChangeRequest/
  controllers/   REST controllers
  services/      Service interfaces + Impl (workflow/notification/export)
  domain/        entities, dtos, enums
  repositories/  Spring Data JPA
  security/      JWT
  config/        SecurityConfig, seeders, initializers
src/main/resources/  templates (Thymeleaf), static, application.properties
Dockerfile · docker-compose.yml · deploy-gcloud.ps1 · seed-users.ps1
```

---

## ภาคผนวก C — ตัวอย่างโค้ด (Config & Java)

### C.1 การตั้งค่า — `src/main/resources/application.properties`

```properties
spring.application.name=ChangeRequest

# โหลดค่าจากไฟล์ .env ที่ root ของโปรเจกต์
spring.config.import=optional:file:./.env[.properties]

# Database (PostgreSQL) — override ทั้งหมดได้ด้วย DB_URL (เช่น Cloud SQL socket)
spring.datasource.url=${DB_URL:jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${DB_NAME:change_request_db}}
spring.datasource.username=${DB_USER:cr_user}
spring.datasource.password=${DB_PASSWORD}
spring.datasource.driver-class-name=org.postgresql.Driver

# JPA / Hibernate
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=true
spring.jpa.properties.hibernate.format_sql=true
spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect

# Thymeleaf (server-side page shells, hydrated by JS)
spring.thymeleaf.cache=false
spring.thymeleaf.prefix=classpath:/templates/
spring.thymeleaf.suffix=.html

# File upload
spring.servlet.multipart.max-file-size=${MAX_FILE_SIZE:25MB}
spring.servlet.multipart.max-request-size=${MAX_REQUEST_SIZE:30MB}
app.upload.allowed-extensions=pdf,docx,xlsx,png,jpg,jpeg
app.upload.max-size-bytes=26214400

# Data seeding (DEV/TEST)
app.seed.enabled=${APP_SEED_ENABLED:false}

# Export PDF (ISMS-3FM-011)
app.export.attach.max-files=${EXPORT_ATTACH_MAX_FILES:50}
app.export.attach.max-total-mb=${EXPORT_ATTACH_MAX_TOTAL_MB:50}
app.export.image.max-dimension=${EXPORT_IMAGE_MAX_DIM:2000}
app.export.libreoffice-path=${LIBREOFFICE_PATH:}
server.tomcat.max-swallow-size=-1

# LINE notification (Messaging API)
line.enabled=${LINE_ENABLED:false}
line.channel-access-token=${LINE_CHANNEL_ACCESS_TOKEN:}
line.default-to=${LINE_DEFAULT_TO:}

# Monitoring (ปิดคำร้องอัตโนมัติหลังเฝ้าระวังครบ N วันทำการ)
app.monitoring.business-days=${MONITORING_BUSINESS_DAYS:3}
app.monitoring.auto-close.enabled=${MONITORING_AUTO_CLOSE:true}
app.monitoring.auto-close.interval-ms=${MONITORING_AUTO_CLOSE_INTERVAL_MS:3600000}

# ปรับ CHECK constraint ของคอลัมน์ enum ให้ตรงกับ enum ปัจจุบันทุกครั้งที่สตาร์ท
app.schema.fix-enum-constraints=${FIX_ENUM_CONSTRAINTS:true}

# Audit report (export)
app.audit.toc.enabled=${AUDIT_TOC_ENABLED:true}
app.audit.watermark.enabled=${AUDIT_WATERMARK_ENABLED:false}
app.audit.sla.urgent-days=${AUDIT_SLA_URGENT_DAYS:3}
app.audit.sla.non-urgent-days=${AUDIT_SLA_NON_URGENT_DAYS:10}
app.audit.logo-path=${AUDIT_LOGO_PATH:}
app.audit.report-url=${AUDIT_REPORT_URL:}

# Server
server.port=${SV_PORT:8080}
server.forward-headers-strategy=framework

# CORS: origin ที่อนุญาต คั่นด้วย ,
app.cors.allowed-origin-patterns=${CORS_ALLOWED_ORIGIN_PATTERNS:http://localhost:3000,http://localhost:5173}

# Export fonts (Thai) embedded into PDF
app.export.font=classpath:fonts/THSarabunNew.ttf
app.export.font-bold=classpath:fonts/THSarabunNew-Bold.ttf

# Emergency Change (ISMS 2569-V1.0)
app.emergency.target-hours=12
app.emergency.backfill-business-days=3
app.emergency.monitoring-business-days=3
app.emergency.holidays=${EMERGENCY_HOLIDAYS:}
```

### C.2 ตัวแปรสภาพแวดล้อม — `.env.example`

```dotenv
# Database (PostgreSQL)
DB_NAME=change_request_db
DB_USER=cr_user
DB_PASSWORD=change-me
DB_HOST=localhost
DB_PORT=5432
# DB_URL=jdbc:postgresql:///change_request_db?cloudSqlInstance=PROJECT:REGION:INSTANCE&socketFactory=com.google.cloud.sql.postgres.SocketFactory

# Server
SV_PORT=8080

# Security
JWT_SECRET=change-me-to-a-long-random-secret

# Upload limits
MAX_FILE_SIZE=25MB
MAX_REQUEST_SIZE=30MB

# Notifications: LINE
LINE_ENABLED=false
LINE_CHANNEL_ACCESS_TOKEN=
LINE_DEFAULT_TO=

# Monitoring / auto-close
MONITORING_AUTO_CLOSE=true
MONITORING_BUSINESS_DAYS=3

# Schema
FIX_ENUM_CONSTRAINTS=true

# CORS
CORS_ALLOWED_ORIGIN_PATTERNS=http://localhost:3000,http://localhost:5173

# Audit report
AUDIT_TOC_ENABLED=true
AUDIT_WATERMARK_ENABLED=false
AUDIT_SLA_URGENT_DAYS=3
AUDIT_SLA_NON_URGENT_DAYS=10

# Export / Emergency
EXPORT_LOGO_PATH=
LIBREOFFICE_PATH=
EMERGENCY_HOLIDAYS=

# Seeding (DEV/TEST)
APP_SEED_ENABLED=false
SEED_CONFIRM=
```

### C.3 Entity — `ChangeRequest` (ตัดมาเฉพาะส่วนสำคัญ)

```java
@Entity
@Table(name = "change_requests", indexes = {
    @Index(name = "idx_cr_created_at", columnList = "created_at"),
    @Index(name = "idx_cr_status", columnList = "status"),
    @Index(name = "idx_cr_system_id", columnList = "system_id"),
    @Index(name = "idx_cr_change_category", columnList = "change_category")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class ChangeRequest {

    @Id @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "change_id", updatable = false, nullable = false)
    private UUID changeId;

    @Version @Column(name = "version")
    private Long version;                       // optimistic locking

    @Column(name = "change_code", length = 30, unique = true)
    private String changeCode;                  // CR-<ปี>-<เลข>

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requester_id", nullable = false)
    private User requester;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "system_id")
    private SystemsOwn system;

    @Enumerated(EnumType.STRING) @Column(name = "change_type")
    private ChangeType changeType;              // STANDARD | MINOR | MAJOR | EMERGENCY

    @Enumerated(EnumType.STRING) @Column(name = "change_category")
    private ChangeCategory changeCategory;      // HARDWARE | APPLICATION

    @Enumerated(EnumType.STRING) @Column(name = "status", nullable = false)
    private ChangeStatus status;

    @Enumerated(EnumType.STRING) @Column(name = "initial_decision", length = 16)
    private InitialDecision initialDecision;    // NULL = คำร้องเก่า (ผ่านแล้ว)

    @Column(name = "standard_pre_approved", nullable = false)
    private boolean standardPreApproved = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // ---- relationships (1 : N) ----
    @OneToMany(mappedBy = "changeRequest", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<StatusHistory> statusHistories = new ArrayList<>();

    @OneToMany(mappedBy = "changeRequest", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Approvals> approvals = new ArrayList<>();

    @OneToMany(mappedBy = "changeRequest", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ChangeRequestAssignee> changeRequestAssignees = new ArrayList<>();

    @OneToMany(mappedBy = "changeRequest", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ExecutionResults> executionResults = new ArrayList<>();

    @OneToOne(mappedBy = "changeRequest")      // 1 : 1
    private ImpactAnalyses impactAnalysis;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) this.createdAt = LocalDateTime.now(); // seeder กำหนดย้อนหลังได้
        if (this.updatedAt == null) this.updatedAt = this.createdAt;
        if (this.status == null) this.status = ChangeStatus.DRAFT;        // progressive save
    }
}
```

### C.4 Enum — `ChangeStatus`

```java
public enum ChangeStatus {
    DRAFT,              // สร้างร่าง
    SUBMITTED,          // ยืนยันส่งแล้ว
    SCREENING,          // System Owner กำลังจัดประเภท/วิเคราะห์ผลกระทบ
    PENDING_REVIEW,     // รอ Change Manager ลงนามทบทวน
    PENDING_APPROVAL,   // รอ Service Owner ตัดสินใจ
    APPROVED,           // อนุมัติแล้ว พร้อมเริ่มดำเนินการ
    REJECTED,           // ไม่อนุมัติ
    IN_PROGRESS,        // กำลังดำเนินการ / กู้คืนแล้วกำลังลองใหม่
    EXECUTION_FAILED,   // ดำเนินการไม่สำเร็จ ยังไม่ได้กู้คืน
    MONITORING,         // เฝ้าระวังผลกระทบ ≥ 3 วันทำการ
    CLOSED_SUCCESS,     // ปิดคำร้อง: สำเร็จ
    CLOSED_FAILED,      // ปิดคำร้อง: ยุติโดยไม่สำเร็จ
    CANCELLED,          // ผู้ร้องขอยกเลิกก่อนเริ่มดำเนินการ

    // เฉพาะ Major
    CAB_MEETING_SCHEDULED, CAB_ANALYZING, PLAN_PREPARATION, CAB_REVIEW,
    IMPLEMENTING, ROLLED_BACK, AWAITING_CAB_ACK,

    // เฉพาะ Emergency
    EMERGENCY_ASSIGNED, AWAITING_ACK
}
```

### C.5 Workflow — ตาราง transition ของ Emergency (`EmergencyChangeWorkflow`)

```java
public record Transition(Action action, ChangeStatus from, ChangeStatus to, Set<Role> roles) {}

private static final Set<Role> CM_SO = EnumSet.of(Role.CHANGE_MANAGER, Role.SYSTEM_OWNER);
private static final Set<Role> ASG   = EnumSet.of(Role.ASSIGNEE);
private static final Set<Role> SV    = EnumSet.of(Role.SERVICE_OWNER);
private static final Set<Role> REQ   = EnumSet.of(Role.REQUESTER);

private static final List<Transition> TABLE = List.of(
    new Transition(DECLARE,          EMERGENCY_ASSIGNED, EMERGENCY_ASSIGNED, CM_SO),
    new Transition(START_PLAN,       EMERGENCY_ASSIGNED, PLAN_PREPARATION,   ASG),
    new Transition(START_IMPLEMENT,  EMERGENCY_ASSIGNED, IMPLEMENTING,       ASG),
    new Transition(SAVE_PLAN,        PLAN_PREPARATION,   PLAN_PREPARATION,   ASG),
    new Transition(BEGIN_IMPLEMENT,  PLAN_PREPARATION,   IMPLEMENTING,       ASG),
    new Transition(RECORD_RESULT,    IMPLEMENTING,       MONITORING,         ASG),
    new Transition(RECORD_RESULT,    IMPLEMENTING,       CLOSED_FAILED,      ASG),   // ไม่สำเร็จ → ปิดงาน (ปัจจุบัน)
    new Transition(RECORD_RESULT,    IMPLEMENTING,       ROLLED_BACK,        ASG),   // (เลิกใช้) เส้นทางปรับแผนเดิม
    new Transition(REVISE_PLAN,      ROLLED_BACK,        PLAN_PREPARATION,   ASG),   // (เลิกใช้)
    new Transition(CLOSE_MONITORING, MONITORING,         AWAITING_ACK,       ASG),
    new Transition(SV_ACK,           AWAITING_ACK,       CLOSED_SUCCESS,     SV),
    new Transition(CANCEL,           DRAFT,              CANCELLED,          REQ),
    new Transition(CANCEL,           SUBMITTED,          CANCELLED,          REQ),
    new Transition(CANCEL,           EMERGENCY_ASSIGNED, CANCELLED,          REQ),
    new Transition(CANCEL,           PLAN_PREPARATION,   CANCELLED,          REQ)
);

/** ADMIN ทำได้ทุกขั้น (superuser) */
public boolean roleAllowed(Action action, User user) {
    if (user.getRoles().stream().anyMatch(r -> r.getRole() == Role.ADMIN)) return true;
    Set<Role> roles = rolesFor(action);
    return user.getRoles().stream().anyMatch(r -> roles.contains(r.getRole()));
}
```

### C.6 Notification — ตารางกฎ (`NotificationRule`)

```java
public enum RecipientRole {
    REQUESTER, ASSIGNEE, CAB, SYSTEM_OWNER, SERVICE_OWNER, CHANGE_MANAGER, APPROVER
}
public record Rule(RecipientRole role, boolean requiresAction, String messageTemplate) {}

// ส่งเฉพาะ role ที่ "ต้องลงมือ"; placeholder {code} = เลขที่คำร้อง
MAP.put(ChangeStatus.SUBMITTED, List.of(
    a(RecipientRole.SYSTEM_OWNER, "คำร้อง {code} ส่งเข้ามาใหม่ในระบบที่คุณดูแล — โปรดพิจารณารับคำร้องและจัดประเภท")));
MAP.put(ChangeStatus.APPROVED, List.of(
    a(RecipientRole.ASSIGNEE, "คำร้อง {code} ได้รับอนุมัติแล้ว — โปรดเริ่มดำเนินการ")));
MAP.put(ChangeStatus.PENDING_APPROVAL, List.of(
    a(RecipientRole.APPROVER, "คำร้อง {code} รอการอนุมัติจากคุณ")));
MAP.put(ChangeStatus.AWAITING_ACK, List.of(
    a(RecipientRole.SERVICE_OWNER, "คำร้อง {code} รอ Service Owner ลงนามรับทราบผล"),
    a(RecipientRole.SYSTEM_OWNER,  "คำร้อง {code} รอลงนามรับทราบผลการเปลี่ยนแปลง")));
MAP.put(ChangeStatus.CLOSED_SUCCESS, List.of(
    passive(RecipientRole.REQUESTER, "คำร้อง {code} ปิดสำเร็จแล้ว")));   // passive = ไม่เด้ง
```

### C.7 Service — sync ผู้รับผิดชอบ (`applyAssignees`)

```java
/** มอบหมายผู้รับผิดชอบ — upsert แล้ว "ลบคนที่ถูกถอดออก" ให้ตรงกับรายการใหม่ */
private void applyAssignees(ChangeRequest cr, Map<UUID, String> requested, User currentUser) {
    Map<UUID, User> usersById = userRepository.findAllById(requested.keySet()).stream()
            .collect(Collectors.toMap(User::getId, u -> u));
    Map<UUID, ChangeRequestAssignee> existing = changeRequestAssigneeRepository
            .findByChangeRequestChangeId(cr.getChangeId()).stream()
            .filter(a -> a.getUser() != null)
            .collect(Collectors.toMap(a -> a.getUser().getId(), a -> a, (x, y) -> x));

    for (Map.Entry<UUID, String> e : requested.entrySet()) {
        User assignee = usersById.get(e.getKey());
        if (assignee == null) throw new RuntimeException("ไม่พบผู้ใช้งาน");
        if (assignee.getRoles().stream().noneMatch(r -> r.getRole() == Role.ASSIGNEE))
            throw new IllegalStateException("ผู้ใช้ " + assignee.getFullName() + " ไม่มีสิทธิ์ ASSIGNEE");

        ChangeRequestAssignee link = existing.getOrDefault(e.getKey(), new ChangeRequestAssignee());
        link.setChangeRequest(cr);
        link.setUser(assignee);
        link.setAssignedBy(currentUser.getFullName());
        if (e.getValue() != null) link.setDuty(e.getValue());
        changeRequestAssigneeRepository.save(link);
    }

    // sync: ลบผู้รับผิดชอบที่ไม่อยู่ในรายการใหม่ (เช่น ลดจาก 2 คนเหลือ 1 คน)
    for (ChangeRequestAssignee link : existing.values()) {
        if (link.getUser() != null && !requested.containsKey(link.getUser().getId())) {
            changeRequestAssigneeRepository.delete(link);
        }
    }
}
```

---

## ภาคผนวก D — หน้าจอและ UX (Screens & UI)

หน้าจอเป็น **Thymeleaf page shell** (HTML โครง + เมนู) แล้วโหลดข้อมูลผ่าน REST API ด้วย JWT ในเบราว์เซอร์

### D.1 แผนผังการนำทาง (Navigation Map)

```mermaid
flowchart TD
    LOGIN(["/login"]) -->|ADMIN| ADMIN(["/admin — ผู้ดูแลระบบ"])
    LOGIN -->|REQUESTER| DASH(["/dashboard"])
    LOGIN -->|role อื่น ๆ| TASKS(["/tasks — งานที่ต้องทำ"])

    NEW(["/requests/new — สร้างคำขอ"]) --> DETAIL(["/requests/:id — รายละเอียด"])
    TASKS --> DETAIL
    LIST(["/requests — คำขอของฉัน"]) --> DETAIL
    DETAIL --> PRINT(["/requests/:id/print — พิมพ์ฟอร์ม"])

    TRACK(["/tracking — ติดตามการดำเนินงาน"])
    AUDIT(["/audit — รายงานย้อนหลัง"])
    PROF(["/profile — ข้อมูลส่วนตัว"])
    ADMIN --> MANAGE(["จัดการผู้ใช้ / ระบบ / ช่องทางแจ้งเตือน"])
```

### D.2 รายการหน้าจอ

| Path | Template | วัตถุประสงค์ | ผู้ใช้ | องค์ประกอบ/การกระทำหลัก |
|---|---|---|---|---|
| `/login` | `login` | เข้าสู่ระบบ | ทุกคน | ฟอร์ม username/password → `POST /auth/login`; แยกหน้าแรกตามบทบาท |
| `/dashboard` | `dashboard` | ภาพรวม/สรุป | ทุกคน | การ์ดสรุป, ทางลัด |
| `/requests/new` | `create` | สร้างคำร้อง | Requester | ฟอร์มรายละเอียด/เหตุผล/ความเร่งด่วน/ประเภท, เลือกระบบ, บันทึกร่าง (`POST /change-requests`) |
| `/requests` | `my-requests` | รายการคำขอของฉัน | Requester | ลิสต์ + ตัวกรองสถานะ, เปิดรายละเอียด |
| `/tasks` | `my-tasks` | งานที่ต้องทำ | ทุกบทบาท (ตามสถานะ) | การ์ดงานที่ถึงคิว + ปุ่มดำเนินการ, progress bar |
| `/requests/{id}` | `detail` | รายละเอียด + ดำเนินการ | ผู้ที่ดูได้ | แท็บข้อมูล/ประวัติ, stepper, แผง "ต้องดำเนินการตอนนี้", ไฟล์แนบ/ลายเซ็น, export |
| `/requests/{id}/print` | `print` | พิมพ์ฟอร์ม ISMS-3FM-011 | ผู้ที่ดูได้ | มุมมองพร้อมพิมพ์ |
| `/tracking` | `tracking` | ติดตามการดำเนินงาน (read-only) | ทุกคน | ลิสต์ + progress bar + ตัวกรอง |
| `/audit` | `audit` | รายงานย้อนหลัง (read-only) | SYSTEM_OWNER, CHANGE_MANAGER, SERVICE_OWNER, ASSIGNEE, ADMIN | ตัวกรอง (ปี/สถานะ/ระบบ/ประเภท), กราฟ, export PDF/Excel |
| `/admin` | `admin` | หน้าผู้ดูแลระบบ | ADMIN | แท็บ: ผู้ใช้งาน · ระบบ · การแจ้งเตือน (CRUD + reset password + ทดสอบส่ง) |
| `/profile` | `profile` | ข้อมูลส่วนตัว | ทุกคน | แก้โปรไฟล์ + อัปโหลด/ลบลายเซ็น |

### D.3 องค์ประกอบที่ใช้ร่วม (Shared UI)
- **Top navigation (เดสก์ท็อป):** สร้างคำขอ · คำขอของฉัน · งานที่ต้องทำ · Dashboard · Admin (แสดงเฉพาะ ADMIN)
- **Bottom navigation (มือถือ):** สร้าง · คำขอ · งาน · Dashboard
- **Hamburger drawer (จอเล็ก/แท็บเล็ต):** เมนูชุดเดียวกับ top nav
- **เมนูโปรไฟล์ (avatar):** ติดตามการดำเนินงาน · รายงานย้อนหลัง · ข้อมูลส่วนตัว · ผู้ดูแลระบบ · ออกจากระบบ
- **การแจ้งเตือน:** ปุ่มกระดิ่ง + bottom sheet (รายการ + "อ่านทั้งหมด") + จุดแจ้งเตือนยังไม่อ่าน
- **Dark mode toggle** (🌙/☀️) — ปรับ design token ของพื้นหลัง/ตัวอักษรให้ผ่าน WCAG AA

### D.4 UX / Responsive
- **Responsive:** เดสก์ท็อปใช้ top nav; มือถือ/แท็บเล็ตใช้ bottom nav + drawer + bottom sheet (`env(safe-area-inset-bottom)`)
- **Role-aware UI:** เมนู/ปุ่มซ่อน/แสดงตามบทบาท (เช่น Admin, รายงานย้อนหลัง) และหน้าแรกหลัง login แยกตามบทบาท
- **Feedback:** skeleton loading (shimmer), toast แจ้งผล, empty state, optimistic/press animation (`dcr-press`)
- **ไดอะแกรมสถานะบนรายละเอียด:** stepper แสดงขั้นที่ถึง + ไฮไลต์ขั้นปัจจุบัน + "ต้องดำเนินการตอนนี้"
