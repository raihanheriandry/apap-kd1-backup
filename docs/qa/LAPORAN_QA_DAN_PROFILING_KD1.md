# Laporan Quality Assurance, Monitoring & Profiling — SIKopDes KD1

Dokumen ini merangkum seluruh bukti pengujian **Quality Assurance (QA)**, **Platform Monitoring**, dan **Application Profiling** untuk layanan **SIKopDes KD1** (*Keanggotaan, Simpanan & Autentikasi*) — Kelompok **C01**.

---

## 1. Unit Testing & Code Coverage (`QA-1`)

| Repositori | Framework & CI/CD | Cakupan Pengujian | Status |
| :--- | :--- | :--- | :---: |
| **Backend (`kd1-be`)** | JUnit 5 + Spring Security Test + JaCoCo `0.8.13` ([`.gitlab-ci.yml`](../../.gitlab-ci.yml)) | 19 berkas test / 180 test (Service, Controller, Exception, Seeder, Auth/Security, Endpoint Tahap 1–4) | **PASS** |
| **Frontend (`kd1-fe`)** | Vitest + Vue Test Utils | 8 berkas spec (`App`, `auth`, `LoginView`, `Simpanan`, `Penarikan`, `TutupBuku`, `kd1-foundation`, `kd2`) | **PASS** |

**Hasil JaCoCo Coverage (`kd1-be`, threshold verifikasi CI/CD ≥ 80% untuk Instruction, Branch, dan Line):**
* **Instruction Coverage**: **`99.69%`** (`8,993 / 9,021`)
* **Branch Coverage**: **`98.14%`** (`1,004 / 1,023`)
* **Line Coverage**: **`99.70%`** (`2,010 / 2,016`)

![Laporan JaCoCo Code Coverage](./images/SS-jacoco-coverage.png)

---

## 2. Smoke Test, Load Test & Stress Test (`QA-2` & `QA-3`)

Seluruh skrip pengujian tersedia di folder [`jmeter/`](../../jmeter/README.md). Pengujian dijalankan dari klien lokal (Apache JMeter `5.6.3` Non-GUI mode) menembak langsung server deployment AWS EC2 (`http://54.161.218.98:8081`).

### A. Ringkasan Eksekusi

| Jenis Uji | Konfigurasi | Total Request | Error | Throughput | Latency Mean / p95 / p99 / Max | Skrip |
| :--- | :--- | :---: | :---: | :---: | :---: | :--- |
| **Smoke Test (PS1)** | 11 check (BE Health, Metrics, Login, 6 API inti, Prometheus, Grafana) | `11` | `0 (0.00%)` | — | `265–774 ms` | [`smoke-test.ps1`](../../jmeter/smoke-test.ps1) |
| **Smoke Test (JMeter)** | `5` users, ramp-up `5s`, `1` loop, 9 endpoint | `45` | `0 (0.00%)` | `6.18 req/s` | `354 / 752 / 790 / 790 ms` | [`smoke-test.jmx`](../../jmeter/smoke-test.jmx) |
| **Load Test (50 Users)** | `50` users, ramp-up `30s`, durasi `120s`, think time `500–1000ms` | `4,722` | `0 (0.00%)` | `39.15 req/s` | `368 / 781 / 802 / 1,049 ms` | [`load-test.jmx`](../../jmeter/load-test.jmx) |
| **Load Test (100 Users)** | `100` users, ramp-up `30s`, durasi `180s`, think time `500–1000ms` | `14,771` | `0 (0.00%)` | `81.77 req/s` | `365 / 776 / 795 / 1,957 ms` | [`load-test.jmx`](../../jmeter/load-test.jmx) |
| **Stress Test (Stepped)** | `200 → 350 → 500` users bertahap (`180s`), think time `200–500ms` | **`72,629`** | **`0 (0.00%)`** | **`399.03 req/s`** | `409 / 1,068 / 1,385 / 2,985 ms` | [`stress-test.jmx`](../../jmeter/stress-test.jmx) |

### B. Breakdown Per Endpoint pada Stress Test (`200 → 350 → 500` Users)

