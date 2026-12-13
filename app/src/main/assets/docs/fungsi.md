Fungsi Aplikasi

InjectApk adalah alat diagnostik untuk menemukan penyebab aplikasi Android berhenti
secara tiba-tiba. Aplikasi ini membaca struktur APK — manifest, kode dex, resource, dan
library native per arsitektur (ABI) — lalu menjalankan pemindaian untuk mengidentifikasi
komponen yang berisiko memicu crash, seperti arsitektur native yang tidak cocok dengan
perangkat, komponen yang diekspor tanpa validasi, serta ketidaksesuaian SDK.

Saat aplikasi target dijalankan, InjectApk menangkap log sistem secara langsung dan
menyalin jejak kesalahan (stack trace) apa adanya. Setiap temuan disusun menjadi laporan
berformat Markdown di folder InjectApk-Results, sehingga dapat dibaca, dibagikan, atau
dilampirkan ke laporan bug.

Seluruh proses berjalan di perangkat; tidak ada data yang dikirim ke server mana pun.
