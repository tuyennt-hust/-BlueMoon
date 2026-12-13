#requires -Version 5.1
[CmdletBinding()]
param(
    [Parameter(Position = 0)]
    [ValidateSet('Start', 'Stop', 'Check', 'Status', 'Restart')]
    [string] $Action = 'Start',
    [string] $BackendJar = 'Backend\target\demo-0.0.1-SNAPSHOT.jar',
    [ValidatePattern('^[a-zA-Z0-9_]{1,64}$')]
    [string] $ExpectedSchema,
    [switch] $InitializeMySql,
    [ValidateRange(5, 300)]
    [int] $TimeoutSeconds = 60
)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$backend = Join-Path $root 'Backend'
$frontend = Join-Path $root 'FrontEnd'
$mysqlDir = Join-Path $root 'mysql'
$backendUrl = 'http://localhost:9090'
$frontendUrl = 'http://localhost:3000'
$backendProbe = 'http://127.0.0.1:9090/api/auth/login'
$frontendProbe = 'http://127.0.0.1:3000'
$hash = [Security.Cryptography.SHA256]::Create()
try {
    $workspaceId = [BitConverter]::ToString($hash.ComputeHash(
        [Text.Encoding]::UTF8.GetBytes($root.ToUpperInvariant())
    )).Replace('-', '').Substring(0, 24)
} finally {
    $hash.Dispose()
}
$statePath = Join-Path ([IO.Path]::GetTempPath()) "BlueMoon-$workspaceId.json"

function Invoke-QuietNative($Executable, [string[]] $Arguments) {
    $ErrorActionPreference = 'Continue'
    $output = @(& $Executable @Arguments 2>&1)
    [pscustomobject]@{
        Code = $LASTEXITCODE
        Text = ($output -join [Environment]::NewLine)
        Stdout = (($output | Where-Object { $_ -isnot [Management.Automation.ErrorRecord] }) -join [Environment]::NewLine)
    }
}

function Find-Executable($Name) {
    $command = Get-Command $Name -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
    if (-not $command) { throw "Required executable $Name is missing from PATH." }
    return $command.Source
}

function Wait-Ready($Description, [scriptblock] $Probe) {
    $timer = [Diagnostics.Stopwatch]::StartNew()
    do {
        if (& $Probe) { return }
        if ($timer.Elapsed.TotalSeconds -lt $TimeoutSeconds) { Start-Sleep -Seconds 1 }
    } while ($timer.Elapsed.TotalSeconds -lt $TimeoutSeconds)
    throw "$Description did not become ready within $TimeoutSeconds seconds."
}

function Read-Settings {
    $required = @('DB_URL', 'DB_USERNAME', 'DB_PASSWORD', 'APP_JWT_SECRET')
    $allowed = $required + @('MAIL_USERNAME', 'MAIL_PASSWORD', 'SEPAY_ACCOUNT_NUMBER',
        'SEPAY_BANK_NAME', 'SEPAY_BANK_CODE', 'SEPAY_API_KEY', 'SEPAY_WEBHOOK_API_KEY', 'SEPAY_QR_URL')
    $settings = @{}
    $path = Join-Path $backend '.env.local'
    if (Test-Path -LiteralPath $path -PathType Leaf) {
        foreach ($line in Get-Content -LiteralPath $path -Encoding UTF8) {
            if ($line -match '^\s*([A-Za-z_][A-Za-z_0-9]*)=(.*)$' -and $Matches[1] -in $allowed) {
                $settings[$Matches[1]] = $Matches[2]
            }
        }
    }
    foreach ($name in $allowed) {
        $value = [Environment]::GetEnvironmentVariable($name, 'Process')
        if ($null -ne $value) { $settings[$name] = $value }
    }
    foreach ($name in $required) {
        if ([string]::IsNullOrWhiteSpace($settings[$name])) {
            throw "Set $name in Backend/.env.local or the current PowerShell process."
        }
    }
    if ($settings.DB_URL -notmatch '^jdbc:mysql://(?:127\.0\.0\.1|localhost):3306/([a-zA-Z0-9_]{1,64})$') {
        throw 'Set DB_URL explicitly to jdbc:mysql://127.0.0.1:3306/<local-schema> without URL options.'
    }
    $schema = $Matches[1]
    if ($schema -in @('mysql', 'information_schema', 'performance_schema', 'sys')) {
        throw 'Select a BlueMoon database, not a MySQL system schema.'
    }
    $settings.DB_URL = "jdbc:mysql://127.0.0.1:3306/$schema"
    try {
        $keyLength = [Convert]::FromBase64String($settings.APP_JWT_SECRET).Length
    } catch {
        throw 'APP_JWT_SECRET must be Base64.'
    }
    if ($keyLength -lt 32) { throw 'APP_JWT_SECRET must represent at least 32 bytes.' }
    return $settings
}

