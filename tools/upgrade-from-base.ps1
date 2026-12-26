# 从基座（lingxiao）升级到当前项目。
#
# 用法：
#   powershell -ExecutionPolicy Bypass -File tools\upgrade-from-base.ps1
#   powershell -ExecutionPolicy Bypass -File tools\upgrade-from-base.ps1 -Ref v1.4.0 -RunTests
#   powershell -ExecutionPolicy Bypass -File tools\upgrade-from-base.ps1 -Upstream E:\java\lingxiao -Ref main
#
# 流程：拉取基座代码与 tag -> 新建 chore/upgrade-base-<日期> 分支 -> 合并 -> 有冲突列出文件并退出 -> 可选跑测试。
param(
    [string]$Upstream = 'https://github.com/hunterlr/lingxiao.git',
    [string]$Ref = 'main',
    [switch]$RunTests,
    [string]$MavenSettings = ''
)

$ErrorActionPreference = 'Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)

if (git status --porcelain --untracked-files=no) {
    Write-Host '工作区有未提交改动，请先提交或暂存后再升级。' -ForegroundColor Red
    git status --short
    exit 1
}

Write-Host "拉取基座：$Upstream ($Ref)"
git fetch $Upstream $Ref --tags
if ($LASTEXITCODE -ne 0) { Write-Host '拉取基座失败。' -ForegroundColor Red; exit 1 }

$before = (git rev-parse --short HEAD).Trim()
$branch = 'chore/upgrade-base-' + (Get-Date -Format 'yyyyMMdd-HHmm')
git checkout -b $branch
if ($LASTEXITCODE -ne 0) { Write-Host '创建升级分支失败。' -ForegroundColor Red; exit 1 }

git merge --no-edit FETCH_HEAD
if ($LASTEXITCODE -ne 0) {
    Write-Host ''
    Write-Host '合并存在冲突，请解决以下文件后提交：' -ForegroundColor Yellow
    git diff --name-only --diff-filter=U | ForEach-Object { Write-Host "  $_" }
    Write-Host '提示：i18n 共享文件恢复为基座版，自己的文案放 src/i18n/modules/；pom 里保留基座模块依赖，用开关关闭。'
    exit 1
}

Write-Host "合并完成：$before -> $((git rev-parse --short HEAD).Trim())（分支 $branch）"

if (Test-Path 'tools/check-migration-versions.mjs') {
    node tools/check-migration-versions.mjs
    if ($LASTEXITCODE -ne 0) { Write-Host '迁移版本号校验失败。' -ForegroundColor Red; exit 1 }
}

if ($RunTests) {
    $mvnArgs = @('-B', '-ntp')
    if ($MavenSettings) { $mvnArgs += @('-s', $MavenSettings, '-gs', $MavenSettings) }
    $mvnArgs += 'test'
    mvn @mvnArgs
    if ($LASTEXITCODE -ne 0) { Write-Host '测试失败，请修复后再合并升级分支。' -ForegroundColor Red; exit 1 }
    Write-Host '测试通过。' -ForegroundColor Green
}

Write-Host ''
Write-Host "升级完成。确认无误后合并 $branch 到主分支。" -ForegroundColor Green