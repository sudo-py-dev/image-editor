#!/usr/bin/env bash
# Makes the key that signs releases. Run it once, on your own computer, never in the cloud.
# The key stays in your home folder, and a copy goes to the "release" environment on GitHub.
set -euo pipefail

repo=sudo-py-dev/image-editor
folder="$HOME/android-keys/image-editor"
key="$folder/release.p12"

for tool in keytool openssl gh base64; do
  command -v "$tool" > /dev/null || { echo "Please install $tool and try again."; exit 1; }
done
gh auth status > /dev/null 2>&1 || { echo "First run: gh auth login"; exit 1; }
if [ -e "$key" ]; then echo "There is already a key in $key. A new one would break updates, so nothing changed."; exit 1; fi
gh api "repos/$repo/environments/release" > /dev/null 2>&1 || {
  echo "First make the environment \"release\", with you as the reviewer:"
  echo "https://github.com/$repo/settings/environments"
  exit 1
}

umask 077
mkdir -p "$folder"
KEY_PASSWORD=$(openssl rand -hex 24)
export KEY_PASSWORD
keytool -genkeypair -keystore "$key" -storetype PKCS12 -storepass:env KEY_PASSWORD -alias release \
  -keyalg RSA -keysize 4096 -validity 20000 -dname "CN=Image Editor"
printf '%s\n' "$KEY_PASSWORD" > "$folder/password.txt"
certificate=$(keytool -exportcert -keystore "$key" -storepass:env KEY_PASSWORD -alias release | openssl dgst -sha256 -r | cut -d' ' -f1)

base64 < "$key" | tr -d '\n' | gh secret set RELEASE_KEY --repo "$repo" --env release
printf %s "$KEY_PASSWORD" | gh secret set RELEASE_KEY_PASSWORD --repo "$repo" --env release
gh variable set CERTIFICATE_SHA256 --repo "$repo" --env release --body "$certificate"

echo
echo "Done. Now copy this folder to a safe place, such as a USB stick: $folder"
echo "Without it nobody can update the app. Never send it to anyone."
echo "The certificate, which everyone may see: $certificate"
