package com.heimdall.nfcc.ui.components

/**
 * Shared legal policy documents for NFCC (Heimdall Technologies).
 * Aligned with Indonesian law: UU PDP (27/2022), UU ITE (11/2008 jo. 1/2024),
 * PP 71/2019, UU Perlindungan Konsumen (8/1999), and UU Perlindungan Anak / PP Tunas.
 * Reused by ProfileSetupScreen consent sheets and SettingsTab -> Tentang.
 */
data class PolicySheetContent(
    val title: String,
    val body: String
)

object PolicyDocuments {
    private const val LAST_UPDATED = "Terakhir diperbarui: 30 Desember 2026"
    private const val CONTACT_INFO = "DM @heimdall atau email empatgcv1@gmail.com"

    val privacyPolicy = PolicySheetContent(
        title = "Kebijakan Privasi",
        body = "$LAST_UPDATED\n\n" +
            "Heimdall Technologies mengelola NFCC (NF Community Center) sebagai pengendali data pribadi. Kebijakan ini menjelaskan data apa yang dikumpulkan, bagaimana diproses, dan hakmu sesuai UU No. 27 Tahun 2022 tentang Pelindungan Data Pribadi (UU PDP).\n\n" +
            "1. Data yang Dikumpulkan\n" +
            "• Data akun: email, username, nama tampilan, tanggal lahir (untuk verifikasi usia 13+), gender (opsional), dan foto profil.\n" +
            "• Konten pengguna: pesan teks, media (foto, video, GIF), dan data komunitas/negara fiksi yang kamu kirim.\n" +
            "• Data penggunaan AI: tier aktif, status langganan, dan ringkasan quota (tanpa menyimpan API key di perangkat).\n" +
            "• Laporan moderasi: deskripsi laporan dan bukti pendukung yang dikirim lewat fitur laporan.\n" +
            "• Diagnostik teknis: crash log anonim untuk stabilitas aplikasi.\n\n" +
            "2. Tujuan & Dasar Pemrosesan\n" +
            "Data diproses berdasarkan persetujuanmu, kebutuhan menjalankan fitur NFCC, keamanan sistem, pencegahan penyalahgunaan, serta kepatuhan terhadap hukum yang berlaku di Indonesia.\n\n" +
            "3. Pihak Ketiga (Pemroses Data)\n" +
            "Kami tidak menjual data pribadi kepada pihak mana pun. Untuk menjalankan fitur aplikasi, data diproses melalui:\n" +
            "• Google Firebase (Auth, Realtime Database, Crashlytics)\n" +
            "• Cloudflare Workers (API proxy dan verifikasi token)\n" +
            "• IDrive e2 (penyimpanan media dan bukti laporan)\n" +
            "• Gateway model AI (Databyte) untuk memproses prompt Heimdall AI\n" +
            "• Giphy untuk pencarian GIF\n\n" +
            "4. Penyimpanan Lokal & Keamanan\n" +
            "Cache pesan dan draft disimpan secara terenkripsi di ruang privat perangkatmu. Kamu dapat membersihkan cache kapan saja lewat menu Data & Penyimpanan. Saat logout, data sesi lokal dibersihkan otomatis.\n\n" +
            "5. Retensi & Hak Pengguna (UU PDP)\n" +
            "Kamu berhak meminta akses, perbaikan, penghapusan akun/data, serta pencabutan persetujuan melalui $CONTACT_INFO. Log sanksi dan bukti laporan keselamatan dapat disimpan secara terbatas selama diperlukan untuk moderasi atau kewajiban hukum."
    )

