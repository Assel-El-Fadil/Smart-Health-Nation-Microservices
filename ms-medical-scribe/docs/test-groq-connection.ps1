$ErrorActionPreference='Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
Add-Type -AssemblyName System.Net.Http
$previousKeyScribe=$env:GROQ_API_KEY
$clientScribe=$null
try {
 $secureScribe=Read-Host 'Collez la cle Groq pour ce diagnostic uniquement (saisie masquee)' -AsSecureString
 $keyScribe=[System.Net.NetworkCredential]::new('', $secureScribe).Password.Trim()
 foreach($passScribe in 1..2){$keyScribe=$keyScribe.Trim([char[]]@([char]34,[char]39)).Trim();$keyScribe=$keyScribe -replace '^(?i:Bearer)\s+','';$keyScribe=$keyScribe.Trim()}
 if([string]::IsNullOrWhiteSpace($keyScribe) -or $keyScribe -match '\s'){throw 'Collez seulement la cle, pas une commande curl ou un texte explicatif.'}
 $env:GROQ_API_KEY=$keyScribe
 $clientScribe=[Net.Http.HttpClient]::new();$clientScribe.Timeout=[TimeSpan]::FromSeconds(20)
 $clientScribe.DefaultRequestHeaders.Authorization=[Net.Http.Headers.AuthenticationHeaderValue]::new('Bearer',$keyScribe)
 $responseScribe=$clientScribe.GetAsync('https://api.groq.com/openai/v1/models').GetAwaiter().GetResult()
 $statusScribe=[int]$responseScribe.StatusCode
 Write-Host "TEST DIRECT GROQ : HTTP $statusScribe"
 if($statusScribe -eq 401){Write-Host 'Groq refuse aussi cette valeur en dehors de Medical Scribe. Le refus ne vient pas de la dictee ni du formulaire.';exit 2}
 if($statusScribe -eq 403){Write-Host 'Groq refuse les permissions de ce compte/projet. Le test ne prouve pas que la cle est incorrecte.';exit 2}
 if($statusScribe -ne 200){Write-Host 'Reponse fournisseur ou reseau inattendue. Communiquez seulement ce code HTTP, jamais la cle.';exit 2}
 Write-Host 'La valeur saisie est acceptee directement par Groq.'
 if(!(Test-Path 'target/runtime-classpath.txt')){
  & .\mvnw.cmd -B -ntp dependency:build-classpath '-Dmdep.outputFile=target/runtime-classpath.txt'
  if($LASTEXITCODE -ne 0){throw 'Classpath Java indisponible'}
 }
 $classpathScribe=[IO.File]::ReadAllText((Join-Path (Get-Location) 'target/runtime-classpath.txt')).Trim()
 & java --class-path $classpathScribe docs/GroqConnectionCheck.java
 if($LASTEXITCODE -ne 0){Write-Host 'Le test Java/Spring echoue alors que le test direct reussit : verifier l URL, le reseau et la configuration Java.';exit 3}
 Write-Host 'DIRECT ET JAVA OK. Si le serveur actif renvoie encore AI_AUTH, il faut le relancer avec cette valeur : son ancienne configuration ne correspond pas au test.'
 Write-Host 'Aucun audio ni texte clinique envoye. Aucune cle sauvegardee.'
}
finally {
 if($clientScribe){$clientScribe.Dispose()}
 if($secureScribe){$secureScribe.Dispose()}
 if($null -eq $previousKeyScribe){Remove-Item Env:GROQ_API_KEY -ErrorAction SilentlyContinue}else{$env:GROQ_API_KEY=$previousKeyScribe}
 $keyScribe=$null;$previousKeyScribe=$null
}