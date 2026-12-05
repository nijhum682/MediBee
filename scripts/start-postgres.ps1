param([ValidateRange(0, 50000)][int]$PortOffset = 0)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
$runtime = Join-Path $projectRoot '.runtime'
$envFile = Join-Path $projectRoot '.env'
New-Item -ItemType Directory -Force -Path $runtime | Out-Null

if (!(Test-Path -LiteralPath $envFile)) {
    throw "Missing .env file at $envFile. Copy .env.example to .env and fill in Supabase/Postgres credentials."
}

$envVars = @{}
Get-Content -LiteralPath $envFile | ForEach-Object {
    $line = $_.Trim()
    if ($line -and !$line.StartsWith('#') -and $line.Contains('=')) {
        $parts = $line.Split('=', 2)
        $envVars[$parts[0].Trim()] = $parts[1].Trim()
    }
}

$pgHost = $envVars['POSTGRES_HOST']
$pgPort = if ($envVars['POSTGRES_PORT']) { $envVars['POSTGRES_PORT'] } else { '5432' }
$pgDb = if ($envVars['POSTGRES_DB']) { $envVars['POSTGRES_DB'] } else { 'postgres' }
$pgUser = $envVars['POSTGRES_USER']
$pgPass = $envVars['POSTGRES_PASSWORD']
$sslMode = if ($envVars['DB_SSL_MODE']) { $envVars['DB_SSL_MODE'] } else { 'require' }
$jwtSecret = if ($envVars['JWT_SECRET']) { $envVars['JWT_SECRET'] } else { 'medibee-local-dev-jwt-signing-key-change-in-prod-32bytes' }

$modules = @(
    @{ Path='services/identity-staff-service'; Name='identity-staff-service'; Port=8081; Schema='identity' },
    @{ Path='services/appointment-queue-service'; Name='appointment-queue-service'; Port=8082; Schema='appointment' },
    @{ Path='services/patient-medical-service'; Name='patient-medical-service'; Port=8083; Schema='medical' },
    @{ Path='api-gateway'; Name='api-gateway'; Port=8080 },
    @{ Path='web-app'; Name='web-app'; Port=8090 }
)

$java = (Get-Command java -ErrorAction Stop).Source
foreach ($module in $modules) { $module.Port += $PortOffset }
foreach ($module in $modules) {
    $jar = Join-Path $projectRoot "$($module.Path)/target/$($module.Name)-0.1.0-SNAPSHOT.jar"
    if (!(Test-Path -LiteralPath $jar)) { throw "Build first: missing $jar" }
    if (Get-NetTCPConnection -LocalPort $module.Port -State Listen -ErrorAction SilentlyContinue) {
        throw "Port $($module.Port) is occupied. Stop the existing application first."
    }
}

$started = @()
try {
    foreach ($module in $modules) {
        $jar = Join-Path $projectRoot "$($module.Path)/target/$($module.Name)-0.1.0-SNAPSHOT.jar"
        $javaArgs = @('-Xms32m','-Xmx192m','-XX:+UseSerialGC','-XX:MaxMetaspaceSize=128m','-XX:ReservedCodeCacheSize=48m','-jar',"`"$jar`"",'--server.address=127.0.0.1',"--server.port=$($module.Port)")
        if ($module.Schema) {
            $jdbcUrl = "jdbc:postgresql://${pgHost}:${pgPort}/${pgDb}?sslmode=${sslMode}&currentSchema=$($module.Schema)"
            $javaArgs += '--spring.profiles.active=postgres'
            $javaArgs += "--DB_URL=$jdbcUrl"
            $javaArgs += "--DB_USER=$pgUser"
            $javaArgs += "--DB_PASSWORD=$pgPass"
            $javaArgs += "--DB_SCHEMA=$($module.Schema)"
            $javaArgs += "--JWT_SECRET=$jwtSecret"
        }
        if ($module.Name -eq 'appointment-queue-service' -or $module.Name -eq 'patient-medical-service') {
            $javaArgs += "--IDENTITY_URL=http://127.0.0.1:$($modules[0].Port)"
        }
        if ($module.Name -eq 'patient-medical-service') {
            $javaArgs += "--APPOINTMENT_URL=http://127.0.0.1:$($modules[1].Port)"
        }
        if ($module.Name -eq 'api-gateway') {
            $routeNames = @('identity','appointments','medical')
            for ($index=0; $index -lt 3; $index++) {
                $javaArgs += "--spring.cloud.gateway.server.webmvc.routes[$index].id=$($routeNames[$index])"
                $javaArgs += "--spring.cloud.gateway.server.webmvc.routes[$index].uri=http://127.0.0.1:$($modules[$index].Port)"
                $javaArgs += "--spring.cloud.gateway.server.webmvc.routes[$index].predicates[0]=Path=/api/v1/$($routeNames[$index])/**"
            }
        }
        if ($module.Name -eq 'web-app') {
            $javaArgs += '--spring.profiles.active=postgres'
            $javaArgs += "--medibee.gateway-url=http://127.0.0.1:$($modules[3].Port)"
        }
        $process = Start-Process -FilePath $java -ArgumentList $javaArgs -WindowStyle Hidden -WorkingDirectory $projectRoot -RedirectStandardOutput (Join-Path $runtime "$($module.Name).out.log") -RedirectStandardError (Join-Path $runtime "$($module.Name).err.log") -PassThru
        $record = @{ Name=$module.Name; Pid=$process.Id; Started=$process.StartTime.ToUniversalTime().ToString('o'); Jar=$jar }
        $started += $record
        $started | ConvertTo-Json -Depth 3 | Set-Content (Join-Path $runtime 'processes.json')
    }
    foreach ($module in $modules) {
        $healthy = $false
        for ($attempt=0; $attempt -lt 60; $attempt++) {
            try {
                $health = Invoke-RestMethod "http://127.0.0.1:$($module.Port)/actuator/health" -TimeoutSec 2
                if ($health.status -eq 'UP') { $healthy=$true; break }
            } catch { }
            Start-Sleep -Seconds 1
        }
        if (!$healthy) { throw "$($module.Name) failed readiness. See .runtime logs." }
        Write-Host "$($module.Name): UP on $($module.Port)"
    }
    Write-Host "MediBee (Supabase Postgres): http://localhost:$($modules[4].Port) | Live service checks: http://localhost:$($modules[4].Port)/system"
} catch {
    & (Join-Path $PSScriptRoot 'stop-local.ps1')
    throw
}
