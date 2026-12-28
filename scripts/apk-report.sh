#!/usr/bin/env bash
# Prints the compressed size of an APK split by content category, then the
# largest single entries. Used by CI to show what an APK is actually made of.
set -euo pipefail
for apk in "$@"; do
  [ -f "$apk" ] || continue
  bytes=$(stat -c%s "$apk")
  echo "=== $apk ${bytes} bytes ($(awk -v b="$bytes" 'BEGIN{printf "%.1f", b/1048576}') MB)"
  unzip -v "$apk" | awk 'NR>3 && $1 ~ /^[0-9]+$/ {
      c=$3; n=$8; split(n,p,"/"); cat=(p[2]==""?"(root)":p[1]);
      sz[cat]+=c; tot+=c }
    END {
      for (x in sz) printf "  %-18s %7.2f MB\n", x, sz[x]/1048576;
      printf "  %-18s %7.2f MB\n", "TOTAL", tot/1048576 }' | sort -k2 -nr
  echo "  -- largest entries"
  unzip -v "$apk" | awk 'NR>3 && $1 ~ /^[0-9]+$/ { printf "  %7.2f MB  %s\n", $3/1048576, $8 }' | sort -nr | head -12
done
