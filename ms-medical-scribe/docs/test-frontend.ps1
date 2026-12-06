$ErrorActionPreference='Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
& npm install --prefix target/local-preview --no-audit --no-fund --package-lock=false react react-dom esbuild vitest jsdom @testing-library/react @testing-library/user-event
if($LASTEXITCODE -ne 0){throw 'Installation outils de test impossible'}
& node target/local-preview/node_modules/vitest/vitest.mjs run --config frontend-integration/vitest.config.mjs
exit $LASTEXITCODE