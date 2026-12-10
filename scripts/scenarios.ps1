<#
  Exécution des scénarios de démonstration A, B et C du TP.

      .\scripts\scenarios.ps1 -Scenario A   # Réserver puis consulter
      .\scripts\scenarios.ps1 -Scenario B   # Conflit 409 puis annulation puis nouvelle réservation
      .\scripts\scenarios.ps1 -Scenario C   # Aide-mémoire du scénario Notifications

  Toutes les requêtes passent par la passerelle (http://localhost:8080).
#>
param(
    [ValidateSet("A", "B", "C")]
    [string]$Scenario = "A"
)

$ErrorActionPreference = "Stop"
$G = "http://localhost:8080"

function Lire-Reponse([scriptblock]$action) {
    try {
        $r = & $action
        return @{ Ok = $true; Code = 200; Corps = $r }
    } catch {
        $resp = $_.Exception.Response
        $code = if ($resp) { [int]$resp.StatusCode } else { 0 }
        $message = ""
        try {
            $stream = $resp.GetResponseStream()
            $reader = New-Object System.IO.StreamReader($stream)
            $message = $reader.ReadToEnd()
        } catch { }
        return @{ Ok = $false; Code = $code; Corps = $message }
    }
}

function Obtenir-Token([string]$identifiant = "secretariat") {
    $corps = @{ identifiant = $identifiant; motDePasse = "demo" } | ConvertTo-Json
    $r = Invoke-RestMethod -Method Post -Uri "$G/api/auth/login" -ContentType "application/json" -Body $corps
    return $r.token
}

function Titre([string]$t) {
    Write-Host ""
    Write-Host ("=" * 68) -ForegroundColor DarkGray
    Write-Host "  $t" -ForegroundColor Cyan
    Write-Host ("=" * 68) -ForegroundColor DarkGray
}

switch ($Scenario) {

    # ==================================================================== A
    "A" {
        Titre "SCÉNARIO A — Réserver puis consulter"
        $token = Obtenir-Token
        $H = @{ Authorization = "Bearer $token" }

        $libres = Invoke-RestMethod -Uri "$G/api/creneaux?statut=LIBRE" -Headers $H
        if (-not $libres -or $libres.Count -eq 0) { throw "Aucun créneau libre : réinitialisez la base (supprimez patient-service/data et praticien-service/data)." }
        $creneau = $libres[0]
        Write-Host "`n1. Créneau libre choisi : #$($creneau.id)  $($creneau.date) $($creneau.heure)  Dr $($creneau.praticien.nom)" -ForegroundColor White

        $corps = @{ patientId = 1; creneauId = $creneau.id; motif = "Contrôle annuel" } | ConvertTo-Json
        $r = Invoke-RestMethod -Method Post -Uri "$G/api/rendez-vous" -Headers $H -ContentType "application/json" -Body $corps
        Write-Host "2. Réservation : HTTP 201  →  référence $($r.reference)  [ $($r.statut) ]" -ForegroundColor Green

        Write-Host "`n3. Tableau de bord du patient (service composite) :" -ForegroundColor White
        $tab = Invoke-RestMethod -Uri "$G/api/tableau-de-bord/patients/1" -Headers $H
        $tab.prochainsRendezVous | ForEach-Object {
            Write-Host ("   - {0}  {1} {2}  Dr {3}" -f $_.reference, $_.creneau.date, $_.creneau.heure, $_.praticien.nom)
        }
        Write-Host "   sources : $($tab.sources | ConvertTo-Json -Compress)"

        Write-Host "`n4. Notification (RabbitMQ → notification-service) :" -ForegroundColor White
        Start-Sleep -Seconds 4
        $journal = Invoke-RestMethod -Uri "$G/api/notifications/journal" -Headers $H
        if ($journal.Count -eq 0) {
            Write-Host "   (journal vide — vérifiez que RabbitMQ tourne et que notification-service est démarré)" -ForegroundColor Yellow
        } else {
            $journal | Select-Object -First 3 | ForEach-Object {
                Write-Host "   - [$($_.destinataire)] $($_.sujet)" -ForegroundColor Green
            }
        }
        Write-Host "`nScénario A terminé." -ForegroundColor Green
    }

    # ==================================================================== B
    "B" {
        Titre "SCÉNARIO B — Conflit 409, annulation, nouvelle réservation"
        $token = Obtenir-Token
        $H = @{ Authorization = "Bearer $token" }

        $libres = Invoke-RestMethod -Uri "$G/api/creneaux?statut=LIBRE" -Headers $H
        if (-not $libres -or $libres.Count -eq 0) { throw "Aucun créneau libre disponible." }
        $creneau = $libres[0]
        Write-Host "`n1. Deux réservations SIMULTANÉES sur le créneau #$($creneau.id) ($($creneau.date) $($creneau.heure))" -ForegroundColor White

        $corpsA = @{ patientId = 1; creneauId = $creneau.id; motif = "Patient A" } | ConvertTo-Json
        $corpsB = @{ patientId = 2; creneauId = $creneau.id; motif = "Patient B" } | ConvertTo-Json
        $uri = "$G/api/rendez-vous"

        $scriptBloc = {
            param($uri, $corps, $token)
            try {
                $r = Invoke-RestMethod -Method Post -Uri $uri -ContentType "application/json" `
                        -Body $corps -Headers @{ Authorization = "Bearer $token" }
                "201 $($r.reference) $($r.statut)"
            } catch {
                $code = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode } else { 0 }
                $msg = ""
                try {
                    $stream = $_.Exception.Response.GetResponseStream()
                    $reader = New-Object System.IO.StreamReader($stream)
                    $msg = $reader.ReadToEnd()
                } catch { }
                "$code $msg"
            }
        }

        $jobs = @()
        $jobs += Start-Job -ScriptBlock $scriptBloc -ArgumentList $uri, $corpsA, $token
        $jobs += Start-Job -ScriptBlock $scriptBloc -ArgumentList $uri, $corpsB, $token

        $resultats = $jobs | Wait-Job | Receive-Job
        $jobs | Remove-Job

        $codes = @()
        foreach ($res in $resultats) {
            $code = 0
            if ($res -match '^\s*(\d{3})\s') { $code = [int]$Matches[1] }
            $codes += $code
            $couleur = switch ($code) { 201 { "Green" } 409 { "Yellow" } default { "Red" } }
            Write-Host "   → HTTP $code  $($res.Substring([Math]::Min(3, $res.Length)))" -ForegroundColor $couleur
        }
        $conflit = $codes -contains 409
        $succes = $codes -contains 201
        Write-Host ("2. Résultat : {0} succès (201), {1} conflit (409) — {2}" -f `
            ($codes -eq 201).Count, ($codes -eq 409).Count,
            $(if ($succes -and $conflit) { "OBJECTIF ATTEINT" } else { "VÉRIFIER : un 201 et un 409 sont attendus" })) `
            -ForegroundColor $(if ($succes -and $conflit) { "Green" } else { "Yellow" })

        # Identification du rendez-vous confirmé
        $rdvs = Invoke-RestMethod -Uri "$G/api/rendez-vous?statut=CONFIRME" -Headers $H
        $rdv = $rdvs | Where-Object { $_.creneauId -eq $creneau.id } | Select-Object -First 1
        if ($rdv) {
            Write-Host "`n3. Annulation du rendez-vous $($rdv.reference) → le créneau est libéré" -ForegroundColor White
            $annule = Invoke-RestMethod -Method Delete -Uri "$G/api/rendez-vous/$($rdv.id)" -Headers $H
            Write-Host "   HTTP 200 → statut $($annule.statut)" -ForegroundColor Green
        }

        Write-Host "`n4. Nouvelle réservation du MÊME créneau :" -ForegroundColor White
        $corps2 = @{ patientId = 2; creneauId = $creneau.id; motif = "Après annulation" } | ConvertTo-Json
        try {
            $r2 = Invoke-RestMethod -Method Post -Uri "$G/api/rendez-vous" -Headers $H -ContentType "application/json" -Body $corps2
            Write-Host "   HTTP 201 → $($r2.reference) : le créneau est bien redevenu libre." -ForegroundColor Green
        } catch {
            Write-Host "   Échec : $($_.Exception.Message)" -ForegroundColor Red
        }
        Write-Host "`nScénario B terminé." -ForegroundColor Green
    }

    # ==================================================================== C
    "C" {
        Titre "SCÉNARIO C — Interrompre Notifications"
        Write-Host @"
  1. Arrêter le consommateur (RabbitMQ reste actif) :
        .\scripts\arreter-notifications.ps1

  2. Confirmer un rendez-vous (le message est publié mais personne ne le consomme) :
        .\scripts\scenarios.ps1 -Scenario A

  3. Constater le message en attente dans RabbitMQ :
        http://localhost:15672  →  Queues  →  notification.rendez-vous  →  Get messages
        (ou : rabbitmqctl list_queues name messages)

  4. Redémarrer Notifications :
        .\scripts\demarrer-notifications.ps1

  5. Vérifier que le message est consommé ET envoyé UNE SEULE fois
     (la table evenement_traite refuse les doublons d'eventId) :
        .\scripts\scenarios.ps1 -Scenario A     puis ouvrir l'onglet Notifications

  Différence REST / asynchrone à observer : avec Notifications arrêté, la
  RÉUSSITE de la réservation (REST) n'est pas affectée — seul l'envoi est retardé.
"@ -ForegroundColor White
    }
}
