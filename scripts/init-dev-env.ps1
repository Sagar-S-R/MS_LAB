$ErrorActionPreference = "Stop"
$envPath = Join-Path (Split-Path -Parent $PSScriptRoot) ".env"

if (Test-Path -LiteralPath $envPath) {
    throw ".env already exists. It was left unchanged."
}

function New-Base64Secret {
    $bytes = New-Object byte[] 32
    $generator = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try {
        $generator.GetBytes($bytes)
    }
    finally {
        $generator.Dispose()
    }
    return [Convert]::ToBase64String($bytes)
}

$values = @(
    "DATABASE_PASSWORD=$(New-Base64Secret)"
    "JWT_SECRET_BASE64=$(New-Base64Secret)"
    "RABBITMQ_USERNAME=ticketapp"
    "RABBITMQ_PASSWORD=$(New-Base64Secret)"
)
Set-Content -LiteralPath $envPath -Value $values -Encoding ASCII
Write-Output "Generated local credentials in .env. Keep this file private; it is git-ignored."
