#!/usr/bin/env bash
# Creates the key that signs release builds, and the keystore.properties that points to it.
# Run it once, in your own terminal. It never overwrites an existing key.
set -euo pipefail
umask 077 # Everything created here is readable by you only.

project_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
properties="$project_dir/keystore.properties"
key_dir="$HOME/.android-keys"
keystore="$key_dir/behisebe-release.p12"

fail() {
    echo "$1" >&2
    exit 1
}

command -v keytool >/dev/null || fail "keytool was not found. Install a JDK first."
[ ! -e "$keystore" ] || fail "$keystore already exists. Keep it: updates must be signed with the same key."
[ ! -e "$properties" ] || fail "$properties already exists. Nothing was changed."
[ -t 0 ] || fail "Run this in a terminal, so that the password can be typed without being shown."

IFS= read -rsp "Choose a password for the release key: " password
echo
IFS= read -rsp "Type it again: " repeated
echo
[ "$password" = "$repeated" ] || fail "The passwords differ. Nothing was created."
[ "${#password}" -ge 8 ] || fail "Use at least 8 characters. Nothing was created."
if LC_ALL=C grep -q '[^!-~]' <<<"$password"; then
    fail "Use only unaccented letters, digits and symbols, without spaces. Nothing was created."
fi

mkdir -p "$key_dir"
chmod 700 "$key_dir"
# Through the environment, because other users can see the arguments of a running command.
BEHISEBE_KEY_PASSWORD="$password" keytool -genkeypair \
    -keystore "$keystore" -storetype PKCS12 -storepass:env BEHISEBE_KEY_PASSWORD \
    -alias behisebe -keyalg RSA -keysize 4096 -validity 36500 -dname "CN=Behisebe"

# In a properties file a backslash starts an escape sequence.
{
    printf 'storeFile=%s\n' "${keystore//\\/\\\\}"
    printf 'keyAlias=behisebe\n'
    printf 'password=%s\n' "${password//\\/\\\\}"
} >"$properties"

cat <<DONE

Created $keystore
    and $properties (ignored by git; it contains the password)

Copy the key to a second safe place and keep the password in a password manager. Without both you
cannot update an installed app: you would have to uninstall it, which deletes its data.
DONE
