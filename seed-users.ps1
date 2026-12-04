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
param([string]$BaseUrl = "http://localhost:8080", [switch]$ConfirmProd)

$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$OutputEncoding = [System.Text.Encoding]::UTF8

# กันการ seed บัญชี default (รหัสอ่อน) ขึ้นระบบจริงโดยไม่ตั้งใจ
if ($BaseUrl -notmatch '(localhost|127\.0\.0\.1)' -and -not $ConfirmProd) {
    throw "BaseUrl '$BaseUrl' ไม่ใช่ localhost — การ seed จะสร้างบัญชี default รหัสอ่อนในระบบจริง ถ้ายืนยันให้ใส่ -ConfirmProd"
}

$users = @(
    # ---- ชุดมาตรฐาน (รหัสเดิม) ----
    @{ username = "admin";         password = "admin1234";    fullName = "ผู้ดูแลระบบ";             email = "admin@test.local";  roles = @("ADMIN", "CHANGE_MANAGER"); position = "ผู้ดูแลระบบ";        phone = "021234567"; department = "ฝ่ายเทคโนโลยีสารสนเทศ" },
    @{ username = "requester";     password = "requester123"; fullName = "สมชาย ผู้ขอ";             email = "req@test.local";    roles = @("REQUESTER");               position = "นักวิเคราะห์ระบบ";  phone = "0811111111"; department = "ฝ่ายเทคโนโลยีสารสนเทศ" },
    @{ username = "svcowner";      password = "svcowner123";  fullName = "มานี Service Owner";      email = "svc@test.local";    roles = @("SERVICE_OWNER");           position = "เจ้าของบริการ";      phone = "0833333333"; department = "ฝ่ายปฏิบัติการ" },
    @{ username = "assignee";      password = "assignee123";  fullName = "สมปอง ผู้ดำเนินการ";       email = "asg@test.local";    roles = @("ASSIGNEE");                position = "วิศวกรระบบ";         phone = "0844444444"; department = "ฝ่ายเทคโนโลยีสารสนเทศ" },
    @{ username = "changemanager"; password = "cm123456";     fullName = "ประธาน Change Manager";   email = "cm@test.local";     roles = @("CHANGE_MANAGER");          position = "Change Manager";     phone = "0855555555"; department = "ฝ่ายบริหารความเปลี่ยนแปลง" },
    @{ username = "cab1";          password = "cab112345";    fullName = "ประธาน CAB";              email = "cab1@test.local";   roles = @("CAB");                     position = "กรรมการ CAB";         phone = "0861000004"; department = "คณะกรรมการบริหารการเปลี่ยนแปลง" },
    # ---- ชุด mock เพิ่มเติม (รหัส Password123!) ให้ตรงกับ MockDataSeeder ----
    @{ username = "cm1";    password = "Password123!"; fullName = "ประธาน Change Manager 1"; email = "cm1@seed.test";    roles = @("CHANGE_MANAGER"); position = "ทดสอบระบบ"; phone = "0800000000"; department = "ฝ่ายทดสอบ (Mock)" },
    @{ username = "cm2";    password = "Password123!"; fullName = "รอง Change Manager 2";    email = "cm2@seed.test";    roles = @("CHANGE_MANAGER"); position = "ทดสอบระบบ"; phone = "0800000000"; department = "ฝ่ายทดสอบ (Mock)" },
    @{ username = "cab2";   password = "Password123!"; fullName = "กรรมการ CAB (Security)";  email = "cab2@seed.test";   roles = @("CAB");            position = "ทดสอบระบบ"; phone = "0800000000"; department = "ฝ่ายทดสอบ (Mock)" },
    @{ username = "so_hw1";  password = "Password123!"; fullName = "อรุณ System Owner (Hardware 1)"; email = "so_hw1@seed.test";  roles = @("SYSTEM_OWNER"); position = "ทดสอบระบบ"; phone = "0800000000"; department = "ฝ่ายทดสอบ (Mock)" },
    @{ username = "so_hw2";  password = "Password123!"; fullName = "วิชัย System Owner (Hardware 2)"; email = "so_hw2@seed.test";  roles = @("SYSTEM_OWNER"); position = "ทดสอบระบบ"; phone = "0800000000"; department = "ฝ่ายทดสอบ (Mock)" },
    @{ username = "so_app1"; password = "Password123!"; fullName = "กิตติ System Owner (Application 1)"; email = "so_app1@seed.test"; roles = @("SYSTEM_OWNER"); position = "ทดสอบระบบ"; phone = "0800000000"; department = "ฝ่ายทดสอบ (Mock)" },
    @{ username = "so_app2"; password = "Password123!"; fullName = "สมหญิง System Owner (Application 2)"; email = "so_app2@seed.test"; roles = @("SYSTEM_OWNER"); position = "ทดสอบระบบ"; phone = "0800000000"; department = "ฝ่ายทดสอบ (Mock)" },
    @{ username = "asg1";   password = "Password123!"; fullName = "สมปอง ผู้ดำเนินการ 1";     email = "asg1@seed.test";   roles = @("ASSIGNEE");       position = "ทดสอบระบบ"; phone = "0800000000"; department = "ฝ่ายทดสอบ (Mock)" },
    @{ username = "asg2";   password = "Password123!"; fullName = "วิภา ผู้ดำเนินการ 2";      email = "asg2@seed.test";   roles = @("ASSIGNEE");       position = "ทดสอบระบบ"; phone = "0800000000"; department = "ฝ่ายทดสอบ (Mock)" },
    @{ username = "asg3";   password = "Password123!"; fullName = "ธนา ผู้ดำเนินการ 3";       email = "asg3@seed.test";   roles = @("ASSIGNEE");       position = "ทดสอบระบบ"; phone = "0800000000"; department = "ฝ่ายทดสอบ (Mock)" },
    @{ username = "req1";   password = "Password123!"; fullName = "สมชาย ผู้ร้องขอ 1";        email = "req1@seed.test";   roles = @("REQUESTER");      position = "ทดสอบระบบ"; phone = "0800000000"; department = "ฝ่ายทดสอบ (Mock)" },
    @{ username = "req2";   password = "Password123!"; fullName = "สมหญิง ผู้ร้องขอ 2";       email = "req2@seed.test";   roles = @("REQUESTER");      position = "ทดสอบระบบ"; phone = "0800000000"; department = "ฝ่ายทดสอบ (Mock)" },
    @{ username = "req3";   password = "Password123!"; fullName = "ประเสริฐ ผู้ร้องขอ 3";     email = "req3@seed.test";   roles = @("REQUESTER");      position = "ทดสอบระบบ"; phone = "0800000000"; department = "ฝ่ายทดสอบ (Mock)" }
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
    $ms = $resp.RawContentStream
    $ms.Position = 0
    $txt = [System.Text.Encoding]::UTF8.GetString($ms.ToArray())
    if ([string]::IsNullOrWhiteSpace($txt)) { return $null }
    return ($txt | ConvertFrom-Json)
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
            position = $u.position; phone = $u.phone; department = $u.department
        } | Out-Null
        Write-Host ("  [repair] {0,-10} -> '{1}'" -f $u.username, $u.fullName) -ForegroundColor Green
    } catch {
        Write-Host ("  [fail]   repair {0,-10} {1}" -f $u.username, $_.Exception.Message) -ForegroundColor Red
    }
}

