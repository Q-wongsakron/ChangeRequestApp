# =============================================================================
#  seed-users.ps1  —  สร้าง/ซ่อม ผู้ใช้ทดสอบ + ระบบตัวอย่าง (Digital Change Request)
#
#  กติกาความปลอดภัยใหม่:
#   - POST /auth/register : สมัครเองได้เฉพาะกรณี "ยังไม่มีผู้ใช้ในระบบ" (bootstrap) หรือได้ role = REQUESTER
#   - POST /users         : สร้างผู้ใช้พร้อมกำหนด role (ต้องเป็น ADMIN)
#  สคริปต์จึง: สร้าง/ล็อกอิน admin ก่อน แล้วใช้ admin สร้าง/ซ่อมผู้ใช้ที่เหลือ
#
#  ใช้งาน: powershell -ExecutionPolicy Bypass -File .\seed-users.ps1
# =============================================================================
param([string]$BaseUrl = "http://localhost:8080")

$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$OutputEncoding = [System.Text.Encoding]::UTF8

$users = @(
    @{ username = "admin";     password = "admin1234";    fullName = "ผู้ดูแลระบบ";        email = "admin@test.local"; roles = @("ADMIN", "CHANGE_MANAGER") },
    @{ username = "requester"; password = "requester123"; fullName = "สมชาย ผู้ขอ";        email = "req@test.local";   roles = @("REQUESTER") },
    @{ username = "sysowner";  password = "sysowner123";  fullName = "วิชัย System Owner"; email = "sys@test.local";   roles = @("SYSTEM_OWNER") },
    @{ username = "svcowner";  password = "svcowner123";  fullName = "มานี Service Owner"; email = "svc@test.local";   roles = @("SERVICE_OWNER") },
    @{ username = "assignee";  password = "assignee123";  fullName = "สมปอง ผู้ดำเนินการ";  email = "asg@test.local";   roles = @("ASSIGNEE") }
)

function Get-Utf8Body($obj) {
    $json = $obj | ConvertTo-Json -Depth 6
    return ,([System.Text.Encoding]::UTF8.GetBytes($json))
}
function Invoke-Json {
    param([string]$Method, [string]$Url, $Obj, $Headers)
    $request = @{ Method = $Method; Uri = $Url; ContentType = "application/json; charset=utf-8"; Body = (Get-Utf8Body $Obj) }
    if ($Headers) { $request.Headers = $Headers }
    return Invoke-RestMethod @request
}
function Get-Json {
    param([string]$Url, $Headers)
    $resp = Invoke-WebRequest -Uri $Url -Headers $Headers -UseBasicParsing
    if ([string]::IsNullOrWhiteSpace($resp.Content)) { return $null }
    return ($resp.Content | ConvertFrom-Json)
}
# คืน "content" ถ้าเป็น response แบบ Page
function Get-JsonList {
    param([string]$Url, $Headers)
    $r = Get-Json -Url $Url -Headers $Headers
    if ($null -eq $r) { return @() }
    if ($r.PSObject.Properties.Name -contains 'content') { return @($r.content) }
    return @($r)
}
function Try-Login {
    param([string]$Username, [string]$Password)
    try {
        $res = Invoke-Json -Method Post -Url "$BaseUrl/auth/login" -Obj @{ username = $Username; password = $Password }
        return $res.token
    } catch { return $null }
}

Write-Host "== Seeding ที่ $BaseUrl ==" -ForegroundColor Cyan

# ---- 1) ให้มี admin ----
$admin = $users[0]
$adminToken = Try-Login -Username $admin.username -Password $admin.password
if (-not $adminToken) {
    try {
        Invoke-Json -Method Post -Url "$BaseUrl/auth/register" -Obj @{
            username = $admin.username; password = $admin.password
            fullName = $admin.fullName; email = $admin.email; roles = $admin.roles
        } | Out-Null
        Write-Host "  [create] admin (bootstrap)" -ForegroundColor Green
    } catch {
        Write-Host "  [warn]   สร้าง admin ไม่ได้ (มีผู้ใช้อยู่แล้วหรือข้อมูลไม่ครบ): $($_.Exception.Message)" -ForegroundColor Yellow
    }
    $adminToken = Try-Login -Username $admin.username -Password $admin.password
}
if (-not $adminToken) {
    Write-Host "  [error]  ล็อกอิน admin ไม่ได้ — หยุด" -ForegroundColor Red
    exit 1
}
$headers = @{ Authorization = "Bearer $adminToken" }

