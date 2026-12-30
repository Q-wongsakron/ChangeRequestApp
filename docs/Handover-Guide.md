# ใบส่งมอบงาน (Handover Document)

ระบบ **DBD Change Request Management System (ISMS Change Management)**
เอกสารนี้สรุปสิ่งที่ส่งมอบ ผู้รับผิดชอบ ขั้นตอนตรวจรับ และข้อมูลการนำขึ้นระบบ

> เอกสารที่เกี่ยวข้อง: [`Development-Guide.md`](Development-Guide.md) · [`System-Specification.md`](System-Specification.md) · [`API-Specification.md`](API-Specification.md) · [`User-Manual.md`](User-Manual.md) · [`Admin-Manual.md`](Admin-Manual.md) · [`Changelog.md`](Changelog.md) · [`../deploy/README.md`](../deploy/README.md)

---

## 1. ข้อมูลโปรเจกต์

| รายการ | ค่า |
|---|---|
| ชื่อระบบ | DBD Change Request Management System |
| Repository | `https://github.com/Q-wongsakron/ChangeRequestApp` (branch `main`) |
| เทคโนโลยี | Spring Boot 4.1.2 · Java 25 · PostgreSQL 16 · Thymeleaf + Vanilla JS + Tailwind (CDN) |
| รันบน | **Ubuntu VM** (Docker Compose, เครือข่ายภายใน) และ **Google Cloud Run + Cloud SQL** |
| แอปเวอร์ชัน | `main` @ `a9fe3c6` (Cloud Run rev `change-request-00021-j4t`; VM: `~/change-request`) |
| วันที่จัดทำ | (ระบุวันที่ส่งมอบจริง) |

---

## 2. รายการสิ่งที่ส่งมอบ (Deliverables)

### 2.1 เอกสาร

| หมวด | เอกสาร | สำหรับ |
|---|---|---|
| ผู้ใช้ | `User-Manual.pdf` | ผู้ใช้ทั่วไป |
| ผู้ดูแลระบบ | `Admin-Manual.pdf` | Admin |
| สเปก/ตรวจรับ | `System-Specification.pdf` (SRS + สถาปัตยกรรม + Workflow + Role matrix) | ผู้ว่าจ้าง/ตรวจรับ |
| สเปกเทคนิค | `API-Specification.pdf` (สเปก REST API ทุกเส้น) | ทีมเทคนิค |
| คู่มือเทคนิค | `Development-Guide.pdf` (setup/build/test/git flow + deploy VM/Cloud + redeploy) | ทีมพัฒนา/DevOps |
| บันทึกการพัฒนา | `Changelog.pdf` (ประวัติการพัฒนาเรียงเฟส) | ผู้ตรวจรับ/ทีมพัฒนา |
| ส่งมอบ | `Handover-Guide.pdf` (เอกสารนี้) | ทุกฝ่าย |
| Deploy | `VM-Deployment-Guide.pdf` (คู่มือขึ้น VM) | IT/DevOps |
| แบบฟอร์ม | `ISMS-2PR-003…pdf`, `ISMS-3FM-011…pdf`, `ISMS-3FM-012…pdf` | อ้างอิงมาตรฐาน ISMS |

### 2.2 ซอฟต์แวร์ / ซอร์สโค้ด
- ซอร์สโค้ดทั้งหมด (Java/Thymeleaf/JS) + `Dockerfile` + `docker-compose.yml`
- สคริปต์ deploy: `deploy-gcloud.ps1` (Cloud), `deploy/deploy.sh` (VM), `deploy/package-vm.ps1`
- สคริปต์ seed ผู้ใช้/ข้อมูลตัวอย่าง: `seed-users.ps1`
- ไฟล์ตั้งค่าตัวอย่าง: `deploy/.env.example`, `.env.example` (**ไม่มีค่าลับ**)

### 2.3 ระบบที่ติดตั้งแล้ว (ถ้าส่งมอบพร้อมระบบ)
- VM (Ubuntu): `~/change-request/deploy` — `docker compose ps` ต้องเป็น Up (healthy) ทั้ง `app` และ `db`
- Cloud Run: service `change-request` (region `asia-southeast1`), Cloud SQL `cr-postgres`

---

## 3. ข้อมูลการเข้าใช้งาน (ไม่ใส่รหัสผ่านในเอกสาร — แยกส่งช่องทางปลอดภัย)

