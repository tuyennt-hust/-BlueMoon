param([switch]$Acceptance)
$schema = if ($Acceptance) { 'bluemoonshowcaseacceptance' } else { 'bluemoon_showcase' }
$dbUser = if ($Acceptance) { 'bm_showcase_acceptance' } else { 'bm_showcase_local' }
$ErrorActionPreference = 'Stop'
$stateDir = Join-Path $PSScriptRoot '..\..\target\final-06'
if ($Acceptance) { $stateDir = Join-Path $stateDir 'replay' }
$null = New-Item -ItemType Directory -Force -Path $stateDir
$accountFile = Join-Path $stateDir 'showcase-db.dpapi'
if (Test-Path -LiteralPath $accountFile) { throw 'A showcase credential file already exists. Preserve it and inspect account state.' }
$password = [guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
$grantSchema = $schema.Replace('_', '\_')
$sql = @"
CREATE USER '$dbUser'@'%' IDENTIFIED BY '$password';
GRANT ALL PRIVILEGES ON ``$grantSchema``.* TO '$dbUser'@'%';
"@
$shell = @'
set -eu
export MYSQL_PWD="$MYSQL_ROOT_PASSWORD"
mysql -uroot -NB -e 'CREATE DATABASE IF NOT EXISTS __SCHEMA__ CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci'
if [ "$(mysql -uroot -NB -e 'SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE()' __SCHEMA__)" != 0 ]; then
    exit 2
fi
mysql -uroot -NB __SCHEMA__ <<'SQL'
'@
$shell = $shell.Replace('__SCHEMA__', $schema)
$shell = ("$shell`n$sql`nSQL`n" -replace "\r", '')
$encoded = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($shell))
$protected = ConvertFrom-SecureString (ConvertTo-SecureString $password -AsPlainText -Force)
Set-Content -LiteralPath $accountFile -Value $protected -Encoding ASCII -NoNewline
$encoded | docker exec -i mysql sh -c 'base64 -di | sh'
if ($LASTEXITCODE -ne 0) { throw 'Account preparation failed. Check account and schema state before retry.' }
Write-Output 'Showcase database account prepared. Credential saved via Windows DPAPI.'
