# =====================================================================
#  deploy-gcloud.ps1 — ดีพลอย ChangeRequest ขึ้น Google Cloud (Cloud Run + Cloud SQL)
#  secrets (DB_PASSWORD, JWT_SECRET) อ่านจาก .env  |  config จาก .env.gcloud
#
#  ใช้งาน:
#    1) แก้ .env.gcloud  (GCP_PROJECT_ID, GCP_REGION, ...)
#    2) .env ต้องมี DB_NAME, DB_USER, DB_PASSWORD, JWT_SECRET
#    3) รัน:  .\deploy-gcloud.ps1
# =====================================================================
param(
    [switch]$SkipBuild,
    [switch]$SkipDeploy
)
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path

function Read-DotEnv([string]$path) {
    $h = @{}
    if (Test-Path $path) {
        Get-Content -LiteralPath $path | ForEach-Object {
            $line = $_.Trim()
            if ($line -and -not $line.StartsWith("#") -and $line.Contains("=")) {
                $i = $line.IndexOf("=")
                $k = $line.Substring(0, $i).Trim()
                $v = $line.Substring($i + 1).Trim()
                if ($v.Length -ge 2 -and $v.StartsWith('"') -and $v.EndsWith('"')) { $v = $v.Substring(1, $v.Length - 2) }
                $h[$k] = $v
            }
        }
    }
    return $h
}
function Need($map, [string]$key) {
    if (-not $map.ContainsKey($key) -or [string]::IsNullOrWhiteSpace($map[$key]) -or $map[$key] -like "*your-*") {
        throw "ขาดค่าที่ต้องตั้งใน config: $key"
    }
    return $map[$key]
}
function Run([string]$cmd) {
    Write-Host "» $cmd" -ForegroundColor Cyan
    cmd /c $cmd
    if ($LASTEXITCODE -ne 0) { throw "คำสั่งล้มเหลว (exit $LASTEXITCODE): $cmd" }
}
function RunIgnore([string]$cmd) {
    Write-Host "» $cmd   (ข้ามถ้ามีอยู่แล้ว)" -ForegroundColor DarkCyan
    cmd /c "$cmd 2>nul"
}
# สร้าง/เพิ่มเวอร์ชัน secret จากค่าล้วน (ไม่มี \r\n ต่อท้าย — กันรหัสผ่าน DB เพี้ยน)
function Set-Secret([string]$name, [string]$value) {
    $tmp = [System.IO.Path]::GetTempFileName()
    try {
        [System.IO.File]::WriteAllText($tmp, $value)
        RunIgnore "gcloud secrets create $name --data-file=`"$tmp`""
        RunIgnore "gcloud secrets versions add $name --data-file=`"$tmp`""
    } finally {
        Remove-Item -LiteralPath $tmp -Force -ErrorAction SilentlyContinue
    }
}
# สร้างผู้ใช้ DB (ข้ามถ้ามีอยู่แล้ว) แล้ว "sync รหัสผ่าน" ให้ตรงกับ secret เสมอ
# - ส่ง argument ตรงให้ gcloud (ไม่ผ่าน cmd /c) → กัน shell injection จากอักขระพิเศษในรหัสผ่าน
# - ไม่พิมพ์รหัสผ่านลง log (mask เป็น ****)
function Set-SqlUser([string]$user, [string]$pass, [string]$inst) {
    Write-Host "» gcloud sql users create/set-password $user --instance=$inst --password=****" -ForegroundColor DarkCyan
    $old = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try {
        & gcloud sql users create $user --instance=$inst "--password=$pass" 2>$null | Out-Null
        & gcloud sql users set-password $user --instance=$inst "--password=$pass" 2>$null | Out-Null
    } finally {
        $ErrorActionPreference = $old
    }
}

$envFile = Join-Path $root ".env"
$cfgFile = Join-Path $root ".env.gcloud"
$envMap = Read-DotEnv $envFile
$gc = Read-DotEnv $cfgFile

