#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
version=$(tr -d '\r\n' < src/main/resources/version.txt)
[[ $version =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]
[[ ! -e dist ]] || { echo "Use a clean checkout (dist already exists)."; exit 1; }
mvn -B clean package
mkdir -p dist/app
cp "target/performance-dashboard-$version.jar" dist/app/dashboard.jar
cp "$HOME/.m2/repository/org/xerial/sqlite-jdbc/3.49.1.0/sqlite-jdbc-3.49.1.0.jar" dist/app/sqlite.jar
echo '5c8609d2ca341deb8c6f71778974b5ba4995c7d32d7c7c89d9392a3e72c39291  dist/app/sqlite.jar' | sha256sum -c -
runtime=zulu21.54.201-ca-fx-jre21.0.13.1-win_x64
curl -fsSL --retry 3 "https://cdn.azul.com/zulu/bin/$runtime.zip" -o target/runtime.zip
echo '95427167f1ccec2c95a5b6a18bd7a23fdb9bdd938c79a4870cbbca9400c40e74  target/runtime.zip' | sha256sum -c -
unzip -q target/runtime.zip -d dist
mv "dist/$runtime" dist/runtime
test -f dist/runtime/bin/javaw.exe
makensis -V2 packaging/launcher.nsi
makensis -V2 packaging/setup.nsi
sha=$(sha256sum Performance-Dashboard-Setup.exe | cut -d' ' -f1)
printf 'version=%s\nsha256=%s\n' "$version" "$sha" > update.properties
