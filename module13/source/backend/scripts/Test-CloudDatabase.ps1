[CmdletBinding()]
param(
    [string]$DatabaseUser = 'team13',
    [string]$JavaHome = 'F:\develop\jdk-21',
    [switch]$WriteProbe
)

$ErrorActionPreference = 'Stop'
$backendRoot = Split-Path -Parent $PSScriptRoot
$javaBinary = Join-Path $JavaHome 'bin/java.exe'
$backendJar = Join-Path $backendRoot 'target/m13-backend.jar'
if (!(Test-Path -LiteralPath $javaBinary)) { throw '找不到Java21，请通过-JavaHome指定JDK21目录。' }
if (!(Test-Path -LiteralPath $backendJar)) { throw '请先在后端目录执行mvnw.cmd verify生成jar。' }

$savedEnvironment = @{
    CLOUD_DB_URL = $env:CLOUD_DB_URL
    CLOUD_DB_USER = $env:CLOUD_DB_USER
    CLOUD_DB_PASSWORD = $env:CLOUD_DB_PASSWORD
    AUTH_TEST_PASSWORD = $env:AUTH_TEST_PASSWORD
}
$cloudSecret = $null
try {
    if ([string]::IsNullOrEmpty($env:CLOUD_DB_PASSWORD)) {
        $cloudSecret = Read-Host '第13组云MySQL密码（隐藏输入）' -AsSecureString
        $env:CLOUD_DB_PASSWORD = [System.Net.NetworkCredential]::new('', $cloudSecret).Password
    }
    if ([string]::IsNullOrEmpty($env:CLOUD_DB_URL)) {
        throw '请设置 CLOUD_DB_URL 指向授权的 M13 业务库。'
    }
    $env:CLOUD_DB_USER = $DatabaseUser
    Remove-Item Env:AUTH_TEST_PASSWORD -ErrorAction SilentlyContinue
    $probe = if ($WriteProbe) { 'true' } else { 'false' }
    & $javaBinary '-jar' $backendJar '--spring.profiles.active=cloud-mysql,cloud-db-check' '--server.address=127.0.0.1' '--server.port=0' '--scaffold.auth.seed=false' '--scaffold.cloud.exit-after-check=true' "--scaffold.cloud.write-probe=$probe"
    if ($LASTEXITCODE -ne 0) { throw '云数据库检查失败，请查看以上错误。' }
}
finally {
    if ($null -ne $cloudSecret) { $cloudSecret.Dispose() }
    foreach ($name in $savedEnvironment.Keys) {
        if ($null -eq $savedEnvironment[$name]) { Remove-Item -LiteralPath "Env:$name" -ErrorAction SilentlyContinue }
        else { Set-Item -LiteralPath "Env:$name" -Value $savedEnvironment[$name] }
    }
}
