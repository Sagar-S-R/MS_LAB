param(
    [string]$BaseUrl = "http://localhost:8080",
    [switch]$StopNotificationDuringBooking
)

$ErrorActionPreference = "Stop"
$runId = Get-Date -Format "yyyyMMddHHmmssfff"
$email = "e2e-$runId@example.test"
$password = "TicketApp-$runId"
$projectRoot = Split-Path -Parent $PSScriptRoot

Write-Host "Registering $email"
$registration = Invoke-RestMethod -Method Post -Uri "$BaseUrl/auth/register" `
    -ContentType "application/json" `
    -Body (@{ email = $email; password = $password; name = "E2E Viewer" } | ConvertTo-Json)

$login = Invoke-RestMethod -Method Post -Uri "$BaseUrl/auth/login" `
    -ContentType "application/json" `
    -Body (@{ email = $email; password = $password } | ConvertTo-Json)
$headers = @{ Authorization = "Bearer $($login.accessToken)" }

$events = Invoke-RestMethod -Method Get -Uri "$BaseUrl/events" -Headers $headers
if ($events -isnot [System.Array]) { $events = @($events) }
if ($events.Count -eq 0) {
    throw "No seeded events were returned."
}
$event = $events[0]
$shows = Invoke-RestMethod -Method Get -Uri "$BaseUrl/events/$($event.id)/shows" -Headers $headers
if ($shows -isnot [System.Array]) { $shows = @($shows) }
if ($shows.Count -eq 0) {
    throw "Event '$($event.title)' has no shows."
}
$show = $shows[0]
$seats = Invoke-RestMethod -Method Get -Uri "$BaseUrl/shows/$($show.id)/seats" -Headers $headers
if ($seats -isnot [System.Array]) { $seats = @($seats) }
$seat = $seats | Where-Object { $_.available } | Select-Object -First 1
if ($null -eq $seat) {
    throw "Show $($show.id) has no available seats."
}

$consumerStopped = $false
try {
    if ($StopNotificationDuringBooking) {
        docker compose --project-directory $projectRoot stop notification-service
        if ($LASTEXITCODE -ne 0) { throw "Could not stop notification-service." }
        $consumerStopped = $true
    }

    $booking = Invoke-RestMethod -Method Post -Uri "$BaseUrl/bookings" `
        -Headers $headers `
        -ContentType "application/json" `
        -Body (@{ showId = $show.id; seatIds = @($seat.id) } | ConvertTo-Json)
    if ($booking.status -ne "CONFIRMED") {
        throw "Expected a confirmed booking; received '$($booking.status)'."
    }

    if ($consumerStopped) {
        $messageCount = 0
        for ($attempt = 0; $attempt -lt 15; $attempt++) {
            $queueOutput = docker compose --project-directory $projectRoot exec -T rabbitmq rabbitmqctl -q list_queues name messages_ready
            if ($LASTEXITCODE -ne 0) { throw "Could not inspect the durable RabbitMQ queue." }
            foreach ($line in $queueOutput) {
                if ($line -match '^booking\.confirmed\.notifications\s+(\d+)$') {
                    $messageCount = [int]$Matches[1]
                    break
                }
            }
            if ($messageCount -gt 0) { break }
            Start-Sleep -Seconds 1
        }
        if ($messageCount -eq 0) {
            throw "No message was queued while notification-service was stopped."
        }
        Write-Host "PASS: RabbitMQ has $messageCount confirmed message(s) queued while the consumer is stopped."

        docker compose --project-directory $projectRoot start notification-service
        if ($LASTEXITCODE -ne 0) { throw "Could not restart notification-service." }
        $consumerStopped = $false
    }

    $notification = $null
    for ($attempt = 0; $attempt -lt 30; $attempt++) {
        try {
            $notifications = Invoke-RestMethod -Method Get -Uri "$BaseUrl/notifications/me" -Headers $headers
            if ($notifications -isnot [System.Array]) { $notifications = @($notifications) }
        }
        catch {
            if ($attempt -eq 29) {
                throw "Notification service did not become available: $($_.Exception.Message)"
            }
            Start-Sleep -Seconds 1
            continue
        }
        $notification = $notifications | Where-Object { $_.bookingId -eq $booking.id } | Select-Object -First 1
        if ($null -ne $notification) {
            break
        }
        Start-Sleep -Seconds 1
    }
    if ($null -eq $notification) {
        throw "Booking $($booking.id) was confirmed but no notification arrived within 30 seconds."
    }

    Write-Host "E2E PASS: $($event.title) / $($show.venue) / $($seat.seatNumber)"
    Write-Host "Booking: $($booking.id) ($($booking.status)); notification stored for user $($registration.userId)."
}
finally {
    if ($consumerStopped) {
        docker compose --project-directory $projectRoot start notification-service
        if ($LASTEXITCODE -ne 0) { throw "Could not restore notification-service." }
    }
}