function Confirm-MySql($Docker, $Settings, $Schema) {
    $endpoint = $env:DOCKER_HOST
    if ($env:DOCKER_CONTEXT -or -not $endpoint) {
        $context = Invoke-QuietNative $Docker @('context', 'inspect', '--format', '{{.Endpoints.docker.Host}}')
        if ($context.Code -ne 0) { throw 'Cannot resolve the Docker context.' }
        $endpoint = $context.Stdout.Trim()
    }
    if ($endpoint -notmatch '^npipe:/+\./pipe/[^/]+$') { throw 'Select a local Windows Docker Desktop context.' }
    $engine = Invoke-QuietNative $Docker @('version', '--format', '{{.Server.Version}}')
    if ($engine.Code -ne 0) { throw 'Docker Engine is unavailable. Start Docker Desktop.' }
    $containers = Invoke-QuietNative $Docker @('ps', '-a', '--filter', 'name=^/mysql$', '--format', '{{.Names}}')
    if ($containers.Code -ne 0) { throw 'Cannot list Docker containers.' }
    if ($containers.Stdout.Trim() -ne 'mysql') {
        if ($Action -eq 'Check' -or -not $InitializeMySql) {
            throw 'MySQL container is missing. Configure mysql/.env before using Start -InitializeMySql.'
        }
        if (-not (Test-Path -LiteralPath (Join-Path $mysqlDir '.env') -PathType Leaf)) {
            throw 'Prepare mysql/.env before creating the container.'
        }
        $compose = @('compose', '--project-directory', $mysqlDir, '-f', (Join-Path $mysqlDir 'docker-compose.yml'))
        if ((Invoke-QuietNative $Docker ($compose + @('config', '--quiet'))).Code -ne 0) {
            throw 'Invalid MySQL Compose configuration.'
        }
        if ((Invoke-QuietNative $Docker ($compose + @('up', '-d', '--no-recreate', 'mysql'))).Code -ne 0) {
            throw 'Compose could not create the MySQL container. Check Docker Desktop.'
        }
    }
    $format = '{{.State.Running}} {{json .Config.Labels}}'
    $container = Invoke-QuietNative $Docker @('inspect', '--type', 'container', '--format', $format, 'mysql')
    if ($container.Code -ne 0 -or $container.Stdout.Trim() -notmatch '^(true|false) (.+)$') {
        throw 'Cannot inspect the MySQL container.'
    }
    $isRunning = $Matches[1] -eq 'true'
    $labels = ConvertFrom-Json -InputObject $Matches[2]
    if ($labels.'com.docker.compose.service' -ne 'mysql') {
        throw 'The container named mysql does not match the expected Compose service.'
    }
    if (-not $isRunning) {
        if ($Action -eq 'Check') { throw 'The MySQL container is stopped.' }
        if ((Invoke-QuietNative $Docker @('start', 'mysql')).Code -ne 0) {
            throw 'Docker could not start the MySQL container.'
        }
    }
    $mapped = Invoke-QuietNative $Docker @('port', 'mysql', '3306/tcp')
    if ($mapped.Code -ne 0 -or $mapped.Stdout.Trim() -ne '127.0.0.1:3306') {
        throw 'Expected the Compose MySQL binding 127.0.0.1:3306.'
    }
    Wait-Ready 'MySQL' {
        (Invoke-QuietNative $Docker @('exec', 'mysql', 'mysqladmin', '--no-defaults', '--protocol=TCP',
            '--host=127.0.0.1', '--connect-timeout=2', 'ping')).Code -eq 0
    }
    $tcp = [Net.Sockets.TcpClient]::new()
    try {
        if (-not $tcp.ConnectAsync('127.0.0.1', 3306).Wait(2000)) { throw 'Connection timed out.' }
    } catch {
        throw 'MySQL is not reachable from Windows at 127.0.0.1:3306.'
    } finally {
        $tcp.Dispose()
    }

    # Require an existing demo setup before starting the application.
    $query = "SELECT DATABASE(), EXISTS(SELECT 1 FROM users WHERE UPPER(TRIM(role)) IN ('ADMIN', 'ROLE_ADMIN') AND activation = 1), EXISTS(SELECT 1 FROM apartments)"
    $previousPassword = [Environment]::GetEnvironmentVariable('MYSQL_PWD', 'Process')
    try {
        [Environment]::SetEnvironmentVariable('MYSQL_PWD', $Settings.DB_PASSWORD, 'Process')
        $result = Invoke-QuietNative $Docker @('exec', '--env', 'MYSQL_PWD', 'mysql', 'mysql', '--no-defaults',
            '--protocol=TCP', '--host=127.0.0.1', '--connect-timeout=3', ('--user=' + $Settings.DB_USERNAME),
            "--database=$Schema", '--batch', '--skip-column-names',
            '--init-command=SET SESSION lock_wait_timeout=3, max_execution_time=3000', "--execute=$query")
    } finally {
        [Environment]::SetEnvironmentVariable('MYSQL_PWD', $previousPassword, 'Process')
    }
    if ($result.Code -ne 0) {
        $errorCode = [regex]::Match($result.Text, '\bERROR (\d{4})\b').Groups[1].Value
        if ($errorCode) { throw "MySQL preflight failed (error $errorCode). Check the target schema and access." }
        throw 'MySQL preflight failed. Check the target schema and access.'
    }
    $columns = $result.Stdout.TrimEnd() -split '\t'
    if ($columns.Count -ne 3 -or $columns[0] -cne $Schema -or $columns[1] -ne '1' -or $columns[2] -ne '1') {
        throw 'The selected schema must contain an admin account and at least one apartment before launch.'
    }
}

