# Library One — Library Management System

**A Java Swing desktop application for managing physical books and reading digital books in one place.**

Built with Java 17, Swing and FlatLaf, Library One provides a simple graphical interface for librarians and library members. It brings book management, borrowing and returning, digital reading, user accounts and reports together in a single application.

Unlike a website, Library One runs directly on your computer. You can try it without setting up a database server by choosing Standalone mode.

[**Windows downloads — GitHub Releases**](https://github.com/kasliwalrishi/Online-Library-Management-System/releases) · [Screenshots](#screenshots) · [Run from source](#run-from-source-for-developers)

> **Preview build:** Windows 11 (64-bit). The installer is unsigned. Standalone workflows have been tested on the developer's machine; a fresh Windows installation, live MySQL setup and upgrade/uninstall data preservation still require verification.

![Library One administrator dashboard](docs/images/admin-dashboard.png)

## Table of contents

- [Quick start — Windows](#quick-start--windows)
- [First-time setup](#first-time-setup)
- [Login details](#login-details)
- [What can you do with Library One?](#what-can-you-do-with-library-one)
- [Screenshots](#screenshots)
- [Technologies used](#technologies-used)
- [Run from source (for developers)](#run-from-source-for-developers)
- [Project structure](#project-structure)
- [Troubleshooting and important notes](#troubleshooting-and-important-notes)
- [Credits](#credits)

## Quick start — Windows

### Requirements

- Windows 11, 64-bit.
- Internet access is needed for online book discovery, but not for normal Standalone library operations.
- **No separate Java, MySQL, IDE or Maven installation is required.** The Windows installer already includes the Java runtime and application dependencies.

### Install in 3 steps

1. Open [GitHub Releases](https://github.com/kasliwalrishi/Online-Library-Management-System/releases). If a release is available, expand **Assets** and download `LibraryOne-Setup-2.0.exe`.
2. Download `SHA256SUMS.txt` from the same release, verify the installer checksum, then double-click the EXE and follow the installation prompts. The installer is unsigned; Windows may display a security warning. Only run it if you trust its source and its checksum matches.
3. Open **LibraryOne** from the desktop shortcut or the Windows Start menu.

> **Download availability:** If no EXE is listed under release assets, the installer is not yet available for download. Use the [source-code installation](#run-from-source-for-developers) below until an installer is published.

<details>
<summary>How do I verify the installer?</summary>

Open PowerShell in the folder containing the downloaded installer and run:

```powershell
Get-FileHash -Algorithm SHA256 .\LibraryOne-Setup-2.0.exe
```

Compare the displayed hash with `SHA256SUMS.txt` from the same release. The values must match. This verifies the file against the supplied copy; it does not replace publisher signing.

</details>

## First-time setup

When you open the application for the first time, it asks how you want to store library data.

| Mode | What it means | Who should use it? |
| --- | --- | --- |
| **Standalone (recommended)** | Uses a built-in H2 database stored on your computer. No MySQL installation is required. | Beginners, students and individual users |
| **MySQL server** | Connects to a MySQL 8 database that you have already set up. | Users who need an external database and know how to configure it |

### Option A: Standalone mode — easiest

1. Choose **Standalone mode** and click **Continue**.
2. Continue through the Configure step to create the local database.
3. Wait for the setup wizard to show **Ready**, then click **Finish**.
4. The sign-in screen will open. Use one of the initial accounts shown below.

The application automatically creates the database tables, sample book records and initial accounts. Your data is saved on your computer when you close the application.

![Choose Standalone mode](docs/images/first-run-setup.png)

### Option B: MySQL server mode — optional

1. Have MySQL 8 running and create an empty database. For example, an authorized MySQL administrator can run:

   ```sql
   CREATE DATABASE library_one CHARACTER SET utf8mb4;
   ```

2. Create or select a MySQL user with access to that database and permission to create/update its tables.
3. In Library One, select **MySQL server mode** and enter the host, port (normally 3306), database name, username and password.
4. Test the connection, then continue through the wizard to initialize the tables.

You can optionally save the password using Windows credential protection (DPAPI). Back up existing data before connecting to an existing database. The original `proj2_lms` database is protected and cannot be selected.

**Note:** A successful live MySQL connection has not yet been verified in the current build. Standalone is the recommended mode for a first demonstration.

## Login details

On a fresh database, Library One creates these accounts:

| Role | Username | Initial password |
| --- | --- | --- |
| Administrator | `admin` | `admin123` |
| Member | `user` | `user123` |

Select the appropriate role on the login screen. You can also use **Use first-run Admin** to fill the initial administrator details.

Both accounts must set a new password at first login. These initial passwords are for setup only, not for ongoing use. Existing account passwords are not reset. New users who register receive the Member role.

![Library One sign-in screen](docs/images/sign-in.png)

## What can you do with Library One?

### Administrator

- Add, edit, import and archive physical books.
- Manage book inventory, authors, genres and member accounts.
- Issue and return books on behalf of members.
- Configure loan periods, borrowing limits, late fees and renewal rules.
- Upload authorized digital books (PDF, EPUB, HTML and TXT).
- View separate physical and digital library statistics, activity logs and CSV/PDF reports.
- Back up and restore library records and uploaded ebooks using supported backup formats.

### Member

- Search books by title or author and filter the catalog.
- Borrow available books, return or renew loans, and reserve unavailable books.
- Choose a due date within the permitted loan period using the calendar.
- Check borrowing history, due dates, late fees and in-app notifications.
- Discover public-domain ebooks through Project Gutenberg and book information through Open Library.
- Read supported ebooks, save bookmarks, resume reading, and track reading history, favourites and goals.

### Digital library

Library One combines a catalog of physical books with an ebook reader. Supported formats include PDF, EPUB, HTML and TXT. PDF supports page rendering and zoom; EPUB and HTML are displayed as reflowed text rather than exact publisher layouts. Readers can use Paper, Sepia and Night themes.

Online discovery requires Internet access. Previously cached and authorized local ebooks can be read offline. Access to a book's metadata does not guarantee access to its full text. DRM-protected content is not supported.

## Screenshots

All screenshots use isolated demonstration data.

| Setup wizard | Dark theme |
| --- | --- |
| ![Standalone setup](docs/images/first-run-setup.png) | ![Standalone setup in dark mode](docs/images/first-run-setup-dark.png) |
| **MySQL configuration** | **Setup complete** |
| ![MySQL configuration form](docs/images/mysql-setup.png) | ![Setup ready](docs/images/setup-ready.png) |

### Member dashboard

![Library One member dashboard](docs/images/member-dashboard.png)

## Technologies used

| Technology | Purpose |
| --- | --- |
| Java 17 | Programming language and application runtime |
| Java Swing | Desktop windows, buttons, forms, menus and tables |
| FlatLaf | Modern light and dark themes for Swing |
| H2 | Built-in database for Standalone mode |
| MySQL 8 | Optional external database server |
| JDBC | Connects Java to the database |
| Maven | Builds the project and manages Java libraries |
| PDFBox, jsoup | PDF rendering and HTML/EPUB text processing |
| Project Gutenberg, Open Library | Online ebook discovery and book metadata |
| jpackage, WiX | Build the Windows installer |

### How the application works

```mermaid
flowchart TD
    A[Java Swing interface] --> B[Java services and application logic]
    B --> C[JDBC database access]
    C --> D[(Local H2 database)]
    C --> E[(MySQL database)]
    B --> F[Digital reader and local files]
    G[Project Gutenberg / Open Library] --> B
```

## Run from source (for developers)

Use this section if you want to study the Java code, modify the application or build it yourself. For simply using the application, the Windows installer is easier.

### 1. Install development tools

- JDK 17 (Java Development Kit)
- Apache Maven 3.9 or newer
- A Java editor, such as VS Code, IntelliJ IDEA or NetBeans (optional)

Check that Java and Maven are available in your terminal:

```powershell
java -version
mvn -version
```

JDK 17 must be available on PATH, and Maven should use it.

### 2. Get the source code

Download the repository ZIP from GitHub and extract it, or clone the repository. Open PowerShell in the extracted/cloned project folder, where `pom.xml` is located.

### 3. Build and run

```powershell
mvn -DskipTests package
java -cp "target/app/*" library.Library
```

Maven downloads the required libraries during the first build. When the app opens, follow the first-time setup wizard. If you have already configured Library One on this Windows account, it may open the saved database instead. Use a fresh test database or separate user-data directory for development, rather than your real library.

For development on the `feature/library-v2` branch, the `run-dev.ps1` launcher uses the protected `proj2_lms_v2_dev` MySQL database and expects database credentials in the terminal environment.

### 4. Build a Windows distribution (optional)

On the `feature/library-v2` Git branch, install JDK 17, Maven and WiX Toolset 3.14. Make sure the WiX executables are on PATH. From the repository folder run:

```powershell
powershell -ExecutionPolicy Bypass -File .\package.ps1
```

The script generates the installer, portable ZIP, SHA-256 manifest and release notes inside `dist/`.

**Publishing a Windows installer (maintainer):** Create a [GitHub release](https://github.com/kasliwalrishi/Online-Library-Management-System/releases/new), attach `LibraryOne-Setup-2.0.exe` and its matching `SHA256SUMS.txt` as release assets, and publish the release. The Windows downloads link above will then lead visitors to your installer without changing this README.

## Project structure

```text
Online-Library-Management-System/
├── docs/images/        # Application screenshots
├── src/library/        # Java Swing screens and application logic
├── src/main/resources/ # Icons and other application resources
├── sql/                # Database setup scripts
├── test/library/       # Integration and UI tests
├── packaging/          # Installer icon and licensing notices
├── .github/workflows/  # Automated Windows packaging workflow
├── pom.xml             # Maven dependencies and build configuration
├── run.ps1             # General launcher
├── run-dev.ps1         # Development (MySQL) launcher
├── package.ps1         # Windows packaging script
├── README.md           # Getting started guide
└── RELEASE_NOTES.md    # Release details and known limitations
```

## Troubleshooting and important notes

| Problem | What to do |
| --- | --- |
| I don't have Java or MySQL | Use the Windows installer once published and select Standalone mode. |
| Windows shows a security warning | The installer is unsigned. Verify the checksum and trust the source before running it. |
| I cannot log in | Check the selected role and username; if you changed the initial password, use the new one. |
| I cannot connect to MySQL | Check that MySQL is running and that the host, port, database and user permissions are correct. |
| The local database is locked | Close other Library One windows/processes before opening it again. |
| Online ebook search is unavailable | Check your Internet connection. Cached and local content can still be opened offline. |

### Where is my data saved?

- Application files: `%LOCALAPPDATA%\LibraryOne-App`
- Standalone database and user files: `%LOCALAPPDATA%\LibraryOne`
- Default backup folder: `%LOCALAPPDATA%\LibraryOne\backups`

The local database is not encrypted by the application. Keep your Windows account protected and store backups privately. Back up your library and uploads before upgrading or uninstalling. Older test installers may have used the shared `%LOCALAPPDATA%\Programs` folder; inspect that location before removing those installations.

### Current verification status

The original project records successful local Standalone database and Admin/Member UI tests. A separate clean Windows install, a successful live MySQL setup, and upgrade/uninstall data preservation remain unverified. This is a preview, not a verified production release.

See [Release notes](RELEASE_NOTES.md) for more technical details and known limitations.

## Credits

Based on the original [Online Library Management System by Rishi Kasliwal](https://github.com/kasliwalrishi/Online-Library-Management-System).

Library One uses open-source Java libraries and external catalog providers. Third-party ebooks and software retain their own licensing terms; only upload or share books you have permission to distribute. See [Third-party notices](packaging/THIRD-PARTY-NOTICES.txt).
