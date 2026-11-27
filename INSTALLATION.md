# Installation Guide — Electricity Bill Generator

This guide covers running the application on Windows, macOS and Linux.
The app is self-contained: **no database, no environment variables and no
internet connection are required at runtime** (only the first Maven build
downloads dependencies).

---

## 1. Prerequisites

| Tool | Version | Check command | Notes |
| --- | --- | --- | --- |
| JDK | **17 or newer** | `java -version` and `javac -version` | a JRE alone is not enough; install a JDK (Temurin, Oracle, OpenJDK all work) |
| Maven | 3.6.3+ | `mvn -version` | or use the IDE's bundled Maven |
| Browser | any modern browser | — | Chrome / Edge / Firefox for the dashboard |

### Installing a JDK

- **Windows:** download [Eclipse Temurin JDK 17](https://adoptium.net/temurin/releases/?version=17) (`.msi`), enable *"Set JAVA_HOME"* in the installer.
- **macOS:** `brew install --cask temurin@17` (or download the `.pkg` from Adoptium).
- **Linux (Debian/Ubuntu):** `sudo apt install openjdk-17-jdk`
- **Linux (RHEL/Fedora):** `sudo dnf install java-17-openjdk-devel`

Verify both commands print version 17+ before continuing.

### Installing Maven

- **Windows/macOS:** download the binary zip/tar from
  [maven.apache.org/download](https://maven.apache.org/download.cgi), extract it,
  add its `bin/` folder to `PATH`.
- **macOS:** `brew install maven`
- **Linux (Debian/Ubuntu):** `sudo apt install maven`

---

## 2. Get the source

```bash
git clone https://github.com/<your-username>/electricity-bill-generator.git
cd electricity-bill-generator
```

(Or download and extract the project zip.)

---

## 3. Run in development mode

```bash
mvn spring-boot:run
```

Wait for `Started ElectricityBillGeneratorApplication`, then open:

```
http://localhost:8080
```

To use a different port:

```bash
# Linux / macOS
SERVER_PORT=9090 mvn spring-boot:run

# Windows (PowerShell)
$env:SERVER_PORT=9090; mvn spring-boot:run
```

---

## 4. Build and run the executable jar

```bash
mvn clean package          # runs the test suite, then builds target/*.jar
java -jar target/electricity-bill-generator-1.0.0.jar
```

Options:

```bash
java -jar target/electricity-bill-generator-1.0.0.jar --server.port=9090
```

---

## 5. Run the tests

```bash
mvn test
```

Expected result: **Tests run: 44, Failures: 0, Errors: 0** — including the
required tariff table (0→50, 100→350, 101→355, 200→850, 201→857, 250→1200).
See [docs/TEST_CASES.md](docs/TEST_CASES.md) for the full matrix.

---

## 6. Import into an IDE

| IDE | Steps |
| --- | --- |
| IntelliJ IDEA | File → Open → select the project folder (Maven project auto-detected). Set *Project SDK* to 17 under File → Project Structure. |
| Eclipse / STS | File → Import → Maven → *Existing Maven Projects* → select folder. |
| VS Code | Install the *Extension Pack for Java*, then open the folder and run via the *Run* lens on `ElectricityBillGeneratorApplication`. |

---

## 7. Troubleshooting

| Symptom | Cause / fix |
| --- | --- |
| `javac: command not found` or `invalid target release: 17` | You have a JRE or an older JDK. Install JDK 17+ and point `JAVA_HOME` at it. |
| `MVN is not recognized` / `mvn: command not found` | Maven's `bin` folder is not on `PATH` (see prerequisites). |
| `Port 8080 was already in use` | Another app occupies the port. Start with `--server.port=9090` or set `SERVER_PORT=9090`. |
| Build fails to download dependencies | First build needs internet access to Maven Central; check your proxy/firewall, then retry `mvn clean package`. |
| Dashboard loads but bill generation fails with a network error | The backend is not running — start it (`mvn spring-boot:run`) and refresh the page. |
| Bill history disappeared | History is stored in the browser's LocalStorage for `http://localhost:8080`; a different port or cleared site data means an empty history. This is by design (no database). |
| PDF opens with missing ₹ symbol | Should not happen (DejaVu fonts are bundled). If you replaced the fonts, keep one that contains U+20B9. |

---

## 8. Deployment notes (optional)

The executable jar can run on any machine or small server with a JDK 17+:

```bash
nohup java -jar electricity-bill-generator-1.0.0.jar --server.port=8080 &
```

For a demonstration on your local network, run with
`--server.address=0.0.0.0` and open `http://<machine-ip>:8080` from other
devices. The application is intended for local/academic use and has no
authentication — do not expose it publicly.
