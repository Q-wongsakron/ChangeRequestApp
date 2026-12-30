# คู่มือย้ายเครื่อง & อัปเดตระบบ (Migration & Update Guide)

เอกสารนี้สำหรับ **ทีม IT/DevOps** ของระบบ **DBD Change Request Management System** (ISMS)
อธิบายวิธี **ย้ายเครื่อง (dev/server)**, **โอนข้อมูล**, **อัปเดตโค้ดบนเครื่องที่ deploy แล้ว**, การทำงานหลัง corporate proxy, WAF/โดเมน/CORS และวิธีทำให้ **ข้อมูลไม่หาย**

> เอกสารที่เกี่ยวข้อง: [`README.md`](README.md) (คู่มือ deploy บน VM ฉบับเต็ม) · [`../docs/Development-Guide.md`](../docs/Development-Guide.md) · [`../docs/Handover-Guide.md`](../docs/Handover-Guide.md)

---

## 1. ภาพรวม & ที่เก็บข้อมูล

| ส่วน | รายละเอียด |
|---|---|
| โค้ด | Git repo = **แหล่งความจริง** (clone ได้ทุกเครื่อง) |
| Container | `app` (Spring Boot → :8080), `db` (PostgreSQL 16) |
| พอร์ต | host `80` → app `8080` (`ports: "80:8080"`) |
| **ข้อมูล DB** | named volume **`change-request_pgdata`** |
| **ไฟล์แนบ/ลายเซ็น** | named volume **`change-request_uploads`** (mount เป็น `/app/uploads`) |
| ความลับ | `.env` (root) และ `deploy/.env` — **ห้าม commit** |

> ข้อมูลไม่ได้อยู่ใน container → ลบ/รีสตาร์ท container ได้โดยข้อมูลยังอยู่ (ดูข้อ 9)

---

## 2. สิ่งที่ต้องมีต่อเครื่อง (Prerequisites)

**เครื่อง DEV**
- JDK 25 · Git · Docker Desktop · (ทางเลือก) gcloud CLI

**เครื่อง SERVER (Ubuntu)**
- Docker Engine + Compose plugin · Git · (ทางเลือก) `ufw`
```bash
sudo apt-get update && sudo apt-get install -y docker.io docker-compose-v2 git
sudo usermod -aG docker "$USER"   # แล้ว logout/login ใหม่
```

---

## 3. ย้ายเครื่อง DEV (ทำครั้งเดียว)

```powershell
git clone https://github.com/Q-wongsakron/ChangeRequestApp.git
cd ChangeRequestApp
Copy-Item .env.example .env      # ตั้ง DB_PASSWORD, JWT_SECRET, SV_PORT (เช่น 8090), CORS
docker compose up -d             # Postgres (local)
.\mvnw.cmd spring-boot:run       # หรือรันใน IDE (ตั้ง JAVA_HOME = JDK 25)
```
- (ทางเลือก) seed ผู้ใช้ทดสอบ: `.\seed-users.ps1 -BaseUrl http://localhost:8090`
- **ไม่ต้องคัดลอกข้อมูลจาก server** — ยกเว้นอยากได้ข้อมูลจริงมาทดสอบ (ใช้ข้อ 6)
- ไฟล์ที่ไม่ต้อง commit/ไม่ควรคัดลอก: `.env`, `.env.gcloud`

---

## 4. ย้ายเครื่อง SERVER (deploy ใหม่ทั้งชุด)

```bash
# 1) โค้ด
git clone https://github.com/Q-wongsakron/ChangeRequestApp.git ~/change-request
cd ~/change-request/deploy

# 2) config (.env) — คัดลอกจาก .env.example แล้วตั้งค่า
cp .env.example .env && nano .env
```

**ค่าที่ต้องตั้งใน `deploy/.env`**

| ตัวแปร | คำอธิบาย |
|---|---|
| `DB_PASSWORD` | รหัสผ่าน DB (ถ้าย้ายข้อมูลเดิม **ต้องคงค่าเดิม**) |
| `JWT_SECRET` | คีย์ JWT (ถ้าย้ายข้อมูลเดิม **ต้องคงค่าเดิม** ไม่งั้น token เก่าใช้ไม่ได้) |
| `CORS_ALLOWED_ORIGIN_PATTERNS` | โดเมน/IP ที่ผู้ใช้เปิดจริง คั่นด้วย `,` เช่น `https://change.dbd.go.th,http://10.98.57.123` |
| `TZ` | `Asia/Bangkok` |
| `DB_DDL_AUTO` | `update` (สร้างตารางให้เอง) |

