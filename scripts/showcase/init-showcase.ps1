param([switch]$Acceptance)
$schema = if ($Acceptance) { 'bluemoonshowcaseacceptance' } else { 'bluemoon_showcase' }
$dbUser = if ($Acceptance) { 'bm_showcase_acceptance' } else { 'bm_showcase_local' }
$ErrorActionPreference = 'Stop'
$stateDir = Join-Path $PSScriptRoot '..\..\target\final-06'
if ($Acceptance) { $stateDir = Join-Path $stateDir 'replay' }
$null = New-Item -ItemType Directory -Force -Path $stateDir
$accountFile = Join-Path $stateDir 'showcase-db.dpapi'
$adminFile = Join-Path $stateDir 'showcase-admin.dpapi'
if (Test-Path -LiteralPath $adminFile) { throw 'Admin credential file already exists. Inspect the initialized schema instead.' }
$dbSecret = Get-Content -LiteralPath $accountFile -Raw | ConvertTo-SecureString
$dbPassword = [Net.NetworkCredential]::new('', $dbSecret).Password
$env:MYSQL_PWD = $dbPassword
try {
    $probe = 'SELECT DATABASE(), (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE());'
    $state = $probe | docker exec -i --env MYSQL_PWD mysql mysql "--user=$dbUser" --host=127.0.0.1 -NB "--database=$schema"
    if ($LASTEXITCODE -ne 0 -or $state -cne "$schema`t0") { throw 'Expected an empty and accessible showcase schema.' }
} finally {
    Remove-Item Env:MYSQL_PWD
}
foreach ($entry in Get-ChildItem Env:) {
    if ($entry.Name -match '^(SPRING_|SEPAY_|MAIL_|BLUEMOON_)' -or $entry.Name -in @('JAVA_TOOL_OPTIONS','JDK_JAVA_OPTIONS','_JAVA_OPTIONS')) {
        [Environment]::SetEnvironmentVariable($entry.Name, $null, 'Process')
    }
}
$env:DB_URL = "jdbc:mysql://127.0.0.1:3306/$schema"
$env:DB_USERNAME = $dbUser
$env:DB_PASSWORD = $dbPassword
$env:APP_JWT_SECRET = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes([guid]::NewGuid().ToString('N')))
$env:BLUEMOON_BOOTSTRAP_ADMIN_USERNAME = 'showcase_admin'
$env:BLUEMOON_BOOTSTRAP_ADMIN_EMAIL = 'showcase-admin@example.test'
$env:BLUEMOON_BOOTSTRAP_ADMIN_PASSWORD = [guid]::NewGuid().ToString('N')
ConvertFrom-SecureString (ConvertTo-SecureString $env:BLUEMOON_BOOTSTRAP_ADMIN_PASSWORD -AsPlainText -Force) |
    Set-Content -LiteralPath $adminFile -Encoding ASCII -NoNewline
& java.exe -jar Backend/target/demo-0.0.1-SNAPSHOT.jar '--server.address=127.0.0.1' '--server.port=9066' '--spring.profiles.active=admin-bootstrap' '--spring.config.location=classpath:/application.properties' "--spring.datasource.url=$env:DB_URL" '--spring.jpa.hibernate.ddl-auto=update' '--spring.sql.init.mode=never' '--bluemoon.bootstrap.admin.enabled=true' '--bluemoon.scheduling.enabled=false'
exit $LASTEXITCODE
