<#
.SYNOPSIS
    停止本机开发环境里电商管理系统的后端和后台前端。

.DESCRIPTION
    只结束本项目的两个进程：
    - 运行 lx-boot\target\lingxiao.jar 的 java 进程；
    - 在本项目 lx-ui-admin 目录下运行 vite 的 node 进程。
    不会影响其他 Java 程序，也不会影响其他项目（例如 lingxiao）的前端进程。
#>

$root = Split-Path -Parent $PSScriptRoot
$jar = Join-Path $root 'lx-boot\target\lingxiao.jar'

$stopped = 0

$backend = Get-CimInstance Win32_Process -Filter "Name='java.exe'" |
    Where-Object { $_.CommandLine -like "*$jar*" }
foreach ($proc in $backend) {
    Stop-Process -Id $proc.ProcessId -ErrorAction SilentlyContinue
    Write-Host "已停止后端进程 $($proc.ProcessId)"
    $stopped++
}

$uiDir = Join-Path $root 'lx-ui-admin'
$frontend = Get-CimInstance Win32_Process -Filter "Name='node.exe'" |
    Where-Object { $_.CommandLine -like "*$uiDir*" -and $_.CommandLine -like '*vite*' }
foreach ($proc in $frontend) {
    Stop-Process -Id $proc.ProcessId -ErrorAction SilentlyContinue
    Write-Host "已停止前端进程 $($proc.ProcessId)"
    $stopped++
}

if ($stopped -eq 0) {
    Write-Host '没有找到正在运行的本项目进程。'
}
