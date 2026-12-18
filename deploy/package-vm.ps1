# =====================================================================
#  package-vm.ps1 — แพ็กโค้ดสำหรับส่งขึ้น VM (Windows / Windows Server)
#  ตัดของที่ไม่จำเป็น + "ตัดไฟล์ความลับ" (.env*) ออกให้อัตโนมัติ
#  ใช้:  powershell -ExecutionPolicy Bypass -File .\package-vm.ps1
# =====================================================================
$ErrorActionPreference = "Stop"
$deployDir = $PSScriptRoot
$root      = Split-Path -Parent $deployDir     # repo root
$out       = Join-Path $deployDir "change-request-src.tgz"

$excludes = @(
  "--exclude=.git",
  "--exclude=.github",
  "--exclude=target",
  "--exclude=node_modules",
  "--exclude=uploads",
  "--exclude=pgdata",
  "--exclude=mockSignature",
  "--exclude=.idea",
  "--exclude=.vscode",
  "--exclude=.env",
  "--exclude=.env.*",
  "--exclude=.envExam",
  "--exclude=*.log",
  "--exclude=change-request-src.tgz"
)

Push-Location $root
try {
  tar -czf $out @excludes .
} finally {
  Pop-Location
}

$size = [math]::Round((Get-Item $out).Length / 1MB, 2)
Write-Host ""
Write-Host "✅ สร้างไฟล์แล้ว: $out  ($size MB)" -ForegroundColor Green
Write-Host "   (ไม่รวม .env/.env.* เพราะเป็นความลับ — สร้างใหม่บน VM จาก deploy\.env.example)"
Write-Host ""
Write-Host "📤 อัปโหลดขึ้น VM:" -ForegroundColor Cyan
Write-Host "   scp `"$out`" <user>@<VM-IP>:~/"
Write-Host ""
Write-Host "🖥️  บน VM (แตกไฟล์ + เข้าโฟลเดอร์):" -ForegroundColor Cyan
Write-Host "   mkdir -p ~/change-request && tar -xzf ~/change-request-src.tgz -C ~/change-request"
Write-Host "   cd ~/change-request/deploy && cp .env.example .env && nano .env && bash deploy.sh"
