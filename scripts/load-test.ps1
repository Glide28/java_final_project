param(
    [Parameter(Mandatory)]
    [PSCredential]$Credential,
    [int]$Requests = 100,
    [ValidateSet('nplus1', 'optimized')]
    [string]$Endpoint = 'nplus1'
)

$uri = "http://localhost:8080/api/messages/$Endpoint"
$durations = [System.Collections.Generic.List[double]]::new()

1..$Requests | ForEach-Object {
    $watch = [System.Diagnostics.Stopwatch]::StartNew()
    Invoke-RestMethod -Uri $uri -Method Get -Authentication Basic -Credential $Credential -AllowUnencryptedAuthentication | Out-Null
    $watch.Stop()
    $durations.Add($watch.Elapsed.TotalMilliseconds)
}

$average = ($durations | Measure-Object -Average).Average
$maximum = ($durations | Measure-Object -Maximum).Maximum
"Endpoint: /$Endpoint; requests: $Requests; average: {0:N2} ms; maximum: {1:N2} ms" -f $average, $maximum
