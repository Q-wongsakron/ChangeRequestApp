# คู่มือนักพัฒนา (Development Guide)

เอกสารนี้สำหรับ **ผู้พัฒนา/ผู้รับงานต่อ** ของระบบ **DBD Change Request Management System** (ISMS Change Management)
อธิบายขั้นตอนการพัฒนา (development steps) ตั้งแต่เตรียมเครื่อง, รันในเครื่อง, build/test, โครงสร้างโค้ด, แนวปฏิบัติ, git flow จนถึงการ deploy

> เอกสารที่เกี่ยวข้อง: [`README.md`](../README.md) (ภาพรวมระบบ) · [`SPEC.md`](SPEC.md) (SRS/Spec ฉบับเต็ม) · [`API-SPEC.md`](API-SPEC.md) · [`USER-MANUAL.md`](USER-MANUAL.md) · [`ADMIN-MANUAL.md`](ADMIN-MANUAL.md) · [`CHANGELOG.md`](CHANGELOG.md) (บันทึกความคืบหน้า) · [`../deploy/README.md`](../deploy/README.md) (deploy บน VM)

---

## 1. ภาพรวมโปรเจกต์

| รายการ | ค่า |
|---|---|
| Application | Spring Boot **4.1.2** (Maven: `ChangeRequest` · `0.0.1-SNAPSHOT`) |
| Language | **Java 25** |
| Base package | `com.wongsakronDBD.ChangeRequest` |
| Database | **PostgreSQL 16** |
| View | Thymeleaf (page shells) + Vanilla JS + TailwindCSS (CDN) + Google Fonts |
| Auth | JWT (jjwt 0.11.5) + BCrypt |
| Export | Apache PDFBox 3.0.8 · Apache POI 5.3.0 · ZXing (QR) |
| Tooling | Lombok, Spring Boot DevTools |
| Config | โหลดไฟล์ `.env` ที่ root ผ่าน `spring.config.import=optional:file:./.env[.properties]` |
| Tests | 30 ไฟล์ทดสอบใน `src/test/java` (`./mvnw test`) |

**แนวคิดสถาปัตยกรรม:** Controller → Service → Repository (layered) แยก service ตามโดเมน
(ChangeRequest, Major, Emergency, Standard, Rollback, Notification, Export, System, User)
สถานะของคำร้องขับด้วย **state machine ต่อประเภท** (Standard / Minor / Major / Emergency)

---

## 2. สิ่งที่ต้องมี (Prerequisites)

- **JDK 25** (`java -version` ต้องเป็น 25)
- **Docker Desktop** (สำหรับรัน PostgreSQL ผ่าน `docker-compose.yml` และสำหรับ build image)
- **Maven Wrapper** มากับโปรเจกต์แล้ว (`mvnw` / `mvnw.cmd`) — ไม่ต้องติดตั้ง Maven แยก
- *(ทางเลือก, สำหรับ deploy Cloud)* **gcloud CLI** + ล็อกอินบัญชีที่มีสิทธิ์ในโปรเจกต์ `deploynodegcp`

---

## 3. ขั้นตอนตั้งค่าและรันในเครื่อง (Local Development)

```powershell
# 1) Clone
git clone https://github.com/Q-wongsakron/ChangeRequestApp.git
cd ChangeRequestApp

# 2) เตรียม environment
Copy-Item .env.example .env      # แล้วแก้ DB_PASSWORD, JWT_SECRET

# 3) เปิด PostgreSQL 16 (ผ่าน docker compose)
docker compose up -d

# 4) รันแอป (Windows PowerShell)
.\mvnw.cmd spring-boot:run
#    macOS/Linux:  ./mvnw spring-boot:run

# 5) เปิดเบราว์เซอร์
#    http://localhost:8080  ->  ระบบพาไปหน้า /login
```

> ครั้งแรก Hibernate จะสร้างสคีมาอัตโนมัติ (`spring.jpa.hibernate.ddl-auto=update`)

