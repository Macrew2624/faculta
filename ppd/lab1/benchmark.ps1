# Benchmark runner for Lab 1 Bank Accounts Simulator
param (
    [int]$Operations = 1000000,
    [int]$IntervalMs = 20
)

$ErrorActionPreference = "Stop"

$bin = ".\bin\bank_sim.exe"
if (-not (Test-Path $bin)) {
    Write-Host "Building project..."
    mingw32-make
}

$csvPath = ".\results\benchmark_results.csv"
"Granularity,Threads,Accounts,TotalOps,ElapsedMs,OpsPerSec,AuditsRun,AuditFailures,AuditPassed" | Out-File -FilePath $csvPath -Encoding utf8

$granularities = @("coarse", "fine")
$threadCounts = @(1, 2, 4, 8, 16)
$accountCounts = @(10, 100, 1000)

Write-Host "======================================================================="
Write-Host "Starting Performance Benchmark Suite"
Write-Host "Total Operations per test: $Operations"
Write-Host "Auditor Interval: $IntervalMs ms"
Write-Host "======================================================================="

$results = @()

foreach ($acc in $accountCounts) {
    foreach ($gran in $granularities) {
        foreach ($t in $threadCounts) {
            Write-Host -NoNewline "Running: Granularity=$gran, Threads=$t, Accounts=$acc ... "
            $cmdOutput = & $bin -t $t -a $acc -o $Operations -g $gran -i $IntervalMs -c
            $cmdOutput | Out-File -FilePath $csvPath -Append -Encoding utf8
            
            $parts = $cmdOutput.Split(',')
            $elapsedMs = [double]$parts[4]
            $opsPerSec = [double]$parts[5]
            $passed = $parts[8] -eq "1"
            
            $results += [PSCustomObject]@{
                Granularity = $gran
                Threads     = $t
                Accounts    = $acc
                ElapsedMs   = $elapsedMs
                OpsPerSec   = $opsPerSec
                Passed      = $passed
            }
            Write-Host "Time: $([math]::Round($elapsedMs, 2)) ms ($([math]::Round($opsPerSec / 1e6, 2)) M ops/s) - Passed: $passed"
        }
    }
}

Write-Host "`nBenchmark completed! Raw data saved to $csvPath"

# Print Markdown summary table
Write-Host "`n### Summary Table (Elapsed Time in ms)`n"
Write-Host "| Accounts | Threads | Coarse-Grained (ms) | Fine-Grained (ms) | Speedup (Fine / Coarse) |"
Write-Host "| :--- | :--- | :--- | :--- | :--- |"

foreach ($acc in $accountCounts) {
    foreach ($t in $threadCounts) {
        $cRow = $results | Where-Object { $_.Accounts -eq $acc -and $_.Threads -eq $t -and $_.Granularity -eq "coarse" }
        $fRow = $results | Where-Object { $_.Accounts -eq $acc -and $_.Threads -eq $t -and $_.Granularity -eq "fine" }
        
        $cTime = $cRow.ElapsedMs
        $fTime = $fRow.ElapsedMs
        $speedup = [math]::Round($cTime / $fTime, 2)
        
        Write-Host "| $acc | $t | $([math]::Round($cTime, 2)) | $([math]::Round($fTime, 2)) | ${speedup}x |"
    }
}
