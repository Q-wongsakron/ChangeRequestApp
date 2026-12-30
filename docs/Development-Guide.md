# คู่มือนักพัฒนา (Development Guide)

เอกสารนี้สำหรับ **ผู้พัฒนา/ผู้รับงานต่อ** ของระบบ **DBD Change Request Management System** (ISMS Change Management)
อธิบายขั้นตอนการพัฒนา (development steps) ตั้งแต่เตรียมเครื่อง, รันในเครื่อง, build/test, โครงสร้างโค้ด, แนวปฏิบัติ, git flow จนถึงการ deploy

> เอกสารที่เกี่ยวข้อง: [`README.md`](../README.md) (ภาพรวมระบบ) · [`System-Specification.md`](System-Specification.md) (SRS/Spec ฉบับเต็ม) · [`API-Specification.md`](API-Specification.md) · [`User-Manual.md`](User-Manual.md) · [`Admin-Manual.md`](Admin-Manual.md) · [`Changelog.md`](Changelog.md) (บันทึกความคืบหน้า) · [`../deploy/README.md`](../deploy/README.md) (deploy บน VM)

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

เป้าหมาย: รันระบบบน Ubuntu VM เข้าถึงจาก **ในเครือข่ายเดียวกัน** ผ่าน `http://<VM-IP>/`
`deploy.sh` จะ **build image จากโค้ดที่อยู่ในเครื่อง VM เอง** (ไม่ได้ดึงจากที่ไหนอัตโนมัติ)
รายละเอียดเต็ม: [`../deploy/README.md`](../deploy/README.md)

**ขั้นที่ 0 — เตรียมเครื่อง VM (ทำครั้งเดียว) — ติดตั้ง Docker Engine + Compose plugin**
```bash
sudo apt-get update
sudo apt-get install -y ca-certificates curl
sudo install -m 0755 -d /etc/apt/keyrings
curl -fsSL https://download.docker.com/linux/ubuntu/gpg | sudo tee /etc/apt/keyrings/docker.asc >/dev/null
sudo chmod a+r /etc/apt/keyrings/docker.asc
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo $VERSION_CODENAME) stable" \
  | sudo tee /etc/apt/sources.list.d/docker.list >/dev/null
sudo apt-get update
sudo apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
sudo usermod -aG docker "$USER"   # แล้ว logout/login ใหม่
```
> ต้องมี **internet** ตอน build ครั้งแรก (ดึง Maven dependency + base image)

**ขั้นที่ 1 — นำโค้ดขึ้น VM** (เลือกวิธี)

ก) **โคลนจาก Git** (ถ้า VM เข้าถึง repo ได้)
```bash
git clone https://github.com/Q-wongsakron/ChangeRequestApp.git
cd ChangeRequestApp
```

ข) **แพ็กส่งจากเครื่อง dev (Windows)** — ไม่ต้องมี git บน VM
```powershell
# บนเครื่อง Windows (ตัด .env/.env.* ออกให้อัตโนมัติ)
powershell -ExecutionPolicy Bypass -File .\deploy\package-vm.ps1     # -> deploy\change-request-src.tgz
scp .\deploy\change-request-src.tgz <user>@<VM-IP>:~/
```
```bash
# บน VM
mkdir -p ~/change-request && tar -xzf ~/change-request-src.tgz -C ~/change-request
```

ค) **ถ้า VM build เองไม่ได้ (ไม่มีเน็ต)** — build ที่เครื่องอื่นแล้วย้าย image
```bash
docker build -t change-request:vm . && docker save change-request:vm | gzip > cr-vm.tgz
scp cr-vm.tgz <user>@<VM-IP>:~/          # บน VM:
gunzip -c cr-vm.tgz | docker load
docker compose up -d --no-build          # ใช้ image ที่โหลดมา ไม่ต้อง build
```

> 🔐 **ห้ามคัดลอก `.env` / `.env.gcloud`** (มีความลับ) — สร้าง `.env` ใหม่บน VM จาก `deploy/.env.example`

