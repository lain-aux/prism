# Prism

Partition backups for Android, on glass.

Prism writes a device partition to an image, or a set of partitions to one archive, without a PC and without a custom recovery. It needs root, because reading `/dev/block/by-name/*` needs root. Everything else, the compression, the encryption, the checksums, happens in the app.


## Screens

Captured from the debug build on an API 34 emulator with the demo dataset, because an emulator has no root:

| | |
|---|---|
| ![Backup](docs/01-backup.png) | ![Partitions](docs/02-partitions.png) |
| ![Archives](docs/03-archives.png) | ![Settings](docs/04-settings.png) |

## What it does

- **Quick profiles.** IMEI and identity (NVRAM, NV data, persist, modem stashes), boot chain, modem firmware, system (`super`), or everything. A profile is a list of partition names, so it works on any vendor and any slot, and partitions the device does not have are skipped.
- **`.img` or archive.** One partition can be written as a plain `.img` you can flash with fastboot or dd. Several partitions go into one `.prism` archive.
- **Compression.** None, or Deflate. The choice is per archive, and the header records it.
- **Password protection.** AES-256-GCM in 4 MB chunks, key derived with PBKDF2-HMAC-SHA256 at 210,000 rounds. The header stays readable so the app can list an archive without the password; the payload does not.
- **Checksums.** Every partition is hashed while it is read, and the digests are written in a footer at the end of the archive. An archive without a footer is an interrupted backup, and Prism says so instead of pretending the file is fine.
- **Verify.** Re-reads the archive and compares every digest against the footer.
- **Restore.** Writes an archive back to `/dev/block/by-name/*`, behind two confirmations.
- **Save a copy.** Puts the archive in `Download/Prism` through MediaStore so other apps and your PC can reach it.
- **Runs in a service.** A foreground service with a wake lock, so a long `super` or `userdata` read survives the screen going off, with progress and a cancel action in the notification.

## Size

The release build is 5.4 MB. Two things get it there. R8 with resource shrinking collapses eight dex files of debug bytecode into one of about 3.4 MB. And the app does not ship the whole SF Symbols catalog: the published Glasmio icons AAR carries 7,151 names, Prism uses 68, so CI strips the catalog out of the AAR and the app carries its own pack under `app/src/main/assets/glasmio`. Regenerate that pack with `scripts/subset_sfcompose.py` whenever a new symbol is referenced; a blank icon means a missing name.

`scripts/apk-report.sh` prints an APK's compressed size split by content, and CI runs it on both builds.

## Design

The interface is liquid glass, built on [Glasmio](https://github.com/NEORUAA/Glasmio) (`io.github.neoruaa.glasmio`). Prism supplies no glass of its own: the top bar, the bottom navigation, the grouped lists, the switches, the segmented controls and the search field are the kit's own components, and the backdrop is the kit's host with a dark sampled colour and no wallpaper, so the material comes from the kit rather than from an image.

The archive password lives in Settings. It is stored as an AES-GCM key in the Android keystore, and "Ask every time" prompts before each backup instead. Backups can be written to a folder you pick with the system picker; the archive is copied there when a run finishes.
Reading Apple's Human Interface Guidelines shaped the decisions more than any one component:

- **One accent, everything else is material.** Colour is a state signal (selection, progress, danger), not decoration. The background is a single dark colour; the material comes from the kit's own glass surfaces and their elevation, not from a wallpaper.
- **A floating tab bar.** A capsule that sits above the content with the safe area respected, four destinations, the selected one carrying a translucent lens and a label. The bar is a sibling of the content, never a cut-out in it.
- **Large titles that belong to the screen.** Each screen opens with a 42 pt title and one line of context, and the content scrolls under it.
- **Depth, not borders.** Grouping comes from glass surfaces with generous corner radii, not from outlines or dividers. Hairlines only separate rows inside a single surface.
- **Motion that explains.** The tab indicator springs between destinations; progress moves; nothing else animates for its own sake.
- **Type with intent.** One family, tight tracking on large sizes, and small caps only for section labels.

Design notes, including the guideline behind each decision: [docs/DESIGN.md](docs/DESIGN.md).

## Archive format

```
[ "PRISM-ARC1" ][ int32 headerLength ][ header JSON ][ payload ][ footer JSON ][ int32 footerLength ]
```

- The **header** is plain JSON: creation time, app version, profile, device, compression, KDF parameters, salt, nonce, and the entry list with each partition's raw size.
- The **payload** is one continuous stream: each entry's raw bytes in order, deflated if requested, then encrypted in 4 MB chunks if a password was set. Each chunk carries its own GCM tag, and the nonce is an 8-byte random prefix plus a 32-bit counter.
- The **footer** holds the per-entry SHA-256 and the payload length. It is written last, so its absence is proof that the run did not finish.

Restoring is done from the header's entry list and the current device's partition names, so an archive made on one build of a device can be restored on another as long as the partition names still exist.

## Build

```bash
gradle assembleDebug
```

CI builds a debug APK on every push and uploads it as an artifact. A release APK is signed with the debug key on purpose: it is for installing on your own device, not for distribution.

- minSdk 31 (the glass needs `RenderEffect`; the lens needs Android 13)
- targetSdk 36, AGP 8.13.2, Kotlin 2.4.21, Compose BOM 2026.12.00

## Warnings

- Root is required and Prism asks your root manager for it. It runs `su -c` and nothing else.
- Restore overwrites partitions. A wrong image on `boot`, `vendor_boot` or an identity partition can leave the device unable to boot. Prism asks twice; it cannot ask for the third time for you.
- Identity partitions hold your IMEI. If you back them up, treat the archive as private, and use a password.
- The archive is not a filesystem image of `userdata`; it is a raw partition copy. It is only as good as the read that produced it, which is why the checksums exist.

## Credits

- Glass: [NEORUAA/Glasmio](https://github.com/NEORUAA/Glasmio), Apache-2.0.
- Design reference: Apple Human Interface Guidelines, Materials, Tab bars, Layout, Typography.

## Licence

MIT.
