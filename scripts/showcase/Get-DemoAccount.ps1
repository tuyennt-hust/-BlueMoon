[CmdletBinding()]
param([ValidateRange(0, 6)][int]$Account = 0, [switch]$List, [switch]$Acceptance)

$ErrorActionPreference = 'Stop'
$stateDir = Join-Path $PSScriptRoot '..\..\target\final-06'
if ($Acceptance) { $stateDir = Join-Path $stateDir 'replay' }
Write-Host '0  showcase_admin'
1..6 | ForEach-Object { Write-Host "$_  showcase_resident_$_" }
if ($List) { return }
if (-not $PSBoundParameters.ContainsKey('Account')) {
    $selection = Read-Host 'Nhap so tai khoan de sao chep mat khau (0-6)'
    if ($selection -notmatch '^[0-6]$') { throw 'Choose a number from 0 to 6.' }
    $Account = [int]$selection
}

$file = if ($Account -eq 0) { 'showcase-admin.dpapi' } else { 'showcase-residents.dpapi' }
$secret = Get-Content -LiteralPath (Join-Path $stateDir $file) -Raw | ConvertTo-SecureString
$value = [Net.NetworkCredential]::new('', $secret).Password
if ($Account -eq 0) {
    $name = 'showcase_admin'
    $password = $value
} else {
    $name = "showcase_resident_$Account"
    $entry = @((ConvertFrom-Json -InputObject $value) | Where-Object name -eq $name)
    if ($entry.Count -ne 1) { throw "No unique credential for $name." }
    $password = $entry[0].password
}
if (-not $password) { throw 'The saved password is empty.' }
Set-Clipboard -Value $password
Write-Host "Tai khoan: $name. Da sao chep mat khau vao clipboard."
Write-Host 'Dan vao Chrome, sau do sao chep mot van ban khac de thay mat khau trong clipboard.'