```bash
# 3) รัน (build ครั้งแรกใช้เวลาหลายนาที)
docker compose up -d --build
```

**4) เครือข่าย/ภายนอก**
- เปิด `ufw` พอร์ต 80 (หรือให้ WAF เป็นตัวเรียก)
- **WAF/โดเมนชี้มาที่ IP ของเครื่องนี้** และเพิ่มโดเมน/IP นั้นลง `CORS_ALLOWED_ORIGIN_PATTERNS` (ไม่งั้นบันทึกข้อมูลไม่ได้ — ดูข้อ 8)

**5) ตรวจรับ** — `/login` 200 · ล็อกอิน `admin` · สร้างคำร้อง · export PDF

---

## 5. อัปเดตโค้ดบนเครื่อง SERVER ที่ deploy แล้ว (งานประจำ)

เมื่อโค้ดถูก push ขึ้น repo แล้ว:
```bash
cd ~/change-request
git pull
cd deploy
docker compose up -d --build      # build image ใหม่ + recreate app
```
- **ข้อมูลไม่หาย** (อยู่ใน volume) — แต่ **ห้ามใช้ `-v`**
- `.env` บน server **คงเดิม** ไม่ต้องแก้ (ยกเว้นโดเมน/IP เปลี่ยน)
- ตรวจหลังอัปเดต: `/login` 200 · สร้างคำร้อง · export PDF

**ถ้าเครื่อง server build ผ่าน proxy/เน็ตไม่ได้** → build ที่เครื่องอื่นแล้วย้าย image:
```bash
# เครื่องที่มี image อยู่แล้ว (dev หรือ server อีกเครื่อง)
docker save change-request:vm | gzip > cr_app_image.tgz
# ย้ายไฟล์ไป server แล้ว
gunzip -c cr_app_image.tgz | docker load
docker compose up -d              # ไม่ต้อง --build
```

> ถ้าโค้ดใหม่มี **การเปลี่ยน schema** (เพิ่มคอลัมน์): `DB_DDL_AUTO=update` จะเพิ่มให้อัตโนมัติตอนสตาร์ท
> หาก server ตั้ง `validate` ต้อง `ALTER TABLE` ให้ตรงก่อน ไม่งั้นแอปจะสตาร์ทไม่ขึ้น

---

## 6. การย้ายข้อมูล (DB + ไฟล์แนบ)

**เครื่องเดิม — dump + pack**
```bash
cd ~/change-request/deploy
docker compose exec -T db pg_dump -U cr_user change_request_db > ~/cr_db.sql
docker run --rm -v change-request_uploads:/data -v "$HOME":/out postgres:16 tar czf /out/cr_uploads.tgz -C /data .
```

**โอนไฟล์** — `scp` / SFTP; ถ้า 2 เครื่องคุยกันไม่ได้ ให้ผ่านเครื่องกลาง

**เครื่องใหม่ — restore (ทำตอน DB ว่าง/ก่อนแอปทำงาน)**
```bash
cd ~/change-request/deploy
docker compose up -d db                                   # สร้าง DB เปล่า
docker compose exec -T db psql -U cr_user change_request_db < ~/cr_db.sql
docker run --rm -v change-request_uploads:/data -v "$HOME":/in postgres:16 tar xzf /in/cr_uploads.tgz -C /data
docker compose up -d app
```
- **ต้องคง `DB_PASSWORD` และ `JWT_SECRET` ใน `.env` ให้ตรงเดิม** ระหว่างย้าย

**ตรวจว่าข้อมูลตรงกัน**
```bash
docker compose exec -T db psql -U cr_user change_request_db -c \
 "select (select count(*) from users) users, (select count(*) from change_requests) crs;"
```

---

## 7. การทำงานหลัง Corporate Proxy

ถ้าเครื่องอยู่ในเครือข่ายที่ **ออกเน็ตตรงไม่ได้** (ต้องผ่าน HTTP proxy เช่น `http://10.98.1.100:3128`) ต้องตั้งค่า 3 จุด:

**ก) Git**
```bash
git config --global http.proxy  http://10.98.1.100:3128
git config --global https.proxy http://10.98.1.100:3128
```