### ใส่ข้อมูลตัวอย่าง (DEV/TEST)
Seeder ถูกปิดไว้เป็นค่าเริ่มต้น — ต้องมี **profile `seed`** + **`app.seed.enabled=true`** + **`SEED_CONFIRM=YES`**

```powershell
# ก) รันพร้อม seed
.\mvnw.cmd spring-boot:run -Dspring-boot.run.arguments="--spring.profiles.active=seed --app.seed.enabled=true"

# ข) หรือยิงใส่ API ที่รันอยู่แล้ว (สร้างผู้ใช้/ระบบ/คำร้องตัวอย่าง)
.\seed-users.ps1 -BaseUrl http://localhost:8080
```

- `DataSeeder` — ชุดผู้ใช้/ระบบเริ่มต้น
- `MockDataSeeder` — ข้อมูลย้อนหลัง 24 เดือน (เดือนละ 10–15 คำร้อง ครบ 4 flow)

---

## 4. Build & Test

```powershell
.\mvnw.cmd clean package       # build jar (ข้าม test: -DskipTests)
.\mvnw.cmd test                # รันชุดทดสอบทั้งหมด (src/test/java)
.\mvnw.cmd test -Dtest=Isms3fm011PdfRendererTest   # รันเคสเดียว
```

**แนวปฏิบัติ:** รัน `.\mvnw.cmd test` ให้ผ่าน **ก่อน commit/push ทุกครั้ง**
(มี test ของ export PDF (ISMS-3FM-011/012), workflow state machine, notification, controller, util)

---

## 5. โครงสร้างโค้ด (ที่ควรรู้)

```
src/main/java/com/wongsakronDBD/ChangeRequest/
├── controllers/            # REST controllers (auth, change-request, export, admin, page, ...)
├── services/               # interface ของ service
│   └── Impl/
│       ├── workflow/       # state machine: Major / Emergency (+ standard/minor ใน service หลัก)
│       ├── notification/   # rule table, recipient resolver, dispatch (Email/LINE/Telegram/Discord)
│       └── export/         # PDF (ISMS-3FM-011/012), Audit report, Excel, AttachmentPdfMerger
├── domain/entities/        # JPA entities + enums (สถานะ, บทบาท, ประเภท)
├── domain/dtos/            # Request/Response DTOs
├── repositories/           # Spring Data JPA repositories
├── security/               # JWT filter + token service
├── config/                 # SecurityConfig, seeders, initializers (FIX_ENUM_CONSTRAINTS ฯลฯ)
└── util/                   # BusinessDays ฯลฯ

src/main/resources/
├── templates/              # Thymeleaf pages (login, dashboard, change-request-detail, admin, audit, help, help-admin, ...)
├── static/                 # JS/CSS, design/*.html, manual/*.pdf (SPEC, API-SPEC, USER/ADMIN-MANUAL)
└── application.properties  # config หลัก (อ่านค่าจาก .env)
```

---

## 6. แนวทางการพัฒนา (Development Conventions)

- **Backend**: ทำงานเป็นเลเยอร์ — เพิ่ม endpoint ใหม่ให้เพิ่มใน `controllers` → `services` (+`Impl`) → `repositories`; ไม่เขียน business logic ในคอนโทรลเลอร์
- **Workflow/สถานะ**: การเปลี่ยนสถานะต้องผ่าน service ของโดเมน/state machine ไม่แก้สถานะตรง ๆ — เพื่อให้ history/notification ถูกต้อง
- **Frontend**: Thymeleaf เรนเดอร์ "โครงหน้า" แล้ว hydrate ข้อมูลผ่าน REST API ที่ต้องมี JWT — อย่าฝังข้อมูลลับในเทมเพลต
- **ความปลอดภัย**: endpoint ใหม่ต้องถูกคุมด้วย Spring Security (เพิ่มใน `SecurityConfig`) ตามบทบาทที่ถูกต้อง
- **PDF/ฟอนต์ไทย**: ฟอร์ม ISMS ใช้ฟอนต์ **THSarabunNew** (โฟลเดอร์ `fonts/`) — ระวังเรื่อง encoding ภาษาไทย
- **ความลับ**: `.env` / `.env.gcloud` ถูก `.gitignore` — **ห้าม commit**; ใช้ `.env.example` เป็นต้นแบบ
- **ไม่เพิ่ม comment/ไม่เพิ่ม dependency** โดยไม่จำเป็น; ถ้าจะเพิ่ม library ให้ตรวจว่ามีใช้อยู่แล้วใน `pom.xml` หรือไม่

