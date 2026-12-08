Unicode true
RequestExecutionLevel user
!include "MUI2.nsh"
Name "Performance Dashboard"
OutFile "../Performance-Dashboard-Setup.exe"
InstallDir "$LOCALAPPDATA\Programs\PerformanceDashboard"
SetCompressor zlib
!define MUI_ICON "icon.ico"
!define MUI_UNICON "icon.ico"
!define MUI_WELCOMEPAGE_TEXT "Installiert oder aktualisiert Performance Dashboard für dein Benutzerkonto. Schließe vor dem Fortfahren alle offenen Dashboard-Fenster. Vorhandene Daten bleiben erhalten."
!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_INSTFILES
!define MUI_FINISHPAGE_RUN "$INSTDIR\Performance Dashboard.exe"
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "German"
Section
 SetOutPath "$INSTDIR"
 File /r "../dist/*"
 WriteUninstaller "$INSTDIR\Uninstall.exe"
 CreateShortcut "$DESKTOP\Performance Dashboard.lnk" "$INSTDIR\Performance Dashboard.exe"
 CreateShortcut "$SMPROGRAMS\Performance Dashboard.lnk" "$INSTDIR\Performance Dashboard.exe"
 WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\PerformanceDashboard" "DisplayName" "Performance Dashboard"
 WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\PerformanceDashboard" "DisplayIcon" "$INSTDIR\Performance Dashboard.exe"
 WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\PerformanceDashboard" "UninstallString" '"$INSTDIR\Uninstall.exe"'
SectionEnd
Section "Uninstall"
 Delete "$DESKTOP\Performance Dashboard.lnk"
 Delete "$SMPROGRAMS\Performance Dashboard.lnk"
 DeleteRegKey HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\PerformanceDashboard"
 Delete "$INSTDIR\Performance Dashboard.exe"
 Delete "$INSTDIR\Uninstall.exe"
 RMDir /r "$INSTDIR\runtime"
 RMDir /r "$INSTDIR\app"
 RMDir "$INSTDIR"
SectionEnd
