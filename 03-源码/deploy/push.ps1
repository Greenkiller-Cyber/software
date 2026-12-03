# FitMate 一键部署（Windows → Linux 服务器）
#
# 用法（首次先改下面 3 个变量，或在当前会话里覆盖）：
#   $env:FITMATE_HOST="1.2.3.4"; $env:FITMATE_USER="ubuntu"; .\deploy\push.ps1
#
# 前置：本机已能 ssh 到服务器（密钥登录），服务器已按 README「部署到云服务器」初始化。
# 服务器端需要：JDK 21、MySQL 8、Nginx、deploy.sh 已放到 /opt/fitmate/deploy.sh

param(
    [string]$HostName = $env:FITMATE_HOST,
    [string]$User     = $env:FITMATE_USER,
    [string]$KeyFile  = $env:FITMATE_KEY,
    [switch]$SkipBuild
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$release = Join-Path $root 'release'

if (-not $HostName -or -not $User) {
    throw '请先设置 $env:FITMATE_HOST 与 $env:FITMATE_USER（例如 ubuntu@1.2.3.4）'
}

$sshArgs = @('-o', 'StrictHostKeyChecking=accept-new')
if ($KeyFile) { $sshArgs += @('-i', $KeyFile) }
$scpArgs = $sshArgs

# 1. 本地构建（后端打 jar、前端出 dist）
if (-not $SkipBuild) {
    Write-Host '==> 构建后端与前端' -ForegroundColor Cyan
    & (Join-Path $root 'build-release.ps1')
}

if (-not (Test-Path (Join-Path $release 'app.jar'))) {
    throw "缺少 $release\app.jar，请先运行 build-release.ps1"
}

# 2. 上传
Write-Host '==> 上传到服务器 /tmp/fitmate-release' -ForegroundColor Cyan
& ssh @sshArgs "$User@$HostName" 'rm -rf /tmp/fitmate-release && mkdir -p /tmp/fitmate-release'
& scp @scpArgs (Join-Path $release 'app.jar') "$User@${HostName}:/tmp/fitmate-release/app.jar"
& scp @scpArgs -r (Join-Path $release 'web') "$User@${HostName}:/tmp/fitmate-release/"

# 3. 远端执行部署脚本（带 sudo）
Write-Host '==> 远端替换与重启' -ForegroundColor Cyan
& ssh @sshArgs "$User@$HostName" 'sudo bash /opt/fitmate/deploy.sh'

Write-Host "==> 完成。访问 http://$HostName/ 验证" -ForegroundColor Green