$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
$adb = if ($env:ANDROID_HOME) { Join-Path $env:ANDROID_HOME "platform-tools\adb.exe" } elseif ($env:ANDROID_SDK_ROOT) { Join-Path $env:ANDROID_SDK_ROOT "platform-tools\adb.exe" } else { "adb" }
& $adb get-state
if ($LASTEXITCODE -ne 0) { throw "Start one Android emulator before running this script." }
& .\gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.recipebook.CookingScreenshotsTest"
if ($LASTEXITCODE -ne 0) { throw "Screenshot test failed." }
New-Item -ItemType Directory -Force screenshots | Out-Null
foreach ($name in @("01-preparation.png", "02-cooking.png", "03-journal.png")) {
    & $adb pull "/sdcard/Android/data/com.example.recipebook.task3/files/screenshots/$name" "screenshots/$name"
    if ($LASTEXITCODE -ne 0) { throw "Failed to pull $name" }
}
$readme = Join-Path $PSScriptRoot "README.md"
$content = Get-Content $readme -Raw -Encoding UTF8
$content = $content.Replace("<!-- Once the PNGs are captured, remove this comment and enable the three Markdown image lines below.", "").Replace("-->", "")
$content = $content.Replace("The images are not included until captured on a live device.", "The screenshots below were captured on a live Android device or emulator.")
[System.IO.File]::WriteAllText($readme, $content, [System.Text.UTF8Encoding]::new($false))
Write-Host "Screenshots saved and README updated. Review and commit the README and three PNG files."
