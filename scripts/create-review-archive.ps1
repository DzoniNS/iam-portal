[CmdletBinding()]
param([string]$Destination='C:\IAM-Backup\IAM-Portal-SE201-Review.zip')
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$projectPath=Split-Path -Parent $PSScriptRoot
$utf8=New-Object Text.UTF8Encoding($false)
$manifest=New-Object 'System.Collections.Generic.List[object]'
function Hash-Bytes([byte[]]$bytes) {
    $sha=[Security.Cryptography.SHA256]::Create()
    try { return ([BitConverter]::ToString($sha.ComputeHash($bytes))).Replace('-','').ToLowerInvariant() }
    finally { $sha.Dispose() }
}
function Add-Entry([string]$name,[byte[]]$bytes) {
    $entry=$zip.CreateEntry($name,[IO.Compression.CompressionLevel]::Optimal)
    $stream=$entry.Open();try{$stream.Write($bytes,0,$bytes.Length)}finally{$stream.Dispose()}
    $manifest.Add([pscustomobject]@{Path=$name;Length=$bytes.Length;SHA256=(Hash-Bytes $bytes)})
}
Push-Location $projectPath
try {
    if (git status --porcelain) { throw 'Arhivu praviti tek nakon završnog commit-a i čistog radnog stabla.' }
    if (-not (Test-Path target/site/jacoco/jacoco.xml)) { throw 'Nedostaje JaCoCo izveštaj.' }
    if (-not (Test-Path target/surefire-reports)) { throw 'Nedostaju JUnit rezultati.' }
    $path=[IO.Path]::GetFullPath($Destination)
    if($path.StartsWith($projectPath.TrimEnd('\')+'\',[StringComparison]::OrdinalIgnoreCase)){throw 'Arhiva mora biti izvan repozitorijuma.'}
    New-Item -ItemType Directory -Path (Split-Path -Parent $path) -Force | Out-Null
    if(Test-Path $path){Move-Item -LiteralPath $path -Destination ($path+'.'+(Get-Date -Format yyyyMMdd_HHmmss)+'.previous')}
    $zip=[IO.Compression.ZipFile]::Open($path,[IO.Compression.ZipArchiveMode]::Create)
    try {
        $tracked=@(git -c core.quotepath=false ls-files)
        if($LASTEXITCODE -ne 0){throw 'Git spisak nije dostupan.'}
        foreach($file in $tracked) {
            if($file -match '(^|/)(\.git|\.idea|\.run|\.env[^/]*|\.test-postgres|\.showcase-postgres)(/|$)|\.(dump|backup|log|jar|class|key|pem|p12|pfx)$'){throw "Nedozvoljena datoteka u Git spisku: $file"}
            Add-Entry $file ([IO.File]::ReadAllBytes((Join-Path $projectPath $file)))
        }
        foreach($directory in @('target/site/jacoco','target/surefire-reports')) {
            foreach($file in Get-ChildItem $directory -Recurse -File) {
                $name=$file.FullName.Substring($projectPath.Length+1).Replace('\','/')
                if($directory -eq 'target/surefire-reports' -and $file.Extension -notin @('.xml','.txt')){continue}
                if($directory -eq 'target/surefire-reports' -and $file.Extension -eq '.xml') {
                    $document=New-Object Xml.XmlDocument; $document.XmlResolver=$null
                    $document.Load($file.FullName)
                    # Rezultati ostaju; lokalne JVM/system properties i runtime logovi se ne izvoze.
                    foreach($node in @($document.SelectNodes('//properties|//system-out|//system-err'))){[void]$node.ParentNode.RemoveChild($node)}
                    Add-Entry $name ($utf8.GetBytes($document.OuterXml))
                } elseif ($file.Name -in @('jacoco-sessions.html','jacoco.xml')) {
                    $report=[IO.File]::ReadAllText($file.FullName)
                    if ($env:COMPUTERNAME) { $report=$report -replace [regex]::Escape($env:COMPUTERNAME),'IAM-REVIEW' }
                    Add-Entry $name ($utf8.GetBytes($report))
                } else { Add-Entry $name ([IO.File]::ReadAllBytes($file.FullName)) }
            }
        }
        $history=(git log --reverse --date=iso-strict '--format=%h | %ad | %s') -join "`n"
        if($LASTEXITCODE -ne 0){throw 'Git istorija nije dostupna.'}
        Add-Entry 'GIT_HISTORY.txt' ($utf8.GetBytes($history))
        $entry=$zip.CreateEntry('ARCHIVE_MANIFEST.json')
        $stream=$entry.Open();try{$bytes=$utf8.GetBytes(($manifest | ConvertTo-Json -Depth 3));$stream.Write($bytes,0,$bytes.Length)}finally{$stream.Dispose()}
    } finally {$zip.Dispose()}
    $read=[IO.Compression.ZipFile]::OpenRead($path)
    try {
        foreach($item in $manifest) {
            $entry=$read.GetEntry($item.Path); if($null -eq $entry){throw 'Nedostaje stavka arhive.'}
            $stream=$entry.Open();$memory=New-Object IO.MemoryStream
            try{$stream.CopyTo($memory);if((Hash-Bytes $memory.ToArray()) -ne $item.SHA256){throw "Neispravan sadržaj arhive: $($item.Path)"}}
            finally{$stream.Dispose();$memory.Dispose()}
        }
    } finally {$read.Dispose()}
    Get-Item -LiteralPath $path | Select-Object FullName,Length
    Write-Host "Arhiva je čitljiva; provereni SHA-256 otisci za $($manifest.Count) datoteka."
} finally { Pop-Location }
