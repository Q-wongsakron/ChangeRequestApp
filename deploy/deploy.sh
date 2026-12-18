#!/usr/bin/env bash
# =============================================================
#  deploy.sh — build + start ChangeRequest บน VM (Docker Compose)
#  ใช้งาน:  bash deploy.sh
# =============================================================
set -euo pipefail
cd "$(dirname "$0")"

DC="docker compose"
if ! docker compose version >/dev/null 2>&1; then
  if command -v docker-compose >/dev/null 2>&1; then DC="docker-compose"; else
    echo "❌ ไม่พบ Docker Compose — ติดตั้ง Docker ก่อน: https://docs.docker.com/engine/install/ubuntu/"
    exit 1
  fi
fi
if ! command -v docker >/dev/null 2>&1; then
  echo "❌ ไม่พบ Docker — ติดตั้งก่อน: https://docs.docker.com/engine/install/ubuntu/"
  exit 1
fi

if [ ! -f .env ]; then
  cp .env.example .env
  echo "📝 สร้างไฟล์ .env จากตัวอย่างแล้ว — กรุณาแก้ค่า (DB_PASSWORD, JWT_SECRET, CORS_ALLOWED_ORIGIN_PATTERNS)"
  echo "   แล้วรันสคริปต์นี้ซ้ำอีกครั้ง"
  exit 0
fi

echo "🔨 กำลัง build + start (ครั้งแรกอาจใช้เวลาหลายนาที)..."
$DC up -d --build

echo "⏳ รอแอปพร้อมใช้งาน..."
for i in $(seq 1 40); do
  if curl -fsS "http://127.0.0.1/login" >/dev/null 2>&1; then
    echo "✅ แอปพร้อมใช้งานแล้ว"
    break
  fi
  sleep 5
done

$DC ps
IP=$(hostname -I 2>/dev/null | awk '{print $1}')
echo ""
echo "🌐 เข้าใช้งานในเครือข่ายที่:  http://${IP:-<VM-IP>}/login"
echo "🧾 ดู log:  $DC logs -f app"
echo "🛑 หยุด:    $DC down        (ข้อมูลยังอยู่)   ลบข้อมูลทั้งหมด: $DC down -v"
