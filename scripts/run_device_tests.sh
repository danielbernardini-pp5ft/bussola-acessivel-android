#!/usr/bin/env bash
# Executa os testes instrumentados no aparelho conectado via adb, uma classe por vez.
# Uso: scripts/run_device_tests.sh [serial] [classes...]
set -u
SERIAL="${1:-854ba217}"
shift || true
CLASSES=("$@")
if [ ${#CLASSES[@]} -eq 0 ]; then
  CLASSES=(CompassFlowTest PointingTest RadioTest AntennaTest RepeaterTest SatelliteTest AccessibilitySettingsTest SettingsTest RoomCrudTest AccessibilityAtfTest)
fi
P="$(cd "$(dirname "$0")/.." && pwd)"
ADB="${ADB:-adb}"
OUT="$P/evidence"
mkdir -p "$OUT"
"$ADB" -s "$SERIAL" shell "svc power stayon true" >/dev/null 2>&1
for C in "${CLASSES[@]}"; do
  FQCN="br.org.bussolaacessivel.$C"
  LOG="$OUT/instr_$C.log"
  echo ">>> $C"
  "$ADB" -s "$SERIAL" shell am instrument -w -e class "$FQCN" br.org.bussolaacessivel.debug.test/androidx.test.runner.AndroidJUnitRunner > "$LOG" 2>&1
  grep -E "^OK \(|^Tests run:|^FAILURES|^There (was|were) [0-9]+ failure|^[0-9]+\) " "$LOG" | head -20
  echo "<<< $C"
done
