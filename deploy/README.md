# Deploy ChangeRequest บน VM (Ubuntu · ใช้ภายในเครือข่าย)

คู่มือนี้ทำให้ระบบรันได้บน Ubuntu VM โดยใช้ **Docker Compose** — เข้าถึงจาก **ในเครือข่ายเดียวกัน** ผ่าน `http://<VM-IP>/`

> ⚠️ **สำคัญ:** `deploy.sh` จะ **build image จากโค้ดที่อยู่ในเครื่อง VM นี้เอง** (ไม่ได้ดึงจากที่ไหนอัตโนมัติ) — คุณต้อง **เอาโค้ดทั้งโปรเจกต์ (รวมโฟลเดอร์ `deploy/`) ขึ้น VM ก่อน** แล้วจึงรัน

## 0) นำโค้ดขึ้นเครื่อง VM (เลือกวิธี)
**ก) โคลนจาก Git** (ถ้า VM เข้าถึง repo ได้)
```bash
git clone https://github.com/Q-wongsakron/ChangeRequestApp.git
cd ChangeRequestApp
```

**ข) คัดลอกจากเครื่องคุณ** (ไม่ต้องมี git บน VM) — จากเครื่อง dev (Windows/WSL/Linux)
```bash
rsync -av --exclude '.git' --exclude 'target' --exclude 'node_modules' \
      --exclude 'uploads' --exclude '.env' --exclude '.env.gcloud' \
      ./ user@<VM-IP>:~/change-request/
# หรือ: zip -r cr.zip . -x '.git/*' 'target/*' '*.env*' ; scp cr.zip user@<VM-IP>:~/
```
> **ห้ามคัดลอก `.env` / `.env.gcloud`** (มีความลับ) — ให้สร้าง `.env` ใหม่บน VM จาก `deploy/.env.example`

**ค) ถ้า VM สร้าง image เองไม่ได้** (ไม่มีเน็ต) — build ที่เครื่องอื่นแล้วย้าย image
```bash
# เครื่องที่ build ได้
docker build -t change-request:vm .
docker save change-request:vm | gzip > cr-vm.tgz
scp cr-vm.tgz user@<VM-IP>:~/
# บน VM
gunzip -c cr-vm.tgz | docker load
docker compose up -d --no-build     # ใช้ image ที่โหลดมา ไม่ต้อง build
```

จากนั้นทำงานทั้งหมดใน `~/change-request/deploy/`

## 1) ติดตั้ง Docker (Ubuntu)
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
> ต้องมี **internet** ตอน build ครั้งแรก (ดึง dependency ของ Maven + base image)

## 2) เตรียมไฟล์
```bash
cd deploy
cp .env.example .env
nano .env      # แก้ DB_PASSWORD, JWT_SECRET, CORS_ALLOWED_ORIGIN_PATTERNS
```
- `JWT_SECRET` สุ่มยาว ๆ: `openssl rand -hex 48`
- `CORS_ALLOWED_ORIGIN_PATTERNS` ใส่ URL ที่ผู้ใช้เปิด เช่น `http://192.168.1.50` (คั่นหลายค่าด้วย `,`)

## 3) รัน
```bash
bash deploy.sh
```
ครั้งแรกจะ build image + สร้าง DB + สตาร์ทแอป (ใช้เวลาหลายนาที) แล้วพิมพ์ URL ให้

## 4) เข้าใช้งาน
- เปิดในเบราว์เซอร์ (เครื่องในเครือข่ายเดียวกัน): **http://&lt;VM-IP&gt;/login**

**สร้างผู้ดูแลระบบคนแรก** (bootstrap) — เลือกทางใดทางหนึ่ง:
```bash
# ก. ยิง API ตรง
curl -X POST http://<VM-IP>/auth/register -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"ChangeMe@2026","fullName":"ผู้ดูแลระบบ","email":"admin@company.local","roles":["ADMIN"]}'

# ข. หรือจากเครื่อง Windows ในเครือข่ายเดียวกัน
#    .\seed-users.ps1 -BaseUrl http://<VM-IP> -ConfirmProd
```
> ⚠️ **เปลี่ยนรหัสผู้ใช้ default ทันที** หลัง seed (อย่าใช้ `admin1234` / `Password123!`)

## 5) ไฟร์วอลล์ (แนะนำ — ให้เข้าได้เฉพาะในเครือข่าย)
```bash
sudo ufw allow from 192.168.0.0/16 to any port 80 proto tcp   # ปรับ subnet ให้ตรง
sudo ufw allow OpenSSH
sudo ufw enable
```
> อย่าเปิดพอร์ต **5432** ออก (DB ไม่ได้ publish ออก host อยู่แล้ว)

## 6) คำสั่งที่ใช้บ่อย
```bash
cd deploy
docker compose ps
docker compose logs -f app
docker compose restart app
docker compose down            # หยุด (ข้อมูลยังอยู่)
docker compose up -d --build   # อัปเดตโค้ดใหม่
docker compose down -v         # ล้างทั้งหมด (DB + uploads) — ระวัง!
```

## 7) สำรองข้อมูล (แนะนำตั้ง cron รายวัน)
```bash
# สำรองฐานข้อมูล
docker compose exec -T db pg_dump -U cr_user change_request_db > backup_$(date +%F).sql
# สำรองไฟล์อัปโหลด/ลายเซ็น (named volume "uploads")
docker run --rm -v change-request_uploads:/data -v "$PWD":/out alpine \
  tar czf /out/uploads_$(date +%F).tgz -C /data .
```
เก็บไฟล์สำรองไว้ **นอกเครื่อง** ด้วย (rsync ไปเครื่องอื่น)

## 8) (ทางเลือก) Nginx ด้านหน้า + HTTPS
ดู [`nginx-internal.conf`](nginx-internal.conf) — ใช้เมื่ออยากได้พอร์ต 80/443 สวย ๆ หรือ self-signed HTTPS
(ถ้าใช้ Nginx ให้เปลี่ยน `ports` ของ `app` ใน compose เป็น `"8080:8080"`)

## หมายเหตุ
- **ภายในเครือข่ายเท่านั้น** — ถ้าอนุญาตให้เข้าจากอินเทอร์เน็ตภายหลัง ต้องมี reverse proxy + TLS จริง และพิจารณาความปลอดภัยเพิ่ม
- **uploads** เก็บใน named volume `uploads` (persist) — สำรองด้วย (ดูข้อ 7)
- **ไม่มี cold start** (รันตลอด) ; ปรับ RAM/CPU ที่เครื่องตามจำนวนผู้ใช้
- ค่า `DB_DDL_AUTO=update` ใช้สร้างสคีมาครั้งแรก — หลังสคีมาครบควรเปลี่ยนเป็น `validate`
- ย้ายข้อมูลจากระบบเดิม (Cloud SQL/GCS): ดู [`migrate-from-cloud.md`](migrate-from-cloud.md)
