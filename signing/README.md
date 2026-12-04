# Release signing (this fork)

This fork — [abdulmalek-alsharafi/cortex](https://github.com/abdulmalek-alsharafi/cortex) — signs its APKs with **its own release key**, created for this fork and held only in this repository's encrypted secrets. It is independent of the upstream project's keys and of any other project's keys.

| | SHA-256 fingerprint |
|---|---|
| **This fork's key** | `A3:27:8C:86:EC:EE:A4:25:3D:8D:B7:FA:89:E4:5B:88:12:21:6C:AC:D0:83:96:68:B2:0C:E7:AE:D2:16:0E:2F` |

Certificate: `CN=Abdulmalek Alsharafi, OU=Mobile, O=Cortex Fork`, alias `cortex`, valid 2026-12-04 → 2051-11-28.

## What this means

- Android treats this fork as a **different signer** from upstream Cortex: it cannot be installed as an update over an upstream-signed copy (uninstall the upstream copy first), and only APKs signed with this fork's key can update this fork's installs.
- There is no key-rotation lineage in this fork: every release APK carries exactly one signer, the certificate above.

## How to verify a download

Run `apksigner verify --verbose --print-certs Cortex-arm64-v8a-signed.apk` (Android SDK build-tools). The APK must verify under the v2 and v3 schemes, and its only signer certificate SHA-256 digest must be the fingerprint above.

Releases are built and signed by the [release workflow](../.github/workflows/build-release.yml) on GitHub's servers from the tagged commit, and each release also has `SHA256SUMS.txt`.

## For maintainers

The release workflow needs these repository secrets and fails without them (there is no fallback key): `RELEASE_KEYSTORE_HEX_1` … `RELEASE_KEYSTORE_HEX_6` (the keystore file, hex-encoded and split into six chunks), `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`. Losing this key means no further updates can be published for installs signed with it, so keep an offline backup of the keystore and its password.