**ขั้นที่ 2 — ตั้งค่า `.env`**
```bash
cd ~/change-request/deploy
cp .env.example .env
nano .env     # ตั้ง DB_PASSWORD, JWT_SECRET, CORS_ALLOWED_ORIGIN_PATTERNS
```
- `JWT_SECRET` สุ่มยาว ๆ: `openssl rand -hex 48`
- `CORS_ALLOWED_ORIGIN_PATTERNS` ใส่ URL ที่ผู้ใช้เปิด เช่น `http://<VM-IP>` (หลายค่าคั่นด้วย `,`)

**ขั้นที่ 3 — รัน**
```bash
bash deploy.sh   # ครั้งแรก: build image + สร้าง DB + สตาร์ท app (ใช้เวลาหลายนาที) แล้วพิมพ์ URL ให้
```

**ขั้นที่ 4 — เข้าใช้งาน + bootstrap ผู้ดูแลคนแรก** (เลือกทางใดทางหนึ่ง)
```bash
# ก) ยิง API ตรง
curl -X POST http://<VM-IP>/auth/register -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"ChangeMe@2026","fullName":"ผู้ดูแลระบบ","email":"admin@company.local","roles":["ADMIN"]}'

# ข) จากเครื่อง Windows ในเครือข่ายเดียวกัน
.\seed-users.ps1 -BaseUrl http://<VM-IP> -ConfirmProd
```
→ เปิด **http://&lt;VM-IP&gt;/login** · ⚠️ **เปลี่ยนรหัสผู้ใช้ default ทันทีหลัง seed** (อย่าใช้ `admin1234` / `Password123!`)

**ขั้นที่ 5 — ไฟร์วอลล์ (จำกัดเฉพาะในเครือข่าย)**
```bash
sudo ufw allow from 192.168.0.0/16 to any port 80 proto tcp   # ปรับ subnet ให้ตรง
sudo ufw allow OpenSSH
sudo ufw enable
```
> อย่าเปิดพอร์ต **5432** ออก (DB ไม่ได้ publish ออก host อยู่แล้ว)