---

## 7. Git Flow & Commit Convention

1. ดึงล่าสุด + สร้าง branch: `git checkout -b feature/your-feature`
2. เขียนโค้ด + รัน `.\mvnw.cmd test` ให้ผ่าน
3. Commit แบบมี prefix ชัดเจน:

   | Prefix | ใช้เมื่อ |
   |---|---|
   | `feat(scope):` | เพิ่มฟีเจอร์ |
   | `fix(scope):` | แก้บั๊ก |
   | `docs:` | เอกสาร |
   | `chore:` | งานทั่วไป/ปรับ build |
   | `style:` | รูปแบบ UI/CSS |

4. Push → เปิด Pull Request อธิบายสิ่งที่แก้ + วิธีทดสอบ
5. Merge เข้า `main` แล้ว deploy (ดูข้อถัดไป)

```powershell
git add -A
git commit -m "feat(scope): สรุปสั้น ๆ"
git push origin feature/your-feature
```

---

## 8. การ Deploy

### 8.1 บน Ubuntu VM (เครือข่ายภายใน — Docker Compose)
รายละเอียดเต็มใน [`../deploy/README.md`](../deploy/README.md) สรุป:
```bash
cd deploy
cp .env.example .env      # แก้ DB_PASSWORD, JWT_SECRET, CORS_ALLOWED_ORIGIN_PATTERNS
bash deploy.sh            # build image บนเครื่อง VM + สตาร์ท app + db
# เข้าใช้: http://<VM-IP>/login
```
- แพ็กโค้ดส่งขึ้น VM: `deploy/package-vm.ps1` (ตัด `.env*` ออกให้อัตโนมัติ)
- อัปเดตโค้ดใหม่: `docker compose up -d --build`
- เฉพาะภายในเครือข่าย (จำกัดด้วย `ufw`) — อย่าเปิดพอร์ต `5432`

### 8.2 Google Cloud (Cloud Run + Cloud SQL)
สคริปต์เดียวจบ: [`../deploy-gcloud.ps1`](../deploy-gcloud.ps1) (อ่าน config จาก `.env.gcloud`, secret จาก `.env`)
```powershell
powershell -ExecutionPolicy Bypass -File .\deploy-gcloud.ps1
#   -SkipBuild   ไม่ build/push image ใหม่
#   -SkipDeploy  สร้าง infra อย่างเดียว
```
Seeder หลัง deploy: `.\seed-users.ps1 -BaseUrl <URL> -ConfirmProd`

> ⚠️ ถ้า `CLOUD_RUN_ALLOW_UNAUTH=true` บริการจะเปิดแบบไม่ล็อกอิน (สาธารณะ) — **ห้าม seed บัญชี default บน URL นั้น**

---

## 9. Checklist ก่อนส่งงาน (Definition of Done)

- [ ] รัน `.\mvnw.cmd test` ผ่าน
- [ ] ไม่มี `.env*` / ความลับถูก commit
- [ ] อัปเดต [`CHANGELOG.md`](CHANGELOG.md) ถ้ามีการเปลี่ยนแปลงสำคัญ
- [ ] อัปเดต [`SPEC.md`](SPEC.md) / [`API-SPEC.md`](API-SPEC.md) ถ้าแก้ behavior หรือ API
- [ ] Commit message ตาม convention + push แล้ว
- [ ] ตรวจว่าเวอร์ชันบน **GitHub / VM / Cloud** ตรงกัน (ถ้า deploy)
