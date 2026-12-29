#!/usr/bin/env bash
# Standalone visual and tooltip regression tests. No game or Forge classes are installed.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
root="$(cd "$here/../../.." && pwd)"
j="$root/src/main/java/am2"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
cd "$tmp"
python3 "$here/fixture.py"
if command -v javac >/dev/null; then
  compiler=(javac)
else
  compiler=(java -m jdk.compiler/com.sun.tools.javac.Main)
fi
mkdir classes
"${compiler[@]}" -encoding UTF-8 -source 8 -target 8 -Xlint:-options -d classes \
  $(find mocks -name '*.java') "$j"/client/armor/Mage{Pattern,Mesh,Vestments}.java \
  "$j"/armor/{AMArmor,ArsMagicaArmorMaterial,ItemMageHood}.java \
  "$j"/api/spell/enums/Affinity.java "$j"/client/vfx/CastingAnimationState.java \
  "$here"/{Verify,TooltipTest}.java
java -ea -cp classes am2.client.armor.Verify
java -ea -cp classes am2.client.armor.TooltipTest "$root/src/main/resources/assets/arsmagica2/lang"
