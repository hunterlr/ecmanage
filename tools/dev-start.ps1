<#
.SYNOPSIS
    启动电商管理系统的后端和后台前端（本机开发用）。

.DESCRIPTION
    - 后端：使用 lx-boot\target\lingxiao.jar，数据库密码通过参数传入，不写进脚本。
    - 前端：在 lx-ui-admin 执行 npm run dev。
    两个进程都在后台运行，日志写到 %LOCALAPPDATA%\Temp\ecmanage\。

.PARAMETER DbPassword
    数据库密码，必填。

.PARAMETER DbUser
    数据库账号，默认 root。

.PARAMETER DbPort
    数据库端口，默认 3306。

.PARAMETER DbName
    数据库名，默认 ecmanage。

.PARAMETER SkipBuild
    加上后不重新编译后端，直接使用已有的 jar。
#>
param(
    [Parameter(Mandatory = $true)]
    [string]$DbPassword,
    [string]$DbUser = 'root',
    [int]$DbPort = 3306,
    [string]$DbName = 'ecmanage',
    [switch]$SkipBuild
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$jar = Join-Path $root 'lx-boot\target\lingxiao.jar'
$logDir = Join-Path $env:LOCALAPPDATA 'Temp\ecmanage'
New-Item -ItemType Directory -Force -Path $logDir | Out-Null

if (-not $SkipBuild -or -not (Test-Path -LiteralPath $jar)) {
    Write-Host '正在编译后端，首次编译需要几分钟...'
    Push-Location $root
    try {
        & mvn -B -ntp -q -pl lx-boot -am -DskipTests package
        if ($LASTEXITCODE -ne 0) { throw '后端编译失败，请查看上面的错误信息。' }
    } finally {
        Pop-Location
    }
}

$running = Get-CimInstance Win32_Process -Filter "Name='java.exe'" |
    Where-Object { $_.CommandLine -like "*$jar*" }
if ($running) {
    Write-Host '后端已经在运行。'
} else {
    $java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { 'java' }
    $env:DB_PASSWORD = $DbPassword
    $env:DB_USER = $DbUser
    $env:DB_PORT = $DbPort
    $env:DB_NAME = $DbName
    Start-Process -FilePath $java `
        -ArgumentList '-Dfile.encoding=UTF-8', '-Duser.timezone=Asia/Shanghai', '-jar', $jar `
        -WorkingDirectory $root `
        -RedirectStandardOutput (Join-Path $logDir 'backend.log') `
        -RedirectStandardError (Join-Path $logDir 'backend-error.log') `
        -WindowStyle Hidden
    Remove-Item Env:\DB_PASSWORD
    Write-Host '后端正在启动...'
}

$vite = Get-CimInstance Win32_Process -Filter "Name='node.exe'" |
    Where-Object { $_.CommandLine -like '*lx-ui-admin*' -and $_.CommandLine -like '*vite*' }
if ($vite) {
    Write-Host '前端已经在运行。'
} else {
    Start-Process -FilePath 'cmd.exe' -ArgumentList '/c', 'npm', 'run', 'dev' `
        -WorkingDirectory (Join-Path $root 'lx-ui-admin') `
        -RedirectStandardOutput (Join-Path $logDir 'frontend.log') `
        -RedirectStandardError (Join-Path $logDir 'frontend-error.log') `
        -WindowStyle Hidden
    Write-Host '前端正在启动...'
}

$ready = $false
for ($i = 0; $i -lt 40; $i++) {
    Start-Sleep -Seconds 2
    try {
        $null = Invoke-RestMethod 'http://127.0.0.1:8080/api/admin/app/profile' -TimeoutSec 2
        $ready = $true
        break
    } catch {
        # 后端还没起来，继续等
    }
}

if ($ready) {
    Write-Host ''
    Write-Host '启动完成。' -ForegroundColor Green
} else {
    Write-Host ''
    Write-Host '后端在 80 秒内没有启动完成，请查看日志：' (Join-Path $logDir 'backend.log') -ForegroundColor Yellow
}
Write-Host "后台地址：http://127.0.0.1:5173    默认账号 admin / admin123"
Write-Host "日志目录：$logDir"