| Endpoint | Samples | Error % | Avg (ms) | p90 (ms) | p95 (ms) | p99 (ms) | Max (ms) | Throughput | Network Recv |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| `GET /api/anggota` | `14,618` | `0.00%` | `302.03` | `418` | `523` | `823` | `1,761` | `81.51/s` | `809.29 KB/s` |
| `GET /api/dashboard` | `14,709` | `0.00%` | `310.60` | `473` | `528` | `831` | `1,872` | `81.62/s` | `56.59 KB/s` |
| `GET /api/simpanan` | `14,542` | `0.00%` | **`801.47`** | `940` | `1,046` | `1,372` | `2,985` | `81.15/s` | **`4,102.75 KB/s`** |
| `GET /api/simpanan/kepatuhan` | `14,453` | `0.00%` | `321.48` | `460` | `562` | `977` | `2,063` | `81.33/s` | `365.94 KB/s` |
| `GET /api/statistik` | `14,306` | `0.00%` | `310.52` | `434` | `542` | `949` | `1,701` | `80.76/s` | `146.15 KB/s` |
| **Total** | **`72,629`** | **`0.00%`** | **`409.32`** | **`925`** | **`1,068`** | **`1,385`** | **`2,985`** | **`399.03/s`** | **`5,392.23 KB/s`** |

### C. Bukti Laporan HTML JMeter

#### Smoke Test (`5` Users)
![JMeter Smoke Test Report](./images/SS-jmeter-smoke.png)

#### Load Test (`100` Users)
![JMeter Load Test 100 Users Report](./images/SS-jmeter-load-100.png)

#### Stress Test (`200 → 350 → 500` Users)
![JMeter Stress Test 500 Users Report](./images/SS-jmeter-stress-500.png)

---

## 3. Platform Monitoring pada Server Deployment (`QA-5`)

* **Stack**: Spring Boot Actuator (`/actuator/health`, `/actuator/prometheus`) + Micrometer + Prometheus (`http://54.161.218.98:19090`, [`prometheus.prod.yaml`](../../prometheus.prod.yaml)) + Grafana (`http://54.161.218.98:13000`, auto-provisioned [`sikopdes-kd1-overview.json`](../../monitoring/grafana/dashboards/sikopdes-kd1-overview.json)).

![Grafana Monitoring Smoke Load Stress Test](./images/SS-smoke-load-stress-test.png)

**Observasi Grafik Grafana (4 Fase dalam 1 Timeline):**
* **19:25 (Smoke Test)**: Beban ringan, sistem `UP`.
* **19:26–19:28 (Load 50 Users)**: EC2 System CPU peak `35.6%`, JVM CPU `30.5%`, Heap Used `51.2 MiB`, HikariCP Active max `1/10`, Live Threads `25`.
* **19:29–19:32 (Load 100 Users)**: EC2 System CPU peak `36.3%`, JVM CPU `31.2%`, Heap Used `130 MiB`, HikariCP Active max `2/10`, Live Threads `25–27`.
* **19:32–19:35 (Stress 200→350→500 Users)**: Kurva throughput menanjak hingga **titik saturasi**:
  * **EC2 System CPU**: **`99.5%`** (JVM Process CPU `57.4%`, sisanya PostgreSQL & Nginx).
  * **PostgreSQL HikariCP**: Active penuh **`10/10`**, Pending connections melonjak hingga **`~120` antrean**.
  * **JVM Threads**: Live Threads naik dari `25` ke **`216`**.
  * **API Max Latency (Server-side)**: Naik dari `~130 ms` ke **`1.53 s`**.
  * **Stabilitas**: HTTP `5xx` tetap **`0.00 req/s`** dan JVM Heap stabil di **`177 MiB`** (`7.5%` dari `2.29 GiB`).

---

## 4. Application-Level Profiling (`QA-4` — Java Flight Recorder / JDK 25)

Profiling dilakukan menggunakan **Java Flight Recorder (JFR)** bawaan JDK 25 (`-XX:StartFlightRecording=settings=profile,duration=28s`) terhadap `kd1-be.jar` yang dijalankan di bawah beban JMeter (`30` concurrent users, `511` request, `0.00%` error).

