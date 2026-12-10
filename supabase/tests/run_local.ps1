<#
.SYNOPSIS
  Corre las migraciones y los tests SQL en un Postgres temporal (no toca ningun servidor existente).
.DESCRIPTION
  Crea un cluster en %TEMP%, carga una imitacion minima de Supabase (tests/local/00_supabase_shim.sql),
  aplica supabase/migrations/*.sql en orden y ejecuta supabase/tests/*_test.sql. Al final borra todo.
  Requiere PostgreSQL instalado (initdb, pg_ctl y psql). Uso:  .\supabase\tests\run_local.ps1
  (Archivo en ASCII a proposito: Windows PowerShell 5.1 lee mal los acentos en UTF-8 sin BOM.)
#>
param(
    [string]$PgBin = 'C:\Program Files\PostgreSQL\18\bin',
    [int]$Port = 54329
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$data = Join-Path $env:TEMP ("patitahub-pgtest-" + [guid]::NewGuid().ToString('N').Substring(0, 8))
$psql = Join-Path $PgBin 'psql.exe'
$pgctl = Join-Path $PgBin 'pg_ctl.exe'
$failed = $false
$env:PGCLIENTENCODING = 'UTF8'   # los .sql estan en UTF-8 (acentos)

function Invoke-SqlFile([string]$file) {
    Write-Host "-> $(Resolve-Path -Relative $file)"
    & $psql -X -q -v ON_ERROR_STOP=1 -h localhost -p $Port -U postgres -d patitahub -f $file
    if ($LASTEXITCODE -ne 0) { throw "Fallo: $file" }
}

try {
    & (Join-Path $PgBin 'initdb.exe') -D $data -U postgres --auth=trust -E UTF8 --locale=C | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'initdb fallo' }

    # Start-Process: si se redirige la salida de pg_ctl, el servidor hereda el pipe y el script se cuelga.
    $start = Start-Process -FilePath $pgctl -NoNewWindow -PassThru -ArgumentList @(
        '-D', "`"$data`"", '-o', "`"-p $Port -c listen_addresses=localhost`"",
        '-l', "`"$(Join-Path $data 'log.txt')`"", '-w', 'start')
    $null = $start.Handle   # necesario para poder leer ExitCode en PowerShell 5.1
    $start.WaitForExit()
    if ($start.ExitCode -ne 0) { throw 'No arranco el Postgres temporal' }

    & $psql -X -q -h localhost -p $Port -U postgres -d postgres -c 'create database patitahub' | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo crear la base de prueba' }

    Push-Location $root
    Invoke-SqlFile 'supabase\tests\local\00_supabase_shim.sql'
    Get-ChildItem 'supabase\migrations\*.sql' | Sort-Object Name | ForEach-Object { Invoke-SqlFile $_.FullName }
    Get-ChildItem 'supabase\tests\*_test.sql' | Sort-Object Name | ForEach-Object { Invoke-SqlFile $_.FullName }
    Write-Host 'TESTS SQL: OK' -ForegroundColor Green
}
catch {
    $failed = $true
    Write-Host "TESTS SQL: FALLO - $($_.Exception.Message)" -ForegroundColor Red
}
finally {
    Pop-Location -ErrorAction SilentlyContinue
    & $pgctl -D $data -m fast -w stop | Out-Null
    Remove-Item -Recurse -Force $data -ErrorAction SilentlyContinue
}

if ($failed) { exit 1 }
