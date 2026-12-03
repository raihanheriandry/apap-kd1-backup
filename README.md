Nama: Raihan Maulana Heriandry
Kelompok: C01 (PIC KD1 & DevOps Bersama)
Mata Kuliah: Arsitektur dan Pemrograman Aplikasi Perusahaan (APAP)

# SIKopDes — KD1 Backend (Spring Boot)

Repositori ini berisi **backend** modul **Keanggotaan, Simpanan, Autentikasi, Penarikan, dan Tutup Buku / SHU** (**KD1**) untuk **Sistem Informasi Koperasi Desa (SIKopDes)** — Kelompok **C01**.

Service **KD1** bertindak sebagai **Identity Provider (IdP)** tunggal seluruh ekosistem SIKopDes sekaligus pengelola data keanggotaan, simpanan (Pokok, Wajib, Sukarela), kepatuhan simpanan wajib otomatis, penarikan simpanan sukarela (manual & debit layanan), serta tutup buku tahunan dan pembagian Sisa Hasil Usaha (SHU).

Frontend-nya berada di repositori terpisah, **`kd1-fe`** (Vue 3 + TypeScript + Vite).

---

## Gambaran umum

SIKopDes dibangun menggunakan arsitektur microservices yang terdiri dari 5 backend Spring Boot terisolasi (`KD1`–`KD5`), 5 database PostgreSQL (`sikd1_db`–`sikd5_db`), dan 1 frontend terpadu. **KD1** menjadi fondasi identitas dan data anggota yang dipakai oleh **KD2** (Pinjaman), **KD3** (Gerai & POS Kasir), **KD4** (Gudang & Distribusi), dan **KD5** (Layanan & Tagihan).

Fitur utama:

- **Identity Provider (IdP) & Manajemen Akun:** login JWT `HS256` (aktif 8 jam), profil akun aktif (`/api/auth/me`), ganti password mandiri, dan CRUD akun dengan validasi `geraiId` ke KD3 serta `gudangId` ke KD4.
- **Siklus Hidup Keanggotaan:** pendaftaran calon anggota, verifikasi/penolakan, aktivasi otomatis melalui setoran simpanan pokok, perubahan status manual (`AKTIF` / `NONAKTIF`), riwayat status, dan keluar anggota (`DELETE /api/anggota/{id}/keluar`) yang terintegrasi dengan KD2 & KD5.
- **Manajemen Simpanan:** pencatatan Simpanan Pokok, Wajib (validasi periode `YYYY-MM` terhadap `tanggalAktivasi` dan bulan berjalan), dan Sukarela (validasi ketat menolak field `periode`), koreksi, serta pembatalan (*soft delete*).
- **Kepatuhan Simpanan Wajib & Scheduler Otomatis:** `ComplianceJob` mengevaluasi tunggakan 3 bulan berturut-turut, mencatat entitas `PemeriksaanKepatuhan`, menonaktifkan anggota secara otomatis (`diubahOleh = SISTEM`), dan membekukan plafon di KD2 & KD5.
- **Penarikan Simpanan Sukarela:** penarikan manual oleh pengurus serta debit & pembatalan debit otomatis dari service internal (KD2, KD3, KD5).
- **Tutup Buku & Pembagian SHU:** pembuatan periode tahun buku, kalkulasi alokasi SHU (Jasa Modal + Jasa Usaha dari kontribusi KD2, KD3, KD5), penetapan, dan distribusi otomatis ke simpanan sukarela anggota aktif.
- **Dashboard, Statistik & Endpoint Internal:** ringkasan pengurus, statistik tren simpanan/keanggotaan, dan 8 endpoint `/api/internal/**` untuk KD2–KD5 yang dilindungi `X-API-KEY`.