**ข) Docker daemon** (สำหรับ `docker pull` base image)
```bash
sudo mkdir -p /etc/systemd/system/docker.service.d
printf '[Service]\nEnvironment="HTTP_PROXY=http://10.98.1.100:3128"\nEnvironment="HTTPS_PROXY=http://10.98.1.100:3128"\nEnvironment="NO_PROXY=localhost,127.0.0.1,::1,10.0.0.0/8"\n' \
 | sudo tee /etc/systemd/system/docker.service.d/http-proxy.conf
sudo systemctl daemon-reload && sudo systemctl restart docker
```

**ค) Docker BUILD (สำคัญ)** — ขั้นตอน `RUN` รัน Java/Maven ซึ่ง **ไม่รับตัวแปร `HTTP_PROXY`**
- `Dockerfile` ของโปรเจกต์ **รองรับแล้ว**: แปลง `HTTPS_PROXY` → `JAVA_TOOL_OPTIONS` และสร้าง `~/.m2/settings.xml` ให้ Maven (ทำงานเฉพาะเมื่อมีการส่ง `HTTP(S)_PROXY` เป็น build args)
- ส่ง proxy ตอน build ผ่าน **override file** `deploy/docker-compose.override.yml` (เฉพาะเครื่องนั้น ไม่ commit):
```yaml
services:
  app:
    build:
      args:
        HTTP_PROXY:  "http://10.98.1.100:3128"
        HTTPS_PROXY: "http://10.98.1.100:3128"
        NO_PROXY:    "localhost,127.0.0.1,::1,10.0.0.0/8"
```
- แล้ว `docker compose up -d --build` จะ build ผ่าน proxy ได้

> อาการถ้าตั้งไม่ครบ: `mvnw` ดาวน์โหลดไม่ผ่าน หรือ Maven ฟ้อง `Network is unreachable` ขณะ resolve dependency

---

## 8. WAF / โดเมน / CORS

ระบบตรวจ **CORS แบบเข้ม**: เบราว์เซอร์จะส่ง header `Origin` ตอน POST/PUT → ถ้า origin **ไม่อยู่ใน allowlist** จะได้ `403 Invalid CORS request` → **อ่านได้แต่บันทึกไม่ได้** ("ข้อมูลไม่เข้า")

- ทุกครั้งที่เพิ่ม **hostname/โดเมน/IP ใหม่** ต้องเพิ่มลง `CORS_ALLOWED_ORIGIN_PATTERNS` (คั่นด้วย `,`) แล้ว `docker compose up -d app`
- **WAF ต้อง forward**: header `Authorization`, body ของ POST/PUT พร้อม `Content-Length` (ถ้าไม่ส่ง Content-Length บาง frontend จะตอบ `411 Length Required`)

**ตรวจสอบเร็ว ๆ**
```bash
curl -s -o /dev/null -w "%{http_code}\n" -X POST http://localhost/change-requests \
  -H "Authorization: Bearer <token>" -H "Content-Type: application/json" \
  -H "Origin: https://change.dbd.go.th" \
  -d '{"changeCategory":"APPLICATION","changeDetails":"t","changeReason":"t","urgency":"NON_URGENT"}'
# ต้องได้ 200 (ไม่ใช่ 403)
```

---

## 9. ทำให้ข้อมูล DB ไม่หาย

## 9.1 กฎพื้นฐาน
| คำสั่ง | ผลกับข้อมูล |
|---|---|
| `docker compose down` | ✅ ปลอดภัย (ไม่ลบ volume) |
| `docker compose restart` / รีสตาร์ท Docker / รีบูต VM | ✅ ปลอดภัย (`restart: unless-stopped`) |
| **`docker compose down -v`** | ❌ **ลบ volume = DB หายหมด** — ห้ามใช้ |
| `docker volume prune` / `docker system prune --volumes` | ❌ ลบ volume — ห้ามรัน |

## 9.2 สำรองเป็นรอบ (แนะนำทำ)
สร้าง `deploy/backup.sh`:
```bash
#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
DIR="${BACKUP_DIR:-$HOME/cr-backups}"; mkdir -p "$DIR"
TS=$(date +%F_%H%M)
docker compose exec -T db pg_dump -U cr_user change_request_db | gzip > "$DIR/db_${TS}.sql.gz"
docker run --rm -v change-request_uploads:/data -v "$DIR":/out postgres:16 tar czf "/out/uploads_${TS}.tgz" -C /data .
find "$DIR" -name '*.gz' -o -name '*.tgz' | xargs -r ls -t | tail -n +31 | xargs -r rm -f   # เก็บ 30 ชุดล่าสุด
```
cron รายวัน 02:00:
```
0 2 * * * $HOME/change-request/deploy/backup.sh >> $HOME/cr-backups/cron.log 2>&1
```