    val termsOfService = PolicySheetContent(
        title = "Ketentuan Layanan",
        body = "$LAST_UPDATED\n\n" +
            "NFCC (NF Community Center) adalah platform komunitas negara fiksi yang dimiliki dan dikelola oleh Heimdall Technologies. Dengan membuat akun atau memakai NFCC, kamu menyetujui ketentuan berikut.\n\n" +
            "1. Akun & Tanggung Jawab\n" +
            "Kamu bertanggung jawab penuh atas keamanan akun, password, dan seluruh aktivitas dari akunmu. Jangan membagikan akses akun atau memakai identitas orang lain tanpa izin.\n\n" +
            "2. Konten Pengguna & Lisensi Terbatas\n" +
            "Hak cipta lore, teks, gambar, dan karya yang kamu buat tetap milikmu. Kamu memberi Heimdall Technologies lisensi non-eksklusif, bebas royalti, dan berlaku global sebatas untuk menyimpan, mengompresi, membuat cache, menampilkan, dan mengirim konten tersebut agar NFCC dapat berjalan.\n\n" +
            "3. Redeem Code & Tier Heimdall AI\n" +
            "• Redeem code adalah produk digital yang aktif seketika saat ditukarkan dan bersifat non-refundable setelah berhasil dipakai, kecuali terbukti ada kegagalan teknis dari sisi NFCC yang membuat tier gagal aktif.\n" +
            "• Paket \"Seumur Hidup\" (Lifetime) berlaku selama masa operasional aktif layanan NFCC dan Heimdall AI.\n" +
            "• Heimdall Technologies berhak menyesuaikan daftar model AI, batas quota, atau struktur tier mengikuti perubahan biaya dan ketersediaan penyedia AI hulu, dengan pemberitahuan sebelumnya melalui tab Pembaruan.\n" +
            "• Penyalahgunaan seperti memalsukan redeem code, scraping otomatis, manipulasi quota, atau eksploitasi API dapat berujung pencabutan tier dan pemblokiran akun tanpa refund.\n\n" +
            "4. Penafian Heimdall AI\n" +
            "Respons Heimdall AI dihasilkan oleh model AI pihak ketiga, dapat mengandung kesalahan atau informasi yang tidak mutakhir, dan bukan nasihat hukum, medis, maupun keuangan.\n\n" +
            "5. Moderasi & Penghentian Layanan\n" +
            "Mengacu pada UU ITE dan PP 71/2019, kami berhak menghapus konten atau membatasi akun (mute, freeze, atau ban) yang melanggar hukum RI atau Panduan Komunitas. Kamu dapat mengajukan peninjauan atau banding lewat channel resmi kami.\n\n" +
            "6. Batas Open Source\n" +
            "Jika sebagian kode klien NFCC dirilis sebagai open source, lisensi tersebut hanya berlaku untuk kode repositori yang ditunjuk dan tidak mencakup merek NFCC/Heimdall Technologies, server/proxy, konfigurasi produksi, maupun data pengguna.\n\n" +
            "7. Batasan Tanggung Jawab\n" +
            "NFCC disediakan \"sebagaimana adanya\" (termasuk pada build Dev, Nightly, Alpha, Beta, Pre-release, dan RC). Sejauh diizinkan hukum Indonesia, total tanggung jawab Heimdall Technologies atas klaim terkait layanan berbayar dibatasi maksimal sebesar pembayaran yang kamu lakukan dalam 3 bulan terakhir.\n\n" +
            "8. Hukum yang Berlaku\n" +
            "Ketentuan ini tunduk pada hukum Republik Indonesia. Sengketa diupayakan selesai lewat musyawarah selama 30 hari kalender sebelum menempuh jalur hukum di Indonesia."
    )

