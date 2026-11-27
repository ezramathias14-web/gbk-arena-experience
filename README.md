# GBK ARENA EXPERIENCE

Website simulasi pemesanan tiket sepak bola & konser di Stadion Utama Gelora Bung Karno (GBK), Jakarta,
dengan visualisasi stadion 3D (Three.js), pemilihan tribun & kursi, checkout simulasi, dan e-ticket ber-QR Code.

> Tugas perkuliahan. **Backend 100% Java** (Spring Boot). JavaScript hanya untuk interaksi browser, animasi, dan 3D.
> Semua event, tim, artis, harga, dan transaksi bersifat **fiktif**. Tidak ada pembayaran uang sungguhan.
> Model 3D mengikuti proporsi GBK (mangkuk berbentuk lintasan atletik 400 m, lapangan 105 × 68 m, atap cincin ±930 m,
> kursi merah-putih), namun bukan replika arsitektur resmi.

## Teknologi
| Lapisan | Teknologi |
|---|---|
| Backend | Java 17+, Spring Boot 3.5, Spring MVC, Spring Data JPA, Bean Validation, Maven |
| Frontend | HTML5, CSS3, JavaScript (ES modules), Thymeleaf |
| 3D | Three.js r170 (via CDN import map) + OrbitControls |
| Database | SQL: H2 berbasis file (default, data permanen di `./data`), MySQL (profil `mysql`), PostgreSQL (profil `postgres`) |
| QR Code | ZXing (dibuat di server Java) |
| Peta | Google Maps embed & tautan petunjuk arah (tanpa API key) |
| Login | Spring Security (form login, BCrypt, CSRF) + thymeleaf-extras-springsecurity6 |
| PDF | OpenPDF (e-ticket PDF dibuat di server) |
| Test | JUnit 5, Spring Boot Test, MockMvc |

## Struktur Folder
```
gbk-arena-experience/
├── pom.xml, mvnw, mvnw.cmd, .mvn/          # Maven + Maven Wrapper
└── src/
    ├── main/java/com/gbkarena/
    │   ├── GbkArenaApplication.java        # entry point (+ @EnableScheduling)
    │   ├── config/DataSeeder.java          # data dummy: 6 tribun, 6 event, ±16.000 kursi
    │   ├── controller/                     # HomeController, EventController, CheckoutController,
    │   │                                   # TicketController, ApiController (REST), exception handlers
    │   ├── service/                        # PricingService, BookingService, SeatService, EventService,
    │   │                                   # TicketService, QrCodeService, FormatService, CodeGenerator
    │   ├── repository/                     # Spring Data JPA repositories
    │   ├── model/                          # Entity: User, Event, StadiumSection, Seat, Booking, Ticket (+ enum)
    │   └── dto/                            # record DTO untuk API & form checkout
    ├── main/resources/
    │   ├── application.properties          # H2
    │   ├── application-mysql.properties    # MySQL
    │   ├── templates/                      # Thymeleaf: index, events, event-detail, stadium, booking,
    │   │                                   # checkout, ticket, my-tickets, verify, about, error, fragments/
    │   └── static/
    │       ├── css/main.css
    │       ├── js/  stadium-layout.js  stadium3d.js  plan2d.js  stage-ui.js  booking.js  stadium-page.js  main.js
    │       └── images/  logo, lambang tim & poster (SVG fiktif), photos/ (foto asli GBK berlisensi bebas)
    └── test/java/com/gbkarena/             # PricingServiceTest, BookingFlowTest, WebLayerTest
```

## Cara Menjalankan
Prasyarat: **JDK 17 atau lebih baru** (cek `java -version`). Maven tidak wajib — gunakan wrapper `mvnw`.
Koneksi internet diperlukan saat build pertama (unduh dependensi) dan di browser (Three.js & font dari CDN).

**Windows (PowerShell / CMD):**
```powershell
.\mvnw.cmd spring-boot:run
```
**macOS / Linux:**
```bash
./mvnw spring-boot:run
```
Buka **http://localhost:8080**.

Alternatif (JAR):
```powershell
.\mvnw.cmd clean package
java -jar target/gbk-arena-experience-1.0.0.jar
```

**IntelliJ IDEA / Eclipse:** Open → pilih folder proyek (dikenali sebagai proyek Maven) → set Project SDK ke JDK 17+ →
jalankan `GbkArenaApplication`.

### Database SQL (default: H2 berbasis file)
- Data tersimpan permanen di folder `data/` — booking & tiket tetap ada setelah aplikasi di-restart.
- Data dummy hanya diisi saat database masih kosong. **Reset data:** hentikan aplikasi lalu hapus folder `data/`.
- Console: http://localhost:8080/h2-console
- JDBC URL: `jdbc:h2:file:./data/gbkarena` · user `sa` · password kosong
- Test otomatis memakai database in-memory terpisah (profil `test`), jadi tidak mengubah data Anda.

### Migrasi ke MySQL
1. `CREATE DATABASE gbk_arena CHARACTER SET utf8mb4;`
2. Set environment variable `DB_USERNAME` dan `DB_PASSWORD` (lihat `application-mysql.properties`).
3. Jalankan: `.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=mysql`

