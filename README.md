# InjectApk

Alat diagnosis crash APK untuk Android 28–35. Analisis statis (manifest, dex, ELF/ABI),
penangkapan `logcat` nyata, rebuild + tanda tangan ulang APK, penggabungan split, dan
laporan Markdown di `/storage/emulated/0/InjectApk-Results/`.

## Modul

| Modul | Isi |
|---|---|
| `:app` | UI Compose, use case, installer, report writer, Shizuku |
| `:apkcore` | ZIP reader/writer, parser/writer AXML, header DEX, ELF, v1/v2 signer |
| `:engine` | Parser native C++ (ZIP, DEX, ELF, AXML) lewat JNI |
| `:testapp` | Aplikasi uji yang sengaja crash (Java, native SIGSEGV, ANR, OOM) |

## Build

Tidak ada `gradle-wrapper.jar` di repo. Di CI gunakan Gradle 8.9:

```bash
gradle wrapper --gradle-version 8.9
./gradlew :app:assembleRelease
```

Keystore release dibaca dari environment:

```
INJECTAPK_KEYSTORE          path ke file .jks
INJECTAPK_STORE_PASSWORD
INJECTAPK_KEY_ALIAS
INJECTAPK_KEY_PASSWORD
```

Tanpa keystore, build tetap berjalan tetapi APK release tidak ditandatangani.

## Alur

1. Splash → onboarding izin (notifikasi, penyimpanan, latar belakang, Shizuku) → dokumen → home.
2. Home: pilih **Apk Terinstall** (analisis + logcat) atau **File APK** (analisis + rebuild + install).
3. Proses berjalan per langkah; laporan ditulis ke `InjectApk-Results/log.<paket>.md`.
4. Antisplit: gabungkan base + configuration split, tanda tangani ulang, pasang.
5. File Manager dua panel: ketuk/lama-tekan APK → kirim ke InjectApk atau Antisplit.

## Batasan yang disengaja

- Aplikasi terinstall tidak di-rebuild: tanda tangan baru memaksa uninstall total.
- `assets/crashagent/crashagent.dex` tidak disertakan; rebuild berjalan manifest-only
  (`android:debuggable=true`) dan tetap valid.
- Antisplit menggabungkan `lib/` dan aset; `resources.arsc` tidak bisa digabung tanpa `aapt2`.
- Tanpa Shizuku: tidak ada `pm install` senyap maupun logcat lintas aplikasi; installer
  memakai dialog konfirmasi sistem.