function Get-OwnedProcess($Record) {
    if (-not $Record.Started) { return }
    $process = Get-Process -Id $Record.Id -ErrorAction SilentlyContinue
    $name = if ($Record.Name) { $Record.Name } else { 'powershell' }
    try {
        if ($process -and $process.ProcessName -eq $name -and
            [string]$process.StartTime.ToUniversalTime().Ticks -eq $Record.Started) {
            return $process
        }
    } catch [InvalidOperationException] {
        # The process exited between lookup and identity validation.
    }
}

function Save-State($Records) {
    if ($Records.Count -eq 0) {
        if (Test-Path -LiteralPath $statePath) { Remove-Item -LiteralPath $statePath }
        return
    }
    $state = @($Records | Select-Object Id, Started, Name, Schema, JarPath, JarModified)
    ConvertTo-Json -InputObject $state | Set-Content -LiteralPath $statePath -Encoding UTF8
}

function Stop-Owned($Records) {
    $remaining = @()
    foreach ($record in $Records) {
        $process = Get-OwnedProcess $record
        if ($process) {
            $null = Invoke-QuietNative "$env:SystemRoot\System32\taskkill.exe" @('/T', '/F', '/PID', [string]$record.Id)
            if (-not $process.WaitForExit(3000)) { $remaining += $record }
        }
    }
    return $remaining
}

function Start-Owned($Name, $Directory, $Executable, [string[]] $Arguments, [hashtable] $Variables, $LogDirectory) {
    $stdout = Join-Path $LogDirectory "$Name.stdout.log"
    $stderr = Join-Path $LogDirectory "$Name.stderr.log"
    $previous = @{}
    # Arguments are fixed flags or Windows filenames, which cannot contain a double quote.
    $commandLine = ($Arguments | ForEach-Object { '"' + $_ + '"' }) -join ' '
    try {
        foreach ($variable in $Variables.Keys) {
            $previous[$variable] = [Environment]::GetEnvironmentVariable($variable, 'Process')
            [Environment]::SetEnvironmentVariable($variable, $Variables[$variable], 'Process')
        }
        $process = Start-Process -FilePath $Executable -ArgumentList $commandLine -WorkingDirectory $Directory -WindowStyle Hidden -PassThru -RedirectStandardOutput $stdout -RedirectStandardError $stderr
        # Retain a handle before a fast-exiting child disappears from the process table.
        $null = $process.Handle
        $startedAt = if (-not $process.HasExited) {
            try { [string]$process.StartTime.ToUniversalTime().Ticks } catch [InvalidOperationException] { $null }
        }
        return [pscustomobject]@{
            Id = $process.Id
            Started = $startedAt
            Name = [IO.Path]::GetFileNameWithoutExtension($Executable)
            Process = $process
            Stdout = $stdout
            Stderr = $stderr
        }
    } catch {
        throw "Could not launch ${Name}. $($_.Exception.Message) Logs: $stdout and $stderr"
    } finally {
        foreach ($variable in $previous.Keys) {
            [Environment]::SetEnvironmentVariable($variable, $previous[$variable], 'Process')
        }
    }
}

