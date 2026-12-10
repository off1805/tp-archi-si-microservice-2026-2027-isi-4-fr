<# Arrêt de tous les services SantéPlus (libère les ports 8761 et 8080-8085). #>
$ports = 8761, 8080, 8081, 8082, 8083, 8084, 8085
$arret = 0

foreach ($p in $ports) {
    $connexions = Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue
    foreach ($c in $connexions) {
        try {
            $proc = Get-Process -Id $c.OwningProcess -ErrorAction Stop
            if ($proc.ProcessName -like "*java*") {
                Stop-Process -Id $c.OwningProcess -Force
                Write-Host "  - $($proc.ProcessName) (port $p)" -ForegroundColor Yellow
                $arret++
            }
        } catch { }
    }
}

if ($arret -eq 0) { Write-Host "Aucun service en cours d'exécution." }
else { Write-Host "$arret service(s) arrêté(s)." -ForegroundColor Green }
