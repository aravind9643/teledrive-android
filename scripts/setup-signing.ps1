# Makes the key every TeleDrive release is signed with, and gives it to GitHub Actions.
# Run it once. The key file and its password can't be replaced: without them no update
# installs over the app people already have. Keep a copy of both somewhere safe.
param(
    [string]$KeyFile = (Join-Path $HOME 'teledrive-release.keystore'),
    [string]$Repository = 'aravind9643/teledrive-android',
    [string]$Account = 'aravind9643',
    [switch]$SkipUpload
)
$ErrorActionPreference = 'Stop'

$keytool = (Get-Command keytool -ErrorAction SilentlyContinue).Source
if (-not $keytool) {
    $keytool = @("$env:JAVA_HOME\bin\keytool.exe", "$env:ProgramFiles\Android\Android Studio\jbr\bin\keytool.exe") |
        Where-Object { Test-Path $_ } | Select-Object -First 1
}
if (-not $keytool) { throw 'keytool was not found. Install a JDK or Android Studio.' }

function Read-Password([string]$Prompt) {
    [System.Net.NetworkCredential]::new('', (Read-Host $Prompt -AsSecureString)).Password
}

$old = $env:TELEDRIVE_KEY_PASSWORD
try {
    $isNew = -not (Test-Path $KeyFile)
    if (-not $env:TELEDRIVE_KEY_PASSWORD) {
        $env:TELEDRIVE_KEY_PASSWORD = Read-Password $(if ($isNew) { 'Choose a password for the new key (12 characters or more)' } else { "Password of $KeyFile" })
        if ($isNew -and $env:TELEDRIVE_KEY_PASSWORD -cne (Read-Password 'The same password again')) { throw 'The two passwords differ. Nothing was made.' }
    }
    if ($isNew) {
        if ($env:TELEDRIVE_KEY_PASSWORD.Length -lt 12) { throw 'Use at least 12 characters. Nothing was made.' }
        & $keytool -genkeypair -keystore $KeyFile -storetype PKCS12 -alias teledrive -keyalg RSA -keysize 4096 -validity 10950 `
            -dname 'CN=TeleDrive' '-storepass:env' TELEDRIVE_KEY_PASSWORD
        if ($LASTEXITCODE -ne 0) { throw 'keytool could not make the key.' }
        Write-Host "Made $KeyFile"
    }
    & $keytool -list -keystore $KeyFile -alias teledrive '-storepass:env' TELEDRIVE_KEY_PASSWORD | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'That password does not open the key.' }

    if ($SkipUpload) { Write-Host 'Not given to GitHub.'; return }
    $oldToken = $env:GH_TOKEN
    try {
        $env:GH_TOKEN = gh auth token --user $Account
        if ($LASTEXITCODE -ne 0) { throw "Sign in to GitHub first: gh auth login (as $Account)" }
        [Convert]::ToBase64String([IO.File]::ReadAllBytes($KeyFile)) | gh secret set KEYSTORE_BASE64 -R $Repository
        if ($LASTEXITCODE -ne 0) { throw 'GitHub did not take the key.' }
        $env:TELEDRIVE_KEY_PASSWORD | gh secret set KEYSTORE_PASSWORD -R $Repository
        if ($LASTEXITCODE -ne 0) { throw 'GitHub did not take the password.' }
    } finally { $env:GH_TOKEN = $oldToken }
    Write-Host "Done. Now copy $KeyFile and its password somewhere safe, off this PC."
} finally { $env:TELEDRIVE_KEY_PASSWORD = $old }