**คำสั่งที่ใช้บ่อย**
```bash
cd ~/change-request/deploy
docker compose ps
docker compose logs -f app
docker compose restart app
docker compose down            # หยุด (ข้อมูลยังอยู่)
docker compose down -v         # ล้างทั้งหมด (DB + uploads) — ระวัง!
```
> ดูวิธี **แก้โค้ดแล้วดีพลอยใหม่** ที่หัวข้อ [8.3](#83-แก้โค้ดแล้วดีพลอยใหม่-edit--redeploy)

**สำรองข้อมูล (แนะนำตั้ง cron รายวัน)**
```bash
docker compose exec -T db pg_dump -U cr_user change_request_db > backup_$(date +%F).sql
docker run --rm -v change-request_uploads:/data -v "$PWD":/out alpine \
  tar czf /out/uploads_$(date +%F).tgz -C /data .
```
> เก็บไฟล์สำรองไว้ **นอกเครื่อง** ด้วย (rsync ไปเครื่องอื่น)

**(ทางเลือก) Nginx ด้านหน้า + HTTPS** — ดู [`../deploy/nginx-internal.conf`](../deploy/nginx-internal.conf)
ถ้าใช้ Nginx ให้เปลี่ยน `ports` ของ `app` ใน compose เป็น `"8080:8080"`

### 8.2 Google Cloud (Cloud Run + Cloud SQL)
สคริปต์เดียวจบ: [`../deploy-gcloud.ps1`](../deploy-gcloud.ps1) (อ่าน config จาก `.env.gcloud`, secret จาก `.env`)
```powershell
powershell -ExecutionPolicy Bypass -File .\deploy-gcloud.ps1
#   -SkipBuild   ไม่ build/push image ใหม่
#   -SkipDeploy  สร้าง infra อย่างเดียว
```
Seeder หลัง deploy: `.\seed-users.ps1 -BaseUrl <URL> -ConfirmProd`

> ⚠️ ถ้า `CLOUD_RUN_ALLOW_UNAUTH=true` บริการจะเปิดแบบไม่ล็อกอิน (สาธารณะ) — **ห้าม seed บัญชี default บน URL นั้น**

### 8.3 แก้โค้ดแล้วดีพลอยใหม่ (Edit → Redeploy)

หลักการ: **แก้ที่เครื่อง dev → รัน test → commit/push → ดึงโค้ดใหม่ที่ปลายทาง → rebuild**
ข้อมูลในฐานข้อมูล **ไม่หาย** เมื่อ redeploy (เก็บใน named volume `pgdata` / Cloud SQL)

**ขั้นเตรียม (เครื่อง dev — ทำทุกครั้งก่อน redeploy)**
```powershell
.\mvnw.cmd test                 # ให้ผ่านก่อน commit
git add -A
git commit -m "feat(scope): สรุปสั้น ๆ"
git push origin main
```
> ⚠️ แก้แค่ template/static ก็ยังต้อง **rebuild image** — โค้ดถูกฝังใน image (ไม่ได้ mount)

#### A) redeploy บน VM (Docker Compose)
บน VM เป็น git clone ของ repo อยู่แล้ว (branch `main`) — ดึงโค้ดใหม่แล้ว rebuild
```bash
# 1) บน VM — ดึงโค้ดล่าสุด
cd ~/change-request
git pull

# 2) rebuild + สลับ container (build context = repo root ตาม deploy/docker-compose.yml)
cd deploy
docker compose up -d --build app

# 3) ตรวจสถานะ
docker compose ps                 # app/db ต้อง Up (healthy)
docker compose logs -f app        # ดู log จนแอปสตาร์ทเสร็จ (Ctrl+C เพื่อออก)
```
- ถ้า VM **ไม่ใช่ git clone** (ส่งโค้ดด้วย tgz): แพ็กใหม่จากเครื่อง dev แล้วอัปทับ
  ```powershell
  powershell -ExecutionPolicy Bypass -File .\deploy\package-vm.ps1   # -> deploy\change-request-src.tgz
  scp .\deploy\change-request-src.tgz <user>@<VM-IP>:~/
  ```
  ```bash
  # บน VM
  tar -xzf ~/change-request-src.tgz -C ~/change-request
  cd ~/change-request/deploy && docker compose up -d --build app
  ```
- ⏱️ ใช้เวลาหลายนาที (Maven build) — แอปหยุดชั่วครู่ตอน recreate container
- ✅ ตรวจปลายทาง: เปิด `http://<VM-IP>/login`
- 🔒 ข้อมูล DB ไม่หาย (volume `pgdata`) — แต่ `docker compose down -v` จะลบทั้ง DB + uploads

#### B) redeploy บน Cloud (Cloud Run — zero-downtime)
```powershell
# เครื่อง dev — build/push image ใหม่ + deploy revision ใหม่ (สคริปต์เดิม)
powershell -ExecutionPolicy Bypass -File .\deploy-gcloud.ps1
```
- ได้ **revision ใหม่** และสลับ traffic ให้อัตโนมัติ (zero-downtime)
- เก็บ revision เก่าไว้ → ย้อนกลับได้:
  ```powershell
  gcloud run revisions list --service change-request --region asia-southeast1
  gcloud run services update-traffic change-request --region asia-southeast1 --to-revisions <REVISION>=100
  ```

#### แก้แค่ config/env (ไม่ต้อง build ใหม่)
- **VM**: แก้ `deploy/.env` แล้ว `docker compose up -d app` (recreate เพื่อรับค่าใหม่)
- **Cloud Run**: `gcloud run services update change-request --region asia-southeast1 --update-env-vars KEY=VALUE`

> 💡 image tag ปัจจุบันเป็น `:1.0` ค่าคงที่ (ทับทุกครั้ง) — ถ้าต้องการเก็บหลายเวอร์ชัน ให้เปลี่ยน `IMAGE_TAG` ใน `.env.gcloud` เป็นเลขใหม่ก่อนรันสคริปต์

---

## 9. Checklist ก่อนส่งงาน (Definition of Done)

- [ ] รัน `.\mvnw.cmd test` ผ่าน
- [ ] ไม่มี `.env*` / ความลับถูก commit
- [ ] อัปเดต [`Changelog.md`](Changelog.md) ถ้ามีการเปลี่ยนแปลงสำคัญ
- [ ] อัปเดต [`System-Specification.md`](System-Specification.md) / [`API-Specification.md`](API-Specification.md) ถ้าแก้ behavior หรือ API
- [ ] Commit message ตาม convention + push แล้ว
- [ ] ตรวจว่าเวอร์ชันบน **GitHub / VM / Cloud** ตรงกัน (ถ้า deploy)
