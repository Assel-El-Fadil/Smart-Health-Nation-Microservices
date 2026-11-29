<#
.SYNOPSIS
    Charge les données de démonstration idempotentes dans MySQL (ms-identite-ins)
    et/ou PostgreSQL (ms-facturation-amo) via docker compose exec.

.EXAMPLE
    .\seed\seed.ps1
    .\seed\seed.ps1 -Target MySql
    .\seed\seed.ps1 -Target Postgres
#>
param(
    [ValidateSet("All", "MySql", "Postgres")]
    [string]$Target = "All"
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent $PSScriptRoot

function Invoke-MySqlSeed {
    $composeDir = Join-Path $RepoRoot "ms-identite-ins"
    $sqlFile = Join-Path $PSScriptRoot "mysql\01-identite-ins-demo.sql"
    $dbUser = if ($env:DB_USERNAME) { $env:DB_USERNAME } else { "identity" }
    $dbPass = if ($env:DB_PASSWORD) { $env:DB_PASSWORD } else { "identity" }
    $dbName = if ($env:MYSQL_DATABASE) { $env:MYSQL_DATABASE } else { "identity_db" }

    Write-Host "[seed] MySQL ($dbName) via ms-identite-ins/docker-compose.yml..." -ForegroundColor Cyan
    Push-Location $composeDir
    try {
        Get-Content -Raw -Encoding UTF8 $sqlFile |
            docker compose exec -T -e "MYSQL_PWD=$dbPass" mysql mysql -u $dbUser $dbName
        if ($LASTEXITCODE -ne 0) {
            throw "Echec du seed MySQL (verifiez que docker compose up -d et Flyway ont tourne sur ms-identite-ins)."
        }
        Write-Host "[seed] MySQL OK." -ForegroundColor Green
    } finally {
        Pop-Location
    }
}

function Invoke-PostgresSeed {
    $composeDir = Join-Path $RepoRoot "ms-facturation-amo"
    $sqlFile = Join-Path $PSScriptRoot "postgres\01-facturation-amo-demo.sql"
    $dbUser = if ($env:DB_USERNAME) { $env:DB_USERNAME } else { "facturation" }
    $dbName = if ($env:POSTGRES_DB) { $env:POSTGRES_DB } else { "facturation_amo" }

    Write-Host "[seed] PostgreSQL ($dbName) via ms-facturation-amo/docker-compose.yml..." -ForegroundColor Cyan
    Push-Location $composeDir
    try {
        Get-Content -Raw -Encoding UTF8 $sqlFile |
            docker compose exec -T postgres psql -v ON_ERROR_STOP=1 -U $dbUser -d $dbName
        if ($LASTEXITCODE -ne 0) {
            throw "Echec du seed PostgreSQL (verifiez que docker compose up -d et Flyway V1/V10/V11 ont tourne sur ms-facturation-amo)."
        }
        Write-Host "[seed] PostgreSQL OK." -ForegroundColor Green
    } finally {
        Pop-Location
    }
}

if ($Target -eq "All" -or $Target -eq "MySql") {
    Invoke-MySqlSeed
}
if ($Target -eq "All" -or $Target -eq "Postgres") {
    Invoke-PostgresSeed
}
