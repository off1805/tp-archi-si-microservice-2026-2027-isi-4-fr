<#
  Scénario C — interrompre le service Notifications.
  Arrête UNIQUEMENT le consommateur (port 8084) : RabbitMQ reste disponible,
  les messages publiés ensuite restent en attente dans la file.
#>
# Exécution Docker : on arrête uniquement le conteneur consommateur.
if ((docker ps --filter "name=santeplus-notifications" --format "{{.Names}}" 2>$null) -eq "santeplus-notifications") {
    docker compose -f (Join-Path (Split-Path -Parent $PSScriptRoot) "docker-compose.yml") stop notification-service
    Write-Host "notification-service (conteneur) arrêté — RabbitMQ reste actif." -ForegroundColor Yellow
    Write-Host "Console http://localhost:15672 (tp / tp2026) → Queues → notification.rendez-vous → Get messages"
    Write-Host "Puis redémarrez : .\scripts\demarrer-notifications.ps1" -ForegroundColor Cyan
    return
}

$connexions = Get-NetTCPConnection -LocalPort 8084 -State Listen -ErrorAction SilentlyContinue
foreach ($c in $connexions) {
    try {
        $proc = Get-Process -Id $c.OwningProcess -ErrorAction Stop
        if ($proc.ProcessName -like "*java*") {
            Stop-Process -Id $c.OwningProcess -Force
            Write-Host "notification-service arrêté (consommateur hors service)." -ForegroundColor Yellow
        }
    } catch { }
}

Write-Host ""
Write-Host "RabbitMQ est toujours actif. Vérification dans la console http://localhost:15672 :" -ForegroundColor Cyan
Write-Host "  Queues → notification.rendez-vous → Get messages"
Write-Host ""
Write-Host "Enchaînez avec : .\scripts\scenarios.ps1 -Scenario A" -ForegroundColor Cyan
Write-Host "Puis redémarrez : .\scripts\demarrer-notifications.ps1" -ForegroundColor Cyan