Seeder hanya mengisi data jika tabel kosong; `ddl-auto=update` menjaga data antar restart.

### PostgreSQL (database online: Render PostgreSQL, Supabase, Neon)
Set environment variable lalu aktifkan profil `postgres`:
```powershell
$env:DB_URL="jdbc:postgresql://HOST:5432/NAMA_DB?sslmode=require"
$env:DB_USERNAME="..."; $env:DB_PASSWORD="..."
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=postgres
```
Di hosting (Render/Railway): tambahkan `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` dan set `SPRING_PROFILES_ACTIVE=prod,postgres`.
Tanpa itu, versi online memakai H2 di disk server (data kembali awal jika server dibuat ulang).

## Fitur & Alur
1. **Beranda** – hero foto asli GBK malam hari, tombol *Explore Stadium*, event populer, kategori Football/Concert, tabel harga.
2. **Stadion 3D** (`/stadium`) – rotasi 360° (drag / sentuh), zoom (scroll / pinch / tombol ±), rotasi otomatis,
   kamera Isometric / Aerial / Sideline / Belakang Gawang dengan transisi animasi, atap cincin, lintasan atletik,
   lampu sorot malam. Klik tribun → detail area & pilihan event.
3. **Event** – 3 pertandingan (tim, logo, kompetisi, jadwal) & 3 konser (artis, poster, tanggal, jam, open gate, layout panggung).
   Konser menampilkan model panggung di 3D/2D (Utara, Selatan, atau tengah).
4. **Pilih tribun & kursi** (`/events/{slug}/book`) – lewat stadion 3D, denah 2D, atau daftar. Seat map per blok/baris/kursi:
   hijau = tersedia, biru = dipilih, abu-abu = tidak tersedia, emas = VIP/VVIP. Klik kursi → info kursi & harga, maks. 8 kursi.
5. **Harga dihitung backend** – `POST /api/pricing/quote` (PricingService): harga × jumlah + biaya layanan 5%.
6. **Checkout** – ringkasan event, jadwal, kategori, blok, kursi, jumlah, harga, biaya layanan, total.
   Kursi ditahan 10 menit (status HELD), scheduler Java melepas booking kedaluwarsa. Optimistic locking (`@Version`) mencegah double booking.
7. **Akun (login & registrasi)** – `/register`, `/login`, `/account`. Password di-hash BCrypt di tabel `app_user`.
   Checkout tetap bisa tanpa akun (tamu); jika login, data pemesan terisi otomatis dan semua tiket tampil di *Akun Saya*.
   Daftar dengan email yang pernah dipakai checkout tamu → tiket lama ikut masuk ke akun.
   **Akun demo:** `demo@gbkarena.test` / `demo12345` (data uji).
8. **Identifikasi tribun geografis** – klik di 3D/denah diklasifikasikan dari posisi titik terhadap lapangan
   (garis diagonal dari sudut lapangan: belakang gawang selalu North/South, sisi panjang East/West, tribun bawah barat VVIP/VIP).
   Aturan yang sama ada di JS (`classifyPoint`) dan Java (`StadiumZoneService`, `GET /api/stadium/zone?x=&y=&z=`); klik 3D dikonfirmasi ke server.
9. **Lihat dari kursi (scene 3D)** – setelah memilih kursi, tombol *Lihat dari kursi ini* memindahkan kamera ke posisi mata di kursi itu (perkiraan).
10. **Lokasi & Google Maps** – peta GBK (mode Peta/Satelit), tombol *Petunjuk Arah*, dan titik akses
   dengan filter *Semua Titik / Stadion GBK / MRT & Transit / Kuliner Sekitar*, kartu tempat, dan panel *Pencari Rute*
   (saran pencarian, kotak cari, tombol *Lokasi Saya* untuk rute dari posisi Anda). Data titik dikurasi di `VenueService` (Java):
   `GET /api/venue` dan `GET /api/venue/search?q=`. Tidak memerlukan API key.
11. **E-ticket** – nomor tiket unik (`GBK-yyMMdd-XXXXXX`), QR Code PNG dari server, status transaksi, cetak/simpan PDF.
   Tombol **Unduh PDF** (`GET /tickets/{kode}/pdf`, satu halaman per tiket dengan QR). Cari ulang di **Tiket Saya** / **Akun Saya**, verifikasi di `/verify/{nomorTiket}`.

| Kategori | Harga |
|---|---|
| VVIP | Rp2.500.000 |
| VIP | Rp1.500.000 |
| West Stand | Rp750.000 |
| East Stand | Rp500.000 |
| North Stand | Rp350.000 |
| South Stand | Rp350.000 |

### REST API
| Method | Endpoint | Keterangan |
|---|---|---|
| GET | `/api/sections?eventId=1` | Kategori + sisa kursi |
| GET | `/api/events/{id}/availability` | Sisa kursi per kategori |
| GET | `/api/events/{id}/sections/{code}/seats` | Seat map (blok → baris → kursi) |
| POST | `/api/pricing/quote` | Body `{"eventId":1,"seatIds":[1,2]}` → harga dari Java |
| GET | `/api/tickets/{nomor}/verify` | Verifikasi tiket |
| GET | `/api/venue` | Lokasi GBK, tautan Google Maps & titik akses |
| GET | `/api/venue/search?q=` | Pencari rute & info sekitar GBK |
| GET | `/api/stadium/zone?x=&y=&z=` | Tribun untuk titik 3D (klasifikasi geografis) |

