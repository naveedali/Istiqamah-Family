#!/bin/bash
# Creates the Google Play upload key for Istiqamah Family, outside the repository.
# Asks for the password, so only the person running it knows it. Never replaces an existing key.
set -euo pipefail
umask 077

dir="${ISTIQAMAH_SIGNING_DIR:-$HOME/.istiqamah-signing}"
key="$dir/istiqamah-upload.jks"
props="$dir/keystore.properties"

if [[ -e "$key" || -e "$props" ]]; then
  echo "There is already a key or settings file in $dir. Nothing was changed." >&2
  exit 1
fi

echo "Choose a password for the upload key: 12 or more letters, digits or symbols,"
echo "with no spaces or backslashes. Nothing shows while you type."
read -rsp "Password: " password; echo
read -rsp "Same password again: " again; echo

[[ "$password" == "$again" ]] || { echo "The passwords differ. Nothing was created." >&2; exit 1; }
if (( ${#password} < 12 )) || LC_ALL=C grep -q '[^!-~]' <<<"$password" || [[ "$password" == *\\* ]]; then
  echo "That password is too short or has a space, backslash or accented letter. Nothing was created." >&2
  exit 1
fi

mkdir -p "$dir"
chmod 700 "$dir"
UPLOAD_KEY_PASSWORD="$password" keytool -genkeypair -keystore "$key" -storetype PKCS12 \
  -storepass:env UPLOAD_KEY_PASSWORD -alias upload -keyalg RSA -keysize 4096 -validity 10950 \
  -dname "CN=Istiqamah Family"
printf 'storeFile=istiqamah-upload.jks\nkeyAlias=upload\nstorePassword=%s\n' "$password" > "$props"

echo
echo "Done. The key and its settings are in $dir"
echo "Now save the password in your password manager, and keep a copy of that folder somewhere safe."