# ---- 4) ระบบตัวอย่าง 3 ระบบ + การมอบหมาย System Owner (ระบบ + สาย) + คำร้องตัวอย่าง ----
function Ensure-Assignment($userId, $sysId, $type, $headers) {
    if (-not $userId -or -not $sysId) { return }
    try {
        Invoke-Json -Method Post -Url "$BaseUrl/system-owner-assignments" -Headers $headers -Obj @{
            userId = $userId; systemId = $sysId; ownershipType = $type
        } | Out-Null
        Write-Host ("  [assign] {0}" -f $type) -ForegroundColor Green
    } catch {
        Write-Host ("  [have]   assignment {0}" -f $type) -ForegroundColor DarkGray
    }
}

try {
    $vo = (Get-JsonList -Url "$BaseUrl/users?role=SERVICE_OWNER&size=1" -Headers $headers | Select-Object -First 1)
    $allUsers2 = Get-JsonList -Url "$BaseUrl/users?size=200" -Headers $headers
    $u = @{}
    foreach ($x in $allUsers2) { $u[$x.username] = $x }

    $systemPlan = @(
        @{ name = "ระบบทะเบียนนิติบุคคล"; owner = "so_hw1"; suffix = "1" },
        @{ name = "ระบบจดทะเบียนพาณิชย์"; owner = "so_app2"; suffix = "2" },
        @{ name = "ระบบ e-Service"; owner = "so_hw1"; suffix = "1" },
        @{ name = "ระบบบัญชีและการเงิน"; owner = "so_app2"; suffix = "2" },
        @{ name = "ระบบฐานข้อมูลกลาง"; owner = "so_hw1"; suffix = "1" },
        @{ name = "ระบบเครือข่ายและความมั่นคงปลอดภัย"; owner = "so_app2"; suffix = "2" },
        @{ name = "ระบบจดหมายอิเล็กทรอนิกส์"; owner = "so_hw1"; suffix = "1" },
        @{ name = "ระบบรายงานผู้บริหาร"; owner = "so_app2"; suffix = "2" },
        @{ name = "ระบบจัดเก็บเอกสาร"; owner = "so_hw1"; suffix = "1" },
        @{ name = "ระบบศูนย์บริการข้อมูล"; owner = "so_app2"; suffix = "2" }
    )
    $systems = Get-JsonList -Url "$BaseUrl/systems" -Headers $headers
    $sysIdByName = @{}

    foreach ($p in $systemPlan) {
        $existing = $systems | Where-Object { $_.name -eq $p.name } | Select-Object -First 1
        if ($existing) {
            $sysId = $existing.systemId
            Write-Host ("  [have]   {0}" -f $p.name) -ForegroundColor DarkGray
        } else {
            $owner = $u[$p.owner]
            $created = Invoke-Json -Method Post -Url "$BaseUrl/systems" -Headers $headers -Obj @{
                name = $p.name; description = "ระบบตัวอย่างสำหรับทดสอบ ($($p.name))"
                systemOwnerId = $(if ($owner) { $owner.id } else { $null }); serviceOwnerId = $vo.id
            }
            $sysId = $created.systemId
            Write-Host ("  [create] {0}" -f $p.name) -ForegroundColor Green
        }
        $sysIdByName[$p.name] = $sysId
    }

    # การมอบหมายแบบ "สายไม่ตรง/ระบบไม่ตรง → ไม่เห็นงาน"
    #  ระบบ A: HARDWARE = so1, APPLICATION = so2   (so1 ไม่เห็นงาน Application ของ A)
    #  ระบบ B: HARDWARE = so3                    (so1/so2 ไม่เห็นงานของ B เลย)
    #  ระบบ C: ไม่มี assignment                    (โชว์เคสไม่มีผู้ดูแล → คิวกลาง/Admin)
    # การมอบหมาย (ตรงกับ mock): ทุกระบบ → so_hw{1|2} = HARDWARE, so_app{1|2} = APPLICATION (กระจายต่อระบบ)
    $assignmentPlan = @()
    foreach ($sp in $systemPlan) {
        $assignmentPlan += @{ system = $sp.name; user = ("so_hw" + $sp.suffix);  type = "HARDWARE" }
        $assignmentPlan += @{ system = $sp.name; user = ("so_app" + $sp.suffix); type = "APPLICATION" }
    }
    foreach ($a in $assignmentPlan) {
        $sysId = $sysIdByName[$a.system]
        if ($u[$a.user] -and $sysId) {
            Ensure-Assignment $u[$a.user].id $sysId $a.type $headers
        }
    }

    # คำร้องตัวอย่าง: A/HARDWARE, A/APPLICATION, B/HARDWARE, C/APPLICATION (C ไม่มีผู้ดูแล)
    $reqToken = Try-Login -Username "requester" -Password "requester123"
    if ($reqToken) {
        $rHeaders = @{ Authorization = "Bearer $reqToken" }
        $crPlan = @(
            @{ systemName = "ระบบทะเบียนนิติบุคคล"; domain = "HARDWARE"; details = "ตัวอย่าง: ปรับปรุงอุปกรณ์ฮาร์ดแวร์"; urgency = "NON_URGENT" },
            @{ systemName = "ระบบจดทะเบียนพาณิชย์"; domain = "APPLICATION"; details = "ตัวอย่าง: ปรับปรุงซอฟต์แวร์/ฟังก์ชัน"; urgency = "URGENT" },
            @{ systemName = "ระบบ e-Service"; domain = "HARDWARE"; details = "ตัวอย่าง: เปลี่ยนอุปกรณ์เครือข่าย"; urgency = "NON_URGENT" },
            @{ systemName = "ระบบฐานข้อมูลกลาง"; domain = "APPLICATION"; details = "ตัวอย่าง: ปรับปรุงซอฟต์แวร์"; urgency = "NON_URGENT" }
        )
        foreach ($c in $crPlan) {
            $sysId = $sysIdByName[$c.systemName]
            if (-not $sysId) { continue }
            try {
                $draft = Invoke-Json -Method Post -Url "$BaseUrl/change-requests" -Headers $rHeaders -Obj @{
                    changeDetails = $c.details; changeReason = "เหตุผลทดสอบระบบ (mock)"; urgency = $c.urgency; changeCategory = $c.domain
                }
                Invoke-Json -Method Post -Url "$BaseUrl/change-requests/$($draft.changeId)/submit" -Headers $rHeaders -Obj @{
                    changeDetails = $c.details; changeReason = "เหตุผลทดสอบระบบ (mock)"; urgency = $c.urgency
                    systemId = $sysId; changeCategory = $c.domain
                } | Out-Null
                Write-Host ("  [create] CR {0} ({1})" -f $c.systemName, $c.domain) -ForegroundColor Green
            } catch {
                Write-Host ("  [fail]   CR {0}: {1}" -f $c.systemName, $_.Exception.Message) -ForegroundColor Red
            }
        }
    } else {
        Write-Host "  [warn]   ล็อกอิน requester ไม่ได้ — ข้ามการสร้างคำร้องตัวอย่าง" -ForegroundColor Yellow
    }
} catch {
    Write-Host ("  [fail]   systems/assignments: {0}" -f $_.Exception.Message) -ForegroundColor Red
}

Write-Host "`n== บัญชีทดสอบ ==" -ForegroundColor Cyan
$users | ForEach-Object { Write-Host ("  {0,-10}  {1}  =>  {2}" -f $_.username, $_.password, $_.fullName) }
Write-Host "`nเปิด $BaseUrl/login เพื่อเข้าสู่ระบบ" -ForegroundColor Cyan