# ---- values ----
$project   = Need $gc "GCP_PROJECT_ID"
$region    = Need $gc "GCP_REGION"
$zone      = if ($gc["GCP_ZONE"]) { $gc["GCP_ZONE"] } else { "$region-b" }
$instance  = Need $gc "SQL_INSTANCE"
$tier      = if ($gc["SQL_TIER"]) { $gc["SQL_TIER"] } else { "db-f1-micro" }
$edition   = if ($gc["SQL_EDITION"]) { $gc["SQL_EDITION"] } else { "ENTERPRISE" }
$arRepo    = Need $gc "AR_REPO"
$imageName = if ($gc["IMAGE_NAME"]) { $gc["IMAGE_NAME"] } else { "change-request" }
$tag       = if ($gc["IMAGE_TAG"]) { $gc["IMAGE_TAG"] } else { "1.0" }
$service   = if ($gc["CLOUD_RUN_SERVICE"]) { $gc["CLOUD_RUN_SERVICE"] } else { "change-request" }
$mem       = if ($gc["CLOUD_RUN_MEMORY"]) { $gc["CLOUD_RUN_MEMORY"] } else { "1Gi" }
$cpu       = if ($gc["CLOUD_RUN_CPU"]) { $gc["CLOUD_RUN_CPU"] } else { "1" }
$maxInst   = if ($gc["CLOUD_RUN_MAX_INSTANCES"]) { $gc["CLOUD_RUN_MAX_INSTANCES"] } else { "4" }
$allowUnauth = ($gc["CLOUD_RUN_ALLOW_UNAUTH"] -eq "true")
$bucket    = $gc["GCS_UPLOAD_BUCKET"]
$provision = ($gc["PROVISION"] -ne "false")
$ddlAuto       = if ($gc["DB_DDL_AUTO"])           { $gc["DB_DDL_AUTO"] }           else { "update" }
$fixEnum       = if ($gc["FIX_ENUM_CONSTRAINTS"])  { $gc["FIX_ENUM_CONSTRAINTS"] }  else { "true" }
$monitorClose  = if ($gc["MONITORING_AUTO_CLOSE"]) { $gc["MONITORING_AUTO_CLOSE"] } else { "false" }
$allowEphemeral = ($gc["ALLOW_EPHEMERAL_UPLOADS"] -eq "true")

$dbName = Need $envMap "DB_NAME"
$dbUser = Need $envMap "DB_USER"
$dbPass = Need $envMap "DB_PASSWORD"
$jwt    = Need $envMap "JWT_SECRET"
$conn   = "$project`:$region`:$instance"
$image  = "$region-docker.pkg.dev/$project/$arRepo/${imageName}:$tag"
$dbUrl  = "jdbc:postgresql:///$dbName`?cloudSqlInstance=$conn&socketFactory=com.google.cloud.sql.postgres.SocketFactory"

if (-not (Get-Command gcloud -ErrorAction SilentlyContinue)) { throw "ไม่พบ gcloud CLI (ติดตั้งก่อน: https://cloud.google.com/sdk/docs/install)" }
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) { throw "ไม่พบ docker" }
if (-not $bucket -and -not $allowEphemeral) { throw "ต้องตั้ง GCS_UPLOAD_BUCKET ใน .env.gcloud (ไม่งั้นไฟล์อัปโหลดจะหายเมื่อ redeploy) — ถ้ายอมรับได้ให้ตั้ง ALLOW_EPHEMERAL_UPLOADS=true" }
if ($allowUnauth) { Write-Host "!! เตือน: CLOUD_RUN_ALLOW_UNAUTH=true — บริการจะเข้าถึงได้แบบไม่ล็อกอิน (สาธารณะ) ห้าม seed บัญชี default บน URL นี้" -ForegroundColor Red }

$projNum = (& gcloud projects describe $project --format="value(projectNumber)").Trim()
$runSa   = "$projNum-compute@developer.gserviceaccount.com"

Write-Host "== โปรเจกต์: $project | region: $region | service: $service ==" -ForegroundColor Yellow

Run "gcloud config set project $project"
Run "gcloud config set run/region $region"

