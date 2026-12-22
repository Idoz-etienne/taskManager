#!/usr/bin/env bash
# Mise à jour par-dessus la dernière Release (T5) : installe l'APK publié, l'ouvre (base et
# réglages créés), installe le nouvel APK PAR-DESSUS (adb install -r, sans désinstaller),
# l'ouvre de nouveau et vérifie que l'app tourne, sans plantage, avec la base gardée.
# Usage : update_test.sh <apk précédent | -> <nouvel apk> <signatures identiques : true|false>
#                        <version précédente> <paquet précédent> <nouveau paquet> [débogable : true|false]
# « - » comme APK précédent : pas de version publiée de cette variante, installation neuve
# seulement (premier APK release signé de la 1.0.0).
set -euo pipefail
old="$1"; new="$2"; same="$3"; previous="$4"; old_pkg="$5"; pkg="$6"; debuggable="${7:-true}"
# APK release (non débogable) : run-as impossible, la base n'est pas inspectée.
# Dernière version publiée avec une clé de debug aléatoire (avant la clé fixe de la 0.13.5).
last_random_key=0.13.4

launch() {
  adb shell monkey -p "$pkg" -c android.intent.category.LAUNCHER 1 >/dev/null
  sleep 10
}

adb uninstall "$old_pkg" >/dev/null 2>&1 || true
adb uninstall "$pkg" >/dev/null 2>&1 || true
keep_db=false
if [ "$old" = "-" ]; then
  echo "::notice::Pas de Release précédente pour $pkg : installation neuve de $new."
  adb install "$new"
else
  echo "== Installation de la Release $previous ($old_pkg)"
  adb install "$old"
  adb shell monkey -p "$old_pkg" -c android.intent.category.LAUNCHER 1 >/dev/null
  sleep 10
  adb shell am force-stop "$old_pkg"
  if [ "$debuggable" = true ]; then
    before=$(adb shell run-as "$old_pkg" ls databases | tr -d '\r')
    echo "Base avant mise à jour : $before"
    [ -n "$before" ] || { echo "::error::La version $previous n'a pas créé de base"; exit 1; }
  fi
  if [ "$old_pkg" != "$pkg" ]; then
    echo "::warning::Paquet changé ($old_pkg -> $pkg, APK debug séparé depuis la 1.0.0) : nouvelle app installée à côté, sans reprise des données (dernière fois)."
    adb install "$new"
  elif [ "$same" = true ]; then
    echo "== Mise à jour par-dessus (même signature)"
    adb install -r "$new"
    keep_db=$debuggable
  elif [ "$(printf '%s\n%s\n' "$previous" "$last_random_key" | sort -V | tail -1)" = "$last_random_key" ]; then
    echo "::warning::La Release $previous a été signée avec une clé de debug aléatoire : mise à jour impossible sans désinstaller (dernière fois). Vérification faite sur une installation neuve."
    adb uninstall "$pkg"
    adb install "$new"
  else
    echo "::error::Signature différente de la Release $previous : la mise à jour échouerait sur le téléphone."
    exit 1
  fi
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
if [ "$keep_db" = true ]; then
  after=$(adb shell run-as "$pkg" ls databases | tr -d '\r')
  echo "Base après mise à jour : $after"
  for f in $before; do
    echo "$after" | grep -qx "$f" || { echo "::error::Fichier de base $f perdu à la mise à jour"; exit 1; }
  done
fi
adb shell dumpsys package "$pkg" | grep -E "versionName|versionCode" | head -2
echo "OK : $pkg depuis ${previous:-rien}"
