<#
  Démarrage complet de l'environnement SantéPlus.
  Ordre : build → Eureka → services métier → notifications → composite → passerelle.
  Usage :  .\scripts\demarrer.ps1            (build + démarrage)
           .\scripts\demarrer.ps1 -SansBuild (démarrage seul)
#>
param([switch]$SansBuild)

$ErrorActionPreference = "Stop"
$racine = Split-Path -Parent $PSScriptRoot

function Attendre-Port($port, $timeoutSec = 90) {
    $debut = Get-Date
    while (((Get-Date) - $debut).TotalSeconds -lt $timeoutSec) {
        try {
            $c = New-Object System.Net.Sockets.TcpClient
            $c.Connect("127.0.0.1", $port)
            $c.Close()
            return $true
        } catch { Start-Sleep -Milliseconds 700 }
    }
    return $false
}

function Demarrer-Module([string]$nom) {
    $dossier = Join-Path $racine $nom
    $jar = Join-Path $dossier "target\$nom-1.0.0.jar"
    if (-not (Test-Path $jar)) { throw "JAR introuvable : $jar  (lancez d'abord le build)" }
    Start-Process -FilePath "java" -ArgumentList "-jar", $jar `
        -WorkingDirectory $dossier -WindowStyle Minimized
    Write-Host "  + $nom" -ForegroundColor Green
}

if (-not $SansBuild) {
    Write-Host "Build des 7 modules..." -ForegroundColor Cyan
    Push-Location $racine
    mvn -q -DskipTests package
    if ($LASTEXITCODE -ne 0) { Pop-Location; throw "Échec du build Maven." }
    Pop-Location
}

# RabbitMQ doit être disponible avant notification-service.
if (-not (Attendre-Port 5672 5)) {
    Write-Warning "RabbitMQ (5672) introuvable — lancez : docker run -d --name rabbitmq-tp -p 5672:5672 -p 15672:15672 rabbitmq:3-management"
}

Write-Host "Démarrage des services..." -ForegroundColor Cyan
Demarrer-Module "eureka-server"
if (-not (Attendre-Port 8761)) { throw "Eureka (8761) n'a pas démarré." }

Demarrer-Module "patient-service"
Demarrer-Module "praticien-service"
Demarrer-Module "rendezvous-service"
Demarrer-Module "notification-service"
Demarrer-Module "composite-service"

Write-Host "Attente de l'enregistrement des services dans Eureka..." -ForegroundColor Cyan
Start-Sleep -Seconds 12

Demarrer-Module "api-gateway"
if (-not (Attendre-Port 8080 120)) { throw "Passerelle (8080) n'a pas démarré." }

Write-Host ""
Write-Host "Environnement prêt :" -ForegroundColor Green
Write-Host "  Interface Web    http://localhost:8080"
Write-Host "  Eureka           http://localhost:8761/eureka"
Write-Host "  RabbitMQ         http://localhost:15672   (tp/tp2026)"
Write-Host ""
Write-Host "Comptes : secretariat/demo  ·  alice.dupont@example.fr/demo" -ForegroundColor Yellow