| รายการ | หมายเหตุ |
|---|---|
| URL ระบบ (VM) | `http://<VM-IP>/login` |
| URL ระบบ (Cloud) | `https://change-request-eiydilvvvq-as.a.run.app` |
| บัญชีผู้ดูแลระบบ | `admin` (รหัสผ่าน **แยกส่ง** ผ่าน password manager) |
| VM | IP / SSH user / รหัสผ่าน — **แยกส่ง** |
| GCP | project `deploynodegcp` (บัญชีผู้มีสิทธิ์) |

> 🔐 **ห้ามส่งไฟล์ `.env` / `.env.gcloud` ในชุดเอกสาร** (มี `DB_PASSWORD`, `JWT_SECRET`) — ส่งแยกหรือกรอกบนเครื่องปลายทางจาก `.env.example`

---

## 4. ค่าที่ต้องตั้งบนเครื่องปลายทาง (จาก `.env.example`)

| ตัวแปร | คำอธิบาย |
|---|---|
| `DB_NAME` / `DB_USER` / `DB_PASSWORD` | ฐานข้อมูล PostgreSQL |
| `JWT_SECRET` | คีย์ลงนาม JWT (สุ่มยาว: `openssl rand -hex 48`) |
| `SV_PORT` | พอร์ตแอป (ค่าเริ่มต้น 8080) |
| `CORS_ALLOWED_ORIGIN_PATTERNS` | origin ที่อนุญาต เช่น `http://<VM-IP>` |
| `MONITORING_BUSINESS_DAYS` / `MONITORING_AUTO_CLOSE` | เกณฑ์เฝ้าระวัง/ปิดอัตโนมัติ |
| `LINE_ENABLED` + `LINE_CHANNEL_ACCESS_TOKEN` | (ทางเลือก) แจ้งเตือน LINE |

---

## 5. ขั้นตอนตรวจรับ (Acceptance Checklist)

- [ ] `docker compose ps` → `app` และ `db` สถานะ **Up (healthy)**
- [ ] เข้า `http://<VM-IP>/login` ได้ และล็อกอิน `admin` สำเร็จ
- [ ] สร้างคำร้องทดสอบ 1 ใบ ครบ flow (Standard/Minor) แล้วส่ง → เห็นสถานะเปลี่ยนถูกต้อง
- [ ] เปิดหน้า `/help` และ `/help/admin` → ดาวน์โหลด PDF ได้ (USER/ADMIN/SPEC/API-SPEC)
- [ ] ส่งออก PDF ฟอร์ม ISMS-3FM-011 และ ISMS-3FM-012 ได้ (ฟอนต์ไทยถูกต้อง)
- [ ] หน้า “รายงานย้อนหลัง/ออดิท” แสดงกราฟและส่งออกได้
- [ ] แจ้งเตือน in-app ทำงาน (และ external ถ้าตั้งค่า)
- [ ] ตรวจ backup: `pg_dump` และ uploads volume (ดู [`../deploy/README.md`](../deploy/README.md))
- [ ] **ล้าง/เปลี่ยนข้อมูลตัวอย่าง** ก่อนใช้งานจริง (เช่นเหลือ `admin` แล้วเปลี่ยนรหัส)

---

## 6. การดูแลระบบต่อ (Ops)

- **อัปเดตเวอร์ชันใหม่**: ดู [`Development-Guide.md`](Development-Guide.md) หัวข้อ 8.3 (VM: `git pull` → `docker compose up -d --build app`; Cloud: รัน `deploy-gcloud.ps1`)
- **สำรองข้อมูล**: `pg_dump` รายวัน + สำรอง uploads volume (แนะนำตั้ง cron)
- **กู้คืน**: `docker compose exec -T db psql -U cr_user -d change_request_db < backup.sql`
- **ข้อควรระวัง**: อย่าเปิดพอร์ต 5432; Cloud Run `CLOUD_RUN_ALLOW_UNAUTH=true` = สาธารณะ (ห้าม seed บัญชี default)

---

## 7. งานค้าง/ข้อเสนอแนะ (Backlog)

- เปลี่ยน `DB_DDL_AUTO` เป็น `validate` หลังสคีมาครบ
- พิจารณาปิด `CLOUD_RUN_ALLOW_UNAUTH` และลดสิทธิ์ service account (least privilege)
- พิจารณาตั้ง HTTPS จริง (reverse proxy + TLS) หากเปิดใช้นอกเครือข่าย

---

## 8. ผู้ส่งมอบ / ผู้รับมอบ

| บทบาท | ชื่อ-นามสกุล | ลายเซ็น | วันที่ |
|---|---|---|---|
| ผู้ส่งมอบ (Developer) | | | |
| ผู้รับมอบ (IT/DevOps) | | | |
| ผู้รับมอบ (User Representative) | | | |
