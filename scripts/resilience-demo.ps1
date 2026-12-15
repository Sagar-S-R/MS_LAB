param(
    [string]$GatewayUrl = "http://localhost:30080"
)

$ErrorActionPreference = "Stop"
$deployment = "event-service"
$namespace = "ticketapp"
$scaledDown = $false
$runId = Get-Date -Format "yyyyMMddHHmmssfff"
$email = "resilience-$runId@example.test"
$password = "TicketApp-$runId"

try {
    Invoke-RestMethod -Method Post -Uri "$GatewayUrl/auth/register" `
        -ContentType "application/json" `
        -Body (@{ email = $email; password = $password; name = "Resilience Demo" } | ConvertTo-Json) | Out-Null
    $login = Invoke-RestMethod -Method Post -Uri "$GatewayUrl/auth/login" `
        -ContentType "application/json" `
        -Body (@{ email = $email; password = $password } | ConvertTo-Json)
    $headers = @{ Authorization = "Bearer $($login.accessToken)" }

    $events = Invoke-RestMethod -Method Get -Uri "$GatewayUrl/events" -Headers $headers
    if ($events -isnot [System.Array]) { $events = @($events) }
    if ($events.Count -eq 0) { throw "No events were returned by the event service." }
    $event = $events | Select-Object -First 1
    $shows = Invoke-RestMethod -Method Get -Uri "$GatewayUrl/events/$($event.id)/shows" -Headers $headers
    if ($shows -isnot [System.Array]) { $shows = @($shows) }
    if ($shows.Count -eq 0) { throw "No shows were returned for event $($event.id)." }
    $show = $shows | Select-Object -First 1
    $seats = Invoke-RestMethod -Method Get -Uri "$GatewayUrl/shows/$($show.id)/seats" -Headers $headers
    if ($seats -isnot [System.Array]) { $seats = @($seats) }
    $availableSeats = @($seats | Where-Object { $_.available } | Select-Object -First 3)
    if ($availableSeats.Count -lt 3) {
        throw "At least three available seats are required for the circuit-breaker demo."
    }

    kubectl scale deployment/$deployment --replicas=0 -n $namespace
    if ($LASTEXITCODE -ne 0) { throw "Could not scale event-service down." }
    $scaledDown = $true
    kubectl wait --for=delete pod -l app=event-service -n $namespace --timeout=90s
    if ($LASTEXITCODE -ne 0) { throw "event-service pod did not terminate before timeout." }

    $login = Invoke-RestMethod -Method Post -Uri "$GatewayUrl/auth/login" `
        -ContentType "application/json" `
        -Body (@{ email = $email; password = $password } | ConvertTo-Json)
    $headers = @{ Authorization = "Bearer $($login.accessToken)" }
    $null = Invoke-RestMethod -Method Get -Uri "$GatewayUrl/bookings/me" -Headers $headers
    $null = Invoke-RestMethod -Method Get -Uri "$GatewayUrl/notifications/me" -Headers $headers
    Write-Host "PASS: login, bookings, and notifications still answer while event-service is down."

    foreach ($seat in $availableSeats) {
        $booking = Invoke-RestMethod -Method Post -Uri "$GatewayUrl/bookings" `
            -Headers $headers `
            -ContentType "application/json" `
            -Body (@{ showId = $show.id; seatIds = @($seat.id) } | ConvertTo-Json)
        if ($booking.status -ne "PENDING_SEAT_CHECK") {
            throw "Expected PENDING_SEAT_CHECK while event-service is down; received '$($booking.status)'."
        }
    }
    Write-Host "PASS: three booking attempts used the timeout/circuit-breaker fallback."
}
finally {
    if ($scaledDown) {
        Write-Host "Restoring event-service..."
        kubectl scale deployment/$deployment --replicas=1 -n $namespace
        if ($LASTEXITCODE -ne 0) { throw "Could not restore event-service." }
        kubectl rollout status deployment/$deployment -n $namespace --timeout=180s
        if ($LASTEXITCODE -ne 0) { throw "event-service did not recover before timeout." }
        Start-Sleep -Seconds 6
        $recoveredBooking = Invoke-RestMethod -Method Post -Uri "$GatewayUrl/bookings" `
            -Headers $headers `
            -ContentType "application/json" `
            -Body (@{ showId = $show.id; seatIds = @($availableSeats[0].id) } | ConvertTo-Json)
        if ($recoveredBooking.status -ne "CONFIRMED") {
            throw "Expected CONFIRMED after event-service recovery; received '$($recoveredBooking.status)'."
        }
        Write-Host "PASS: event-service recovered; booking returned $($recoveredBooking.status)."
    }
}
