param([ValidateSet('mock','real')][string]$AiMode='mock')
$ErrorActionPreference='Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
$env:SPRING_PROFILES_ACTIVE='local'
$env:SCRIBE_AI_MODE=$AiMode
try {
 $env:SCRIBE_DB_USER=Read-Host 'Utilisateur MySQL [root par defaut : Entree]'
 if([string]::IsNullOrWhiteSpace($env:SCRIBE_DB_USER)){$env:SCRIBE_DB_USER='root'}
 $password=Read-Host 'Mot de passe MySQL (Entree si vide)' -AsSecureString
 $env:SCRIBE_DB_PASSWORD=[System.Net.NetworkCredential]::new('', $password).Password
 if($AiMode -eq 'real'){
  $key=Read-Host 'Cle Groq privee (saisie masquee, ne pas coller dans le chat)' -AsSecureString
  $keyTextScribe=[System.Net.NetworkCredential]::new('', $key).Password.Trim()
  foreach($passScribe in 1..2){$keyTextScribe=$keyTextScribe.Trim([char[]]@([char]34,[char]39)).Trim();$keyTextScribe=$keyTextScribe -replace '^(?i:Bearer)\s+','';$keyTextScribe=$keyTextScribe.Trim()}
  $env:GROQ_API_KEY=$keyTextScribe
  if([string]::IsNullOrWhiteSpace($env:GROQ_API_KEY)){throw 'GROQ_API_KEY est obligatoire en mode reel'}
  if($keyTextScribe -match '\s'){throw 'La cle contient des espaces internes : collez uniquement sa valeur.'}
  Write-Host 'Verification Groq avec la configuration Java qui sera transmise au serveur...'
  & .\mvnw.cmd -B -ntp dependency:build-classpath '-Dmdep.outputFile=target/runtime-classpath.txt'
  if($LASTEXITCODE -ne 0){throw 'Verification impossible : classpath Java indisponible. Le serveur existant est conserve.'}
  $classpathScribe=[IO.File]::ReadAllText((Join-Path (Get-Location) 'target/runtime-classpath.txt')).Trim()
  & java --class-path $classpathScribe docs/GroqConnectionCheck.java
  if($LASTEXITCODE -ne 0){throw 'Verification Groq refusee. Le serveur existant est conserve. Aucun redemarrage avec une configuration non verifiee.'}
  Write-Host 'Groq Java HTTP 200 : demarrage avec cette meme cle verifiee.'
 }
 # Collect and validate configuration BEFORE stopping the existing backend.
 $listener=Get-NetTCPConnection -State Listen -LocalPort 8015 -ErrorAction SilentlyContinue | Select-Object -First 1
 if($listener){
  $running=Get-CimInstance Win32_Process -Filter "ProcessId = $($listener.OwningProcess)"
  if($running.CommandLine -notlike '*com.g5.scribe.MedicalScribeApplication*'){throw 'Port 8015 occupe par un autre programme'}
  Stop-Process -Id $listener.OwningProcess
 }
 [IO.Directory]::CreateDirectory((Join-Path (Get-Location) 'target')) | Out-Null
 Write-Host "Demarrage backend en mode $AiMode. Attendez Started MedicalScribeApplication."
 Write-Host 'Les messages de demarrage sont conserves dans target/local-run.log.'
 & cmd.exe /d /c '.\mvnw.cmd -B -ntp spring-boot:run 2>&1' | Tee-Object -FilePath 'target/local-run.log'
 if($LASTEXITCODE -ne 0){throw 'Le backend ne demarre pas. Consultez target/local-run.log (ne partagez aucun secret).'}
}
finally {
 $keyTextScribe=$null
 if($key){$key.Dispose()}
 Remove-Item Env:GROQ_API_KEY -ErrorAction SilentlyContinue
 Remove-Item Env:SCRIBE_DB_PASSWORD -ErrorAction SilentlyContinue
}