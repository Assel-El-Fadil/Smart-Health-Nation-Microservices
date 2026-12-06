$ErrorActionPreference='Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
if(!(Test-Path 'target/local-preview/node_modules/esbuild')){
 & npm install --prefix target/local-preview --no-audit --no-fund --package-lock=false react react-dom esbuild
 if($LASTEXITCODE -ne 0){throw 'Installation des dependances impossible'}
}
& node frontend-integration/preview.cjs