function Wait-Application($Name, $Record, [scriptblock] $HttpProbe, $Secrets) {
    try {
        Wait-Ready $Name {
            $Record.Process.Refresh()
            if ($Record.Process.HasExited) {
                $Record.Process.WaitForExit()
                $lines = foreach ($path in @($Record.Stdout, $Record.Stderr)) {
                    Get-Content -LiteralPath $path -Tail 200 -ErrorAction SilentlyContinue
                }
                $detail = $lines | Where-Object { $_ -match 'Schema-validation:|Unable to access jarfile|Could not find or load main class|UnsupportedClassVersionError|Access denied for user|Communications link failure|Unknown database' } | Select-Object -Last 1
                if (-not $detail) {
                    $detail = $lines | Where-Object { $_ -match 'Caused by:|(^\s*(Error|Exception|Description):)|\bERROR\b' } | Select-Object -Last 1
                }
                foreach ($secret in $Secrets) {
                    if ($detail -and $secret) { $detail = $detail.Replace($secret, '[redacted]') }
                }
                $exitCode = $Record.Process.ExitCode
                $message = "$Name exited before readiness."
                if ($null -ne $exitCode) { $message = "$Name exited before readiness (exit code $exitCode)." }
                if ($detail) { $message += " $($detail.Trim())" }
                throw $message
            }
            & $HttpProbe
        }
    } catch {
        throw "$($_.Exception.Message) Logs: $($Record.Stdout) and $($Record.Stderr)"
    }
}

function Test-Http($Url, [switch] $LoginRoute) {
    $response = $null
    try {
        $request = [Net.HttpWebRequest]::Create($Url)
        $request.Proxy = $null
        $request.Timeout = 2000
        $request.AllowAutoRedirect = $false
        if ($LoginRoute) {
            $request.Method = 'OPTIONS'
            $request.Headers['Origin'] = $frontendUrl
            $request.Headers['Access-Control-Request-Method'] = 'POST'
        }
        $response = $request.GetResponse()
        if ($response.StatusCode -ne [Net.HttpStatusCode]::OK) { return $false }
        # Confirm the browser's CORS preflight without invoking the login handler.
        return -not $LoginRoute -or ($response.Headers['Access-Control-Allow-Origin'] -eq $frontendUrl -and
            $response.Headers['Access-Control-Allow-Methods'] -match '(?:^|,)\s*POST\s*(?:,|$)')
    } catch {
        return $false
    } finally {
        if ($response) { $response.Dispose() }
    }
}

