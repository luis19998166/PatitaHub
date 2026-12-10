<#
.SYNOPSIS
  Aplica migraciones en el proyecto de Supabase por la Management API (sin abrir el panel).
.DESCRIPTION
  Lee de local.properties (nunca de Git):
    SUPABASE_URL           -> https://<ref>.supabase.co (ya existe)
    SUPABASE_ACCESS_TOKEN  -> token personal: supabase.com/dashboard/account/tokens
  Uso:  .\supabase\apply_remote.ps1 0005_mascotas 0006_reportes
  Cada archivo se manda entero en una sola consulta (si falla, la migracion no queda a medias
  porque el archivo corre como un bloque). Despues de aplicarla, correr su test en el SQL Editor o
  con -Test, que manda supabase/tests/<nombre>_test.sql (termina en ROLLBACK, no deja datos).
  (Archivo en ASCII a proposito: Windows PowerShell 5.1 lee mal los acentos en UTF-8 sin BOM.)
#>
param(
    [Parameter(Mandatory = $true, ValueFromRemainingArguments = $true)][string[]]$Names,
    [switch]$Test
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

function Invoke-RemoteSql([string]$file) {
    $sql = [System.IO.File]::ReadAllText($file, [System.Text.Encoding]::UTF8)
    $body = [System.Text.Encoding]::UTF8.GetBytes((@{ query = $sql } | ConvertTo-Json -Compress))
    $resp = Invoke-WebRequest -UseBasicParsing -Method Post `
        -Uri "https://api.supabase.com/v1/projects/$ref/database/query" `
        -Headers @{ Authorization = "Bearer $($props.SUPABASE_ACCESS_TOKEN)" } `
        -ContentType 'application/json; charset=utf-8' -Body $body
    $text = [System.Text.Encoding]::UTF8.GetString($resp.RawContentStream.ToArray())
    Write-Host "OK $([System.IO.Path]::GetFileName($file)): $text"
}

foreach ($name in $Names) {
    $migration = Join-Path $root "supabase\migrations\$name.sql"
    if (-not (Test-Path $migration)) { throw "No existe $migration" }
    if ($Test) {
        Invoke-RemoteSql (Join-Path $root "supabase\tests\$($name)_test.sql")
    } else {
        Invoke-RemoteSql $migration
    }
}
