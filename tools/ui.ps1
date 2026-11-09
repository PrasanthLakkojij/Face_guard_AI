function Revive {
  adb shell am start -n com.example.faceguard/.MainActivity | Out-Null
  Start-Sleep 3
  $svc = "com.example.faceguard/com.example.faceguard.service.AppWatcher"
  $cur = (adb shell settings get secure enabled_accessibility_services).Trim()
  if ($cur -notlike "*$svc*") {
    $new = if ($cur -and $cur -ne "null") { "${cur}:$svc" } else { $svc }
    adb shell settings put secure enabled_accessibility_services $new | Out-Null
    adb shell settings put secure accessibility_enabled 1 | Out-Null
    Start-Sleep 2
  }
  adb shell dumpsys activity services com.example.faceguard | findstr /i "GuardService isForeground"
  adb shell dumpsys notification | findstr /i faceguard
}

function Capture-AuditShot($name) {
  $png = "audit\shots\$name.png"
  $txt = "audit\shots\$name.txt"
  adb shell screencap -p /sdcard/shot.png | Out-Null
  adb pull /sdcard/shot.png $png | Out-Null
  adb shell rm /sdcard/shot.png | Out-Null
  $top = adb shell dumpsys activity activities | findstr topResumedActivity
  $focus = adb shell dumpsys window | findstr mCurrentFocus
  $content = "$top`r`n$focus"
  Set-Content -Path $txt -Value $content -Encoding utf8
  Write-Output "Captured ${name}:"
  Write-Output $content
}
