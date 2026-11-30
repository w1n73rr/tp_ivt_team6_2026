# Disposable PostgreSQL; never reads a developer .env or logs HTTP credentials.
$ErrorActionPreference = 'Stop'
$passwordBackendRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$passwordContainer = 'ty3-password-check-' + [guid]::NewGuid().ToString('N').Substring(0, 8)
$passwordCreated = $false
$passwordEnvironment = @{}
foreach ($passwordVariable in @('TEST_DATABASE_URL', 'TEST_DATABASE_USERNAME', 'TEST_DATABASE_PASSWORD')) {
    $passwordEnvironment[$passwordVariable] = [Environment]::GetEnvironmentVariable($passwordVariable, 'Process')
}
try {
    docker run -d --name $passwordContainer -e POSTGRES_DB=password_test -e POSTGRES_USER=password_test -e POSTGRES_PASSWORD=synthetic-test-only -p 127.0.0.1::5432 postgres:16-alpine
    if ($LASTEXITCODE -ne 0) { throw 'Start Docker Desktop and retry.' }
    $passwordCreated = $true
    $passwordReady = $false
    for ($passwordAttempt = 0; $passwordAttempt -lt 30; $passwordAttempt++) {
        docker exec $passwordContainer pg_isready -U password_test -d password_test 2>$null | Out-Null
        if ($LASTEXITCODE -eq 0) { $passwordReady = $true; break }
        Start-Sleep -Seconds 1
    }
    if (-not $passwordReady) { throw 'Disposable PostgreSQL did not become ready.' }
    $passwordBinding = docker port $passwordContainer 5432/tcp
    if ($LASTEXITCODE -ne 0 -or $passwordBinding -notmatch '^127\.0\.0\.1:(\d+)$') {
        throw 'Could not discover PostgreSQL port.'
    }
    $env:TEST_DATABASE_URL = 'jdbc:postgresql://127.0.0.1:' + $Matches[1] + '/password_test'
    $env:TEST_DATABASE_USERNAME = 'password_test'
    $env:TEST_DATABASE_PASSWORD = 'synthetic-test-only'
    Push-Location -LiteralPath $passwordBackendRoot
    try {
        & .\gradlew.bat test --tests '*PasswordServiceTest' --tests '*Jwt*Test' --tests '*UserControllerTest' --tests '*GeneratedApiContractTest' --tests '*GenerationWebSocketRevocationTest' --tests '*PasswordIntegrationTest' bootJar --rerun-tasks
        if ($LASTEXITCODE -ne 0) { throw 'Password checks failed. See backend/build/reports/tests/test/index.html.' }
    } finally { Pop-Location }
} finally {
    foreach ($passwordVariable in $passwordEnvironment.Keys) {
        [Environment]::SetEnvironmentVariable($passwordVariable, $passwordEnvironment[$passwordVariable], 'Process')
    }
    if ($passwordCreated) {
        docker rm -f -v $passwordContainer
        if ($LASTEXITCODE -ne 0) { Write-Warning "Could not remove disposable container: $passwordContainer" }
    }
}