Isi README:
[Teknologi](#teknologi) ·
[Design principle](#design-principle-dan-pattern) ·
[Arsitektur](#arsitektur-backend) ·
[Integrasi](#integrasi-antarmodul) ·
[Keamanan](#autentikasi-dan-otorisasi) ·
[Desain data](#desain-data) ·
[Aturan bisnis](#aturan-bisnis) ·
[Quality assurance](#quality-assurance) ·
[Deployment](#deployment) ·
[Cara instalasi](#cara-instalasi) ·
[API](#dokumentasi-api) ·
[Bukti](#bukti-pengujian-dan-deployment)

---

## Teknologi

| Bagian | Teknologi |
| --- | --- |
| Bahasa & Runtime | Java 25 Toolchain (`options.release = 21`), Eclipse Temurin JRE 25 |
| Framework | Spring Boot `4.1.1`: WebMVC, Data JPA, JDBC, Validation, Security, OAuth2 Resource Server, Actuator, DevTools |
| Autentikasi | Spring Security + Nimbus JOSE+JWT `9.37.3` (`HS256`) + BCrypt |
| Database | PostgreSQL 16 (`sikd1_db`) lewat Docker Compose; H2 in-memory hanya untuk unit & integration test |
| Library | Lombok, Datafaker `2.4.2` (data seeder sintetis), Jackson JSR-310, Micrometer Registry Prometheus |
| Build & Container | Gradle Wrapper (`gradlew`), Dockerfile multi-stage non-root, Nginx `1.27` (Blue-Green Reverse Proxy) |
| Test & Coverage | JUnit 5, Mockito, MockMvc, Spring Security Test, JaCoCo `0.8.13` (batas minimum 80%) |
| Load, Stress & Profiling | Apache JMeter `5.6.3`, Java Flight Recorder (JFR — JDK 25) |
| CI/CD & Server | GitLab CI/CD (Runner `aws-kd1`), Buildah, Docker Hub, AWS EC2 |
| Monitoring | Prometheus + Grafana (auto-provisioned dashboard di EC2 & lokal) |

---

## Design principle dan pattern

Prinsip berikut diterapkan langsung di kode `kd1-be`:

| Prinsip / pattern | Penerapan di kode | Manfaat |
| --- | --- | --- |
| **Layered architecture** & **Separation of Concerns** | `controller/` (11 REST controller) → `service/` & `service/impl/` → `repository/` → `model/`. Controller hanya menerima request, validasi `@Valid`, cek RBAC, dan membungkus `BaseResponse<T>` | Aturan bisnis terpisah dari detail HTTP dan query database sehingga mudah dipelihara dan diuji |
| **Dependency Inversion (DIP)** & **Constructor Injection** | Setiap service dan client eksternal memakai *interface* (`AnggotaService`, `SimpananService`, `TutupBukuService`, `ExternalClientService`, dll.) yang disuntik lewat constructor | Implementasi mudah diganti tanpa mengubah pemanggil; pada unit/integration test, `ExternalClientService` dapat di-mock dengan bersih |
| **Single Responsibility (SRP)** | Domain dipecah per tanggung jawab: `AuthService`, `AkunService`, `AnggotaService`, `SimpananService`, `KepatuhanService`, `PenarikanService`, `TutupBukuService`, `DashboardService`, `StatistikService`, `ComplianceJob` | Setiap class memiliki satu alasan untuk berubah dan cakupan unit test lebih terfokus |
| **Adapter / Facade Pattern** | `ExternalClientService` & `ExternalClientServiceImpl` membungkus seluruh panggilan HTTP keluar ke KD2–KD5 beserta header `X-API-KEY` dan penanganan `503 Service Unavailable` | Service domain bebas dari detail HTTP/URL; peralihan dari mock server ke service live cukup mengubah env variable |
| **DTO Separation** | Request dan response dipisah di `dto/request/` dan `dto/response/` dengan pembungkus standar `BaseResponse<T>` | Struktur tabel database tidak bocor ke luar dan mencegah *infinite recursion* saat serialisasi JSON |
| **Security Filter Chain** | `CorsConfig` → `ApiKeyFilter` (`/api/internal/**`) → `JwtTokenProvider` / OAuth2 Resource Server (`HS256`) → `@PreAuthorize` & *ownership check* | Pengecekan autentikasi dan otorisasi terpusat di `SecurityConfig` tanpa duplikasi di setiap endpoint |
| **Centralized Exception Handling** | `GlobalExceptionHandler` (`@RestControllerAdvice`) memetakan `BadRequestException`, `ConflictException`, `ForbiddenException`, `ResourceNotFoundException`, `ServiceUnavailableException`, `UnauthorizedException`, dan validasi DTO ke `BaseResponse` | Format error konsisten di seluruh 11 controller tanpa blok `try-catch` berulang dan tanpa membocorkan stack trace |

### Manfaat terukur & trade-off

- **Testability tinggi:** pemisahan *interface* service (DIP) dan isolasi `ExternalClientService` memungkinkan **180 test lulus (`0` gagal)** dengan JaCoCo **99.69% Instruction Coverage**, **98.14% Branch Coverage**, dan **99.70% Line Coverage** (melampaui batas minimum 80% untuk seluruh metrik).
- **Efisiensi autentikasi:** desain JWT *stateless* (`HS256`, TTL 8 jam) menjaga CPU KD1 tidak terbebani validasi token berulang dari KD2–KD5 — terbukti pada Stress Test JMeter (`200 → 500` users, `72.629` request) dengan **`0.00%` error** dan `0.00 req/s` HTTP `5xx`.
- **Trade-off:** pemisahan *interface*, `*ServiceImpl`, dan DTO menambah jumlah file (*boilerplate*) serta *mapping* Entity ↔ DTO, namun sebanding dengan kestabilan kontrak API. Panggilan sinkron ke KD2–KD5 membuat latensi proses seperti keluar anggota bergantung pada ketersediaan service tujuan, yang dimitigasi dengan respons terstruktur `503 Service Unavailable`.

---

## Arsitektur backend

Backend menggunakan **layered architecture** (REST API tanpa view, tampilan ditangani oleh `kd1-fe`). Request masuk melalui Nginx Blue-Green proxy (`sikd1_proxy`), melewati lapisan keamanan Spring Security, lalu diproses bertahap hingga database PostgreSQL.

```mermaid
flowchart TB
    User(["Pengguna / Admin / Pengurus / Anggota"])
    Client["Frontend Vue (kd1-fe) / Postman / KD2–KD5"]
    User --> Client

    subgraph BE["KD1 Backend — Spring Boot, port 8081"]
        direction TB
        subgraph SEC["Security Layer"]
            F["CorsConfig → ApiKeyFilter (X-API-KEY)<br/>→ JWT HS256 (SecurityConfig)"]
        end
        subgraph L1["Presentation Layer"]
            C["11 REST Controllers<br/>Auth, Akun, Anggota, Simpanan, Kepatuhan,<br/>RiwayatStatus, Penarikan, TutupBuku,<br/>Dashboard, Statistik, Internal"]
            DTO["DTO<br/>*Request (@Valid), *Response, BaseResponse"]
            H["GlobalExceptionHandler"]
        end
        subgraph L2["Business Layer"]
            SI["Service Interfaces<br/>AnggotaService, SimpananService,<br/>TutupBukuService, ExternalClientService, ..."]
            S["Service Implementations<br/>*ServiceImpl"]
            E["8 JPA Entities + Enum Role<br/>Akun, Anggota, Simpanan, RiwayatStatus,<br/>PemeriksaanKepatuhan, Penarikan,<br/>PeriodeTutupBuku, AlokasiSHU"]
        end
        subgraph L3["Data Access Layer"]
            R["8 Spring Data JPA Repositories<br/>+ Specification"]
        end
        Job["ComplianceJob<br/>@Scheduled kepatuhan simpanan wajib"]
        Seed["DataSeeder<br/>CommandLineRunner idempoten"]
    end

    DB[("PostgreSQL 16<br/>sikd1_db")]
    EXT["Service Eksternal<br/>KD2, KD3, KD4, KD5"]

    Client -->|"HTTP + JSON"| F
    F --> C
    C --- DTO
    C --> SI
    SI -.->|diimplementasikan| S
    S --> E
    S --> R
    S -->|"X-API-KEY"| EXT
    Job --> SI
    Seed --> R
    R -->|"Hibernate / JDBC"| DB
    S -.->|"custom exception"| H
    H -.->|"BaseResponse error"| Client
```

| Lapisan | Package | Tanggung jawab | Yang tidak boleh ada di sini |
| --- | --- | --- | --- |
| Security | `config/`, `config/security/` | CORS, `ApiKeyFilter` (`/api/internal/**`), pembuatan & verifikasi JWT `HS256`, aturan RBAC | Logika bisnis domain & query kompleks |
| Presentation | `controller/`, `dto/`, `exception/` | Routing endpoint, validasi `@Valid`, otorisasi `@PreAuthorize`, membungkus `BaseResponse`, pemetaan exception | Logika bisnis & akses langsung repository |
| Business | `service/`, `service/impl/`, `model/` | Validasi aturan bisnis (siklus status, periode simpanan, kepatuhan, kalkulasi SHU, integrasi KD2–KD5) | Detail HTTP servlet / header response |
| Data access | `repository/` | Query Spring Data JPA & `Specification` ke PostgreSQL | Aturan bisnis |
| Pendukung | `scheduler/`, `seeder/` | Job pemeriksaan kepatuhan terjadwal dan data awal idempoten | – |

### Ketergantungan antarclass

Contoh pada modul keanggotaan (`AnggotaController` → `AnggotaServiceImpl`). Seluruh dependency disuntik lewat **constructor injection** dan bergantung pada **interface** (Dependency Inversion):

```mermaid
classDiagram
    direction LR
    class AnggotaController {
        -AnggotaService anggotaService
    }
    class AnggotaService {
        <<interface>>
        +getAllAnggota(search, status) List
        +getAnggotaById(id) AnggotaDetailResponse
        +createAnggota(request) Anggota
        +verifikasiAnggota(id, request) Anggota
        +tolakAnggota(id, request) Anggota
        +updateStatusAnggota(id, request) Anggota
        +keluarAnggota(id, request) Anggota
    }
    class AnggotaServiceImpl
    class AnggotaRepository {
        <<interface>>
    }
    class SimpananRepository {
        <<interface>>
    }
    class RiwayatStatusAnggotaRepository {
        <<interface>>
    }
    class AkunRepository {
        <<interface>>
    }
    class ExternalClientService {
        <<interface>>
        +cekPinjamanAktifKd2(anggotaId) boolean
        +cekTagihanAktifKd5(anggotaId) boolean
        +bekukanPlafonKd2(anggotaId, alasan) void
        +tutupPlafonKd2(anggotaId, alasan) void
        +tutupPlafonKd5(anggotaId, alasan) void
    }
    class ExternalClientServiceImpl

    AnggotaController --> AnggotaService
    AnggotaService <|.. AnggotaServiceImpl
    AnggotaServiceImpl --> AnggotaRepository
    AnggotaServiceImpl --> SimpananRepository
    AnggotaServiceImpl --> RiwayatStatusAnggotaRepository
    AnggotaServiceImpl --> AkunRepository
    AnggotaServiceImpl --> ExternalClientService
    ExternalClientService <|.. ExternalClientServiceImpl
```

```java
// Contoh constructor injection di AnggotaServiceImpl (tanpa @Autowired)
public AnggotaServiceImpl(
        AnggotaRepository anggotaRepository,
        SimpananRepository simpananRepository,
        RiwayatStatusAnggotaRepository riwayatStatusAnggotaRepository,
        AkunRepository akunRepository,
        ExternalClientService externalClientService
) {
    this.anggotaRepository = anggotaRepository;
    this.simpananRepository = simpananRepository;
    this.riwayatStatusAnggotaRepository = riwayatStatusAnggotaRepository;
    this.akunRepository = akunRepository;
    this.externalClientService = externalClientService;
}
```

---

## Integrasi antarmodul

Setiap modul SIKopDes memiliki backend dan database sendiri, berkomunikasi via REST API dengan pembungkus `BaseResponse<T>`. Endpoint antarservice berada di `/api/internal/**` dan wajib menyertakan header `X-API-KEY`.

```mermaid
flowchart LR
    FE["Frontend Vue (kd1-fe)<br/>http://3.234.99.17"]
    KD1["KD1 Backend (IdP)<br/>port 8081"]
    KD2["KD2 — Pinjaman<br/>port 8082"]
    KD3["KD3 — Gerai & Kasir<br/>port 8083"]
    KD4["KD4 — Gudang<br/>port 8084"]
    KD5["KD5 — Layanan & Tagihan<br/>port 8085"]

    FE -->|"Login & Bearer JWT"| KD1
    FE -. "Bearer JWT (stateless)" .-> KD2
    FE -. "Bearer JWT (stateless)" .-> KD3
    FE -. "Bearer JWT (stateless)" .-> KD4
    FE -. "Bearer JWT (stateless)" .-> KD5

    KD1 -->|"X-API-KEY: cek pinjaman,<br/>bekukan/tutup plafon, kontribusi SHU"| KD2
    KD1 -->|"X-API-KEY: validasi gerai,<br/>kontribusi SHU"| KD3
    KD1 -->|"X-API-KEY: validasi gudang"| KD4
    KD1 -->|"X-API-KEY: cek tagihan,<br/>bekukan/tutup plafon, kontribusi SHU"| KD5

    KD2 -->|"anggota, ringkasan, bekukan,<br/>debit/batal sukarela"| KD1
    KD3 -->|"anggota, batch, debit/batal sukarela"| KD1
    KD5 -->|"anggota, ringkasan, bekukan,<br/>debit/batal sukarela"| KD1
```

| Arah | Endpoint | Dipakai untuk |
| --- | --- | --- |
| KD1 → KD2 | `GET /api/internal/pinjaman/ringkasan/{anggotaId}`, `POST /api/internal/anggota/{id}/bekukan-plafon`, `POST /api/internal/anggota/{id}/tutup-plafon`, `GET /api/internal/pinjaman/kontribusi-shu` | Cek pinjaman aktif saat anggota keluar (`I-3`), pembekuan/penutupan plafon, dan kontribusi jasa usaha SHU |
| KD1 → KD3 | `GET /api/internal/gerai/{id}`, `GET /api/internal/penjualan/kontribusi-shu` | Validasi `geraiId` aktif saat pembuatan/edit akun `KASIR` dan kontribusi jasa usaha SHU |
| KD1 → KD4 | `GET /api/internal/gudang/{id}` | Validasi `gudangId` aktif saat pembuatan/edit akun `PETUGAS_GUDANG` |
| KD1 → KD5 | `GET /api/internal/tagihan/ringkasan/{anggotaId}`, `POST /api/internal/anggota/{id}/bekukan-plafon`, `POST /api/internal/anggota/{id}/tutup-plafon`, `GET /api/internal/tagihan/kontribusi-shu` | Cek tagihan/klaim terbuka saat anggota keluar (`I-3`), pembekuan/penutupan plafon, dan kontribusi jasa usaha SHU |
| KD2/3/5 → KD1 | `/api/internal/anggota/**`, `/api/internal/penarikan/{id}/batal` | Lihat [daftar endpoint internal](#6-endpoint-internal-antarservice-apiinternal--header-x-api-key) |

Penanganan kegagalan service lain:

- Jika service tujuan (`KD2`, `KD3`, `KD4`, atau `KD5`) tidak dapat dijangkau / timeout / mengembalikan error jaringan, `ExternalClientServiceImpl` melempar `ServiceUnavailableException` sehingga KD1 membalas **`503 Service Unavailable`** dengan pesan yang jelas.
- Pada proses keluar anggota (`DELETE /api/anggota/{id}/keluar`), jika anggota masih memiliki pinjaman berjalan di KD2 atau tagihan terbuka di KD5, KD1 membalas **`409 Conflict`**.

---

## Autentikasi dan otorisasi

Setiap request melewati lapisan keamanan berurutan di `SecurityConfig`:

1. **`CorsConfig`.** Hanya origin yang terdaftar di `ALLOWED_ORIGINS` (frontend lokal maupun server produksi `http://3.234.99.17`) yang diizinkan browser.
2. **`ApiKeyFilter`.**
   - Khusus `/api/internal/**`: tidak memakai JWT, wajib header `X-API-KEY` yang cocok dengan variabel lingkungan `API_KEY`. Jika kosong atau tidak cocok → **`401 Unauthorized`**.
3. **JWT Stateless (`HS256`, TTL 8 jam).**
   - Diterbitkan oleh `POST /api/auth/login` melalui `JwtTokenProvider` dan ditandatangani dengan `JWT_SECRET` (minimal 32 karakter).
   - Klaim wajib pada payload JWT: `sub` (ID Akun `AKNxxxx`), `username`, `nama`, `role`, `anggotaId`, `geraiId`, `gudangId`.
   - Service lain (`KD2`–`KD5`) memverifikasi JWT secara *stateless* memakai `JWT_SECRET` yang sama tanpa memanggil KD1.
4. **RBAC & Ownership Check.**
   - Otorisasi endpoint dikendalikan melalui `@PreAuthorize` berdasarkan `role`.
   - Untuk role `ANGGOTA`, akses ke data detail anggota, saldo sukarela, simpanan, riwayat status, penarikan, dan riwayat SHU dicek kepemilikannya (`anggotaId` di token harus sama dengan resource yang diakses; jika berbeda → **`403 Forbidden`**).

### Matriks Role (RBAC)

| Role | Hak akses di KD1 |
| --- | --- |
| `ADMIN` | Akses penuh seluruh modul termasuk manajemen akun (`/api/akun/**`). Hanya dibuat oleh seeder. |
| `PENGURUS` | Kelola anggota, simpanan, kepatuhan, penarikan, tutup buku/SHU, riwayat status, dashboard, dan statistik. |
| `ANGGOTA` | Akses *read-only* data milik sendiri (*ownership check* via `anggotaId` pada JWT): profil anggota, saldo sukarela, simpanan, riwayat status, penarikan, dan riwayat SHU. |
| `KASIR` | Login melalui KD1 (terikat `geraiId`), akses `/api/auth/me` dan `/api/akun/me/password`. |
| `PETUGAS_GUDANG` | Login melalui KD1 (terikat `gudangId`), akses `/api/auth/me` dan `/api/akun/me/password`. |

Seluruh secret (`JWT_SECRET`, `API_KEY`, `DB_PASSWORD`) hanya dibaca dari environment (`.env` lokal atau GitLab CI/CD Variables yang di-*mask*) dan tidak pernah di-commit ke repositori.

---

## Struktur package

```text
kd1-be/
├── .env                          # konfigurasi lokal (tidak di-commit, lihat Cara instalasi)
├── .env.example                  # template environment variables tanpa secret
├── .gitlab-ci.yml                # pipeline CI/CD: test -> build (Buildah) -> blue-green deploy
├── Dockerfile                    # multi-stage build (JDK 25 -> JRE 25 non-root)
├── build.gradle                  # dependensi, JUnit 5, JaCoCo (>= 80%)
├── docker-compose.yml            # stack lokal (PostgreSQL 16, Prometheus, Grafana)
├── docker-compose.prod-db.yml    # stack produksi EC2 (DB, Nginx Proxy, Prometheus, Grafana)
├── prometheus.yaml               # konfigurasi scrape Prometheus lokal
├── prometheus.prod.yaml          # konfigurasi scrape Prometheus produksi
├── nginx/                        # konfigurasi Nginx Blue-Green reverse proxy
│   ├── default.conf
│   ├── active-upstream.conf
│   └── active-slot
├── monitoring/grafana/           # auto-provisioning datasource & dashboard Grafana
├── jmeter/                       # test plan Smoke, Load, Stress & skrip eksekusi
│   ├── README.md
│   ├── smoke-test.ps1
│   ├── smoke-test.jmx
│   ├── load-test.jmx
│   ├── stress-test.jmx
│   └── run-jmeter.ps1
├── docs/qa/                      # laporan QA, profiling JFR & bukti screenshot
│   ├── LAPORAN_QA_DAN_PROFILING_KD1.md
│   └── images/                   # screenshot JMeter & Grafana
└── src/
    ├── main/
    │   ├── java/apap/tk/c01/kd1/
    │   │   ├── config/           # CorsConfig & security/ (SecurityConfig, ApiKeyFilter, JwtTokenProvider)
    │   │   ├── controller/       # 11 REST controller (publik, terautentikasi, internal)
    │   │   ├── dto/              # request/, response/ & BaseResponse<T>
    │   │   ├── exception/        # GlobalExceptionHandler & 6 custom exceptions
    │   │   ├── model/            # 8 JPA entity + enum Role
    │   │   ├── repository/       # 8 Spring Data JPA repositories
    │   │   ├── scheduler/        # ComplianceJob (scheduler kepatuhan simpanan wajib)
    │   │   ├── seeder/           # DataSeeder (akun default, sampel anggota, historis 2023)
    │   │   └── service/          # interface + impl/ (business logic & ExternalClientServiceImpl)
    │   └── resources/
    │       ├── application.yaml
    │       ├── application-local.yaml
    │       └── application-prod.yaml
    └── test/                     # 16 kelas unit & integration test (141 test, H2 + MockMvc)
```

---

## Desain data

```mermaid
erDiagram
    ANGGOTA ||--o| AKUN : "dimiliki akun ANGGOTA"
    ANGGOTA ||--o{ SIMPANAN : "memiliki"
    ANGGOTA ||--o{ RIWAYAT_STATUS_ANGGOTA : "memiliki"
    PEMERIKSAAN_KEPATUHAN ||--o{ RIWAYAT_STATUS_ANGGOTA : "memicu (SISTEM)"
    ANGGOTA ||--o{ PENARIKAN_SIMPANAN : "melakukan"
    ANGGOTA ||--o{ ALOKASI_SHU : "menerima"
    PERIODE_TUTUP_BUKU ||--o{ ALOKASI_SHU : "membagi"
    SIMPANAN |o--o| ALOKASI_SHU : "dikreditkan ke sukarela"

    AKUN {
        string id PK "AKNxxxx"
        string username UK
        string password "BCrypt"
        string nama
        string role "ADMIN|PENGURUS|KASIR|PETUGAS_GUDANG|ANGGOTA"
        string anggota_id FK
        string gerai_id
        string gudang_id
        boolean aktif
    }
    ANGGOTA {
        string id PK "ANGxxxx"
        string nomor_anggota UK "KOP-YYYY-xxxx"
        string nama
        string nik "16 digit"
        string email
        string telepon
        text alamat
        string status_keanggotaan
        datetime tanggal_daftar
        datetime tanggal_aktivasi
    }
    SIMPANAN {
        string id PK "SMPxxxx"
        string anggota_id FK
        string jenis_simpanan "POKOK|WAJIB|SUKARELA"
        bigint nominal
        date tanggal_setor
        string periode "YYYY-MM (hanya WAJIB)"
        string status "AKTIF|BATAL"
        text keterangan
    }
    RIWAYAT_STATUS_ANGGOTA {
        string id PK "RSTxxxx"
        string anggota_id FK
        string status_sebelumnya
        string status_baru
        text alasan
        string diubah_oleh "PENGURUS|SISTEM|SISTEM-KD2|username"
        datetime tanggal_perubahan
        string pemeriksaan_id FK
    }
    PEMERIKSAAN_KEPATUHAN {
        string id PK "PKPxxxx"
        datetime waktu_eksekusi
        string periode_awal "YYYY-MM"
        string periode_akhir "YYYY-MM"
        int jumlah_diperiksa
        int jumlah_dinonaktifkan
    }
    PENARIKAN_SIMPANAN {
        string id PK "TRKxxxx"
        string anggota_id FK
        bigint nominal
        datetime tanggal
        string sumber "MANUAL|LAYANAN"
        string referensi_id
        string status "BERHASIL|DIBATALKAN"
        text alasan_batal
    }
    PERIODE_TUTUP_BUKU {
        string id PK "TBKxxxx"
        int tahun UK
        bigint total_shu
        int persen_jasa_modal
        int persen_jasa_usaha
        string status "DRAF|DIHITUNG|DITETAPKAN|DIBAGIKAN"
        datetime tanggal_ditetapkan
        bigint sisa_pembulatan
    }
    ALOKASI_SHU {
        string id PK "SHUxxxx"
        string periode_id FK
        string anggota_id FK
        bigint total_simpanan
        bigint total_transaksi
        bigint shu_jasa_modal
        bigint shu_jasa_usaha
        bigint total_shu
        string simpanan_id FK
    }
```

Keputusan desain data:

- **Nominal Rupiah memakai `Long` (`BIGINT`)**, bukan `double`/`float`, untuk mencegah galat pembulatan floating-point pada perhitungan saldo dan SHU.
- **Nama atribut `tanggalAktivasi`** dipakai secara konsisten sesuai revisi backlog untuk menjadi acuan batas awal periode Simpanan Wajib.
- **Audit trail terstruktur:** seluruh entitas memiliki `createdAt` dan `updatedAt`, dan setiap perubahan status anggota dicatat pada `RiwayatStatusAnggota` beserta relasi `pemeriksaanId` apabila dipicu oleh scheduler `PemeriksaanKepatuhan`.
- **Soft delete & kompensasi:** pembatalan simpanan mengubah `status` menjadi `BATAL` beserta `keterangan`; pembatalan penarikan mengubah `status` menjadi `DIBATALKAN` beserta `alasanBatal` sehingga histori keuangan tetap terjaga.
- **Indeks & constraint database:** `username` (unik), `nomor_anggota` (unik), `tahun` pada `periode_tutup_buku` (unik), indeks `anggota_id` dan `referensi_id` pada `penarikan_simpanan`.

---

## Aturan bisnis

### Siklus status keanggotaan

```mermaid
stateDiagram-v2
    [*] --> MENUNGGU_VERIFIKASI: daftar anggota (diubahOleh = PENGURUS)
    MENUNGGU_VERIFIKASI --> DITOLAK: tolak + alasan
    MENUNGGU_VERIFIKASI --> MENUNGGU_SETORAN_POKOK: verifikasi
    MENUNGGU_SETORAN_POKOK --> AKTIF: setor simpanan pokok (set tanggalAktivasi)
    AKTIF --> NONAKTIF: nonaktifkan manual / ComplianceJob (3 bln menunggak) / bekukan KD2-KD5
    NONAKTIF --> AKTIF: aktifkan kembali
    AKTIF --> KELUAR: keluar* (bebas pinjaman KD2 & tagihan KD5)
    NONAKTIF --> KELUAR: keluar* (bebas pinjaman KD2 & tagihan KD5)
    DITOLAK --> [*]
    KELUAR --> [*]
```

*\*Keluar anggota (`DELETE /api/anggota/{id}/keluar`) mengecek bebas pinjaman aktif di KD2 dan tagihan terbuka di KD5. Jika masih ada kewajiban → `409 Conflict`. Jika lolos → status menjadi `KELUAR`, akun `ANGGOTA` dinonaktifkan, dan plafon di KD2 & KD5 ditutup.*

### Siklus periode tutup buku dan kalkulasi SHU

```mermaid
stateDiagram-v2
    [*] --> DRAF: POST /api/tutup-buku
    DRAF --> DIHITUNG: POST /api/tutup-buku/{id}/hitung
    DIHITUNG --> DIHITUNG: hitung ulang
    DIHITUNG --> DITETAPKAN: PUT /api/tutup-buku/{id}/tetapkan
    DITETAPKAN --> DIBAGIKAN: POST /api/tutup-buku/{id}/bagikan
    DIBAGIKAN --> [*]
```

Formula alokasi SHU per anggota aktif pada tahun buku:

```text
totalDanaJasaModal = totalSHU × (persenJasaModal / 100)
totalDanaJasaUsaha = totalSHU × (persenJasaUsaha / 100)

shuJasaModal(i) = floor( (simpananAktif(i) / Σ simpananAktif) × totalDanaJasaModal )
shuJasaUsaha(i) = floor( (kontribusiUsaha(i) / Σ kontribusiUsaha) × totalDanaJasaUsaha )
totalSHU(i)     = shuJasaModal(i) + shuJasaUsaha(i)
sisaPembulatan  = totalSHU - Σ totalSHU(i)
```

Kontribusi usaha anggota diambil dari total transaksi pada **KD2** (pinjaman), **KD3** (belanja gerai), dan **KD5** (layanan/tagihan). Saat status beralih ke `DIBAGIKAN`, setiap `AlokasiSHU` otomatis dikreditkan sebagai transaksi **Simpanan Sukarela** baru dan `simpananId` tercatat pada alokasi.

### Ringkasan validasi

| Domain | Aturan utama |
| --- | --- |
| **Akun** | `username` unik, password minimal 8 karakter (disimpan BCrypt). Role `ADMIN` tidak bisa dibuat lewat endpoint. Role `KASIR` wajib `geraiId` aktif (validasi KD3); `PETUGAS_GUDANG` wajib `gudangId` aktif (validasi KD4); `ANGGOTA` wajib `anggotaId` valid. |
| **Anggota** | NIK tepat 16 digit, email unik & valid. Pendaftaran awal mencatat riwayat dengan `diubahOleh = PENGURUS`. Keluar anggota wajib menyertakan `alasan` dan bebas kewajiban di KD2 & KD5. |
| **Simpanan** | `POKOK` ≥ Rp100.000 (mengaktifkan anggota & mengisi `tanggalAktivasi`); `WAJIB` ≥ Rp20.000 dengan `periode` format `YYYY-MM` (tidak lebih awal dari bulan `tanggalAktivasi`, tidak melebihi bulan berjalan, dan maks. 1 aktif per periode); `SUKARELA` > 0 dan **wajib `400 Bad Request` jika menyertakan field `periode`**. |
| **Kepatuhan** | `ComplianceJob` mengevaluasi anggota `AKTIF` pada 3 bulan kalender terakhir, membuat record `PemeriksaanKepatuhan` (`PKPxxxx`), menonaktifkan anggota yang menunggak 3 bulan berturut-turut, dan membekukan plafon ke KD2 & KD5. |
| **Penarikan** | Nominal > 0 dan tidak melebihi saldo sukarela tersedia (`Σ SUKARELA AKTIF - Σ PENARIKAN BERHASIL`). Debit internal (`LAYANAN`) wajib `referensiId` unik (idempoten). |
| **Tutup Buku & SHU** | `tahun` unik dan lebih kecil dari tahun berjalan. `totalSHU > 0`, `persenJasaModal + persenJasaUsaha = 100`. Hanya periode `DRAF` atau `DIHITUNG` yang boleh dihapus. |

---

## Quality assurance

Ringkasan seluruh mekanisme QA. Laporan lengkap tersedia di [`docs/qa/LAPORAN_QA_DAN_PROFILING_KD1.md`](docs/qa/LAPORAN_QA_DAN_PROFILING_KD1.md) dan bukti tangkapan layar ada di [Bukti pengujian dan deployment](#bukti-pengujian-dan-deployment).

| Mekanisme | Alat | Hasil |
| --- | --- | --- |
| Unit test & integration test | JUnit 5, Mockito, MockMvc, Spring Security Test, H2 | **19 kelas test (180 test)**, seluruhnya lulus (`0` gagal) |
| Code coverage | JaCoCo `0.8.13` (otomatis di stage `test` GitLab CI, threshold ≥ 80% untuk Instruction, Branch, dan Line) | Instruction **99.69%**, Branch **98.14%**, Line **99.70%** |
| Smoke test | PowerShell (`smoke-test.ps1`) & Apache JMeter `5.6.3` (`5` users) | `11/11` check PASS & `45/45` request (`0.00%` error) |
| Load test | Apache JMeter `5.6.3` (`50` & `100` users ke AWS EC2) | `4.722` & `14.771` request, rata-rata `365–368 ms`, error **`0.00%`** |
| Stress test | Apache JMeter `5.6.3` (`200 → 350 → 500` users bertahap, `180s`) | **`72.629`** request, throughput **`399.03 req/s`**, error **`0.00%`**, HTTP `5xx` **`0.00 req/s`** |
| Application profiling | Java Flight Recorder (JFR — JDK 25) di bawah beban JMeter | CPU hot method #1 `BCrypt.key` (`27.62%`), GC overhead `< 0.7%`, max pause `12.5 ms`, tanpa memory leak |
| Platform monitoring | Spring Actuator, Micrometer, Prometheus, Grafana di AWS EC2 | Target `sikd1-proxy:8081` **UP**, dashboard Grafana auto-provisioned aktif |

### Pengujian otomatis

| File test | Jenis | Yang diuji |
| --- | --- | --- |
| `Kd1BeApplicationTests` | Context | Pemuatan Spring context & bean konfigurasi |
| `AuthAndSecurityTest` | Integrasi (MockMvc + H2) | Login JWT `HS256`, 401/403 RBAC, ownership `ANGGOTA`, dan validasi `X-API-KEY` pada `/api/internal/**` |
| `Tahap1EndpointsTest` | Integrasi (MockMvc + H2) | Endpoint Akun, Anggota, Simpanan Pokok/Wajib/Sukarela, validasi ketat periode |
| `Tahap2IntegrationAndInternalTest` | Integrasi (MockMvc + H2) | Endpoint internal (`/api/internal/**`), keluar anggota (`409`/`503`), kepatuhan & riwayat status |
| `Tahap3PenarikanTest` | Integrasi (MockMvc + H2) | Penarikan sukarela manual, debit sukarela internal, dan pembatalan debit |
| `Tahap4TutupBukuTest` | Integrasi (MockMvc + H2) | Siklus tutup buku (`DRAF` → `DIHITUNG` → `DITETAPKAN` → `DIBAGIKAN`), kalkulasi & distribusi SHU |
| `AkunServiceTest`, `AnggotaServiceTest`, `SimpananServiceTest`, `AuthServiceTest` | Unit | Aturan bisnis inti akun, autentikasi/ubah password, siklus keanggotaan, dan validasi simpanan |
| `KepatuhanServiceTest`, `ComplianceJobTest`, `RiwayatStatusServiceTest` | Unit | Scheduler kepatuhan 3 bulan, pencatatan `PemeriksaanKepatuhan`, dan riwayat status |
| `PenarikanServiceTest`, `StatistikServiceTest`, `TutupBukuServiceTest` | Unit | Saldo sukarela, validasi penarikan, kalkulasi statistik, dan seluruh cabang siklus tutup buku & SHU |
| `ExternalClientServiceTest` | Unit | Komunikasi ke KD2–KD5 dan pemetaan error jaringan menjadi `503 Service Unavailable` |
| `ControllerAndExceptionCoverageTest` | Unit | Cakupan seluruh cabang controller, ownership check JWT, `GlobalExceptionHandler`, dan `DashboardServiceImpl` |
| `DataSeederTest` | Unit | Idempotensi `DataSeeder` untuk akun default, sampel anggota, dan data historis 2023 |

### Smoke test, load test, dan stress test (JMeter)

Seluruh test plan tersedia di folder [`jmeter/`](jmeter/README.md) (`smoke-test.jmx`, `load-test.jmx`, `stress-test.jmx`) dan dijalankan dalam mode Non-GUI dari klien lokal langsung ke server produksi AWS EC2 (`http://54.161.218.98:8081`):

```powershell
# Contoh eksekusi dari root kd1-be menggunakan skrip runner
.\jmeter\run-jmeter.ps1 -Mode load -Threads 100 -Duration 180
```

| Jenis uji | Konfigurasi | Total request | Error | Throughput | Latency Mean / p95 / p99 / Max | Skrip |
| --- | --- | :---: | :---: | :---: | :---: | --- |
| **Smoke (PS1)** | 11 check (Health, Metrics, Login, 6 API inti, Prometheus, Grafana) | `11` | `0 (0.00%)` | – | `265–774 ms` | [`smoke-test.ps1`](jmeter/smoke-test.ps1) |
| **Smoke (JMeter)** | `5` users, ramp-up `5s`, 1 loop, 9 endpoint | `45` | `0 (0.00%)` | `6.18 req/s` | `354 / 752 / 790 / 790 ms` | [`smoke-test.jmx`](jmeter/smoke-test.jmx) |
| **Load 50 Users** | `50` users, ramp-up `30s`, `120s`, think time `500–1000ms` | `4.722` | `0 (0.00%)` | `39.15 req/s` | `368 / 781 / 802 / 1.049 ms` | [`load-test.jmx`](jmeter/load-test.jmx) |
| **Load 100 Users** | `100` users, ramp-up `30s`, `180s`, think time `500–1000ms` | `14.771` | `0 (0.00%)` | `81.77 req/s` | `365 / 776 / 795 / 1.957 ms` | [`load-test.jmx`](jmeter/load-test.jmx) |
| **Stress (Stepped)** | `200 → 350 → 500` users bertahap (`180s`), think time `200–500ms` | **`72.629`** | **`0 (0.00%)`** | **`399.03 req/s`** | `409 / 1.068 / 1.385 / 2.985 ms` | [`stress-test.jmx`](jmeter/stress-test.jmx) |

Breakdown per endpoint pada Stress Test (`200 → 350 → 500` users):

| Endpoint | Samples | Error % | Avg (ms) | p95 (ms) | p99 (ms) | Max (ms) | Throughput | Network Recv |
| --- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| `GET /api/anggota` | `14.618` | `0.00%` | `302.03` | `523` | `823` | `1.761` | `81.51/s` | `809.29 KB/s` |
| `GET /api/dashboard` | `14.709` | `0.00%` | `310.60` | `528` | `831` | `1.872` | `81.62/s` | `56.59 KB/s` |
| `GET /api/simpanan` | `14.542` | `0.00%` | **`801.47`** | `1.046` | `1.372` | `2.985` | `81.15/s` | **`4.102.75 KB/s`** |
| `GET /api/simpanan/kepatuhan` | `14.453` | `0.00%` | `321.48` | `562` | `977` | `2.063` | `81.33/s` | `365.94 KB/s` |
| `GET /api/statistik` | `14.306` | `0.00%` | `310.52` | `542` | `949` | `1.701` | `80.76/s` | `146.15 KB/s` |
| **Total** | **`72.629`** | **`0.00%`** | **`409.32`** | **`1.068`** | **`1.385`** | **`2.985`** | **`399.03/s`** | **`5.392.23 KB/s`** |

Temuan & analisis bottleneck:

- **HikariCP Pool (`max=10`) jenuh pada 500 users:** koneksi aktif mencapai `10/10` dengan antrean *pending* `~120`, mendorong Max Latency server ke `1.53 s` (rekomendasi: naikkan `maximum-pool-size` ke `20–30`).
- **Payload `GET /api/simpanan` tanpa pagination:** rata-rata `801.47 ms` (~2,6× lebih lambat dari endpoint lain) dan memakai `4.10 MB/s` (~76% total bandwidth) (rekomendasi: terapkan `Pageable`, DTO projection ringkas, dan kompresi GZIP).
- **Stabilitas tinggi:** meski EC2 System CPU menyentuh `99.5%` pada puncak 500 users, HTTP `5xx` tetap **`0.00 req/s`** dan JVM Heap stabil di **`177 MiB`** (`7.5%` dari `2.29 GiB`).

### Profiling (Java Flight Recorder / JDK 25)

Profiling dilakukan menggunakan **JFR** (`-XX:StartFlightRecording=settings=profile,duration=28s`) terhadap `kd1-be.jar` di bawah beban JMeter (`30` concurrent users, `511` request, `0.00%` error):

| Peringkat | Method (`jfr view hot-methods`) | Samples | Persentase CPU | Analisis |
| :---: | --- | :---: | :---: | --- |
| 1 | `BCrypt.key(...)` | `200` | **`27.62%`** | Hashing BCrypt pada `POST /api/auth/login` paling intensif CPU secara desain keamanan — memvalidasi desain JWT *stateless* (login sekali per sesi 8 jam) |
| 2 | `java.net.URL.<init>(...)` | `25` | `3.45%` | Resolusi resource / classloader nested Spring Boot JAR |
| 3 | `java.util.HashMap.getNode(Object)` | `13` | `1.80%` | Lookup map internal Spring/Hibernate/Jackson |
| 4 | `StatistikServiceImpl.getStatistik(...)` | `3` | **`0.41%`** | Satu-satunya hotspot domain bisnis KD1 (agregasi on-the-fly; dapat dioptimasi dengan SQL `GROUP BY` + `@Cacheable`) |

- **Alokasi memori:** `byte[]` (`41.01%`), `String` (`7.22%`), `int[]` (`4.00%`) dari serialisasi JSON response & Hibernate.
- **Garbage Collection:** `44` pause (`194 ms` total selama `28s` = `< 0.7%` overhead), median `3.99 ms`, p95 `9.49 ms`, max `12.5 ms`. Live heap stabil di `~52 MB` (tanpa memory leak maupun GC thrashing).

### Monitoring di server

```mermaid
flowchart LR
    BE["sikd1-be-blue / green<br/>port 8081"] --> PX["Nginx Blue-Green Proxy<br/>sikd1_proxy:8081"]
    PX -->|"scrape tiap 15 detik<br/>/actuator/prometheus"| PR["Prometheus<br/>port 19090"]
    PR --> GR["Grafana<br/>port 13000"]
    Dev(["Tim C01"]) --> GR
```

- **Actuator & Micrometer:** mengekspos `/actuator/health` dan `/actuator/prometheus`.
- **Prometheus:** melakukan scrape ke target `sikd1-proxy:8081` tiap 15 detik di network Docker `sikopdes-kd1-net` ([`prometheus.prod.yaml`](prometheus.prod.yaml)).
- **Grafana:** dashboard `"SIKopDes KD1 Backend — Overview & Monitoring"` terpasang otomatis (*auto-provisioned*) dari [`monitoring/grafana/dashboards/sikopdes-kd1-overview.json`](monitoring/grafana/dashboards/sikopdes-kd1-overview.json), menampilkan status UP, uptime, JVM heap, process & system CPU, API request rate, error rate 5xx, latency, koneksi HikariCP, JVM threads, dan logback events.

---

## Deployment

### CI/CD

Pipeline [`.gitlab-ci.yml`](.gitlab-ci.yml) berjalan otomatis di GitLab Runner (`aws-kd1`) setiap ada push ke branch `main` atau `master`:

```mermaid
flowchart LR
    A["test<br/>gradlew test + JaCoCo<br/>(min. 80%)"] --> B["build<br/>Buildah build linux/amd64<br/>+ push :commit-sha ke Docker Hub"]
    B --> C["deploy (Blue-Green)<br/>SSH ke EC2, start slot non-aktif,<br/>healthcheck → reload Nginx → stop slot lama"]
```

### Strategi deployment

- **Blue-Green Zero-Downtime Deployment:** Nginx proxy (`sikd1_proxy`) membaca slot aktif (`blue` atau `green`) di `nginx/active-slot`. Pipeline menyalakan container baru di slot non-aktif, memeriksa `/actuator/health` hingga 24× percobaan, lalu melakukan `nginx -s reload` untuk cutover tanpa *downtime*.
- **Auto-Rollback:** jika container baru gagal sehat, reload Nginx gagal, atau verifikasi proxy pasca-cutover gagal, trafik otomatis tetap di slot lama dan container baru dibersihkan.
- **Image immutable per commit:** setiap image diberi tag `$CI_COMMIT_SHORT_SHA` untuk pelacakan versi dan rollback cepat.
- **Satu deploy dalam satu waktu:** `resource_group: production` mencegah dua pipeline men-deploy bersamaan.
- **Kontainer aman & hemat RAM:** Dockerfile multi-stage (`eclipse-temurin:25-jdk` → `25-jre`) berjalan sebagai user non-root dengan `--restart unless-stopped` dan `JAVA_TOOL_OPTIONS='-XX:MaxRAMPercentage=60.0'`.
- **Mock Server KD2–KD5 (`sikd1-mock-services`):** berjalan di network Docker yang sama selama masa integrasi sebelum service KD2–KD5 live aktif penuh; peralihan ke service live cukup memperbarui `KD2_BASE_URL`–`KD5_BASE_URL` di GitLab CI/CD Variables.

### Lokasi layanan production (AWS EC2)

| Layanan | Alamat | Keterangan |
| --- | --- | --- |
| **KD1 Backend API** | `http://54.161.218.98:8081` | Melalui Nginx Blue-Green Proxy (`sikd1_proxy`) |
| **Health Check** | `http://54.161.218.98:8081/actuator/health` | Status `UP` + header `X-Deployment-Slot` (`blue`/`green`) |
| **Prometheus Metrics** | `http://54.161.218.98:8081/actuator/prometheus` | Metrik Micrometer untuk scraping |
| **Prometheus UI** | `http://54.161.218.98:19090` | Target monitoring `sikd1-proxy:8081` |
| **Grafana Dashboard** | `http://54.161.218.98:13000` | Visualisasi metrik KD1 (*auto-provisioned*) |
| **Frontend SIKopDes** | `http://3.234.99.17` | Portal Vue.js terpadu (`kd1-fe`) |

Cara cepat mengecek KD1 aktif: `curl -i http://54.161.218.98:8081/actuator/health` harus mengembalikan HTTP **200** dengan `{"status":"UP"}` dan header `X-Deployment-Slot`.

---

## Cara instalasi

### Prasyarat

| Aplikasi | Versi | Cek dengan |
| --- | --- | --- |
| Git | versi terbaru | `git --version` |
| JDK | 21 / 25 | `java --version` |
| Docker Desktop (Docker Compose) | versi terbaru | `docker --version` |
| Postman | opsional, untuk uji API | – |

Gradle tidak perlu dipasang terpisah karena repositori sudah menyertakan Gradle Wrapper (`gradlew` / `gradlew.bat`).

### 1. Clone repositori

```bash
git clone https://gitlab.cs.ui.ac.id/apap-gasal-2026-2027/tugas-kelompok/c01/kd1-be.git
cd kd1-be
```

### 2. Buat file `.env`

Salin `.env.example` menjadi `.env` di root `kd1-be`, lalu sesuaikan nilainya (jangan di-commit):

```properties
SERVER_PORT=8081
DB_URL=jdbc:postgresql://localhost:5432/sikd1_db
DB_USERNAME=sikd1_user
DB_PASSWORD=sikd1_password
JWT_SECRET=<minimal-32-karakter-disepakati-kelompok-c01>
API_KEY=<api-key-internal-kelompok-c01>
ALLOWED_ORIGINS=http://localhost:5173,http://localhost:3000,http://3.234.99.17
KD2_BASE_URL=http://localhost:8082
KD3_BASE_URL=http://localhost:8083
KD4_BASE_URL=http://localhost:8084
KD5_BASE_URL=http://localhost:8085
```

`application.yaml` membaca file ini secara otomatis melalui `spring.config.import: optional:file:.env[.properties]`.

### 3. Jalankan infrastruktur lokal dengan Docker Compose

```bash
docker compose up -d
docker compose ps
```

Perintah di atas menjalankan **PostgreSQL 16** (`sikd1_db` di `localhost:5432`), **Prometheus** (`localhost:19090`), dan **Grafana** (`localhost:13000`, default `admin`/`admin`).

### 4. Jalankan backend

```powershell
# Windows PowerShell
.\gradlew.bat bootRun
```

```bash
# macOS / Linux
./gradlew bootRun
```

Saat pertama kali dijalankan pada database kosong, `DataSeeder` secara otomatis mengisi akun default, sampel anggota lintas status, transaksi simpanan, riwayat status, `PKP0001`, serta data historis tahun buku 2023 (`ANG0201`–`ANG0203`) untuk pengujian Tutup Buku & SHU.

#### Akun default hasil seeder

| ID Akun | Username | Password | Role | Relasi ID |
| --- | --- | --- | --- | --- |
| `AKN0001` | `admin` | `admin123` | `ADMIN` | – |
| `AKN0002` | `pengurus` | `pengurus123` | `PENGURUS` | – |
| `AKN0003` | `kasir1` | `kasir123` | `KASIR` | `geraiId: GRI0001` |
| `AKN0004` | `gudang1` | `gudang123` | `PETUGAS_GUDANG` | `gudangId: GUD0001` |
| `AKN0005` | `anggota1` | `anggota123` | `ANGGOTA` | `anggotaId: ANG0001` |
| `AKN0006` | `anggota2` | `anggota123` | `ANGGOTA` | `anggotaId: ANG0002` |
| `AKN0007` | `anggota3` | `anggota123` | `ANGGOTA` | `anggotaId: ANG0007` |

### 5. Verifikasi & jalankan test

```powershell
# Verifikasi health endpoint
curl http://localhost:8081/actuator/health

# Menjalankan unit + integration test (H2, tidak butuh Docker) dan cek JaCoCo >= 80%
.\gradlew.bat test jacocoTestReport jacocoTestCoverageVerification

# Membangun executable JAR (build/libs/kd1-be.jar)
.\gradlew.bat bootJar
```

Laporan hasil test dan coverage dapat dibuka di `build/reports/tests/test/index.html` dan `build/reports/jacoco/test/html/index.html`.

### 6. Menghentikan layanan

- Backend: tekan `Ctrl + C` di terminal `bootRun`.
- Infrastruktur Docker: `docker compose down` (tambahkan `-v` jika ingin mengosongkan volume database).

### Troubleshooting

| Gejala | Penyebab & solusi |
| --- | --- |
| `Connection to localhost:5432 refused` | PostgreSQL belum berjalan. Jalankan `docker compose up -d` dan cek `docker compose ps`. |
| `Could not resolve placeholder 'JWT_SECRET'` | File `.env` belum dibuat atau belum berisi `JWT_SECRET` (minimal 32 karakter) dan `API_KEY`. |
| `Port 8081 was already in use` | Masih ada proses backend lain di port 8081. Hentikan proses lama atau ubah `SERVER_PORT` di `.env`. |
| `503 Service Unavailable` saat keluar anggota / hitung SHU | Service eksternal (`KD2`–`KD5`) di `KD*_BASE_URL` tidak aktif. Jalankan service terkait atau `sikd1-mock-services`. |

---

## Cara penggunaan

Backend dapat digunakan melalui portal frontend **`kd1-fe`** atau langsung lewat **Postman**:

1. Panggil `POST /api/auth/login` dengan akun seeder (misal `pengurus` / `pengurus123`) untuk mendapatkan `token`.
2. Di Postman, buka tab **Authorization** → pilih **Bearer Token** → tempel `token`.
3. Kirim request ke endpoint target (untuk `POST`/`PUT`, gunakan **Body → raw → JSON**).

Alur lengkap yang disarankan untuk mencoba siklus bisnis KD1:

```mermaid
flowchart LR
    A["POST /api/auth/login<br/>dapatkan JWT"] --> B["POST /api/anggota<br/>MENUNGGU_VERIFIKASI"]
    B --> C["POST /api/anggota/{id}/verifikasi<br/>MENUNGGU_SETORAN_POKOK"]
    C --> D["POST /api/simpanan/pokok<br/>AKTIF + tanggalAktivasi"]
    D --> E["POST /api/simpanan<br/>WAJIB / SUKARELA"]
    E --> F["POST /api/penarikan<br/>atau Tutup Buku & SHU"]
```

---

## Dokumentasi API

Base URL lokal: `http://localhost:8081` · Base URL produksi: `http://54.161.218.98:8081`.

### Format response

Seluruh endpoint mengembalikan pembungkus `BaseResponse<T>` yang seragam:

```json
{
  "status": 200,
  "message": "Pesan hasil operasi",
  "timestamp": "2026-12-02T19:25:00.123+07:00",
  "data": {}
}
```

| HTTP | Kapan dipakai |
| --- | --- |
| `200` / `201` | Operasi berhasil (termasuk pembuatan data baru) |
| `400` | Validasi input gagal, format JSON/periode salah, atau aturan bisnis dilanggar (misal `periode` diisi pada simpanan `SUKARELA`) |
| `401` | Token JWT tidak ada/tidak valid/kedaluwarsa, atau `X-API-KEY` salah pada `/api/internal/**` |
| `403` | Role tidak memiliki hak akses, atau `ANGGOTA` mengakses data milik anggota lain |
| `404` | Resource dengan ID yang diminta tidak ditemukan |
| `409` | Konflik bisnis (duplikasi data unik, atau anggota masih memiliki pinjaman aktif KD2 / tagihan KD5 saat keluar) |
| `500` | Error tak terduga di server (stack trace hanya dicatat di log) |
| `503` | Service eksternal (`KD2`–`KD5`) tidak dapat dijangkau |

### 1. Autentikasi (`/api/auth`)

| Method | Endpoint | Akses | Deskripsi |
| --- | --- | --- | --- |
| `POST` | `/api/auth/login` | Publik | Login dan mendapatkan JWT `HS256` (aktif 8 jam) |
| `GET` | `/api/auth/me` | Authenticated | Mengambil profil akun dari token aktif |

### 2. Manajemen Akun (`/api/akun`)

| Method | Endpoint | Akses | Deskripsi |
| --- | --- | --- | --- |
| `GET` | `/api/akun` | `ADMIN` | Daftar seluruh akun (filter `role`, `aktif`, `search`) |
| `GET` | `/api/akun/{id}` | `ADMIN` | Detail akun berdasarkan ID |
| `POST` | `/api/akun` | `ADMIN` | Membuat akun baru (validasi `geraiId` ke KD3 / `gudangId` ke KD4 / `anggotaId`) |
| `PUT` | `/api/akun/{id}` | `ADMIN` | Memperbarui data akun |
| `DELETE` | `/api/akun/{id}` | `ADMIN` | Menonaktifkan akun |
| `PUT` | `/api/akun/me/password` | Authenticated | Mengubah password akun yang sedang login |

### 3. Keanggotaan (`/api/anggota`)

| Method | Endpoint | Akses | Deskripsi |
| --- | --- | --- | --- |
| `GET` | `/api/anggota` | `ADMIN`, `PENGURUS` | Daftar seluruh anggota (filter `status`, `search`) |
| `GET` | `/api/anggota/{id}` | `ADMIN`, `PENGURUS`, `ANGGOTA` (milik sendiri) | Detail anggota beserta ringkasan simpanan & riwayat status |
| `POST` | `/api/anggota` | `ADMIN`, `PENGURUS` | Pendaftaran calon anggota baru (`MENUNGGU_VERIFIKASI`, `diubahOleh = PENGURUS`) |
| `PUT` | `/api/anggota/{id}` | `ADMIN`, `PENGURUS` | Memperbarui profil anggota |
| `POST` | `/api/anggota/{id}/verifikasi` | `ADMIN`, `PENGURUS` | Verifikasi pendaftaran → `MENUNGGU_SETORAN_POKOK` |
| `POST` | `/api/anggota/{id}/tolak` | `ADMIN`, `PENGURUS` | Menolak pendaftaran → `DITOLAK` |
| `PUT` | `/api/anggota/{id}/status` | `ADMIN`, `PENGURUS` | Mengubah status anggota (`AKTIF` / `NONAKTIF`) + bekukan plafon KD2/KD5 jika `NONAKTIF` |
| `DELETE` | `/api/anggota/{id}/keluar` | `ADMIN`, `PENGURUS` | Memproses anggota keluar (cek kewajiban KD2 & KD5, nonaktifkan akun, tutup plafon) |
| `GET` | `/api/anggota/{id}/saldo-sukarela` | `ADMIN`, `PENGURUS`, `ANGGOTA` (milik sendiri) | Mengambil saldo simpanan sukarela tersedia milik anggota |

### 4. Simpanan & Kepatuhan (`/api/simpanan`)

| Method | Endpoint | Akses | Deskripsi |
| --- | --- | --- | --- |
| `GET` | `/api/simpanan` | `ADMIN`, `PENGURUS`, `ANGGOTA` (milik sendiri) | Daftar transaksi simpanan (filter `jenis`, `anggotaId`, tanggal, `status`) |
| `GET` | `/api/simpanan/{id}` | `ADMIN`, `PENGURUS`, `ANGGOTA` (milik sendiri) | Detail transaksi simpanan |
| `POST` | `/api/simpanan/pokok` | `ADMIN`, `PENGURUS` | Catat simpanan pokok sekaligus mengaktifkan anggota (`AKTIF`) dan mengatur `tanggalAktivasi` |
| `POST` | `/api/simpanan` | `ADMIN`, `PENGURUS` | Catat simpanan `WAJIB` atau `SUKARELA` |
| `PUT` | `/api/simpanan/{id}` | `ADMIN`, `PENGURUS` | Koreksi transaksi simpanan |
| `DELETE` | `/api/simpanan/{id}` | `ADMIN`, `PENGURUS` | Pembatalan transaksi simpanan (*soft delete* + alasan) |
| `GET` | `/api/simpanan/kepatuhan` | `ADMIN`, `PENGURUS` | Ringkasan kepatuhan simpanan wajib + 5 riwayat `PemeriksaanKepatuhan` terakhir |
| `POST` | `/api/simpanan/kepatuhan/trigger` | `ADMIN`, `PENGURUS` | Menjalankan job pemeriksaan kepatuhan secara manual |

### 5. Riwayat Status, Penarikan, Tutup Buku/SHU, Dashboard & Statistik

| Method | Endpoint | Akses | Deskripsi |
| --- | --- | --- | --- |
| `GET` | `/api/riwayat-status` | `ADMIN`, `PENGURUS`, `ANGGOTA` (milik sendiri) | Daftar riwayat perubahan status anggota |
| `GET` | `/api/riwayat-status/{id}` | `ADMIN`, `PENGURUS`, `ANGGOTA` (milik sendiri) | Detail riwayat status (menyertakan `PemeriksaanKepatuhan` jika `diubahOleh = SISTEM`) |
| `GET` | `/api/penarikan` | `ADMIN`, `PENGURUS`, `ANGGOTA` (milik sendiri) | Riwayat penarikan simpanan sukarela |
| `POST` | `/api/penarikan` | `ADMIN`, `PENGURUS` | Mencatat penarikan simpanan sukarela manual |
| `GET` | `/api/tutup-buku` | `ADMIN`, `PENGURUS` | Daftar periode tutup buku & SHU |
| `POST` | `/api/tutup-buku` | `ADMIN`, `PENGURUS` | Membuat periode tutup buku baru (`DRAF`) |
| `GET` | `/api/tutup-buku/{id}` | `ADMIN`, `PENGURUS` | Detail periode tutup buku beserta daftar alokasi SHU |
| `DELETE` | `/api/tutup-buku/{id}` | `ADMIN`, `PENGURUS` | Menghapus periode tutup buku (khusus `DRAF`/`DIHITUNG`) |
| `POST` | `/api/tutup-buku/{id}/hitung` | `ADMIN`, `PENGURUS` | Menghitung alokasi SHU (kontribusi usaha dari KD2, KD3, KD5) |
| `PUT` | `/api/tutup-buku/{id}/tetapkan` | `ADMIN`, `PENGURUS` | Menetapkan hasil perhitungan SHU (`DITETAPKAN`) |
| `POST` | `/api/tutup-buku/{id}/bagikan` | `ADMIN`, `PENGURUS` | Membagikan SHU ke simpanan sukarela anggota aktif (`DIBAGIKAN`) |
| `GET` | `/api/tutup-buku/anggota/{anggotaId}` | `ADMIN`, `PENGURUS`, `ANGGOTA` (milik sendiri) | Riwayat penerimaan SHU per anggota |
| `GET` | `/api/dashboard` | `ADMIN`, `PENGURUS` | Ringkasan metrik beranda pengurus |
| `GET` | `/api/statistik` | `ADMIN`, `PENGURUS` | Data statistik keanggotaan dan tren simpanan |

### 6. Endpoint Internal Antarservice (`/api/internal/**` — Header `X-API-KEY`)

| Method | Endpoint | Konsumen | Deskripsi |
| --- | --- | --- | --- |
| `GET` | `/api/internal/anggota` | KD2, KD3, KD5 | Daftar anggota internal (filter `aktif`, `search`) |
| `GET` | `/api/internal/anggota/{id}` | KD2, KD3, KD5 | Detail anggota internal berdasarkan ID |
| `POST` | `/api/internal/anggota/batch` | KD2, KD3, KD5 | Lookup batch data anggota berdasarkan daftar `anggotaIds` |
| `GET` | `/api/internal/anggota/{id}/ringkasan-simpanan` | KD2, KD5 | Ringkasan total simpanan pokok, wajib, dan sukarela anggota |
| `POST` | `/api/internal/anggota/{id}/bekukan` | KD2, KD5 | Membekukan status keanggotaan (`NONAKTIF`) dari service eksternal |
| `GET` | `/api/internal/anggota/{id}/saldo-sukarela` | KD2, KD3, KD5 | Cek saldo simpanan sukarela tersedia anggota |
| `POST` | `/api/internal/anggota/{id}/debit-sukarela` | KD2, KD3, KD5 | Mendebit saldo simpanan sukarela untuk pembayaran lintas modul |
| `POST` | `/api/internal/penarikan/{id}/batal` | KD2, KD3, KD5 | Membatalkan transaksi debit simpanan sukarela (kompensasi/rollback) |

### 7. Health & Observability

| Method | Endpoint | Akses | Deskripsi |
| --- | --- | --- | --- |
| `GET` | `/actuator/health` | Publik | Status kesehatan Spring Boot (`liveness` & `readiness`) |
| `GET` | `/actuator/prometheus` | Publik | Metrik Prometheus (JVM, HTTP, HikariCP, dll.) |
| `GET` | `/nginx-health` | Publik (via Nginx) | Healthcheck Nginx Blue-Green proxy (`200 OK`) |

### Contoh request & response

```json
// POST /api/auth/login
{
  "username": "pengurus",
  "password": "pengurus123"
}
```

```json
// POST /api/simpanan (Simpanan Wajib)
{
  "anggotaId": "ANG0001",
  "jenisSimpanan": "WAJIB",
  "nominal": 50000,
  "tanggalSetor": "2026-12-01",
  "periode": "2026-12",
  "keterangan": "Iuran wajib Desember 2026"
}
```

```json
// DELETE /api/anggota/ANG0001/keluar
{
  "alasan": "Pindah domisili keluar desa"
}
```

```json
// Contoh error: Simpanan SUKARELA menyertakan field periode (400 Bad Request)
{
  "status": 400,
  "message": "Field periode tidak diperbolehkan untuk simpanan SUKARELA",
  "timestamp": "2026-12-02T19:25:00.123+07:00",
  "data": null
}
```

### Nilai enum & status

- `role`: `ADMIN`, `PENGURUS`, `KASIR`, `PETUGAS_GUDANG`, `ANGGOTA`
- `statusKeanggotaan`: `MENUNGGU_VERIFIKASI`, `MENUNGGU_SETORAN_POKOK`, `AKTIF`, `NONAKTIF`, `KELUAR`, `DITOLAK`
- `jenisSimpanan`: `POKOK`, `WAJIB`, `SUKARELA`
- `statusSimpanan`: `AKTIF`, `BATAL`
- `sumberPenarikan`: `MANUAL`, `LAYANAN`
- `statusPenarikan`: `BERHASIL`, `DIBATALKAN`
- `statusTutupBuku`: `DRAF`, `DIHITUNG`, `DITETAPKAN`, `DIBAGIKAN`

---

## Bukti pengujian dan deployment

Laporan detail beserta analisis bottleneck dan rekomendasi optimasi disimpan di [`docs/qa/LAPORAN_QA_DAN_PROFILING_KD1.md`](docs/qa/LAPORAN_QA_DAN_PROFILING_KD1.md). Seluruh tangkapan layar disimpan di [`docs/qa/images/`](docs/qa/images/).

### JaCoCo Code Coverage

Laporan JaCoCo `0.8.13` dari 19 kelas pengujian (**180 test lulus, 0 gagal**): Instruction Coverage **99.69%** (`8.993 / 9.021`), Branch Coverage **98.14%** (`1.004 / 1.023`), dan Line Coverage **99.70%** (`2.010 / 2.016`) — seluruh metrik melampaui batas minimum verifikasi CI/CD `80%`:

![Laporan JaCoCo Code Coverage](docs/qa/images/SS-jacoco-coverage.png)

### Smoke Test, Load Test & Stress Test (Apache JMeter 5.6.3)

**Smoke Test — 5 pengguna (`45` request, error `0.00%`)**

![JMeter Smoke Test Report](docs/qa/images/SS-jmeter-smoke.png)

**Load Test — 100 pengguna (`14.771` request, rata-rata `365 ms`, error `0.00%`)**

![JMeter Load Test 100 Users Report](docs/qa/images/SS-jmeter-load-100.png)

**Stress Test — `200 → 350 → 500` pengguna bertahap (`72.629` request, `399.03 req/s`, error `0.00%`)**

![JMeter Stress Test 500 Users Report](docs/qa/images/SS-jmeter-stress-500.png)

### Monitoring di Server Production (Prometheus & Grafana — AWS EC2)

**Timeline penuh 4 fase pengujian (Smoke → Load 50 → Load 100 → Stress 200→350→500 Users)**

Terlihat status tetap **UP**, HTTP `5xx` tetap **`0.00 req/s`**, JVM Heap stabil di **`177 MiB`** (`7.5%`), dengan puncak EC2 System CPU `99.5%` dan antrean HikariCP pada 500 users:

![Grafana Monitoring Smoke Load Stress Test](docs/qa/images/SS-smoke-load-stress-test.png)

<details>
<summary>Tangkapan layar Grafana per fase beban (Load 50 & Load 100 Users)</summary>

**Fase Load Test 50 Users (EC2 CPU peak `35.6%`, JVM CPU `30.5%`, Heap `51.2 MiB`, HikariCP Active `1/10`)**

![Grafana Load Test 50 Users](docs/qa/images/SS-grafana-load-50.png)

**Fase Load Test 100 Users (EC2 CPU peak `36.3%`, JVM CPU `31.2%`, Heap `130 MiB`, HikariCP Active `2/10`)**

![Grafana Load Test 100 Users](docs/qa/images/SS-grafana-load-100.png)

</details>
