$ErrorActionPreference = 'Stop'
$base = 'http://127.0.0.1:8015/api/v1/scribe/jobs'
$config = Invoke-RestMethod 'http://127.0.0.1:8015/api/v1/scribe/configuration'
if($config.aiMode -ne 'mock'){throw 'Ce script utilise un binaire fictif. En mode reel, enregistrez une voix fictive depuis le navigateur.'}
$job = Invoke-RestMethod -Method Post -Uri $base -ContentType 'application/json' -Body '{"patientIns":"INS-FICTIF-001","encounterId":"CONSULT-FICTIVE-001"}'
$url = "$base/$($job.id)"
$null = Invoke-RestMethod -Method Post -Uri "$url/recording-authorization" -ContentType 'application/json' -Body '{"confirmed":true}'
# Fichier multipart fictif en memoire : le STT mock ignore le contenu binaire.
$boundary = 'G5DemoBoundary'
$multipart = "--$boundary`r`nContent-Disposition: form-data; name=`"audio`"; filename=`"demo.webm`"`r`nContent-Type: audio/webm`r`n`r`nAUDIO-FICTIF-POUR-MOCK`r`n--$boundary--`r`n"
$null = Invoke-RestMethod -Method Post -Uri "$url/audio" -ContentType "multipart/form-data; boundary=$boundary" -Body $multipart
$null = Invoke-RestMethod -Method Put -Uri "$url/transcription" -ContentType 'application/json' -Body '{"text":"Consultation fictive : fatigue depuis trois jours, a evaluer par le medecin."}'
$null = Invoke-RestMethod -Method Post -Uri "$url/structure"
$null = Invoke-RestMethod -Method Put -Uri "$url/draft" -ContentType 'application/json' -Body '{"motif":"Suivi fictif","observations":"Fatigue rapportee dans un scenario fictif","evaluation":"Evaluation de demonstration","plan":"Plan fictif relu par le medecin"}'
$validated = Invoke-RestMethod -Method Post -Uri "$url/validate" -ContentType 'application/json' -Body '{"confirmed":true}'
Write-Output "Validation : $($validated.status), par $($validated.validatedBy) a $($validated.validatedAt)"
$published = Invoke-RestMethod -Method Post -Uri "$url/publish"
Write-Output "Publication : $($published.status) - SIMULATION UNIQUEMENT, aucun DPI reel. Job : $($job.id)"