### A. CPU Hot Methods (`jfr view hot-methods`)

| Peringkat | Method | Samples | Persentase CPU | Analisis |
| :---: | :--- | :---: | :---: | :--- |
| 1 | `org.springframework.security.crypto.bcrypt.BCrypt.key(...)` | `200` | **`27.62%`** | Hashing BCrypt saat login (`POST /api/auth/login`) paling intensif CPU secara desain keamanan. |
| 2 | `java.net.URL.<init>(...)` / `Handler.indexOfSeparator(...)` | `25` | `3.45%` | Inisialisasi classloader / resolusi resource pada nested Spring Boot JAR. |
| 3 | `java.util.HashMap.getNode(Object)` | `13` | `1.80%` | Lookup map internal framework (Spring/Hibernate/Jackson). |
| 4 | `apap.tk.c01.kd1.service.impl.StatistikServiceImpl.getStatistik(...)` | `3` | **`0.41%`** | **Hotspot domain bisnis KD1 #1** (agregasi data keanggotaan & simpanan on-the-fly). |

### B. Memory Allocation Pressure (`jfr view allocation-by-class`)
* **`byte[]` (`41.01%`)**, **`java.lang.String` (`7.22%`)**, **`int[]` (`4.00%`)** — sebagian besar berasal dari serialisasi JSON response (terutama `GET /api/simpanan` yang menghasilkan payload ~`50 KB/request`) dan query parsing Hibernate.

### C. Garbage Collection Health (`jfr view gc-pauses`)
* **Total GC Pauses**: `44` kali (`194 ms` total selama `28s` = `< 0.7%` overhead).
* **Median Pause**: `3.99 ms` | **Average**: `4.40 ms` | **p95**: `9.49 ms` | **Maximum**: **`12.5 ms`**.
* **Live Heap pasca-GC**: Stabil di `~52 MB` $\rightarrow$ **tidak ada memory leak maupun GC thrashing**.

---

## 5. Analisis Bottleneck & Rekomendasi Optimasi Terukur

1. **Bottleneck #1 — Database Connection Pool (`HikariCP max=10`) pada 500 Concurrent Users**
   * *Bukti*: Saat Stress Test 500 users, HikariCP Active penuh (`10/10`) dan antrean Pending melonjak hingga `~120`, mendorong Max Latency server ke `1.53 s`.
   * *Optimasi*: Naikkan `spring.datasource.hikari.maximum-pool-size` (mis. `20–30`) selaras dengan `max_connections` PostgreSQL dan kapasitas vCPU EC2.
2. **Bottleneck #2 — Payload Besar tanpa Pagination pada `GET /api/simpanan`**
   * *Bukti*: `GET /api/simpanan` memiliki latency rata-rata **`801.47 ms`** (~2.6× lebih lambat dari endpoint lain) dan menghabiskan **`4.10 MB/s`** (76% total bandwidth Stress Test) serta mendorong alokasi `byte[]` (`41.01%` di JFR).
   * *Optimasi*: Terapkan pagination (`Pageable`), DTO projection ringkas (tanpa menyematkan seluruh objek `Anggota` di list), dan aktifkan `server.compression.enabled=true` (GZIP).
3. **Bottleneck #3 — Komputasi BCrypt pada Login**
   * *Bukti*: `BCrypt.key` menyumbang **`27.62%`** sampel CPU di JFR dan rata-rata latency `609.81 ms` pada Load Test 100 users.
   * *Validasi Arsitektur*: Desain **stateless JWT (HS256, TTL 8 jam)** pada SIKopDes terbukti tepat karena login cukup dilakukan sekali per sesi tanpa membebani CPU KD1 di setiap request antarservice.
4. **Bottleneck #4 — Agregasi Berulang di `StatistikServiceImpl.getStatistik`**
   * *Bukti*: Muncul sebagai satu-satunya method bisnis KD1 di daftar Top CPU Hot Methods JFR (`0.41%`).
   * *Optimasi*: Gunakan query agregasi SQL (`COUNT`/`SUM`/`GROUP BY`) langsung di database dan tambahkan cache jangka pendek (`@Cacheable` TTL 30–60 detik).
