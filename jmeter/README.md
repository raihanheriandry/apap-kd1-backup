# Pengujian Performa & Smoke Test SIKopDes KD1

Folder ini berisi skenario **Smoke Test**, **Load Test**, dan **Stress Test** untuk backend **SIKopDes KD1** (`http://54.161.218.98:8081`) menggunakan Apache JMeter (Non-GUI mode) dan PowerShell.

## Daftar File
* `smoke-test.ps1` — Smoke test cepat end-to-end (tanpa perlu JMeter) untuk mengecek Backend, Frontend (`:80`), Prometheus (`:19090`), dan Grafana (`:13000`).
* `smoke-test.jmx` — JMeter Smoke Test (default: `5` users, ramp-up `5s`, `1` loop).
* `load-test.jmx` — JMeter Load Test (default: `50` users, ramp-up `30s`, durasi `120s`, think time `500–1000ms`).
* `stress-test.jmx` — JMeter Stress Test bertahap (default: `200` $\rightarrow$ `350` $\rightarrow$ `500` concurrent users selama `180s`, think time `200–500ms`).
* `run-jmeter.ps1` — Script runner yang otomatis mendeteksi **JMeter lokal** (dari `PATH`, `JMETER_HOME`, `E:\apache-jmeter-*\bin\jmeter.bat`, atau parameter `-JmeterPath`) dan fallback ke **Docker (`alpine/jmeter:5.6.3`)**, lalu langsung membuat laporan HTML di `jmeter/results/`.

---

## Cara Menjalankan (Dari Lokal $\rightarrow$ Server EC2)

### 1. Smoke Test Cepat (BE + Prometheus + Grafana, Opsional FE)
```powershell
cd e:\apap\tk\kd1-be\jmeter
.\smoke-test.ps1

# Sertakan Frontend jika URL FE sudah aktif:
.\smoke-test.ps1 -FrontendUrl "http://<IP-FE>:5173"
```
Atau jalankan versi JMeter:
```powershell
.\run-jmeter.ps1 -Plan smoke
```

### 2. Load Test (50 & 100 Concurrent Users)
Buka Grafana terlebih dahulu di `http://54.161.218.98:13000` untuk memantau CPU, JVM Heap, GC, dan HTTP latency secara real-time.
```powershell
# Default: 50 users, ramp-up 30s, durasi 120s
.\run-jmeter.ps1 -Plan load

# Variasi 100 users, ramp-up 30s, durasi 180s
.\run-jmeter.ps1 -Plan load -Threads 100 -RampUp 30 -Duration 180
```

### 3. Stress Test Bertahap (200 $\rightarrow$ 350 $\rightarrow$ 500 Users)
```powershell
# Default bertahap: 0-60s = 200 users, 60-120s = 350 users, 120-180s = 500 users
.\run-jmeter.ps1 -Plan stress

# Contoh override tahap lebih ringan (100 -> 200 -> 300 users)
.\run-jmeter.ps1 -Plan stress -Stage1Threads 100 -Stage2Threads 100 -Stage3Threads 100
```

### 4. Target Server Lokal (Opsional)
Semua script dapat diarahkan ke backend lokal (`localhost:8081`):
```powershell
.\smoke-test.ps1 -BackendUrl "http://localhost:8081" -SkipInfra
.\run-jmeter.ps1 -Plan smoke -HostAddress "localhost" -Port 8081
```

---

## Catatan Penting
* Folder `jmeter/results/` sudah masuk `.gitignore` agar file `.jtl` dan laporan HTML tidak ikut ter-push ke GitLab.
* File `.jmx`, `.ps1`, dan `README.md` aman untuk di-commit dan di-push ke repositori `kd1-be`.
* Setelah `run-jmeter.ps1` selesai, buka file `jmeter/results/<plan>-<timestamp>/report/index.html` di browser untuk melihat ringkasan throughput, error rate, dan persentil latency (p90/p95/p99).
