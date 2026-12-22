# NFC recovery LAB — experimental, read-only
This branch is NOT the upstream fix and must never be merged into dev. The separate
upstream candidate is fix/reliable-archive-sync.

- Installs under com.marchernandezmo.flipper.nfcrecovery, not the official package.
- Build uses a disposable debug certificate, no release/signing secrets, no analytics,
  no internet permission and no Android cloud backup.
- RPC queue admits only an explicit allowlist of read-only requests plus session/info.
  The lab only imports new NFC files from /ext/nfc; it does not use or commit the
  bidirectional sync manifest, update favorites, push keys, rename, delete, or
  overwrite an existing/deleted Android key.
- Compare the directory inventory with the hashed inventory before importing.
  Verify each raw download against the device's MD5 and preserve accompanying
  .shd data when importing a new main file. Existing local entries are left alone.
  MD5 here detects transfer errors, not authenticity.
- Limits: firmware RPC omits non-ASCII names, nested folders are out of scope,
  and orphan shadow files are not imported. An incomplete listing aborts.
  An already-existing local key is not silently repaired or overwritten.
- GitHub Actions only publishes an artifact after unit tests, package-ID check,
  INTERNET permission check and APK signature verification. No production release.

## Hardware checklist
Before installing or pairing, use qFlipper to back up the full SD card and export
the official mobile archive, storing both privately. Verify the backup opens.
Never uninstall the official app, clear its data, or share real NFC dumps or logs.
Force-stop the official app to avoid concurrent synchronization. Use a disposable
SD card with synthetic tags first: record the names, byte lengths and SHA-256 of
all files via USB, connect the LAB, synchronize repeatedly, disconnect during a
transfer, reconnect, then compare the complete SD snapshot. The same paths and
hashes must remain unchanged. The APK has not been validated on physical hardware.
Do not test other UI features; blocked RPC requests may display errors. The LAB
archive is not a migration or replacement for the official archive.
