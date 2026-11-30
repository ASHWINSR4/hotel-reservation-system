# Frees port 8080, then starts the app with the "dev" profile (in-memory H2 database).
# Usage, from the project root:  .\run-dev.ps1

# Stop whatever is listening on port 8080. One process can listen more than once (IPv4 and IPv6).
$owners = Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue |
    Select-Object -ExpandProperty OwningProcess -Unique

if (-not $owners) {
    Write-Host "Port 8080 is already free."
}
foreach ($id in $owners) {
    $name = (Get-Process -Id $id -ErrorAction SilentlyContinue).ProcessName
    Stop-Process -Id $id -Force -ErrorAction SilentlyContinue
    # Give it a moment to exit, then report what really happened.
    Wait-Process -Id $id -Timeout 10 -ErrorAction SilentlyContinue
    if (Get-Process -Id $id -ErrorAction SilentlyContinue) {
        Write-Warning "Could not stop $name (PID $id) on port 8080. Try an administrator PowerShell."
    } else {
        Write-Host "Stopped $name (PID $id), which was using port 8080."
    }
}

# Run from the project root (where this script is), then return to the folder you started in.
Push-Location $PSScriptRoot
try {
    .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
} finally {
    Pop-Location
}
