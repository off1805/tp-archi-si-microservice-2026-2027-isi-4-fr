<#
  Vérification de la règle métier : deux réservations simultanées sur un même
  créneau → un HTTP 201 et un HTTP 409, et cela même si plusieurs instances de
  rendezvous-service tournent (la protection est en base, pas dans la JVM).

  Usage :
      .\scripts\concurrent.ps1                    # 1 instance
      .\scripts\concurrent.ps1 -Instances 2       # après avoir lancé une 2e instance sur le port 8086
#>
param([int]$Instances = 1)

$ErrorActionPreference = "Stop"
$G = "http://localhost:8080"

if ($Instances -gt 1) {
    $racine = Split-Path -Parent $PSScriptRoot
    $jar = Join-Path $racine "rendezvous-service\target\rendezvous-service-1.0.0.jar"
    Write-Host "Démarrage de $Instances instances de rendezvous-service..." -ForegroundColor Cyan
    for ($i = 1; $i -lt $Instances; $i++) {
        $port = 8085 + $i          # 8086, 8087...
        Start-Process -FilePath "java" -ArgumentList "-jar", $jar, "--server.port=$port" `
            -WorkingDirectory (Join-Path $racine "rendezvous-service") -WindowStyle Minimized
        Write-Host "  + instance $i sur le port $port" -ForegroundColor Green
    }
    Start-Sleep -Seconds 15
}

$tok = (Invoke-RestMethod -Method Post -Uri "$G/api/auth/login" -ContentType "application/json" `
        -Body '{"identifiant":"secretariat","motDePasse":"demo"}').token
$H = @{ Authorization = "Bearer $tok" }

$libres = Invoke-RestMethod -Uri "$G/api/creneaux?statut=LIBRE" -Headers $H
if (-not $libres -or $libres.Count -eq 0) { throw "Aucun créneau libre." }
$creneau = $libres[0]
Write-Host "Créneau cible : #$($creneau.id)  $($creneau.date) $($creneau.heure)" -ForegroundColor White

# 8 requêtes simultanées, toutes sur le même créneau
$corps = @{ patientId = 1; creneauId = $creneau.id; motif = "Concurrent" } | ConvertTo-Json
$jobs = 1..8 | ForEach-Object {
    Start-Job -ScriptBlock {
        param($uri, $corps, $token, $index)
        try {
            $r = Invoke-RestMethod -Method Post -Uri $uri -ContentType "application/json" `
                    -Body $corps -Headers @{ Authorization = "Bearer $token" }
            "#$index → HTTP 201  $($r.reference)"
        } catch {
            $code = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode } else { 0 }
            "#$index → HTTP $code"
        }
    } -ArgumentList "$G/api/rendez-vous", $corps, $tok, $_
}

$resultats = $jobs | Wait-Job | Receive-Job
$jobs | Remove-Job

Write-Host ""
$resultats | Sort-Object | ForEach-Object {
    $couleur = if ($_ -match "201") { "Green" } elseif ($_ -match "409") { "Yellow" } else { "Red" }
    Write-Host "  $_" -ForegroundColor $couleur
}

$succes = ($resultats | Where-Object { $_ -match "201" }).Count
$conflit = ($resultats | Where-Object { $_ -match "409" }).Count
Write-Host ""
Write-Host "  $succes confirmation(s), $conflit conflit(s) attendu(s) : 1 et 7." -ForegroundColor Cyan
