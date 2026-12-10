<#
.SYNOPSIS
  Corre un archivo SQL en el proyecto de Supabase por la Management API (D-030).
.DESCRIPTION
  Usa SUPABASE_URL y SUPABASE_ACCESS_TOKEN de local.properties.
  -DryRun cambia el "commit;" final por "rollback;" (el archivo tiene que abrir con begin;).
  Uso:  .\supabase\run_sql.ps1 supabase\seed\seed_demo.sql [-DryRun]
  (ASCII a proposito: Windows PowerShell 5.1 lee mal los acentos en UTF-8 sin BOM.)
#>
param(
    [Parameter(Mandatory = $true)][string]$File,
    [switch]$DryRun
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$props = @{}
Get-Content (Join-Path $root 'local.properties') | ForEach-Object {
    if ($_ -match '^\s*([A-Z_]+)\s*=\s*(.*)$') { $props[$Matches[1]] = $Matches[2].Trim() }
}
if (-not $props.SUPABASE_ACCESS_TOKEN) { throw 'Falta SUPABASE_ACCESS_TOKEN en local.properties' }
if ($props.SUPABASE_URL -notmatch 'https://([a-z0-9]+)\.supabase\.co') { throw 'SUPABASE_URL invalida' }
$ref = $Matches[1]

$path = (Resolve-Path $File).Path
$sql = [System.IO.File]::ReadAllText($path, [System.Text.Encoding]::UTF8)
if ($DryRun) {
    if ($sql -notmatch '(?m)^commit;\s*$') { throw 'Para -DryRun el archivo tiene que terminar con commit;' }
    $sql = $sql -replace '(?m)^commit;\s*$', 'rollback;'
}
$body = [System.Text.Encoding]::UTF8.GetBytes((@{ query = $sql } | ConvertTo-Json -Compress))
try {
    $resp = Invoke-WebRequest -UseBasicParsing -Method Post `
        -Uri "https://api.supabase.com/v1/projects/$ref/database/query" `
        -Headers @{ Authorization = "Bearer $($props.SUPABASE_ACCESS_TOKEN)" } `
        -ContentType 'application/json; charset=utf-8' -Body $body
    Write-Output ([System.Text.Encoding]::UTF8.GetString($resp.RawContentStream.ToArray()))
} catch {
    if ($_.ErrorDetails) { Write-Output "ERROR: $($_.ErrorDetails.Message)" } else { throw }
    exit 1
}
