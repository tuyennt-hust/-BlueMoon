$ErrorActionPreference = 'Stop'
$stateDir = Join-Path $PSScriptRoot '..\..\target\final-06\replay'
function Read-LocalSecret([string] $Name) {
    $secure = Get-Content -LiteralPath (Join-Path $stateDir $Name) -Raw | ConvertTo-SecureString
    [Net.NetworkCredential]::new('', $secure).Password
}
function Assert-Equal($Actual, $Expected, [string] $Message) {
    if ($Actual -ne $Expected) { throw $Message }
}
$schema = 'bluemoonshowcaseacceptance'
$listener = Get-NetTCPConnection -LocalPort 9066 -State Listen | Select-Object -First 1
if (!$listener -or $listener.LocalAddress -ne '127.0.0.1') { throw 'Expected loopback bootstrap on 9066.' }
$process = Get-CimInstance Win32_Process -Filter "ProcessId=$($listener.OwningProcess)"
$arguments = $process.CommandLine.Replace([string][char]34, '') -split '\s+'
if ($process.Name -ne 'java.exe' -or "--spring.datasource.url=jdbc:mysql://127.0.0.1:3306/$schema" -notin $arguments) {
    throw 'Bootstrap does not target the acceptance schema.'
}
$sql = @'
SELECT DATABASE();
SELECT COUNT(*) FROM apartments;
SELECT COUNT(*) FROM households;
SELECT COUNT(*) FROM household_members;
SELECT COUNT(*) FROM residents;
SELECT COUNT(*) FROM users;
SELECT COUNT(*) FROM fee_campaigns WHERE status='OPEN';
SELECT COUNT(*) FROM fee_campaigns WHERE status='CLOSED';
SELECT COUNT(*) FROM bills WHERE status='PAID';
SELECT COUNT(*) FROM bills WHERE status='UNPAID';
SELECT COUNT(*) FROM bills WHERE status='CANCELLED';
SELECT COUNT(*) FROM payment_transactions WHERE provider='CASH' AND status='SUCCESS';
SELECT COALESCE(SUM(amount),0) FROM payment_transactions WHERE provider='CASH' AND status='SUCCESS';
SELECT COUNT(*) FROM bills b LEFT JOIN (SELECT bill_id,SUM(amount) amount FROM payment_transactions WHERE status='SUCCESS' GROUP BY bill_id) p ON p.bill_id=b.id WHERE (b.status='PAID' AND (p.amount IS NULL OR b.amount<>p.amount)) OR (b.status<>'PAID' AND p.amount IS NOT NULL);
SELECT COUNT(*) FROM households h JOIN apartments a ON a.id=h.apartment_id WHERE a.status='VACANT';
SELECT COUNT(*) FROM household_members m LEFT JOIN households h ON m.household_id=h.id LEFT JOIN residents r ON m.resident_id=r.id WHERE h.id IS NULL OR r.id IS NULL;
SELECT default_amount FROM fee_types WHERE fee_code='SC-CAR';
'@
$previous = $env:MYSQL_PWD
try {
    $env:MYSQL_PWD = Read-LocalSecret 'showcase-db.dpapi'
    $rows = @($sql | docker exec -i --env MYSQL_PWD mysql mysql --host=127.0.0.1 -ubm_showcase_acceptance -NB "--database=$schema")
    if ($LASTEXITCODE -ne 0) { throw 'Acceptance SQL validation failed.' }
} finally {
    [Environment]::SetEnvironmentVariable('MYSQL_PWD', $previous, 'Process')
}
$expected = @($schema,50,16,48,49,49,3,3,16,64,16,16,2800000,0,0,0,1200000)
Assert-Equal ($rows -join ',') ($expected -join ',') "Unexpected acceptance counts: $($rows -join ',')"
$origin = 'http://127.0.0.1:9066/api'
function Login([string] $Name, [string] $Password) {
    try {
        $json = @{ name=$Name; password=$Password } | ConvertTo-Json -Compress
        $result = Invoke-RestMethod -Uri "$origin/auth/login" -Method Post -ContentType 'application/json' -Body $json
        if (!$result.token) { throw 'Missing token.' }
        return @{ Authorization = "Bearer $($result.token)" }
    } catch { throw "Authentication failed for $Name." }
}
$admin = Login 'showcase_admin' (Read-LocalSecret 'showcase-admin.dpapi')
$residents = ConvertFrom-Json -InputObject (Read-LocalSecret 'showcase-residents.dpapi')
Assert-Equal $residents.Count 6 'Expected six local demo residents'
foreach ($resident in $residents) {
    $session = Login $resident.name $resident.password
    $detail = Invoke-RestMethod -Uri "$origin/user/apartment-detail" -Headers $session
    if (!$detail.apartment.apartmentNumber) { throw 'Resident apartment association missing.' }
}
$statistics = Invoke-RestMethod -Uri "$origin/admin/payments/statistics?allTime=true" -Headers $admin
Assert-Equal $statistics.invoiceDuePeriod.receivable 15600000 'Receivable mismatch'
Assert-Equal $statistics.invoiceDuePeriod.collected 2800000 'Collected mismatch'
Assert-Equal $statistics.outstanding 12800000 'Outstanding mismatch'
Assert-Equal $statistics.cashFlowTransactionPeriod.collected 2800000 'Cash flow mismatch'
'PASS: 50 apartments, 16 households, 48 members, 49 profiles/accounts, 6 campaigns, 96 bills, 16 CASH transactions, 0 mismatches.'
'PASS: admin and six residents authenticate; statistics 15600000 / 2800000 / 12800000 VND; parking catalog 1200000 VND.'
