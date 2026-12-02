#!/usr/bin/env bash
# Runs the automatic tests, prints a summary, then lists the manual acceptance scenarios.
set -e
cd "$(dirname "$0")/.."

BUILD=0
[ "${1:-}" = "--build" ] && BUILD=1

status=0
./gradlew testDebugUnitTest || status=$?

total=0; failed=0; skipped=0
for f in app/build/test-results/testDebugUnitTest/*.xml; do
  [ -e "$f" ] || continue
  line=$(grep -m1 '<testsuite ' "$f")
  t=$(sed -n 's/.* tests="\([0-9]*\)".*/\1/p' <<<"$line")
  fl=$(sed -n 's/.* failures="\([0-9]*\)".*/\1/p' <<<"$line")
  er=$(sed -n 's/.* errors="\([0-9]*\)".*/\1/p' <<<"$line")
  sk=$(sed -n 's/.* skipped="\([0-9]*\)".*/\1/p' <<<"$line")
  total=$((total + t)); failed=$((failed + fl + er)); skipped=$((skipped + sk))
done
echo
echo "== Résumé : $((total - failed - skipped)) réussis, $failed échoués, $skipped ignorés (sur $total) =="

if [ "$status" -eq 0 ] && [ "$BUILD" -eq 1 ]; then
  ./gradlew assembleDebug || status=$?
fi

echo
echo "== Scénarios à vérifier à la main (docs/tests/ACCEPTATION.md) =="
grep -E '^\| A-[0-9]+ .*Manuel' docs/tests/ACCEPTATION.md \
  | awk -F'|' '{gsub(/^ +| +$/,"",$2); gsub(/^ +| +$/,"",$3); gsub(/^ +| +$/,"",$4); gsub(/^ +| +$/,"",$5); printf "  [ ] %s (%s) %s -> %s\n", $2, $3, $4, $5}'
echo
exit "$status"
