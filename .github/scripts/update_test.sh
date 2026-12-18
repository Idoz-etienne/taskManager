#!/usr/bin/env bash
# Mise à jour par-dessus la dernière Release (T5) : installe l'APK publié, l'ouvre (base et
# réglages créés), installe le nouvel APK PAR-DESSUS (adb install -r, sans désinstaller),
# l'ouvre de nouveau et vérifie que l'app tourne, sans plantage, avec la base gardée.
# Usage : update_test.sh <apk précédent> <nouvel apk> <signatures identiques : true|false> <version précédente>
set -euo pipefail
old="$1"; new="$2"; same="$3"; previous="$4"
pkg=com.idoz.taskmanager
# Dernière version publiée avec une clé de debug aléatoire (avant la clé fixe de la 0.13.5).
last_random_key=0.13.4

launch() {
  adb shell monkey -p "$pkg" -c android.intent.category.LAUNCHER 1 >/dev/null
  sleep 10
}

adb uninstall "$pkg" >/dev/null 2>&1 || true
echo "== Installation de la Release $previous"
adb install "$old"
launch
adb shell am force-stop "$pkg"
before=$(adb shell run-as "$pkg" ls databases | tr -d '\r')
echo "Base avant mise à jour : $before"
[ -n "$before" ] || { echo "::error::La version $previous n'a pas créé de base"; exit 1; }

if [ "$same" = true ]; then
  echo "== Mise à jour par-dessus (même signature)"
  adb install -r "$new"
elif [ "$(printf '%s\n%s\n' "$previous" "$last_random_key" | sort -V | tail -1)" = "$last_random_key" ]; then
  echo "::warning::La Release $previous a été signée avec une clé de debug aléatoire : mise à jour impossible sans désinstaller (dernière fois). Vérification faite sur une installation neuve."
  adb uninstall "$pkg"
  adb install "$new"
else
  echo "::error::Signature différente de la Release $previous : la mise à jour échouerait sur le téléphone."
  exit 1
fi

adb logcat -c
launch
if ! adb shell pidof "$pkg" >/dev/null; then
  adb logcat -d | tail -200
  echo "::error::L'app ne tourne plus après la mise à jour"
  exit 1
fi
if adb logcat -d | grep -E "FATAL EXCEPTION|Process: $pkg" ; then
  echo "::error::Plantage après la mise à jour"
  exit 1
fi
after=$(adb shell run-as "$pkg" ls databases | tr -d '\r')
echo "Base après mise à jour : $after"
if [ "$same" = true ]; then
  for f in $before; do
    echo "$after" | grep -qx "$f" || { echo "::error::Fichier de base $f perdu à la mise à jour"; exit 1; }
  done
fi
adb shell dumpsys package "$pkg" | grep -E "versionName|versionCode" | head -2
echo "OK : mise à jour depuis $previous"