    val communityGuidelines = PolicySheetContent(
        title = "Panduan Komunitas",
        body = "$LAST_UPDATED\n\n" +
            "NFCC dibangun supaya komunitas negara fiksi punya satu ruang bersama yang nyaman, tanpa birokrasi berlapis. Setiap komunitas boleh menjaga identitas, lore, dan aturan internalnya selama tetap sejalan dengan hukum RI dan panduan ini.\n\n" +
            "1. Saling Menghormati\n" +
            "Hargai sesama member dan karya tiap negara fiksi. Dilarang melakukan pelecehan, perundungan berat, ujaran kebencian, SARA, ancaman kekerasan, atau doxxing (menyebarkan data pribadi orang lain tanpa izin).\n\n" +
            "2. Konten & Aktivitas yang Dilarang\n" +
            "Dilarang mengirim atau menyebarkan konten yang melanggar hukum RI, termasuk penipuan, judi online, pornografi, kekerasan ekstrem/terorisme, malware, link phishing, spam, bot tanpa izin, impersonation, serta pelanggaran hak cipta.\n\n" +
            "3. Roleplay & Konflik Fiktif\n" +
            "Politik, diplomasi, maupun konflik dalam konteks roleplay negara fiksi diperbolehkan selama jelas bersifat fiktif, tidak menyerang individu nyata, dan tidak melanggar larangan di atas.\n\n" +
            "4. Penegakan & Pelaporan\n" +
            "Pelanggaran dapat ditindak bertahap mulai dari penghapusan konten, mute, freeze, hingga ban permanen (pelanggaran berat dapat langsung diblokir permanen). Gunakan fitur laporan secara jujur; penyalahgunaan laporan palsu juga dapat dikenai sanksi."
    )

    val childSafetyPolicy = PolicySheetContent(
        title = "Kebijakan Usia & Keselamatan Anak",
        body = "$LAST_UPDATED\n\n" +
            "Keselamatan anak adalah prioritas mutlak Heimdall Technologies, sejalan dengan UU Perlindungan Anak (UU 35/2014), Pasal 25 UU PDP, dan regulasi perlindungan anak di ruang digital Indonesia.\n\n" +
            "1. Batas Usia 13+\n" +
            "NFCC hanya ditujukan bagi pengguna berusia minimal 13 tahun. Pengguna berusia 13 hingga 17 tahun wajib menggunakan aplikasi dengan sepengetahuan dan persetujuan orang tua atau wali.\n\n" +
            "2. Toleransi Nol\n" +
            "Kami menerapkan toleransi nol terhadap eksploitasi seksual anak (CSAM), pelecehan, grooming, pemerasan, atau perundungan berat yang melibatkan anak di bawah umur.\n\n" +
            "3. Penanganan Prioritas & Bukti\n" +
            "Laporan terkait keselamatan anak ditangani secara prioritas dan dapat berujung ban permanen seketika. Bukti laporan disimpan secara terisolasi untuk kebutuhan moderasi dan pelaporan kepada otoritas berwenang di Indonesia apabila diwajibkan hukum.\n\n" +
            "4. Hak Orang Tua/Wali\n" +
            "Orang tua atau wali dapat menghubungi $CONTACT_INFO untuk meminta peninjauan atau penghapusan akun anak di bawah umur yang digunakan tanpa izin."
    )

    val openSourceLicenses = PolicySheetContent(
        title = "Lisensi Open Source",
        body = "NFCC dirilis di bawah lisensi GNU Affero General Public License v3.0 (AGPL-3.0).\n" +
            "Teks resmi: https://www.gnu.org/licenses/agpl-3.0.html\n\n" +
            "Library open source yang digunakan:\n\n" +
            "• AndroidX, Jetpack Compose, Material 3, Media3 (ExoPlayer & Transformer)\n" +
            "  Lisensi: Apache License 2.0\n" +
            "  https://developer.android.com/jetpack\n" +
            "  Digunakan untuk UI, pemutaran, dan transcoding video/audio di perangkat.\n\n" +
            "• Kotlin, Kotlinx Coroutines, Kotlinx Serialization\n" +
            "  Lisensi: Apache License 2.0\n" +
            "  https://kotlinlang.org/\n\n" +
            "• Firebase Android SDK (Auth, Realtime Database, Crashlytics)\n" +
            "  Lisensi: Apache License 2.0\n" +
            "  https://firebase.google.com/\n\n" +
            "• Rust Crypto & Parser Crates (aes-gcm, hmac, pbkdf2, sha2, flate2, jni, zeroize)\n" +
            "  Lisensi: MIT / Apache License 2.0\n" +
            "  https://crates.io/\n\n" +
            "Catatan: Lisensi open source hanya berlaku untuk kode klien dan library yang disebutkan di atas, tidak mencakup merek NFCC/Heimdall Technologies, server/proxy produksi, maupun data pengguna."
    )
}
