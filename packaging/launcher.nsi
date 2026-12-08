Unicode true
RequestExecutionLevel user
SilentInstall silent
Name "Performance Dashboard"
Icon "icon.ico"
OutFile "../dist/Performance Dashboard.exe"
Section
  SetOutPath "$LOCALAPPDATA\PerformanceDashboard\Data"
  ClearErrors
  ExecWait '"$EXEDIR\runtime\bin\javaw.exe" -Ddashboard.installed=true --add-modules javafx.controls -cp "$EXEDIR\app\dashboard.jar;$EXEDIR\app\sqlite.jar" app.Main' $0
  IfErrors failed
  StrCmp $0 0 done
  failed:
  MessageBox MB_ICONSTOP "Start fehlgeschlagen. Prüfe, ob die App vollständig installiert ist."
  done:
SectionEnd
