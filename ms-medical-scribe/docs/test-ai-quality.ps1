$ErrorActionPreference='Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
$previousQualityKeyScribe=$env:GROQ_API_KEY
$secureQualityScribe=$null
try {
 $secureQualityScribe=Read-Host 'Cle Groq deja validee (saisie masquee ; ne pas creer une nouvelle cle)' -AsSecureString
 $env:GROQ_API_KEY=[System.Net.NetworkCredential]::new('', $secureQualityScribe).Password
 & .\mvnw.cmd -B -ntp compile dependency:build-classpath '-Dmdep.outputFile=target/runtime-classpath.txt'
 if($LASTEXITCODE -ne 0){throw 'Compilation du client impossible'}
 $qualityClasspathScribe=[IO.File]::ReadAllText((Join-Path (Get-Location) 'target/runtime-classpath.txt')).Trim()+';'+(Join-Path (Get-Location) 'target/classes')
 & java --class-path $qualityClasspathScribe docs/AiQualityCheck.java
 if($LASTEXITCODE -ne 0){throw 'Le controle IA n a pas abouti. Partagez uniquement les lignes QUALITY_, jamais la cle.'}
}
finally {
 if($secureQualityScribe){$secureQualityScribe.Dispose()}
 if($null -eq $previousQualityKeyScribe){Remove-Item Env:GROQ_API_KEY -ErrorAction SilentlyContinue}else{$env:GROQ_API_KEY=$previousQualityKeyScribe}
 $previousQualityKeyScribe=$null
}