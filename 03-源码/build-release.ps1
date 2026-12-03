<#
.SYNOPSIS
    打一个可直接上传的发布包到 03-源码/release/。

.DESCRIPTION
    三件事：跑测试 → 打包 jar → 构建前端 dist，然后把产物与必要文件归拢到 release/。
    release/ 已在 .gitignore 中，产物不入库。

.EXAMPLE
    .\build-release.ps1              # 跑测试后打包
    .\build-release.ps1 -SkipTests   # 跳过测试（仅本地快速重打）
#>
param(
    [switch]$SkipTests
)

$ErrorActionPreference = 'Stop'

$root    = $PSScriptRoot
$backend = Join-Path $root 'backend'
$front   = Join-Path $root 'frontend'
$release = Join-Path $root 'release'

# 固定工具链路径（与 README 环境要求一致，避免 PATH 里是别的版本）
$mvn = 'C:\Users\35909\.m2\wrapper\dists\apache-maven-3.9.12-bin\5nmfsn99br87k5d4ajlekdq10k\apache-maven-3.9.12\bin\mvn.cmd'
$npm = 'C:\Program Files\nodejs\npm.cmd'

if (-not (Test-Path $mvn)) { throw "找不到 Maven：$mvn" }
if (-not (Test-Path $npm)) { throw "找不到 npm：$npm" }

Write-Host '==> 1/3 后端打包' -ForegroundColor Cyan
Push-Location $backend
try {
    $mvnArgs = @('-B', "-Dmaven.repo.local=$root\.m2-repo")
    if ($SkipTests) { $mvnArgs += '-DskipTests' }
    $mvnArgs += 'package'
    & $mvn @mvnArgs
    if ($LASTEXITCODE -ne 0) { throw '后端打包失败' }
} finally { Pop-Location }

Write-Host '==> 2/3 前端构建' -ForegroundColor Cyan
Push-Location $front
try {
    # Windows 上 esbuild 删临时文件会被安全软件拦，把 TEMP 指到项目内
    $env:TEMP = Join-Path $front '.tmp'
    $env:TMP  = $env:TEMP
    New-Item -ItemType Directory -Force -Path $env:TEMP | Out-Null
    & $npm run build
    if ($LASTEXITCODE -ne 0) { throw '前端构建失败' }
} finally { Pop-Location }

Write-Host '==> 3/3 归拢发布包' -ForegroundColor Cyan
if (Test-Path $release) { Remove-Item $release -Recurse -Force }
New-Item -ItemType Directory -Force -Path $release | Out-Null

$jar = Get-ChildItem (Join-Path $backend 'target') -Filter 'fitmate-backend-*.jar' |
       Where-Object { $_.Name -notlike '*.original' } | Select-Object -First 1
if (-not $jar) { throw '找不到打好的 jar' }

Copy-Item $jar.FullName (Join-Path $release 'app.jar')
Copy-Item (Join-Path $front 'dist') (Join-Path $release 'web') -Recurse
Copy-Item (Join-Path $root 'deploy') (Join-Path $release 'deploy') -Recurse
Copy-Item (Join-Path $backend 'src\main\resources\db') (Join-Path $release 'db') -Recurse

$size = [math]::Round(((Get-ChildItem $release -Recurse -File | Measure-Object Length -Sum).Sum / 1MB), 1)
Write-Host "==> 完成：$release（约 $size MB）" -ForegroundColor Green
Get-ChildItem $release | Select-Object Name, @{N='大小';E={ if ($_.PSIsContainer) { '目录' } else { '{0:N1} MB' -f ($_.Length/1MB) } }}