$mutex = [Threading.Mutex]::new($false, "Local\BlueMoon-$workspaceId")
$locked = $false
try {
    try { $locked = $mutex.WaitOne(0) } catch [Threading.AbandonedMutexException] { $locked = $true }
    if (-not $locked) { throw 'Another BlueMoon launcher command is running for this workspace.' }
    $records = @()
    if (Test-Path -LiteralPath $statePath) {
        $records = @((Get-Content -LiteralPath $statePath -Raw | ConvertFrom-Json) | Where-Object { $_ })
    }
    $owned = @($records | Where-Object { Get-OwnedProcess $_ })
    if ($Action -eq 'Status') {
        $backendProcess = $owned | Where-Object Name -eq 'java' | Select-Object -First 1
        $frontendProcess = $owned | Where-Object Name -eq 'node' | Select-Object -First 1
        $schema = if ($backendProcess) { $backendProcess.Schema } else { '-' }
        $backendReady = $null -ne $backendProcess -and (Test-Http $backendProbe -LoginRoute)
        $frontendReady = $null -ne $frontendProcess -and (Test-Http $frontendProbe)
        Write-Host "Launcher processes: $($owned.Count); schema: $schema; backend ready: $backendReady; frontend ready: $frontendReady"
        return
    }
    if ($Action -eq 'Stop') {
        $remaining = @(Stop-Owned $records)
        Save-State $remaining
        if ($remaining.Count) { throw 'Some launcher processes are still running. Retry Stop.' }
        Write-Host 'No launcher-owned backend or frontend is running. MySQL was left running.'
        return
    }

    $settings = Read-Settings
    $schema = $settings.DB_URL.Substring($settings.DB_URL.LastIndexOf('/') + 1)
    if ($ExpectedSchema -and $schema -cne $ExpectedSchema) {
        throw "Configured DB_URL does not select the expected schema '$ExpectedSchema'."
    }
    if ($owned.Count -gt 0) {
        $sameJar = -not $PSBoundParameters.ContainsKey('BackendJar')
        if ($Action -eq 'Start' -and -not $sameJar) {
            $candidate = $BackendJar
            if (-not [IO.Path]::IsPathRooted($candidate)) { $candidate = Join-Path $root $candidate }
            $file = Get-Item -LiteralPath $candidate -ErrorAction SilentlyContinue
            $sameJar = $null -ne $file -and $file.FullName -eq $owned[0].JarPath -and
                [string]$file.LastWriteTimeUtc.Ticks -eq $owned[0].JarModified
        }
        if ($Action -eq 'Start' -and $sameJar -and $owned.Count -eq 2 -and
            $records[0].Schema -ceq $schema -and
            (Test-Http $backendProbe -LoginRoute) -and (Test-Http $frontendProbe)) {
            Write-Host "Already ready. Backend: $backendUrl  Frontend: $frontendUrl"
            return
        }
        if ($Action -eq 'Start') { throw 'Launcher processes already exist. Use Restart to apply a new configuration or JAR.' }
    } elseif ($Action -ne 'Check') {
        $listeners = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
        $busy = @($listeners.Port | Where-Object { $_ -in @(9090, 3000) } | Sort-Object -Unique)
        if ($busy.Count) { throw "Port(s) $($busy -join ', ') already in use by another process." }
    }

    $java = Find-Executable 'java.exe'
    $node = Find-Executable 'node.exe'
    $npm = Find-Executable 'npm.cmd'
    $docker = Find-Executable 'docker.exe'
    $javaVersion = Invoke-QuietNative $java @('-version')
    if ($javaVersion.Code -ne 0 -or $javaVersion.Text -notmatch 'version "17(?:[.+-]|")') {
        throw 'Java 17 is required. Check JAVA_HOME and PATH.'
    }
    if ((Invoke-QuietNative $node @('--version')).Code -ne 0 -or
        (Invoke-QuietNative $npm @('--version')).Code -ne 0) {
        throw 'Node.js and npm must be available on PATH.'
    }
    if (-not [IO.Path]::IsPathRooted($BackendJar)) { $BackendJar = Join-Path $root $BackendJar }
    $reactScripts = Join-Path $frontend 'node_modules\react-scripts\bin\react-scripts.js'
    if (-not (Test-Path -LiteralPath $reactScripts -PathType Leaf)) { throw 'Frontend dependencies are missing. See LOCAL_SETUP.md.' }
    $installedLock = Get-Item -LiteralPath (Join-Path $frontend 'node_modules\.package-lock.json') -ErrorAction SilentlyContinue
    $frontendInputs = Get-Item -LiteralPath @((Join-Path $frontend 'package.json'), (Join-Path $frontend 'package-lock.json'))
    if (-not $installedLock -or @($frontendInputs | Where-Object LastWriteTimeUtc -gt $installedLock.LastWriteTimeUtc).Count) {
        throw 'Frontend dependency install is missing or older than its manifest. Run npm ci as described in LOCAL_SETUP.md.'
    }
    $jarFile = Get-Item -LiteralPath $BackendJar -ErrorAction SilentlyContinue
    $explicitJar = $PSBoundParameters.ContainsKey('BackendJar')
    $inputs = @()
    if (-not $explicitJar) {
        $inputs = @(Get-Item -LiteralPath (Join-Path $backend 'pom.xml'))
        $inputs += @(Get-ChildItem -LiteralPath (Join-Path $backend 'src\main') -Recurse -Force)
    }
    if (-not $jarFile -or $jarFile.PSIsContainer -or
        $inputs.Where({ $_.LastWriteTimeUtc -gt $jarFile.LastWriteTimeUtc }, 'First').Count) {
        if ($Action -eq 'Check' -or $explicitJar) {
            throw 'Backend JAR is missing or stale. Run Start to prepare the default JAR or select a verified JAR.'
        }
        if ($owned.Count) {
            throw 'The default backend JAR needs rebuilding. Run Stop, then Start so Windows can release the JAR.'
        }
        Write-Host 'Preparing the backend JAR using Maven Wrapper.'
        Push-Location -LiteralPath $backend
        try {
            & .\mvnw.cmd -B -ntp '-DskipTests' package
            if ($LASTEXITCODE -ne 0) { throw "Backend build failed (Maven exit $LASTEXITCODE). Services were not started." }
        } finally {
            Pop-Location
        }
        $jarFile = Get-Item -LiteralPath $BackendJar -ErrorAction SilentlyContinue
        if (-not $jarFile -or $jarFile.PSIsContainer -or
            $inputs.Where({ $_.LastWriteTimeUtc -gt $jarFile.LastWriteTimeUtc }, 'First').Count) {
            throw 'Maven did not produce a current backend JAR.'
        }
    }
    $BackendJar = $jarFile.FullName
    $timer = [Diagnostics.Stopwatch]::StartNew()
    Confirm-MySql $docker $settings $schema
    Write-Host ("MySQL preflight for schema {0}: {1:N1}s" -f $schema, $timer.Elapsed.TotalSeconds)
    if ($Action -eq 'Check') { return }

    if ($Action -eq 'Restart' -and $owned.Count) {
        $remaining = @(Stop-Owned $records)
        Save-State $remaining
        if ($remaining.Count) { throw 'Some launcher processes are still running. Retry Stop.' }
        $listeners = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
        $busy = @($listeners.Port | Where-Object { $_ -in @(9090, 3000) } | Sort-Object -Unique)
        if ($busy.Count) { throw "Port(s) $($busy -join ', ') already in use by another process." }
    }

    # Keep inherited Spring/Java overrides out of the child, including schema and scheduler settings.
    foreach ($entry in Get-ChildItem Env:) {
        if ($entry.Name -like 'SPRING_*' -or $entry.Name -in @('JAVA_TOOL_OPTIONS', 'JDK_JAVA_OPTIONS', '_JAVA_OPTIONS')) {
            $settings[$entry.Name] = $null
        }
    }
    $backendArgs = @('-jar', $BackendJar, '--server.address=127.0.0.1', '--server.port=9090',
        '--spring.config.location=classpath:/application.properties', '--spring.jpa.hibernate.ddl-auto=validate',
        '--spring.sql.init.mode=never', '--bluemoon.scheduling.enabled=false',
        '--bluemoon.bootstrap.admin.enabled=false', "--spring.datasource.url=$($settings.DB_URL)")
    $frontendEnv = @{ HOST = '127.0.0.1'; PORT = '3000'; BROWSER = 'none'; HTTPS = 'false'
        REACT_APP_API_BASE_URL = $backendUrl }
    $logDirectory = Join-Path ([IO.Path]::GetTempPath()) ("BlueMoon-Logs-{0}-{1}" -f $workspaceId, [guid]::NewGuid().ToString('N'))
    $null = New-Item -ItemType Directory -Path $logDirectory
    Write-Host "Backend JAR: $BackendJar"
    Write-Host "Application logs: $logDirectory"
    $secrets = @($settings.DB_PASSWORD, $settings.APP_JWT_SECRET, $settings.MAIL_PASSWORD, $settings.SEPAY_API_KEY, $settings.SEPAY_WEBHOOK_API_KEY)
    $started = @()
    try {
        $timer.Restart()
        $started += Start-Owned 'Backend' $backend $java $backendArgs $settings $logDirectory
        $started[0] | Add-Member -NotePropertyName Schema -NotePropertyValue $schema
        $started[0] | Add-Member -NotePropertyName JarPath -NotePropertyValue $BackendJar
        $started[0] | Add-Member -NotePropertyName JarModified -NotePropertyValue ([string]$jarFile.LastWriteTimeUtc.Ticks)
        Save-State $started
        Wait-Application 'Backend on port 9090' $started[0] { Test-Http $backendProbe -LoginRoute } $secrets
        Write-Host ("Backend ready in {0:N1}s" -f $timer.Elapsed.TotalSeconds)
        $timer.Restart()
        $started += Start-Owned 'Frontend' $frontend $node @($reactScripts, 'start') $frontendEnv $logDirectory
        Save-State $started
        Wait-Application 'Frontend on port 3000' $started[1] { Test-Http $frontendProbe } $secrets
        Write-Host ("Frontend ready in {0:N1}s" -f $timer.Elapsed.TotalSeconds)
    } catch {
        Save-State @(Stop-Owned $started)
        throw
    }
    Write-Host "Ready. Backend: $backendUrl  Frontend: $frontendUrl"
} finally {
    if ($locked) { $mutex.ReleaseMutex() }
    $mutex.Dispose()
}
