# SIKopDes — KD1 Backend (Keanggotaan, Simpanan & Autentikasi)

Backend microservice **KD1** untuk **Sistem Informasi Koperasi Desa (SIKopDes)** — Kelompok **C01** (Mata Kuliah Arsitektur dan Pemrograman Aplikasi Perusahaan / APAP).

Service **KD1** bertindak sebagai **Identity Provider (IdP)** tunggal seluruh ekosistem SIKopDes serta pengelola domain **Keanggotaan**, **Simpanan**, **Kepatuhan Simpanan Wajib**, **Penarikan Simpanan**, **Tutup Buku & SHU**, **Dashboard/Statistik**, dan **Integrasi Internal Antarservice (KD2–KD5)**.

---

## Daftar Isi

1. [Tech Stack](#tech-stack)
2. [Fitur Utama](#fitur-utama)
3. [Arsitektur Keamanan & RBAC](#arsitektur-keamanan--rbac)
4. [Struktur Proyek](#struktur-proyek)
5. [Entitas & Siklus Bisnis](#entitas--siklus-bisnis)
6. [Dokumentasi API](#dokumentasi-api)
7. [Data Seeder & Akun Default](#data-seeder--akun-default)
8. [Konfigurasi Environment Variables](#konfigurasi-environment-variables)
9. [Menjalankan Secara Lokal](#menjalankan-secara-lokal)
10. [Pengujian & Code Coverage](#pengujian--code-coverage)
11. [Deployment Production (AWS EC2), CI/CD & Monitoring](#deployment-production-aws-ec2-cicd--monitoring)

---

## Tech Stack

| Komponen | Teknologi |
| --- | --- |
| Bahasa & Runtime | Java 25 Toolchain (`options.release = 21`), Eclipse Temurin JRE 25 |
| Framework | Spring Boot `4.1.1` (WebMVC, Data JPA, Validation, Actuator, Security) |
| Autentikasi | Spring Security OAuth2 Resource Server + Nimbus JOSE+JWT (`HS256`) |
| Database | PostgreSQL 16 (`sikd1_db`) untuk lokal & produksi; H2 in-memory untuk testing |
| Build & Testing | Gradle Wrapper, JUnit 5, Spring Security Test, JaCoCo `0.8.13` (min. 80%) |
| Monitoring | Micrometer + Prometheus + Grafana (auto-provisioned dashboard) |
| Container & Proxy | Docker (multi-stage non-root), Docker Compose, Nginx 1.27 (Blue-Green Proxy) |
| CI/CD | GitLab CI/CD (Buildah + SSH Blue-Green Zero-Downtime Deployment) |

---

## Fitur Utama

- **Identity Provider (IdP) & Manajemen Akun**: Login JWT (`HS256`, TTL 8 jam), profil pengguna (`/api/auth/me`), ganti password mandiri, serta CRUD akun tervalidasi ke KD3 (gerai) dan KD4 (gudang).
- **Siklus Hidup Keanggotaan**: Pendaftaran calon anggota, verifikasi/penolakan, aktivasi otomatis via setoran simpanan pokok, perubahan status manual (`AKTIF` / `NONAKTIF`), serta proses keluar anggota (`DELETE /api/anggota/{id}/keluar`) yang terintegrasi dengan KD2 & KD5.
- **Manajemen Simpanan**: Pencatatan Simpanan Pokok, Wajib (validasi periode `YYYY-MM` terhadap `tanggalAktivasi` dan bulan berjalan), dan Sukarela (validasi ketat menolak field `periode`), koreksi transaksi, dan pembatalan (soft-delete).
- **Kepatuhan Simpanan Wajib & Scheduler Otomatis**: Job terjadwal (`ComplianceJob`) yang mengevaluasi tunggakan 3 bulan berturut-turut, mencatat entitas `PemeriksaanKepatuhan`, menonaktifkan anggota secara otomatis, serta membekukan plafon di KD2 & KD5.
- **Penarikan Simpanan Sukarela**: Penarikan manual oleh pengurus serta debit & pembatalan debit otomatis dari service internal (KD2, KD3, KD5) untuk pembayaran angsuran/transaksi.
- **Tutup Buku & Pembagian SHU**: Pembuatan periode tahun buku, kalkulasi alokasi SHU (Jasa Modal + Jasa Usaha dari kontribusi KD2, KD3, KD5), penetapan, dan distribusi otomatis SHU ke simpanan sukarela anggota aktif.
- **Dashboard, Statistik & Audit Trail**: Ringkasan dashboard pengurus, statistik keanggotaan/simpanan, serta riwayat perubahan status anggota yang terhubung dengan log pemeriksaan kepatuhan.

---

## Arsitektur Keamanan & RBAC

### 1. Autentikasi JWT (Stateless)

- Endpoint login: `POST /api/auth/login`
- Algoritma: `HS256` menggunakan `JWT_SECRET` (dibagikan ke KD2–KD5 agar tiap service memverifikasi token secara *stateless* tanpa memanggil KD1).
- Masa aktif token: **8 jam**.
- Klaim wajib dalam payload JWT:
  - `sub`: ID Akun (format `AKNxxxx`)
  - `username`, `nama`, `role`
  - `anggotaId` (khusus `ANGGOTA`), `geraiId` (khusus `KASIR`), `gudangId` (khusus `PETUGAS_GUDANG`)

### 2. Matriks Role (RBAC)

| Role | Hak Akses di KD1 |
| --- | --- |
| `ADMIN` | Akses penuh seluruh modul termasuk manajemen akun (`/api/akun/**`). |
| `PENGURUS` | Kelola anggota, simpanan, kepatuhan, penarikan, tutup buku/SHU, riwayat status, dashboard, dan statistik. |
| `ANGGOTA` | Akses *read-only* data milik sendiri (*ownership check* via `anggotaId` pada JWT): profil anggota, saldo sukarela, simpanan, riwayat status, penarikan, dan riwayat SHU. |
| `KASIR` | Login melalui KD1 (terikat `geraiId`), akses `/api/auth/me` dan `/api/akun/me/password`. |
| `PETUGAS_GUDANG` | Login melalui KD1 (terikat `gudangId`), akses `/api/auth/me` dan `/api/akun/me/password`. |

### 3. Keamanan Endpoint Internal (`/api/internal/**`)

- Seluruh endpoint di bawah `/api/internal/**` tidak menggunakan JWT, melainkan wajib menyertakan header `X-API-KEY` yang cocok dengan variabel `API_KEY` (diverifikasi oleh `ApiKeyFilter`).
- Permintaan tanpa atau dengan `X-API-KEY` yang salah akan ditolak dengan status `401 Unauthorized`.
- Jika komunikasi ke service eksternal (KD2–KD5) gagal/tidak dapat dijangkau, KD1 mengembalikan `503 Service Unavailable`.

---

## Struktur Proyek

```text
kd1-be/
├── .gitlab-ci.yml                  # Pipeline CI/CD (test -> build -> blue-green deploy)
├── Dockerfile                      # Multi-stage build (JDK 25 -> JRE 25 non-root)
├── build.gradle                    # Dependensi, konfigurasi JUnit & JaCoCo (>= 80%)
├── docker-compose.yml              # Stack lokal (PostgreSQL, Prometheus, Grafana)
├── docker-compose.prod-db.yml      # Stack produksi EC2 (DB, Nginx Proxy, Prometheus, Grafana)
├── prometheus.yaml                 # Konfigurasi scrape Prometheus lokal
├── prometheus.prod.yaml            # Konfigurasi scrape Prometheus produksi
├── nginx/                          # Konfigurasi Nginx Blue-Green reverse proxy
│   ├── default.conf
│   ├── active-upstream.conf
│   └── active-slot
├── monitoring/grafana/             # Auto-provisioning datasource & dashboard Grafana
└── src/
    ├── main/
    │   ├── java/apap/tk/c01/kd1/
    │   │   ├── config/             # CORS, SecurityConfig, JwtTokenProvider, ApiKeyFilter
    │   │   ├── controller/         # 11 REST Controller (publik, terautentikasi, internal)
    │   │   ├── dto/                # Request & Response DTO + BaseResponse
    │   │   ├── exception/          # GlobalExceptionHandler & custom exceptions
    │   │   ├── model/              # 8 Entity JPA + Enum Role
    │   │   ├── repository/         # Spring Data JPA Repositories
    │   │   ├── scheduler/          # ComplianceJob (scheduler kepatuhan)
    │   │   ├── seeder/             # DataSeeder (data awal & akun default idempoten)
    │   │   └── service/            # Interface & implementasi business logic + ExternalClientService
    │   └── resources/
    │       ├── application.yaml
    │       ├── application-local.yaml
    │       └── application-prod.yaml
    └── test/                       # 16 kelas unit & integration test (H2 + MockMvc)
```

---

## Entitas & Siklus Bisnis

### Entitas Utama (`sikd1_db`)

1. **`Akun`** (`AKNxxxx`) — Kredensial pengguna, role, status aktif, dan relasi `anggotaId`/`geraiId`/`gudangId`.
2. **`Anggota`** (`ANGxxxx`) — Data keanggotaan, `nomorAnggota`, NIK, email, `tanggalDaftar`, `tanggalAktivasi`, dan `statusKeanggotaan`.
3. **`RiwayatStatusAnggota`** (`RSTxxxx`) — Jejak perubahan status anggota beserta aktor (`PENGURUS`/`SISTEM`) dan referensi `pemeriksaanId`.
4. **`Simpanan`** (`SMPxxxx`) — Transaksi simpanan `POKOK`, `WAJIB`, dan `SUKARELA` (dengan soft-delete pembatalan).
5. **`PemeriksaanKepatuhan`** (`PKPxxxx`) — Log eksekusi pemeriksaan kepatuhan simpanan wajib (otomatis/manual).
6. **`PenarikanSimpanan`** (`PNRxxxx`) — Catatan penarikan simpanan sukarela manual maupun debit internal.
7. **`PeriodeTutupBuku`** (`PTBxxxx`) — Data periode tahun buku, total SHU, proporsi jasa modal & jasa usaha, dan status (`DRAFT` → `DIHITUNG` → `DITETAPKAN` → `DIBAGIKAN`).
8. **`AlokasiSHU`** (`SHUxxxx`) — Rincian perhitungan dan distribusi SHU per anggota pada suatu periode tutup buku.

### Siklus Status Anggota

```text
MENUNGGU_VERIFIKASI ──(tolak)──> DITOLAK
        │
   (verifikasi)
        ▼
MENUNGGU_SETORAN_POKOK ──(setor simpanan pokok)──> AKTIF ◄──(aktifkan kembali)──► NONAKTIF
                                                     │                               │
                                                     └──────────(keluar*)────────────┘
                                                                   ▼
                                                                KELUAR
```

*\*Keluar anggota (`DELETE /api/anggota/{id}/keluar`) memeriksa bebas pinjaman/tagihan ke KD2 & KD5. Jika masih ada kewajiban → `409 Conflict`; jika lolos → status menjadi `KELUAR`, akun `ANGGOTA` dinonaktifkan, dan plafon KD2 & KD5 ditutup.*

---

## Dokumentasi API

Seluruh response menggunakan format standar `BaseResponse`:

```json
{
  "status": 200,
  "message": "Pesan hasil operasi",
  "timestamp": "2026-12-02T01:14:37.342+07:00",
  "data": {}
}
```

### 1. Autentikasi (`/api/auth`)

| Method | Endpoint | Akses | Deskripsi |
| --- | --- | --- | --- |
| `POST` | `/api/auth/login` | Publik | Login dan mendapatkan JWT `HS256` (aktif 8 jam). |
| `GET` | `/api/auth/me` | Authenticated | Mengambil profil akun dari token aktif. |

### 2. Manajemen Akun (`/api/akun`)

| Method | Endpoint | Akses | Deskripsi |
| --- | --- | --- | --- |
| `GET` | `/api/akun` | `ADMIN` | Daftar seluruh akun (filter `role`, `aktif`, `search`). |
| `GET` | `/api/akun/{id}` | `ADMIN` | Detail akun berdasarkan ID. |
| `POST` | `/api/akun` | `ADMIN` | Membuat akun baru (validasi `geraiId` ke KD3 / `gudangId` ke KD4 / `anggotaId`). |
| `PUT` | `/api/akun/{id}` | `ADMIN` | Memperbarui data akun. |
| `DELETE` | `/api/akun/{id}` | `ADMIN` | Menonaktifkan akun. |
| `PUT` | `/api/akun/me/password` | Authenticated | Mengubah password akun yang sedang login. |

### 3. Keanggotaan (`/api/anggota`)

| Method | Endpoint | Akses | Deskripsi |
| --- | --- | --- | --- |
| `GET` | `/api/anggota` | `ADMIN`, `PENGURUS` | Daftar seluruh anggota (filter `status`, `search`). |
| `GET` | `/api/anggota/{id}` | `ADMIN`, `PENGURUS`, `ANGGOTA` (milik sendiri) | Detail anggota beserta ringkasan simpanan & riwayat status. |
| `POST` | `/api/anggota` | `ADMIN`, `PENGURUS` | Pendaftaran calon anggota baru (`MENUNGGU_VERIFIKASI`). |
| `PUT` | `/api/anggota/{id}` | `ADMIN`, `PENGURUS` | Memperbarui profil anggota. |
| `POST` | `/api/anggota/{id}/verifikasi` | `ADMIN`, `PENGURUS` | Verifikasi pendaftaran → `MENUNGGU_SETORAN_POKOK`. |
| `POST` | `/api/anggota/{id}/tolak` | `ADMIN`, `PENGURUS` | Menolak pendaftaran → `DITOLAK`. |
| `PUT` | `/api/anggota/{id}/status` | `ADMIN`, `PENGURUS` | Mengubah status anggota (`AKTIF` / `NONAKTIF`) + bekukan plafon KD2/KD5 jika `NONAKTIF`. |
| `DELETE` | `/api/anggota/{id}/keluar` | `ADMIN`, `PENGURUS` | Memproses anggota keluar (cek kewajiban KD2 & KD5, nonaktifkan akun, tutup plafon). |
| `GET` | `/api/anggota/{id}/saldo-sukarela` | `ADMIN`, `PENGURUS`, `ANGGOTA` (milik sendiri) | Mengambil saldo simpanan sukarela tersedia milik anggota. |

### 4. Simpanan & Kepatuhan (`/api/simpanan`)

| Method | Endpoint | Akses | Deskripsi |
| --- | --- | --- | --- |
| `GET` | `/api/simpanan` | `ADMIN`, `PENGURUS`, `ANGGOTA` (milik sendiri) | Daftar transaksi simpanan dengan filter jenis, anggota, tanggal, status. |
| `GET` | `/api/simpanan/{id}` | `ADMIN`, `PENGURUS`, `ANGGOTA` (milik sendiri) | Detail transaksi simpanan. |
| `POST` | `/api/simpanan/pokok` | `ADMIN`, `PENGURUS` | Catat simpanan pokok sekaligus mengaktifkan anggota (`AKTIF`) dan mengatur `tanggalAktivasi`. |
| `POST` | `/api/simpanan` | `ADMIN`, `PENGURUS` | Catat simpanan `WAJIB` atau `SUKARELA`. |
| `PUT` | `/api/simpanan/{id}` | `ADMIN`, `PENGURUS` | Koreksi transaksi simpanan. |
| `DELETE` | `/api/simpanan/{id}` | `ADMIN`, `PENGURUS` | Pembatalan transaksi simpanan (soft-delete + alasan). |
| `GET` | `/api/simpanan/kepatuhan` | `ADMIN`, `PENGURUS` | Ringkasan kepatuhan simpanan wajib + 5 riwayat pemeriksaan terakhir. |
| `POST` | `/api/simpanan/kepatuhan/trigger` | `ADMIN`, `PENGURUS` | Menjalankan job pemeriksaan kepatuhan secara manual. |

### 5. Riwayat Status, Penarikan, Tutup Buku/SHU, Dashboard & Statistik

| Method | Endpoint | Akses | Deskripsi |
| --- | --- | --- | --- |
| `GET` | `/api/riwayat-status` | `ADMIN`, `PENGURUS`, `ANGGOTA` (milik sendiri) | Daftar riwayat perubahan status anggota. |
| `GET` | `/api/riwayat-status/{id}` | `ADMIN`, `PENGURUS`, `ANGGOTA` (milik sendiri) | Detail riwayat status (menyertakan detail `PemeriksaanKepatuhan` jika oleh `SISTEM`). |
| `GET` | `/api/penarikan` | `ADMIN`, `PENGURUS`, `ANGGOTA` (milik sendiri) | Riwayat penarikan simpanan sukarela. |
| `POST` | `/api/penarikan` | `ADMIN`, `PENGURUS` | Mencatat penarikan simpanan sukarela manual. |
| `GET` | `/api/tutup-buku` | `ADMIN`, `PENGURUS` | Daftar periode tutup buku & SHU. |
| `POST` | `/api/tutup-buku` | `ADMIN`, `PENGURUS` | Membuat periode tutup buku baru (`DRAFT`). |
| `GET` | `/api/tutup-buku/{id}` | `ADMIN`, `PENGURUS` | Detail periode tutup buku beserta daftar alokasi SHU. |
| `DELETE` | `/api/tutup-buku/{id}` | `ADMIN`, `PENGURUS` | Menghapus periode tutup buku (khusus `DRAFT`/`DIHITUNG`). |
| `POST` | `/api/tutup-buku/{id}/hitung` | `ADMIN`, `PENGURUS` | Menghitung alokasi SHU (mengambil kontribusi usaha dari KD2, KD3, KD5). |
| `PUT` | `/api/tutup-buku/{id}/tetapkan` | `ADMIN`, `PENGURUS` | Menetapkan hasil perhitungan SHU (`DITETAPKAN`). |
| `POST` | `/api/tutup-buku/{id}/bagikan` | `ADMIN`, `PENGURUS` | Membagikan SHU ke simpanan sukarela anggota aktif (`DIBAGIKAN`). |
| `GET` | `/api/tutup-buku/anggota/{anggotaId}` | `ADMIN`, `PENGURUS`, `ANGGOTA` (milik sendiri) | Riwayat penerimaan SHU per anggota. |
| `GET` | `/api/dashboard` | `ADMIN`, `PENGURUS` | Ringkasan metrik beranda pengurus. |
| `GET` | `/api/statistik` | `ADMIN`, `PENGURUS` | Data statistik keanggotaan dan simpanan. |

### 6. Endpoint Internal Antarservice (`/api/internal/**` — Header `X-API-KEY`)

| Method | Endpoint | Konsumen | Deskripsi |
| --- | --- | --- | --- |
| `GET` | `/api/internal/anggota` | KD2, KD3, KD5 | Daftar anggota internal (filter `aktif`, `search`). |
| `GET` | `/api/internal/anggota/{id}` | KD2, KD3, KD5 | Detail anggota internal berdasarkan ID. |
| `POST` | `/api/internal/anggota/batch` | KD2, KD3, KD5 | Lookup batch data anggota berdasarkan daftar `anggotaIds`. |
| `GET` | `/api/internal/anggota/{id}/ringkasan-simpanan` | KD2, KD5 | Ringkasan total simpanan pokok, wajib, dan sukarela anggota. |
| `POST` | `/api/internal/anggota/{id}/bekukan` | KD2, KD5 | Membekukan status keanggotaan (`NONAKTIF`) dari service eksternal. |
| `GET` | `/api/internal/anggota/{id}/saldo-sukarela` | KD2, KD3, KD5 | Cek saldo simpanan sukarela tersedia anggota. |
| `POST` | `/api/internal/anggota/{id}/debit-sukarela` | KD2, KD3, KD5 | Mendebit saldo simpanan sukarela untuk pembayaran lintas modul. |
| `POST` | `/api/internal/penarikan/{id}/batal` | KD2, KD3, KD5 | Membatalkan transaksi debit simpanan sukarela (kompensasi/rollback). |

### 7. Health & Observability

| Method | Endpoint | Akses | Deskripsi |
| --- | --- | --- | --- |
| `GET` | `/actuator/health` | Publik | Status kesehatan aplikasi Spring Boot (`liveness` & `readiness`). |
| `GET` | `/actuator/prometheus` | Publik | Metrik Prometheus (JVM, HTTP, HikariCP, dll.). |
| `GET` | `/nginx-health` | Publik (via Nginx) | Healthcheck Nginx Blue-Green proxy (`200 OK`). |

---

## Data Seeder & Akun Default

Saat aplikasi pertama kali dijalankan pada database kosong, `DataSeeder` secara otomatis membuat akun default, data anggota sampel (berbagai status), transaksi simpanan, riwayat status, `PKP0001`, serta data historis tahun buku 2023 (`ANG0201`, `ANG0202`, `ANG0203`) untuk pengujian Tutup Buku & SHU.

| ID Akun | Username | Password | Role | Relasi ID |
| --- | --- | --- | --- | --- |
| `AKN0001` | `admin` | `admin123` | `ADMIN` | — |
| `AKN0002` | `pengurus` | `pengurus123` | `PENGURUS` | — |
| `AKN0003` | `kasir1` | `kasir123` | `KASIR` | `geraiId: GRI0001` |
| `AKN0004` | `gudang1` | `gudang123` | `PETUGAS_GUDANG` | `gudangId: GUD0001` |
| `AKN0005` | `anggota1` | `anggota123` | `ANGGOTA` | `anggotaId: ANG0001` |
| `AKN0006` | `anggota2` | `anggota123` | `ANGGOTA` | `anggotaId: ANG0002` |
| `AKN0007` | `anggota3` | `anggota123` | `ANGGOTA` | `anggotaId: ANG0007` |

---

## Konfigurasi Environment Variables

Salin `.env.example` menjadi `.env` di root direktori `kd1-be`:

| Variabel | Wajib | Default / Contoh | Keterangan |
| --- | --- | --- | --- |
| `SERVER_PORT` | Tidak | `8081` | Port HTTP Spring Boot |
| `DB_URL` | Ya | `jdbc:postgresql://localhost:5432/sikd1_db` | JDBC URL PostgreSQL |
| `DB_USERNAME` | Ya | `sikd1_user` | Username database |
| `DB_PASSWORD` | Ya | `sikd1_password` | Password database |
| `JWT_SECRET` | Ya | Minimal 32 karakter | Secret key `HS256` (harus sama dengan KD2–KD5) |
| `API_KEY` | Ya | Secret internal | Nilai header `X-API-KEY` untuk `/api/internal/**` |
| `ALLOWED_ORIGINS` | Tidak | `http://localhost:5173,...` | Daftar origin CORS dipisahkan koma |
| `KD2_BASE_URL` | Tidak | `http://localhost:8082` | Base URL Service KD2 (Pinjaman) |
| `KD3_BASE_URL` | Tidak | `http://localhost:8083` | Base URL Service KD3 (Gerai & Kasir) |
| `KD4_BASE_URL` | Tidak | `http://localhost:8084` | Base URL Service KD4 (Gudang & Distribusi) |
| `KD5_BASE_URL` | Tidak | `http://localhost:8085` | Base URL Service KD5 (Kesehatan/Klaim) |

---

## Menjalankan Secara Lokal

### Prasyarat

- Java 21 / 25
- Docker & Docker Compose

### Langkah-langkah

1. **Jalankan infrastruktur lokal (PostgreSQL, Prometheus, Grafana):**
   ```bash
   docker compose up -d
   ```
2. **Siapkan file `.env`:**
   ```bash
   cp .env.example .env
   ```
   Sesuaikan `JWT_SECRET` (minimal 32 karakter) dan `API_KEY`.
3. **Jalankan aplikasi Spring Boot:**
   ```bash
   ./gradlew bootRun
   ```
   *(Di Windows PowerShell gunakan `.\gradlew.bat bootRun`.)*
4. **Verifikasi layanan lokal:**
   - API KD1: `http://localhost:8081/actuator/health`
   - Prometheus: `http://localhost:19090`
   - Grafana: `http://localhost:13000` (default `admin` / `admin`)

---

## Pengujian & Code Coverage

Proyek dilengkapi **16 kelas pengujian** (unit test service, scheduler, seeder, security/RBAC, serta integration test endpoint Tahap 1–4) dengan batas minimal coverage JaCoCo **80%** (terverifikasi **81.47%** instruction coverage).

```bash
./gradlew test jacocoTestReport jacocoTestCoverageVerification
```

Laporan hasil test dan coverage dapat dilihat di:
- JUnit HTML Report: `build/reports/tests/test/index.html`
- JaCoCo HTML Report: `build/reports/jacoco/test/html/index.html`

---

## Deployment Production (AWS EC2), CI/CD & Monitoring

### 1. Endpoint Layanan Production (AWS EC2)

| Layanan | URL | Keterangan |
| --- | --- | --- |
| **KD1 Backend API** | `http://54.161.218.98:8081` | Melalui Nginx Blue-Green Proxy (`sikd1_proxy`) |
| **Health Check** | `http://54.161.218.98:8081/actuator/health` | Status liveness & readiness + header `X-Deployment-Slot` |
| **Prometheus Metrics** | `http://54.161.218.98:8081/actuator/prometheus` | Endpoint metrik Micrometer |
| **Prometheus UI** | `http://54.161.218.98:19090` | Scraping target `sikd1-proxy:8081` tiap 15 detik |
| **Grafana Dashboard** | `http://54.161.218.98:13000` | Visualisasi metrik KD1 (auto-provisioned) |

### 2. Strategi Blue-Green Deployment (`.gitlab-ci.yml`)

Setiap push ke branch `main` / `master` menjalankan 3 stage pada GitLab Runner (`aws-kd1`):
1. **`test`**: Menjalankan `./gradlew --no-daemon test jacocoTestReport jacocoTestCoverageVerification` dan mempublikasikan laporan JUnit + JaCoCo.
2. **`build`**: Membangun image Docker `linux/amd64` menggunakan **Buildah** dan push ke Docker Hub dengan tag `$CI_COMMIT_SHORT_SHA`.
3. **`deploy`**:
   - Membaca slot aktif saat ini (`blue` atau `green`) di `nginx/active-slot`.
   - Menjalankan container baru pada slot non-aktif di network `sikopdes-kd1-net`.
   - Melakukan healthcheck ke `/actuator/health` (hingga 24x percobaan). Jika gagal → **auto-rollback** (trafik tetap di slot lama).
   - Memperbarui `nginx/active-upstream.conf` dan menjalankan `nginx -s reload` untuk cutover **zero-downtime**.
   - Memverifikasi proxy pasca-cutover, menghentikan container slot lama, dan membersihkan image lama.

### 3. Mock Server KD2–KD5 Sementara (`sikd1-mock-services`)

Sebelum service KD2, KD3, KD4, dan KD5 asli dideploy, container `sikd1-mock-services` berjalan di network Docker yang sama (`sikopdes-kd1-net`) untuk melayani seluruh kontrak integrasi keluar KD1:
- **KD2 Mock** (`http://sikd1-mock-services:8082`): Ringkasan pinjaman anggota (`ANG0008` disimulasikan memiliki pinjaman aktif → `409 Conflict` saat keluar), bekukan/tutup plafon, dan kontribusi SHU.
- **KD3 Mock** (`http://sikd1-mock-services:8083`): Validasi gerai (`GRI0001`, `GRI0002`, `GRI_NONAKTIF`) dan kontribusi SHU.
- **KD4 Mock** (`http://sikd1-mock-services:8084`): Validasi gudang (`GUD0001`, `GUD0002`).
- **KD5 Mock** (`http://sikd1-mock-services:8085`): Ringkasan tagihan anggota (`ANG0009` disimulasikan memiliki tagihan terbuka → `409 Conflict` saat keluar), bekukan/tutup plafon, dan kontribusi SHU.

Saat service KD2–KD5 asli sudah tersedia, cukup perbarui variabel `KD2_BASE_URL` s.d. `KD5_BASE_URL` di GitLab CI/CD Variables lalu matikan container `sikd1-mock-services`.
