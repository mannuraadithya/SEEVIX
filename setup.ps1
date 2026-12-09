$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$aiDirectory = Join-Path $projectRoot 'seevix-ai'
$backendDirectory = Join-Path $projectRoot 'seevix-backend'
$venvDirectory = Join-Path $aiDirectory '.venv'

foreach ($commandName in @('java', 'javac', 'mvn', 'py')) {
    if (-not (Get-Command $commandName -ErrorAction SilentlyContinue)) {
        throw "Required command '$commandName' was not found on PATH. Install JDK 25, Maven 3.9+, and Python 3, then rerun .\setup.ps1."
    }
}

$javacVersion = (& javac -version 2>&1 | Out-String).Trim()
if ($LASTEXITCODE -ne 0 -or $javacVersion -notmatch '\b25(?:\.|$)') {
    throw "SEEVIX requires JDK 25. Detected '$javacVersion'. Install/select JDK 25 and ensure javac is on PATH."
}
Write-Host "Using $javacVersion"

$mavenOutput = (& mvn -version 2>&1 | Out-String)
if ($LASTEXITCODE -ne 0 -or $mavenOutput -notmatch 'Apache Maven (\d+)\.(\d+)') {
    throw "Could not read the Maven version. Check that Maven 3.9+ is installed and available on PATH."
}
$mavenVersion = [version]::new([int]$Matches[1], [int]$Matches[2])
if ($mavenVersion -lt [version]'3.9') {
    throw "SEEVIX requires Maven 3.9 or later; detected $mavenVersion."
}
Write-Host "Using Maven $mavenVersion"

& py -3 --version
if ($LASTEXITCODE -ne 0) {
    throw "Python 3 is unavailable through the Windows py launcher. Install Python 3 and rerun .\setup.ps1."
}

if (-not (Test-Path $venvDirectory)) {
    & py -3 -m venv $venvDirectory
    if ($LASTEXITCODE -ne 0) {
        throw "Could not create the Python virtual environment at '$venvDirectory'. Review the Python installation and retry."
    }
}

$python = Join-Path $venvDirectory 'Scripts\python.exe'
& $python -m pip install --upgrade pip
if ($LASTEXITCODE -ne 0) {
    throw "Could not upgrade pip. Check network access and the Python/pip error above, then rerun .\setup.ps1."
}

& $python -m pip install -r (Join-Path $aiDirectory 'requirements.txt')
if ($LASTEXITCODE -ne 0) {
    throw "Python dependency installation failed. Review the pip error above; no automatic repair was attempted. Fix the reported cause and rerun .\setup.ps1."
}

Push-Location $aiDirectory
try {
    & $python -c "import main; print('SEEVIX AI app: OK')"
    if ($LASTEXITCODE -ne 0) {
        throw "Python dependency or AI app verification failed. Review the import error above and rerun .\setup.ps1 after correcting it."
    }
}
finally {
    Pop-Location
}

Push-Location $backendDirectory
try {
    & mvn -B -DskipTests package
    if ($LASTEXITCODE -ne 0) {
        throw "Java backend build failed. Review the Maven output above; no automatic repair was attempted."
    }
}
finally {
    Pop-Location
}

Write-Host 'SEEVIX setup and verification completed successfully.'
Write-Host "Activate the Python environment with: .\seevix-ai\.venv\Scripts\Activate.ps1"