# ---- 2) สร้างผู้ใช้ที่เหลือผ่าน POST /users (admin) ----
$allUsers = Get-JsonList -Url "$BaseUrl/users?size=200" -Headers $headers
foreach ($u in $users) {
    if ($u.username -eq $admin.username) { continue }
    if (Try-Login -Username $u.username -Password $u.password) {
        Write-Host ("  [have]   {0,-10}" -f $u.username) -ForegroundColor DarkGray
        continue
    }
    try {
        Invoke-Json -Method Post -Url "$BaseUrl/users" -Headers $headers -Obj @{
            username = $u.username; password = $u.password
            fullName = $u.fullName; email = $u.email; roles = $u.roles
        } | Out-Null
        Write-Host ("  [create] {0,-10} roles={1}" -f $u.username, ($u.roles -join ",")) -ForegroundColor Green
    } catch {
        Write-Host ("  [fail]   {0,-10} {1}" -f $u.username, $_.Exception.Message) -ForegroundColor Red
    }
}

# ---- 3) ซ่อมชื่อ/อีเมล/บทบาท (แก้ "?????") ----
$allUsers = Get-JsonList -Url "$BaseUrl/users?size=200" -Headers $headers
foreach ($u in $users) {
    $existing = $allUsers | Where-Object { $_.username -eq $u.username } | Select-Object -First 1
    if (-not $existing) { continue }
    try {
        Invoke-Json -Method Put -Url "$BaseUrl/users/$($existing.id)" -Headers $headers -Obj @{
            fullName = $u.fullName; email = $u.email; roles = $u.roles
        } | Out-Null
        Write-Host ("  [repair] {0,-10} -> '{1}'" -f $u.username, $u.fullName) -ForegroundColor Green
    } catch {
        Write-Host ("  [fail]   repair {0,-10} {1}" -f $u.username, $_.Exception.Message) -ForegroundColor Red
    }
}

# ---- 4) ระบบตัวอย่าง ----
try {
    $systems = Get-JsonList -Url "$BaseUrl/systems" -Headers $headers
    $so = (Get-JsonList -Url "$BaseUrl/users?role=SYSTEM_OWNER&size=1" -Headers $headers | Select-Object -First 1)
    $vo = (Get-JsonList -Url "$BaseUrl/users?role=SERVICE_OWNER&size=1" -Headers $headers | Select-Object -First 1)
    if (-not $so -or -not $vo) {
        Write-Host "  [warn]   ไม่พบ System/Service Owner — ข้ามการสร้างระบบ" -ForegroundColor Yellow
    } elseif ($systems.Count -eq 0) {
        Invoke-Json -Method Post -Url "$BaseUrl/systems" -Headers $headers -Obj @{
            name = "ระบบทดสอบ"; description = "ระบบตัวอย่างสำหรับทดสอบ"
            systemOwnerId = $so.id; serviceOwnerId = $vo.id
        } | Out-Null
        Write-Host "  [create] ระบบทดสอบ" -ForegroundColor Green
    } else {
        Write-Host ("  [skip]   มีระบบอยู่แล้ว {0} รายการ" -f $systems.Count) -ForegroundColor DarkGray
    }
} catch {
    Write-Host ("  [fail]   systems: {0}" -f $_.Exception.Message) -ForegroundColor Red
}

Write-Host "`n== บัญชีทดสอบ ==" -ForegroundColor Cyan
$users | ForEach-Object { Write-Host ("  {0,-10}  {1}  =>  {2}" -f $_.username, $_.password, $_.fullName) }
Write-Host "`nเปิด $BaseUrl/login เพื่อเข้าสู่ระบบ" -ForegroundColor Cyan