## Online-kan (Deploy)
Proyek sudah siap di-deploy ke hosting yang mendukung **Docker**:
- `Dockerfile` – build JAR dengan Maven lalu jalankan di JRE 17 (heap dibatasi 300 MB agar muat di paket gratis ±512 MB).
- `render.yaml` – konfigurasi Render (Blueprint).
- `application-prod.properties` – profil produksi: H2 console dimatikan, cache aktif.
- `server.port=${PORT:8080}` – otomatis memakai port dari hosting.

> Tanpa PostgreSQL, versi online memakai H2 di disk server: data bisa kembali awal saat server dibuat ulang (deploy baru / paket gratis). Untuk data permanen online, pakai profil `postgres`.
> Pada paket gratis, server bisa "tidur" saat tidak dipakai; akses pertama setelahnya butuh ±1 menit.

### 1. Unggah ke GitHub
```powershell
git init
git add .
git commit -m "GBK Arena Experience"
gh repo create gbk-arena-experience --public --source . --push
```
(atau buat repository di github.com lalu ikuti petunjuk *push an existing repository*.)

### 2a. Render (render.com)
1. Login dengan akun GitHub → **New +** → **Blueprint** → pilih repository `gbk-arena-experience`.
2. Render membaca `render.yaml` dan membangun `Dockerfile` (build pertama ±5–10 menit).
3. Selesai → link seperti `https://gbk-arena-experience.onrender.com` siap dibagikan.

Alternatif tanpa Blueprint: **New + → Web Service** → pilih repo → Runtime **Docker** → Instance **Free** → Deploy.

### 2b. Railway (railway.app)
**New Project → Deploy from GitHub repo** → pilih repo. Railway otomatis memakai `Dockerfile`.
Lalu **Settings → Networking → Generate Domain** untuk mendapatkan link publik.

### Cek sebelum dibagikan
Buka link → Beranda, Stadion 3D, pilih kursi, checkout, e-ticket. Jika gagal, lihat tab **Logs** di dashboard hosting.

## Kredit Foto
Foto asli GBK diambil dari Wikimedia Commons dengan lisensi bebas (detail di `static/images/photos/CREDITS.txt`):
- `gbk-night.jpg` – Daddynnoob, **CC0** ([sumber](https://commons.wikimedia.org/wiki/File:Stadion_Utama_Gelora_Bung_Karno,_5_Oktober_2026.jpg))
- `gbk-tribune.jpg` – Ditjen Cipta Karya, Kementerian PUPR, **Public Domain** ([sumber](https://commons.wikimedia.org/wiki/File:GBK_Main_Stadium_new_seats.jpg))

Logo tim, poster, dan nama event tetap fiktif.

## Cara Pengujian
### Otomatis
```powershell
.\mvnw.cmd test
```
35 test:
- `StadiumZoneServiceTest` – 15 titik: belakang gawang → North/South, sudut, sisi panjang, VVIP/VIP.
- `AuthFlowTest` – /account wajib login, login akun demo, registrasi + auto-login, email ganda ditolak, validasi password, CSRF.
- `PricingServiceTest` – daftar harga sesuai spesifikasi, subtotal/biaya layanan/total, batas tiket, format Rupiah.
- `BookingFlowTest` – PDF e-ticket valid, data dummy termuat, quote dari backend, alur reserve → confirm → tiket + QR, kursi HELD tidak bisa dipesan ulang,
  konfirmasi idempoten, cancel melepas kursi, tidak boleh mencampur kategori.
- `WebLayerTest` – semua halaman merender (200), event tidak ada → 404, API sections/seats, API venue + peta Google Maps, validasi quote kosong → 400.

### Manual (skenario demo)
1. Beranda → **Explore Stadium** → putar, zoom, coba tiap tombol kamera & rotasi 360°, klik tribun → detail muncul.
2. **Events** → pilih *Aurora Skies* → **Pilih Tribun & Kursi** → klik tribun di 3D (atau tab *Denah 2D*).
3. Pilih 2–3 kursi hijau → ringkasan menampilkan harga dari server → **Lanjut ke Checkout**.
4. Kirim form kosong → pesan validasi muncul. Isi nama, email, centang persetujuan → **Konfirmasi Pembelian**.
5. E-ticket dengan QR tampil → **Cetak / Simpan PDF** → klik *Verifikasi tiket*.
6. Kembali ke halaman kursi event yang sama → kursi tadi kini abu-abu (terjual).
7. **Tiket Saya** → cari dengan email yang dipakai.
8. Uji responsif: DevTools (Ctrl+Shift+M) → iPhone/iPad; 3D bisa diputar dengan jari, seat map dapat digeser.
9. Uji API: `curl http://localhost:8080/api/events/1/sections/VVIP/seats`