## 9.3 กู้คืน
```bash
gunzip -c cr-backups/db_YYYY-MM-DD_HHMM.sql.gz | docker compose exec -T db psql -U cr_user change_request_db
docker run --rm -v change-request_uploads:/data -v "$HOME/cr-backups":/in postgres:16 \
  sh -c "rm -rf /data/* && tar xzf /in/uploads_YYYY-MM-DD_HHMM.tgz -C /data"
```

## 9.4 แนวปฏิบัติ
- **เก็บสำรองนอกเครื่อง** (rsync/scp ไปอีกเครื่องหรือ share) — ถ้า VM/ดิสก์พัง สำรองในเครื่องเดียวกันก็หาย
- **ทดสอบกู้คืนเป็นระยะ** (สำคัญที่สุด)
- (ทางเลือก) เปลี่ยน named volume → **bind mount** (`./pgdata:/var/lib/postgresql/data`) ให้ข้อมูลอยู่ในโฟลเดอร์โปรเจกต์ (ย้าย/backup ง่าย) — ต้องหยุด container ก่อนย้ายข้อมูล
- (ขั้นสูง) PostgreSQL WAL archiving / `pgBackRest` สำหรับ point-in-time recovery

---

## 10. Troubleshooting (อาการ → สาเหตุ → แก้)

| อาการ | สาเหตุ | แก้ |
|---|---|---|
| เข้าโดเมนแล้ว **บันทึกข้อมูลไม่ได้** (`403 Invalid CORS request`) | โดเมน/IP ไม่อยู่ใน CORS allowlist | เพิ่มใน `CORS_ALLOWED_ORIGIN_PATTERNS` + `docker compose up -d app` |
| ปุ่มทดสอบ/action บางตัวได้ `411 Length Required` | POST ไม่มี body/Content-Length ผ่าน frontend/WAF | ตรวจ WAF ว่า forward body+length; แอปส่ง body แล้ว |
| `docker compose build` ล้ม `mvnw` ดาวน์โหลดไม่ผ่าน / `Network is unreachable` | อยู่หลัง proxy แต่ไม่ได้ตั้งให้ Java/Maven | ตั้ง proxy (ข้อ 7) + override file build args |
| แอปสตาร์ทไม่ขึ้นหลังอัปเดตโค้ดที่มีคอลัมน์ใหม่ | ตั้ง `DB_DDL_AUTO=validate` แต่ DB ยังไม่มีคอลัมน์ | เปลี่ยนเป็น `update` ชั่วคราว หรือ `ALTER TABLE` ก่อน |
| ส่งอีเมลไม่สำเร็จ `Couldn't connect ... 587` | เครือข่ายบล็อกพอร์ต SMTP | เปิดพอร์ต 587/465 หรือใช้ relay/ผู้ให้บริการอื่น (LINE/Discord วิ่ง 443 ใช้ได้) |
| `ssh` เข้าเครื่องไม่ได้ชั่วคราว | เครื่อง/เน็ตสะดุด | ลองใหม่; ตรวจ `ping`/พอร์ต 22 |

---

## 11. Checklist สั้น ๆ

**ย้ายเครื่อง DEV**: ติดตั้ง (JDK25/Git/Docker) → `git clone` → `.env` → `docker compose up -d` → `mvnw spring-boot:run`
**ย้ายเครื่อง SERVER**: ติดตั้ง Docker/Git → `git clone` → `deploy/.env` → (ย้ายข้อมูลจากข้อ 6) → `docker compose up -d --build` → ตั้ง firewall/WAF + CORS → ตรวจรับ
**อัปเดตโค้ด (server เดิม)**: `git pull` → `docker compose up -d --build` → ตรวจรับ
**ก่อน/หลังย้ายทุกครั้ง**: [ ] `.env` (ค่า `JWT_SECRET`/`DB_PASSWORD` คงเดิม) · [ ] `CORS` ตรงโดเมน/IP · [ ] สำรองข้อมูล (ข้อ 9) · [ ] ไม่ใช้ `-v`
