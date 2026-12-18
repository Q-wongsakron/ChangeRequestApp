#!/usr/bin/env bash
# แพ็กโค้ดสำหรับส่งขึ้น VM (Linux/macOS/WSL) — ตัดความลับ (.env*) ออก
set -euo pipefail
cd "$(dirname "$0")"
root=".."
out="change-request-src.tgz"

tar -czf "$out" \
  --exclude='.git' --exclude='.github' --exclude='target' --exclude='node_modules' \
  --exclude='uploads' --exclude='pgdata' --exclude='mockSignature' \
  --exclude='.idea' --exclude='.vscode' --exclude='.env' --exclude='.env.*' \
  --exclude='.envExam' --exclude='*.log' --exclude="$out" \
  -C "$root" .

echo "✅ สร้างไฟล์: $(pwd)/$out  ($(du -h "$out" | cut -f1))"
echo "📤 อัปโหลด:  scp $out <user>@<VM-IP>:~/"
echo "🖥️  บน VM:  mkdir -p ~/change-request && tar -xzf ~/change-request-src.tgz -C ~/change-request"
echo "          cd ~/change-request/deploy && cp .env.example .env && nano .env && bash deploy.sh"
