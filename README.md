# SecuAttendance 

A secure, local biometric attendance tracking system designed for campus networks. The system prevents attendance fraud (buddy checking) through biometric face verification and network validation (IP subnet checks and latency measurements).

It consists of two main components:
1. **Admin Host Application** (`SecureLocalAttendance_Admin`): Runs on the instructor's device, hosts a local API server, manages student records, performs enrollment, and generates reports.
2. **Student Client Application** (`SecureLocalAttendance_Student`): Runs on kiosk/student devices, connects to the Admin server, and handles attendance check-in.

---

## Features 

* **Biometric Face Verification**: Uses OpenCV face detection and facial feature vector comparison (cosine similarity) to check in students.
* **Anti-Spoofing Network Validation**: Matches student IP addresses against allowed subnets and checks network latency to prevent remote proxy check-ins (e.g., via VPN or SSH tunnels).
* **Local Database Storage**: Stores courses, schedules, student information, and attendance logs in structured, human-readable local CSV files.
* **Offline First**: Works entirely on the local network (LAN) without requiring external internet access.
* **Interactive JavaFX UI**: Premium, modern interface for both administrators and students.

---

## Directory Structure 

```
SecuAttendance/
├── SecureLocalAttendance_Admin/         # Admin Host application
│   ├── src/
│   │   ├── java/                        # Source files (JavaFX & Logic)
│   │   └── resources/                   # UI views, styles, and XML models
│   ├── data/                            # Local CSV database tables
│   ├── config.properties.example        # Configuration template
│   └── pom.xml                          # Maven configuration
│
├── SecureLocalAttendance_Student/       # Student Client application
│   ├── src/
│   │   ├── java/                        # Source files
│   │   └── resources/                   # UI resources
│   ├── config.properties.example        # Configuration template
│   └── pom.xml                          # Maven configuration
│
└── .gitignore                           # Excludes sensitive data & build files
```

---

## Prerequisites 

* **Java JDK 17** or higher
* **Apache Maven** (configured in your PATH)
* **Webcam** (on both Admin and Student devices for face recognition)

---

## Configuration & Setup 

Both projects require a `config.properties` file in their respective root directories to run.

### 1. Admin Host Setup
Copy the configuration template:
```bash
cd SecureLocalAttendance_Admin
cp config.properties.example config.properties
```
Edit `config.properties`:
* `server.port`: The port on which the Admin host API server will listen (default: `7777`).
* `network.allowed_subnets`: List of campus IP subnets allowed to check in (comma-separated, e.g., `192.168.1.,10.0.0.`).
* `network.allowed_mac_ouis`: Authorized hardware manufacturers (comma-separated, e.g., `00:1A:2B`).
* `network.max_latency_ms`: Maximum allowed ping latency to detect network tunnel bypasses.

### 2. Student Client Setup
Copy the configuration template:
```bash
cd SecureLocalAttendance_Student
cp config.properties.example config.properties
```
Edit `config.properties`:
* `server.url`: Set this to the Admin host's LAN IP address (e.g., `http://192.168.1.100:7777`).

---

# How to Run 
Compile and launch either application using Maven:

### Running the Admin Host
```bash
cd SecureLocalAttendance_Admin
mvn clean javafx:run
```

### Running the Student Client
```bash
cd SecureLocalAttendance_Student
mvn clean javafx:run
```

---

## Security Best Practices 

* **Keep `config.properties` Local**: Never commit `config.properties` to GitHub as it contains deployment-specific network subnets and local configuration details. (It is excluded by `.gitignore`).
* **Secure Database**: The CSV files in `SecureLocalAttendance_Admin/data/` contain default password hashes. Upon first boot, ensure you change the default credentials in the settings.
