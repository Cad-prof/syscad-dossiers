$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $root '.env'

if (-not (Test-Path $envFile)) {
  throw "Copy .env.example to .env and configure it first: $envFile"
}

foreach ($line in Get-Content $envFile) {
  if ($line -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=(.*)$') {
    $name = $Matches[1]
    $value = $Matches[2].Trim().Trim('"').Trim("'")
    Set-Item "Env:$name" $value
  }
}

Set-Location $root
& (Join-Path $root 'mvnw.cmd') spring-boot:run
exit $LASTEXITCODE