if ($provision) {
    Write-Host "`n== 1) เปิด API ==" -ForegroundColor Yellow
    Run "gcloud services enable run.googleapis.com sqladmin.googleapis.com artifactregistry.googleapis.com secretmanager.googleapis.com cloudbuild.googleapis.com"

    Write-Host "`n== 2) Artifact Registry ==" -ForegroundColor Yellow
    RunIgnore "gcloud artifacts repositories create $arRepo --repository-format=docker --location=$region"

    Write-Host "`n== 3) Cloud SQL (PostgreSQL) ==" -ForegroundColor Yellow
    RunIgnore "gcloud sql instances create $instance --database-version=POSTGRES_16 --edition=$edition --tier=$tier --region=$region --storage-size=10GB --storage-auto-increase"
    RunIgnore "gcloud sql databases create $dbName --instance=$instance"
    Set-SqlUser $dbUser $dbPass $instance

    Write-Host "`n== 4) Secret Manager (จาก .env) ==" -ForegroundColor Yellow
    Set-Secret "db-password" $dbPass
    Set-Secret "jwt-secret"  $jwt

    Write-Host "`n== 4b) IAM: ให้ Cloud Run อ่าน secret + ต่อ Cloud SQL ==" -ForegroundColor Yellow
    RunIgnore "gcloud secrets add-iam-policy-binding db-password --member=`"serviceAccount:$runSa`" --role=`"roles/secretmanager.secretAccessor`""
    RunIgnore "gcloud secrets add-iam-policy-binding jwt-secret --member=`"serviceAccount:$runSa`" --role=`"roles/secretmanager.secretAccessor`""
    RunIgnore "gcloud projects add-iam-policy-binding $project --member=`"serviceAccount:$runSa`" --role=`"roles/cloudsql.client`" --condition=None"
}

if (-not $SkipBuild) {
    Write-Host "`n== 5) Build & Push image ==" -ForegroundColor Yellow
    Run "gcloud auth configure-docker $region-docker.pkg.dev --quiet"
    Run "docker build -t $image $root"
    Run "docker push $image"
}

if (-not $SkipDeploy) {
    Write-Host "`n== 6) Deploy Cloud Run ==" -ForegroundColor Yellow
    $envVars = "DB_NAME=$dbName,DB_USER=$dbUser,SV_PORT=8080,DB_URL=$dbUrl,SPRING_JPA_HIBERNATE_DDL_AUTO=$ddlAuto,FIX_ENUM_CONSTRAINTS=$fixEnum,MONITORING_AUTO_CLOSE=$monitorClose"
    $secrets = "DB_PASSWORD=db-password:latest,JWT_SECRET=jwt-secret:latest"
    $auth = if ($allowUnauth) { "--allow-unauthenticated" } else { "--no-allow-unauthenticated" }
    $vol = ""
    if ($bucket) {
        RunIgnore "gcloud storage buckets create gs://$bucket --location=$region"
        RunIgnore "gcloud storage buckets add-iam-policy-binding gs://$bucket --member=`"serviceAccount:$runSa`" --role=`"roles/storage.objectAdmin`""
        $vol = "--add-volume name=gcs,type=cloud-storage,bucket=$bucket --add-volume-mount volume=gcs,mount-path=/app/uploads"
    }
    Run "gcloud run deploy $service --image $image --region $region --platform managed $auth --add-cloudsql-instances $conn --set-env-vars `"$envVars`" --set-secrets `"$secrets`" --memory $mem --cpu $cpu --max-instances $maxInst $vol"

    Write-Host "`n== URL ==" -ForegroundColor Yellow
    Run "gcloud run services describe $service --region $region --format=value(status.url)"
}

Write-Host "`n✔ เสร็จ — ขั้นถัดไป: seed ผู้ใช้ด้วย  .\seed-users.ps1 -BaseUrl <URL ที่ได้ด้านบน> -ConfirmProd" -ForegroundColor Green
Write-Host "  (ห้ามใช้ profile mockseed บนโปรดักชัน)" -ForegroundColor DarkYellow
