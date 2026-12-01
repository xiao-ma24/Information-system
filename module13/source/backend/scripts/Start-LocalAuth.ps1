[CmdletBinding()]
param(
    [ValidatePattern('^[A-Za-z0-9_]+$')][string]$Database = 'm13_auth_local',
    [string]$DatabaseUser = 'root',
    [string]$DatabaseHost = '127.0.0.1',
    [ValidateRange(1, 65535)][int]$DatabasePort = 3306,
    [ValidateRange(1, 65535)][int]$Port = 18080,
    [string]$JavaHome = 'F:\develop\jdk-21',
    [Alias('IncludeExample')][switch]$IncludeInMemory,
    [switch]$IncludeCloud,
    [string]$CloudDatabaseUser = 'team13'
)

$ErrorActionPreference = 'Stop'
$backendRoot = Split-Path -Parent $PSScriptRoot
$javaBinary = Join-Path $JavaHome 'bin/java.exe'
$backendJar = Join-Path $backendRoot 'target/m13-backend.jar'
if (!(Test-Path -LiteralPath $javaBinary)) { throw '找不到Java21，请通过-JavaHome指定JDK21目录。' }
if (!(Test-Path -LiteralPath $backendJar)) { throw '请先在后端目录执行mvnw.cmd verify生成jar。' }

# 只启动已初始化的本地账号库，不建表、不写入账号、不保存凭据。
$savedEnvironment = @{
    DB_URL = $env:DB_URL
    DB_USERNAME = $env:DB_USERNAME
    DB_PASSWORD = $env:DB_PASSWORD
    AUTH_TEST_PASSWORD = $env:AUTH_TEST_PASSWORD
    CLOUD_DB_URL = $env:CLOUD_DB_URL
    CLOUD_DB_USER = $env:CLOUD_DB_USER
    CLOUD_DB_PASSWORD = $env:CLOUD_DB_PASSWORD
}
$databaseSecret = $null
$cloudSecret = $null
try {
    if ([string]::IsNullOrEmpty($env:DB_PASSWORD)) {
        $databaseSecret = Read-Host '本地MySQL密码（隐藏输入）' -AsSecureString
        $env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', $databaseSecret).Password
    }
    $env:DB_URL = 'jdbc:mysql://{0}:{1}/{2}?characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&sslMode=REQUIRED&connectTimeout=5000&socketTimeout=10000' -f $DatabaseHost, $DatabasePort, $Database
    $env:DB_USERNAME = $DatabaseUser
    Remove-Item Env:AUTH_TEST_PASSWORD -ErrorAction SilentlyContinue
    $profiles = if ($IncludeInMemory) { 'auth-mysql,in-memory' } else { 'auth-mysql' }
    if ($IncludeCloud) {
        if ([string]::IsNullOrEmpty($env:CLOUD_DB_PASSWORD)) {
            $cloudSecret = Read-Host '第13组云MySQL密码（隐藏输入）' -AsSecureString
            $env:CLOUD_DB_PASSWORD = [System.Net.NetworkCredential]::new('', $cloudSecret).Password
        }
        if ([string]::IsNullOrEmpty($env:CLOUD_DB_URL)) {
            throw '请设置 CLOUD_DB_URL 指向授权的 M13 业务库。'
        }
        $env:CLOUD_DB_USER = $CloudDatabaseUser
        $profiles += ',cloud-mysql'
        Write-Host '同时连接第13组云业务库 postgraduate_mgmt；不自动建表或导入数据。'
    }
    Write-Host "启动本地账号库 $Database；接口 http://127.0.0.1:$Port；Ctrl+C停止。"
    & $javaBinary '-jar' $backendJar "--spring.profiles.active=$profiles" '--scaffold.auth.demo-switch=true' '--server.address=127.0.0.1' "--server.port=$Port"
    if ($LASTEXITCODE -ne 0) { throw '后端已退出，请检查以上启动错误。' }
}
finally {
    if ($null -ne $databaseSecret) { $databaseSecret.Dispose() }
    if ($null -ne $cloudSecret) { $cloudSecret.Dispose() }
    foreach ($name in $savedEnvironment.Keys) {
        if ($null -eq $savedEnvironment[$name]) { Remove-Item -LiteralPath "Env:$name" -ErrorAction SilentlyContinue }
        else { Set-Item -LiteralPath "Env:$name" -Value $savedEnvironment[$name] }
    }
}
