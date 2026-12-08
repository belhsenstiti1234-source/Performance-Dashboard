$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (!(Get-Command javac -ErrorAction SilentlyContinue)) { throw 'Bitte JDK 21 installieren und PATH pruefen.' }
New-Item -ItemType Directory -Force .runtime/fx, target/classes | Out-Null
function Fetch($url, $dest, $hash) {
    if (!(Test-Path $dest) -or (Get-FileHash $dest).Hash -ne $hash) {
        Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile $dest
        if ((Get-FileHash $dest).Hash -ne $hash) { throw "Pruefsumme ungueltig: $dest" }
    }
}
Fetch 'https://repo.maven.apache.org/maven2/org/openjfx/javafx-base/21.0.6/javafx-base-21.0.6-win.jar' '.runtime/fx/base.jar' '618a1149089d1459cc569cc10eac05c5589a532473d09f35c1e9ea2c5b6de50e'
Fetch 'https://repo.maven.apache.org/maven2/org/openjfx/javafx-graphics/21.0.6/javafx-graphics-21.0.6-win.jar' '.runtime/fx/graphics.jar' '4b0981384551f39a0ca9679672f2abbedd9d0966763205534fca230b1cf314a5'
Fetch 'https://repo.maven.apache.org/maven2/org/openjfx/javafx-controls/21.0.6/javafx-controls-21.0.6-win.jar' '.runtime/fx/controls.jar' 'df877b7d330abeed47f2cae466a54f338cccf9d81bf29c464f5a948ee49e4f72'
Fetch 'https://repo.maven.apache.org/maven2/org/xerial/sqlite-jdbc/3.49.1.0/sqlite-jdbc-3.49.1.0.jar' '.runtime/sqlite.jar' '5c8609d2ca341deb8c6f71778974b5ba4995c7d32d7c7c89d9392a3e72c39291'

Copy-Item src/main/resources/* target/classes/ -Force
$files = (Get-ChildItem src/main/java/app/*.java).FullName
javac --release 21 -encoding UTF-8 --module-path .runtime/fx --add-modules javafx.controls -d target/classes $files
if ($LASTEXITCODE -ne 0) { throw 'Kompilierung fehlgeschlagen' }
java --module-path .runtime/fx --add-modules javafx.controls -cp 'target/classes;src/main/resources;.runtime/sqlite.jar' app.Main
if ($LASTEXITCODE -ne 0) { throw 'Start fehlgeschlagen' }
