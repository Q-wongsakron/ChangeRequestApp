<div align="center">

# 🛡️ DBD Change Request Management System

**ระบบบริหารจัดการคำร้องขอเปลี่ยนแปลง (Change Request) ตามมาตรฐาน ISMS**
Full-stack Change Management · 4 Change Flows · Role-based Workflow · Audit & PDF/Excel Export

![Java](https://img.shields.io/badge/Java-25-orange?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.2-6DB33F?logo=springboot&logoColor=white)
![Spring Security](https://img.shields.io/badge/Spring%20Security-JWT-6DB33F?logo=springsecurity&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white)
![Thymeleaf](https://img.shields.io/badge/Thymeleaf-Tailwind-005F0F?logo=thymeleaf&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-ready-2496ED?logo=docker&logoColor=white)
![Google Cloud](https://img.shields.io/badge/Deploy-Cloud%20Run-4285F4?logo=googlecloud&logoColor=white)

</div>

---

## 📖 ภาพรวม (Overview)

ระบบสำหรับบริหาร **คำร้องขอเปลี่ยนแปลงระบบสารสนเทศ** ครอบคลุมกระบวนการตามเอกสาร ISMS ขององค์กร — ตั้งแต่ **สร้างคำร้อง → พิจารณารับ → จัดประเภทและวิเคราะห์ผลกระทบ → มอบหมาย → ทบทวน/อนุมัติ (รวม CAB) → ดำเนินการและทดสอบ → เฝ้าระวังผลกระทบ → ปิดคำร้อง → ลงนามรับทราบ** พร้อม **ส่งออกเป็นเอกสาร PDF ตามแบบฟอร์มราชการ/ISMS** และ **รายงานย้อนหลังสำหรับออดิท**

- 🌐 **ภาษา**: UI เป็นภาษาไทย
- 🔐 **ความปลอดภัย**: JWT + Role-based Access Control (RBAC)
- 📱 **Responsive**: ใช้งานได้ทั้งเดสก์ท็อปและมือถือ
- ☁️ **พร้อมขึ้น Cloud**: มีสคริปต์ deploy ขึ้น Google Cloud Run + Cloud SQL ให้ในที่เดียว

> A full-stack **IT Change Management** application implementing the ISMS change-control workflow with 4 change flows (Standard / Minor / Major / Emergency), role-based approvals, impact analysis, CAB meetings, monitoring, PDF (ISMS forms) & Excel reporting, and multi-channel notifications.

---

## ✨ ฟีเจอร์หลัก (Key Features)

| หมวด | รายละเอียด |
|---|---|
| 🧭 **4 Change Flows** | **Standard** (Pre-approved, ISMS-3FM-012) · **Minor** · **Major** (ผ่าน CAB) · **Emergency** (เร่งด่วน มีตัวนับเวลา) |
| 👥 **Role-based Workflow** | 7 บทบาท: Requester, System Owner, Service Owner, Change Manager, CAB, Assignee, Admin — กำหนดสิทธิ์/ผู้รับผิดชอบต่อขั้น |
| 🔑 **Authentication** | ล็อกอินด้วย JWT, แฮชรหัสผ่านด้วย BCrypt, แยกหน้าแรกตามบทบาท (Admin → ผู้ดูแลระบบ, Requester → Dashboard, อื่น ๆ → งานที่ต้องทำ) |
| 🧾 **Impact Analysis & Assignment** | System Owner กรอกผลกระทบ/ความเสี่ยง + มอบหมายผู้รับผิดชอบ (เพิ่ม/ลด/แก้ไขได้) |
| 🗳️ **Approvals & CAB Meeting** | ทบทวนโดย Change Manager, อนุมัติโดย Service Owner / CAB, นัดประชุม CAB + บันทึกมติ |
| 🧪 **Execution & Testing** | บันทึกผลการดำเนินงาน + ผลทดสอบ 3 ชุด (เจ้าของระบบ / ผู้ใช้ / Security), ไฟล์แนบ, กู้คืนระบบ (Rollback) |
| ⏱️ **Monitoring & Auto-close** | เฝ้าระวังผลกระทบ N วันทำการ, ปิดคำร้องอัตโนมัติ, บันทึกปัญหา/ความเสี่ยงย้อนหลัง |
| 🔔 **Multi-channel Notifications** | In-app + **Email (SMTP) · LINE · Telegram · Discord** — เปิด/ปิดและตั้งค่า token ผ่านหน้าผู้ดูแลระบบ |
| 📄 **PDF / Excel Export** | ฟอร์ม **ISMS-3FM-011** (Change Request), ฟอร์ม **ISMS-3FM-012** (Standard Change), รายงานออดิท PDF (มีสารบัญ/กราฟ/QR) และ Excel |
| 📊 **Audit & Tracking** | หน้า “ติดตามการดำเนินงาน” (read-only) และ “รายงานย้อนหลัง/ออดิท” พร้อมตัวกรองและ SLA |
| 🛠️ **Admin Console** | จัดการผู้ใช้งาน, ระบบ (Systems), System Owner Assignment ต่อ (ระบบ + สาย), และช่องทางแจ้งเตือน |
| 🌱 **Seeders** | สุ่มข้อมูลตัวอย่างย้อนหลัง 24 เดือน + ชุดผู้ใช้/ระบบสำหรับ DEV/TEST |

---

## 🧱 เทคโนโลยีที่ใช้ (Tech Stack)

| ชั้น (Layer) | เทคโนโลยี |
|---|---|
| **Language** | Java 25 |
| **Framework** | Spring Boot 4.1.2 (Web MVC, Data JPA, Security, Validation, Mail) |
| **View** | Thymeleaf (page shells) + Vanilla JS + TailwindCSS (CDN) |
| **Database** | PostgreSQL 16 |
| **Auth** | JWT (jjwt 0.11.5) + BCrypt |
| **PDF / Excel** | Apache PDFBox 3.0.8, Apache POI 5.3.0, ZXing (QR) |
| **Cloud** | Google Cloud Run + Cloud SQL (PostgreSQL) + Artifact Registry + Secret Manager |
| **Build / Deploy** | Maven Wrapper, Docker (multi-stage), `deploy-gcloud.ps1` |
| **Tooling** | Lombok, Spring Boot DevTools |

---

## 🏗️ สถาปัตยกรรม (Architecture)

```mermaid
flowchart LR
    subgraph Client["🖥️ Browser"]
        UI["Thymeleaf + Tailwind + Vanilla JS<br/>(JWT in localStorage)"]
    end

    subgraph App["⚙️ Spring Boot Application"]
        SEC["Spring Security<br/>(JWT Filter + RBAC)"]
        CTRL["REST Controllers"]
        SVC["Services<br/>(Workflow / Notification / Export)"]
        REPO["Spring Data JPA Repositories"]
        EXP["Exporters<br/>PDF (ISMS forms) · Excel"]
        NOTI["Notification Dispatcher<br/>Email · LINE · Telegram · Discord"]
    end

    DB[("🐘 PostgreSQL 16<br/>Cloud SQL")]
    EXT["📨 External Channels"]
    GCS[("☁️ GCS<br/>uploads / signatures")]

    UI -->|REST /api| SEC --> CTRL --> SVC --> REPO --> DB
    SVC --> EXP
    SVC --> NOTI --> EXT
    SVC --> GCS
```

- **Backend**: layered (Controller → Service → Repository), แยก service ตามโดเมน (ChangeRequest, Major, Emergency, Standard, Rollback, Notification, Export, System, User)
- **Frontend**: Thymeleaf เรนเดอร์ "โครงหน้า" แล้ว hydrate ข้อมูลผ่าน REST API ที่ป้องกันด้วย JWT
- **State machine**: สถานะ/การเปลี่ยนผ่านถูกนิยามเป็น workflow ต่อประเภท (ดูหัวข้อถัดไป)

---

## 🔀 กระบวนการทำงาน (Workflows)

ระบบรองรับ 4 เส้นทาง โดยใช้ **Change Status** ร่วมกันและมี transition table แยกตามประเภท

```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> SUBMITTED: ส่งคำร้อง
    SUBMITTED --> SUBMITTED: พิจารณารับ (Initial Decision)
    SUBMITTED --> SCREENING: อนุมัติรับ + จัดประเภท
    SCREENING --> PENDING_REVIEW: วิเคราะห์ผลกระทบ + มอบหมาย
    PENDING_REVIEW --> PENDING_APPROVAL: CM ทบทวน
    PENDING_APPROVAL --> APPROVED: อนุมัติ
    PENDING_APPROVAL --> REJECTED: ไม่อนุมัติ
    APPROVED --> IN_PROGRESS: เริ่มดำเนินการ
    IN_PROGRESS --> MONITORING: ดำเนินการสำเร็จ
    IN_PROGRESS --> CLOSED_FAILED: ล้มเหลว / ยุติ
    MONITORING --> CLOSED_SUCCESS: ปิดคำร้อง
    CLOSED_SUCCESS --> CLOSED_SUCCESS: ลงนามรับทราบ
```

### 4 เส้นทาง (Flows)

| Flow | เอกสาร | ลักษณะเด่น |
|---|---|---|
| 🟦 **Standard** | ISMS-3FM-012 | Pre-approved ดำเนินการได้ทันที — ใช้ “แบบบันทึก Standard Change” + ลงนามรับทราบโดยผู้ดูแลระบบ |
| 🟩 **Minor** | ISMS-3FM-011 | คำร้องทั่วไป ขนาดเล็ก — อนุมัติโดย Service Owner |
| 🟨 **Major** | ISMS-3FM-011 | ต้องผ่าน **CAB** (นัดประชุม → วิเคราะห์ → พิจารณาแผน → เฝ้าระวัง → CAB ลงนามรับทราบ) |
| 🟥 **Emergency** | ISMS-3FM-011 | เร่งด่วน เป้าหมาย 12 ชม. — ประกาศ Emergency, ทำแผนย้อนหลัง, Service Owner ลงนามรับทราบ |

---

## 👤 บทบาทและสิทธิ์ (Roles & Permissions)

| Role | หน้าที่หลัก |
|---|---|
| **REQUESTER** | สร้าง/แก้ไข/ส่งคำร้อง, ติดตามสถานะ, ยกเลิก/ส่งใหม่ |
| **SYSTEM_OWNER** | พิจารณารับ + จัดประเภท, วิเคราะห์ผลกระทบ + มอบหมาย, เฝ้าระวัง, ลงนามรับทราบผลการปิด |
| **CHANGE_MANAGER** | ทบทวนผลวิเคราะห์ (ลงนาม), ดูแลกระบวนการ, ประกาศ Emergency |
| **SERVICE_OWNER** | อนุมัติ (Minor), ลงนามรับทราบผลการปิดคำร้อง |
| **CAB** | ประชุม/วิเคราะห์/พิจารณาแผน (Major), ลงนามรับทราบ |
| **ASSIGNEE** | ผู้ดำเนินการเปลี่ยนแปลง — บันทึกผลการดำเนินงาน/ทดสอบ, ขอ Rollback |
| **ADMIN** | จัดการผู้ใช้/ระบบ/สิทธิ์/ช่องทางแจ้งเตือน และแก้ไขข้อมูลได้ทุกสถานะ |

---

## 🚀 เริ่มต้นใช้งาน (Getting Started)

### สิ่งที่ต้องมี (Prerequisites)
- **JDK 25**
- **Docker** (สำหรับรัน PostgreSQL ผ่าน docker-compose)
- (ทางเลือก) **Maven Wrapper** ถูกมากับโปรเจกต์แล้ว (`mvnw` / `mvnw.cmd`)

### 1) Clone
```bash
git clone https://github.com/Q-wongsakron/ChangeRequestApp.git
cd ChangeRequestApp
```

### 2) ตั้งค่า Environment
คัดลอกไฟล์ตัวอย่างแล้วแก้ค่า
```bash
cp .env.example .env       # Windows: Copy-Item .env.example .env
```
ตัวอย่างค่าเริ่มต้น:
```dotenv
DB_NAME=change_request_db
DB_USER=cr_user
DB_PASSWORD=your_db_password
DB_PORT=5432
SV_PORT=8080
JWT_SECRET=change-me-to-a-long-random-secret
```

### 3) เปิดฐานข้อมูล (PostgreSQL 16)
```bash
docker compose up -d
```

### 4) รันแอปพลิเคชัน
```bash
# macOS / Linux
./mvnw spring-boot:run

# Windows (PowerShell)
.\mvnw.cmd spring-boot:run
```
เปิดเบราว์เซอร์ที่ **http://localhost:8080** → ระบบจะพาไปหน้า `/login`

> 💡 บนรันครั้งแรก สคีมาจะถูกสร้างอัตโนมัติ (`spring.jpa.hibernate.ddl-auto=update`)

### 5) (DEV) ใส่ข้อมูลตัวอย่าง
```bash
# เปิด profile + flag สำหรับ seed (ดูรายละเอียดในหัวข้อ Seeders)
./mvnw spring-boot:run -Dspring-boot.run.arguments="--spring.profiles.active=seed --app.seed.enabled=true"
```
หรือใช้สคริปต์ `seed-users.ps1` ยิงใส่ API ที่รันอยู่

---

## 🔧 ตัวแปรสภาพแวดล้อม (Environment Variables)

ค่าทั้งหมดโหลดจากไฟล์ `.env` ที่ root (`spring.config.import=optional:file:./.env[.properties]`)

| ตัวแปร | ค่าเริ่มต้น | คำอธิบาย |
|---|---|---|
| `DB_NAME` | `change_request_db` | ชื่อฐานข้อมูล |
| `DB_USER` | `cr_user` | ผู้ใช้ฐานข้อมูล |
| `DB_PASSWORD` | _(ต้องตั้ง)_ | รหัสผ่านฐานข้อมูล |
| `DB_HOST` / `DB_PORT` | `localhost` / `5432` | โฮสต์/พอร์ต (ถูก override ด้วย `DB_URL` ได้) |
| `DB_URL` | — | JDBC URL เต็ม (ใช้กับ Cloud SQL socket) |
| `SV_PORT` | `8080` | พอร์ตที่แอป listen |
| `JWT_SECRET` | _(ต้องตั้ง)_ | คีย์ลงนาม JWT (ตั้งให้ยาว/สุ่ม) |
| `MAX_FILE_SIZE` / `MAX_REQUEST_SIZE` | `25MB` / `30MB` | ขนาดไฟล์อัปโหลด |
| `LINE_ENABLED` / `LINE_CHANNEL_ACCESS_TOKEN` / `LINE_DEFAULT_TO` | `false` | LINE Messaging API (หรือตั้งผ่านหน้าผู้ดูแลระบบ) |
| `MONITORING_AUTO_CLOSE` | `true` | ปิดคำร้องอัตโนมัติเมื่อเฝ้าระวังครบกำหนด |
| `MONITORING_BUSINESS_DAYS` | `3` | จำนวนวันทำการเฝ้าระวัง |
| `FIX_ENUM_CONSTRAINTS` | `true` | ปรับ CHECK constraint ของ enum ตอนสตาร์ท |
| `CORS_ALLOWED_ORIGIN_PATTERNS` | localhost + production URLs | origin ที่อนุญาต (คั่นด้วย `,`) |
| `AUDIT_*` | ตามค่าใน properties | ตัวเลือกของรายงานออดิท (สารบัญ/โลโก้/QR/SLA/…) |
| `APP_SEED_ENABLED` + `SEED_CONFIRM=YES` | `false` | เปิด seeder (DEV/TEST) |

> 🔐 **คำเตือน**: ไฟล์ `.env` และ `.env.gcloud` ถูก `.gitignore` ไว้ — **อย่า commit ความลับขึ้น repo**

---

## ☁️ การนำขึ้น Google Cloud (Deployment)

มีสคริปต์ครบในตัว: [`deploy-gcloud.ps1`](deploy-gcloud.ps1) — สร้างและเชื่อมโยงทุกอย่างให้ในรันเดียว

**สิ่งที่สคริปต์ทำให้:**
1. เปิด GCP APIs ที่จำเป็น
2. สร้าง **Artifact Registry** สำหรับเก็บ Docker image
3. สร้าง **Cloud SQL (PostgreSQL 16)** + database + user
4. สร้าง **Secret Manager** (`db-password`, `jwt-secret`) จาก `.env` + ผูก IAM
5. **Build & push** Docker image
6. **Deploy Cloud Run** (ผูก `--add-cloudsql-instances` + `--set-secrets` + volume GCS สำหรับ uploads)
7. คืนค่า **Service URL**

```powershell
# 1) ตั้งค่า config โปรเจกต์ในไฟล์ .env.gcloud (GCP_PROJECT_ID, region, ...)
# 2) รันสคริปต์
powershell -ExecutionPolicy Bypass -File .\deploy-gcloud.ps1

# ตัวเลือก
#   -SkipBuild   ไม่ build/push image ใหม่
#   -SkipDeploy  สร้าง infra อย่างเดียว
```

จากนั้น seed ผู้ใช้ (ต้องยืนยันสำหรับระบบจริง):
```powershell
.\seed-users.ps1 -BaseUrl <URL ที่ได้> -ConfirmProd
```

> Dockerfile เป็นแบบ **multi-stage** (Maven build → JRE) และสคริปต์ตั้งค่า CORS/`server.forward-headers-strategy` ให้รองรับการอยู่หลัง proxy ของ Cloud Run แล้ว

---

## 🔌 REST API (ภาพรวม)

Base path หลัก: `/change-requests` (ต้องมี `Authorization: Bearer <JWT>`)

<details>
<summary><b>ขยายดูรายการ endpoint หลัก</b></summary>

**คำร้อง (Change Request)**
| Method | Path | คำอธิบาย |
|---|---|---|
| `POST` | `/change-requests` | สร้างฉบับร่าง |
| `GET` | `/change-requests` | รายการ (มีตัวกรอง/ค้นหา) |
| `GET` | `/change-requests/{id}` | รายละเอียด |
| `PUT` | `/change-requests/{id}` | แก้ไขข้อมูล |
| `POST` | `/change-requests/{id}/submit` | ส่งคำร้อง |
| `POST` | `/change-requests/{id}/initial-decision` | พิจารณารับคำร้อง |
| `POST` | `/change-requests/{id}/classify` | จัดประเภท/จัดระดับ |
| `POST` | `/change-requests/{id}/system-analysis` | วิเคราะห์ผลกระทบ + มอบหมาย |
| `POST` | `/change-requests/{id}/review` | CM ทบทวน |
| `POST` | `/change-requests/{id}/decide` | อนุมัติ/ไม่อนุมัติ |
| `POST` | `/change-requests/{id}/execution-result` | บันทึกผลการดำเนินงาน/ทดสอบ |
| `POST` | `/change-requests/{id}/close` | ปิดคำร้อง |
| `POST` | `/change-requests/{id}/acknowledge` | ลงนามรับทราบผลการปิด |
| `POST` | `/change-requests/{id}/retry` \| `/cancel` \| `/resubmit` \| `/clone` | การกระทำอื่น ๆ |
| `GET` | `/change-requests/{id}/status-history` | ประวัติสถานะ |

**อื่น ๆ**
- `POST /change-requests/{id}/meeting` — นัดประชุม CAB (Major) · `/major/**`, `/emergency/**` สำหรับ workflow เฉพาะทาง
- `/auth/login` · `/users/**` (จัดการผู้ใช้, สิทธิ์)
- `/systems/**`, `/system-owner-assignments/**` — ระบบ + ผู้ดูแลระบบ
- `/notifications/**` (in-app) · `/admin/notifications/**` (ตั้งค่าช่องทาง)
- `/change-requests/audit/export/**` — ส่งออกรายงาน (PDF/Excel)
- `/attachments/**` — จัดการไฟล์แนบ · `/users/me/signature` — ลายเซ็น

</details>

---

## 📂 โครงสร้างโปรเจกต์ (Project Structure)

```
ChangeRequest/
├── src/main/java/com/wongsakronDBD/ChangeRequest/
│   ├── controllers/        # REST controllers (auth, change-request, export, admin, ...)
│   ├── services/           # Service interfaces
│   │   └── Impl/
│   │       ├── workflow/   # state machines: Major / Emergency
│   │       ├── notification/  # rule table, recipient resolver, dispatch (email/LINE/Telegram/Discord)
│   │       └── export/     # PDF (ISMS-3FM-011/012), Audit report, Excel
│   ├── domain/entities/    # JPA entities + enums
│   ├── domain/dtos/        # Request/Response DTOs
│   ├── repositories/       # Spring Data JPA repositories
│   ├── security/           # JWT filter / token service
│   └── config/             # SecurityConfig, seeders, initializers
├── src/main/resources/
│   ├── templates/          # Thymeleaf pages (login, dashboard, detail, admin, audit, ...)
│   ├── static/             # JS/CSS assets
│   └── application.properties
├── Dockerfile              # multi-stage build
├── docker-compose.yml      # local PostgreSQL
├── deploy-gcloud.ps1       # one-shot GCP deploy
├── seed-users.ps1          # seed users via API
└── pom.xml
```

---

## 🌱 Seeders (สำหรับ DEV/TEST)

ถูกควบคุมด้วย profile + flag (ปิดไว้เป็นค่าเริ่มต้น — ปลอดภัยในโปรดักชัน)

- **`DataSeeder`** — ชุดผู้ใช้/ระบบเริ่มต้น
- **`MockDataSeeder`** — สุ่มข้อมูลย้อนหลัง **24 เดือน** (เดือนละ 10–15 คำร้อง ครบ 4 flow) พร้อม “ค้าง 12 รายการล่าสุด” ไล่สถานะ/แจ้งเตือนจริง

เงื่อนไข: profile `seed` **และ** `app.seed.enabled=true` **และ** `SEED_CONFIRM=YES`

---

## 🔒 หมายเหตุด้านความปลอดภัย

- รหัสผ่านผู้ใช้แฮชด้วย **BCrypt**; โทเคนเป็น **JWT** ที่หมดอายุได้
- เฉพาะ **ADMIN** ที่เข้าถึงหน้าผู้ดูแลระบบ/จัดการผู้ใช้ (บังคับที่ method security)
- ควรตั้งค่า **`JWT_SECRET`** และ **รหัสฐานข้อมูล** ให้แข็งแรง และเปลี่ยนรหัสผู้ใช้เริ่มต้นทันทีหลัง deploy
- อย่า commit ไฟล์ `.env*` (มี secret) — `.gitignore` กันไว้แล้ว

---

## 🤝 การมีส่วนร่วม (Contributing)

1. Fork & สร้าง branch: `feature/your-feature`
2. Commit แบบมี message ชัดเจน
3. เปิด Pull Request อธิบายสิ่งที่แก้ + วิธีทดสอบ

## 📄 License

โปรเจกต์ภายใน/เพื่อการศึกษา — ยังไม่ได้ระบุ license อย่างเป็นทางการ (ระบุเพิ่มได้ตามนโยบายองค์กร)

---

<div align="center">

Made with ❤️ for **DBD Change Management (ISMS)**

</div>
