<# Redémarre le service Notifications (scénario C : les messages en attente sont consommés). #>
$racine = Split-Path -Parent $PSScriptRoot

# Exécution Docker : on relance le conteneur consommateur.
$etat = docker ps -a --filter "name=santeplus-notifications" --format "{{.Names}}" 2>$null
if ($etat -eq "santeplus-notifications") {
    docker compose -f (Join-Path $racine "docker-compose.yml") start notification-service
    Write-Host "notification-service (conteneur) redémarré — les messages en attente vont être consommés." -ForegroundColor Green
    return
}

$nom = "notification-service"
$jar = Join-Path $racine "$nom\target\$nom-1.0.0.jar"

if (-not (Test-Path $jar)) { throw "JAR introuvable : $jar" }

Start-Process -FilePath "java" -ArgumentList "-jar", $jar `
    -WorkingDirectory (Join-Path $racine $nom) -WindowStyle Minimized

Write-Host "notification-service redémarré — les messages en attente dans" -ForegroundColor Green
Write-Host "notification.rendez-vous vont être consommés (idempotence sur eventId)."
