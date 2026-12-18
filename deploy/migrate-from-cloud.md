# ย้ายข้อมูลจาก Cloud (Cloud SQL + GCS) → VM

ย้าย **ฐานข้อมูล** และ **ไฟล์อัปโหลด/ลายเซ็น** จากระบบเดิมมาเข้า VM ที่รันด้วย `docker compose`

> ทำจากเครื่องที่มี **gcloud** (หรือทำบน VM ถ้าติดตั้ง gcloud)

---

## 1) สำรองฐานข้อมูลจาก Cloud SQL

เลือกวิธีใดวิธีหนึ่ง:

### วิธี A — `gcloud sql export` (ไม่ต้องเปิด network)
```bash
gcloud config set project deploynodegcp

# export ไป GCS (bucket เดียวกับที่ใช้เก็บ uploads หรือ bucket อื่นในโปรเจกต์)
gcloud sql export sql cr-postgres gs://deploynodegcp-cr-uploads/db-dump.sql \
  --database=change_request_db --offload --quiet

# ดาวน์โหลดลงเครื่อง
gcloud storage cp gs://deploynodegcp-cr-uploads/db-dump.sql .
```

### วิธี B — `pg_dump` ตรง (ต้องเปิด authorized network ชั่วคราว)
```bash
# 1) เปิด IP เครื่องนี้ชั่วคราว
MYIP=$(curl -s https://api.ipify.org)
gcloud sql instances patch cr-postgres --authorized-networks="$MYIP/32" --quiet

# 2) dump (ต้องมี Postgres client v16)
PGPASSWORD='<db-password>' pg_dump -h <CLOUD_SQL_PUBLIC_IP> -U cr_user -d change_request_db \
  --no-owner --no-privileges -f db-dump.sql

# 3) ปิด authorized network คืน
gcloud sql instances patch cr-postgres --clear-authorized-networks --quiet
```

คัดลอก `db-dump.sql` ไปยัง VM (เช่น `scp db-dump.sql user@<VM-IP>:~/change-request/deploy/`)

---

## 2) Restore เข้าฐานข้อมูลบน VM
บน VM (โฟลเดอร์ `deploy/` ที่รัน compose อยู่):
```bash
# ให้ DB container รันอยู่ (แต่แอปยังไม่ต้องก็ได้)
docker compose up -d db
docker compose exec -T db psql -U cr_user -d change_request_db < db-dump.sql

# ตรวจจำนวนตาราง/แถว
docker compose exec -T db psql -U cr_user -d change_request_db -c "select count(*) from change_requests;"
```
> ถ้า dump สร้างด้วย Cloud SQL อาจมี owner/สิทธิ์ต่าง — ใช้ `--no-owner --no-privileges` ตอน dump (ตามด้านบน) เพื่อเลี่ยงปัญหา

---

## 3) ย้ายไฟล์อัปโหลด/ลายเซ็น (uploads)
```bash
# ดาวน์โหลดจาก GCS ลงเครื่อง (ทำจากเครื่องที่มี gcloud)
gcloud storage cp -r gs://deploynodegcp-cr-uploads/ ./uploads_tmp/

# คัดลอกเข้า VM แล้วเอาเข้า volume ของ container "app" ที่ mount ไว้ที่ /app/uploads
scp -r uploads_tmp user@<VM-IP>:~/change-request/deploy/
# บน VM:
cd ~/change-request/deploy
docker compose cp ./uploads_tmp/. app:/app/uploads/
```
> โครงสร้างที่ต้องได้: `/app/uploads/attachments/...` และ `/app/uploads/signatures/...`
> เนื่องใน DB เก็บ path แบบ relative ใต้ upload-dir จึงต้องวางไฟล์ให้ตรงโครงสร้างเดิม

---

## 4) ตั้งค่า/ตรวจสอบหลังย้าย
- แก้ `.env` บน VM: `JWT_SECRET` ใหม่ (ได้), **`CORS_ALLOWED_ORIGIN_PATTERNS` = URL ของ VM**, รหัส DB ให้ตรงกับที่ restore
- สตาร์ทแอป: `docker compose up -d --build`
- ตรวจสอบ:
  - login ด้วยบัญชีเดิมได้
  - เปิดคำร้องที่มี **ไฟล์แนบ** และ **ลายเซ็น** → แสดงถูกต้อง
  - export PDF/Excel ได้
- หลังยืนยันแล้ว แนะนำเปลี่ยน `DB_DDL_AUTO=validate` ใน `.env`

---

## 5) Checklist ความครบถ้วน
- [ ] ย้ายตารางทั้งหมด (นับ rows ของ `change_requests`, `users`, `notifications`, `execution_results`)
- [ ] ไฟล์แนบ (`/app/uploads/attachments`) ครบ
- [ ] ลายเซ็น (`/app/uploads/signatures`) ครบ
- [ ] ตั้งค่าฟอนต์/โลโก้/ตัวเลือกรายงานใน `.env` (ถ้าใช้)
- [ ] เปลี่ยนรหัสผู้ใช้ default / ตั้ง notification ช่องทางที่ต้องใช้ในหน้าแอดมิน
- [ ] ตั้ง backup รายวัน (ดู `README.md` ข้อ 7)
