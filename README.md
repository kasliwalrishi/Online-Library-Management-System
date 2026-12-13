# Library One

Java 17 desktop library management with Swing, FlatLaf, a local H2 database or MySQL 8. Development is on `feature/library-v2`. See [CHECKLIST.md](CHECKLIST.md) for verification status.

## Screenshots

The onboarding, sign-in and dashboard screenshots use isolated demo data. The MySQL image shows the connection form only; it does not contain saved credentials or a live server connection.

![First-launch database setup](docs/images/first-run-setup.png)

![First-launch setup in dark theme](docs/images/first-run-setup-dark.png)

![MySQL connection setup](docs/images/mysql-setup.png)

![Standalone setup complete](docs/images/setup-ready.png)

![Sign-in screen](docs/images/sign-in.png)

![Administrator dashboard](docs/images/admin-dashboard.png)

![Member dashboard](docs/images/member-dashboard.png)

## Windows installation

Download `LibraryOne-Setup-2.0.exe` and `SHA256SUMS.txt` from the same release, verify the installer hash, and run it. The per-user installer places application files under `%LOCALAPPDATA%\LibraryOne-App` and adds a Start Menu entry, desktop shortcut and standard Windows uninstall entry. Alternatively, extract `LibraryOne-Portable-2.0.zip` and run `LibraryOne/LibraryOne.exe`. Both include a Java runtime; VS Code and a separate JDK are not required. Windows 11 x64 is required. The installer is unsigned.

First launch opens a three-step **Choose Mode → Configure → Ready** wizard. Standalone is selected and marked Recommended. Database initialization runs asynchronously with progress, so the window remains responsive. The same wizard supports light and dark FlatLaf themes, shows startup and connection status, and keeps its actions in a fixed footer when the form needs scrolling. The MySQL form includes password reveal, a connection test and optional Windows DPAPI credential storage. The screenshot shows the form without a live MySQL connection; successful MySQL initialization is not verified on this machine.

First launch presents two choices:

- **Standalone mode** uses an embedded, persistent H2 database. It creates its schema, sample titles and initial accounts automatically; MySQL is not required. The local database and new standalone ebook/cache files are under `%LOCALAPPDATA%\LibraryOne`. This mode has passed local tests but **has not been verified on a clean Windows installation**; treat this build as a preview until that verification is completed. Only one application process can open the standalone database at a time. The database file is not encrypted by the application; protect the Windows account and any backups.
- **MySQL server mode** connects to an existing MySQL 8 database. An administrator may create an empty database in Workbench, for example `CREATE DATABASE library_one CHARACTER SET utf8mb4;`, and grant the application account table and migration permissions. The wizard tests the connection and initializes tables. Existing records are preserved; back up a database before migration. The original `proj2_lms` database is blocked by the wizard. Host, database and username are saved in `%LOCALAPPDATA%\LibraryOne\connection.properties`; an optional checkbox stores the password encrypted with Windows DPAPI for the current Windows account. Leave it unchecked to enter the password each launch. Existing settings and uploaded files in `%USERPROFILE%\.library-one` remain readable. Environment variables `PROJ2_DB_URL`, `PROJ2_DB_USER` and `PROJ2_DB_PASSWORD` override the first-launch flow for development.


On first initialization, `admin/admin123` and `user/user123` are created if those names do not already exist, and both must change password at first login. The sign-in screen includes a **Use first-run Admin** button to fill the initial Admin details; the first sign-in then prompts for a new password. Existing accounts are never reset. Back up the database and ebook files before uninstalling or upgrading. The default backup location is `%LOCALAPPDATA%\LibraryOne\backups`; choose a separate drive for disaster recovery. The current installer targets `%LOCALAPPDATA%\LibraryOne-App`, separate from `%LOCALAPPDATA%\LibraryOne`; upgrade and uninstall data preservation have not yet been verified. Back up data before updating any older preview installer. Earlier previews used unsafe installation locations and are not automatically removed by this installer. Do not uninstall an earlier test installation that reports `%LOCALAPPDATA%\Programs` as its installation location until you have checked what else is stored there; that location is shared. Installer artifacts are currently unsigned.

## Build and package a release

Install JDK 17, Maven 3.9+ and WiX Toolset 3.14 (its `candle.exe` and `light.exe` must be on PATH). From `feature/library-v2`, run `powershell -ExecutionPolicy Bypass -File .\package.ps1`. The script builds Maven dependencies, generates a runtime image, then writes the installer, portable ZIP, SHA-256 manifest and release notes to `dist/`. `package.ps1 -SkipInstaller` builds only the portable ZIP and hashes it. The GitHub Actions Windows workflow tests the H2 UI, packages all four release files and uploads them. A manual workflow run can optionally create a GitHub Release with the same files and generated GitHub notes. The project uses Maven Central dependencies; no parent-folder JDBC JAR is required.

Physical operations need no Internet connection; MySQL mode requires a connection to its configured MySQL server. Previously cached Gutenberg books and authorized uploaded files can be read offline; remote discovery needs a connection or a previously cached search. Third-party works retain their original notices and licensing terms.

## Run the development application

Open PowerShell **inside `proj2\Online-Library-Management-System`**:

```powershell
$env:PROJ2_DB_USER = 'YOUR_MYSQL_USERNAME'
$env:PROJ2_DB_PASSWORD = 'YOUR_MYSQL_PASSWORD'
powershell -ExecutionPolicy Bypass -File .\run-dev.ps1
```

`run-dev.ps1` requires `feature/library-v2` and selects the existing `proj2_lms_v2_dev` database on localhost:3306. It rejects an environment URL pointing at another database. If an older terminal still has `PROJ2_DB_URL=.../proj2_lms`, clear that variable first:

```powershell
Remove-Item Env:PROJ2_DB_URL -ErrorAction SilentlyContinue
```

JDK 17 and Maven 3.9+ must be on PATH. Maven resolves MySQL Connector/J, FlatLaf, Gson, LGoodDatePicker, PDFBox, jsoup, H2 and JNA into the project build output. The source launcher recompiles current sources and does not require a driver in a parent folder.

The development database already exists on this workstation. On a new machine, an authorized MySQL administrator can run `sql/development.sql`. Startup creates missing tables and columns additively. It does not drop databases, clear tables or overwrite existing accounts. MySQL permissions must allow these schema migrations and application reads/writes. Development credentials can be provided through terminal environment variables.

`run.ps1` remains the general launcher and uses the configured database URL. Use `run-dev.ps1` during this branch's development.

## Accounts

On the first initialization only, missing demonstration accounts are inserted with salted PBKDF2 hashes:

| Role | Username | Initial password |
| --- | --- | --- |
| Admin | `admin` | `admin123` |
| Member | `user` | `user123` |

Select the matching role on the login screen. Both accounts must choose a different password before entering the dashboard. Existing passwords and accounts are preserved; these defaults do not reset an existing account. Public registration creates Members only. Administrators can deactivate members and issue temporary passwords requiring a change on next login. Profile password changes verify the current password.

## Physical library

Search by title/author and filter by genre or availability. Administrators add/edit/archive books, validate ISBNs, import metadata, rename authors/genres, manage members and issue books on their behalf. Archiving preserves loan history. A stale inventory edit is rejected if circulation changed available copies meanwhile.

Members borrow, return, renew and reserve unavailable titles. Defaults are three active loans, a fourteen-day initial loan, two seven-day renewals and a daily late fee of 1.00. Settings change these policies. The due-date picker allows any date in the current loan window and starts at day seven; the service validates dates independently. Returns store the actual date, and each loan retains its fee rate. Existing historic returned rows without an actual return date are not assigned invented fees.

Borrowing uses row locks and transactions. Duplicate active loans, over-limit borrowing, overdue/over-limit renewals, and renewals with waiting reservations are rejected. The earliest waiting reservation gets priority when a copy returns. Notifications show due/overdue loans and reservation availability; clearing dismisses displayed alerts for that account. A new overdue state creates a new alert. These are in-app alerts, not email delivery.

## Digital library and reading

- **Digital Library:** live Project Gutenberg OPDS search, pagination and covers. Gutendex remains an optional integration; its timeout does not block the default catalog. Downloads use bounded retries, timeouts and cached pages/text/covers.
- **Book Discovery:** Open Library metadata, covers and source links. Google Books metadata and provider-authorized previews use `GOOGLE_BOOKS_API_KEY` from the environment. Missing keys or provider failures fall back to Open Library. Open Library source links are not promises of ebook availability. Metadata is cached for 24 hours and reused after network failures.
- **Library Ebooks:** active Gutenberg titles already opened and authorized files uploaded by an administrator. Uploaded files remain separate from physical inventory.
- **Reader:** rendered PDF pages with zoom/search; reflowed EPUB, HTML and UTF-8 text; chapter/page navigation; Paper/Sepia/Night themes; fullscreen; bookmarks; autosave and resume. EPUB/HTML currently use text reflow, so publisher layouts, embedded images and interactive content are not reproduced. Encrypted/DRM content is rejected.
- **Continue Reading**, **Favourites**, **Reading History** and author/popularity-based **Recommendations** use per-account records. Reading sessions count time while the reader is focused. Profile shows annual completion count, a configurable goal and reading minutes. Reaching the final page/end marks completion.

Admin uploads accept PDF, EPUB, HTML and TXT up to 30 MB and require an explicit permission/license statement. Standalone uploads are stored in `%LOCALAPPDATA%\LibraryOne\uploads`; existing MySQL-mode uploads remain under `%USERPROFILE%\.library-one\uploads`. Network images and documents have size limits and allowed hosts. EPUB parsing limits expanded size and disables external XML entities. Gutenberg texts retain their included notices. Check the work's rights in your location; the application does not bypass DRM, paywalls or provider access controls.

## Administration, reports and backups

Physical borrowing and digital reading sessions have separate charts and data. Reports & Audit displays activity and exports CSV or PDF. CSV values are escaped against spreadsheet formula interpretation. Circulation receipts can be saved locally. Tables provide sorting, paging and full-value tooltips.

Portable ZIP backups contain database rows and uploaded ebook bytes (120 MB expanded limit). Legacy JSON backups contain database rows only. Both include account password hashes; store them privately. Restore inserts missing records in a transaction, preserves existing records, and rejects conflicting account/book identities, file contents or relational constraints. It is not a destructive rollback. ZIP restore checks archive paths and sizes, validates ebooks, and rolls back newly copied files if database restore fails. JSON restore needs its original upload files. Existing database rows are never overwritten during either restore mode.

## Verification

```powershell
powershell -ExecutionPolicy Bypass -File .\test-dev.ps1
powershell -ExecutionPolicy Bypass -File .\test-dev.ps1 -Network
powershell -ExecutionPolicy Bypass -File .\test-dev.ps1 -Ui
powershell -ExecutionPolicy Bypass -File .\test-standalone.ps1 -Ui
```

`test-dev.ps1` restricts MySQL tests to the development database. Tests create uniquely named QA records; completed test books are archived and test members disabled, preserving audit history. The network option checks live Open Library metadata/covers/cache and Gutenberg OPDS. The standalone script uses isolated temporary databases; add `-Ui` to test the first-launch flow in light/dark themes, responsive 700×580 layout and simulated 150% Java UI scale, the MySQL form and its failure state, all Admin/Member navigation pages, first-login password setup, borrow/return, login/logout theme changes, and reader restoration, resizing and theme contrast for PDF, EPUB, HTML and TXT. MySQL UI tests need `PROJ2_DB_USER` and `PROJ2_DB_PASSWORD` set locally in the test shell; successful live MySQL initialization was unavailable for this run. A live keyed Google Books response is not yet verified.

The final verification matrix is in [CHECKLIST.md](CHECKLIST.md). This run verified H2 standalone workflows and Admin/Member UI workflows. MySQL credentials were unavailable, and installation on a separate clean Windows machine remains pending; H2 results do not establish either. Install, upgrade and uninstall preservation also remain pending because this workstation has an earlier LibraryOne uninstall entry at the shared `%LOCALAPPDATA%\Programs` location, which is being preserved until its contents are checked.

`capture-screenshots.ps1` regenerates the onboarding, sign-in and dashboard README images from an isolated H2 demo database. `test/library/VisualSmoke.java` verifies passwords and selected roles before launching actual dashboards with clearly named QA accounts. These test utilities are not compiled into the packaged app. Additional inspection captures are stored in the Git-ignored `screenshots-verification/v2/` folder. See CHECKLIST for tested screens and remaining visual checks.

## Structure

- `src/library/`: Swing screens, authentication, circulation/reading services, database helpers and additive migrations.
- `sql/`: database bootstrap and legacy setup scripts; current migrations are in `Setup` and `V2Schema`.
- `test/library/`: executable integration and UI verification harnesses.
- `docs/images/`: sanitized README screenshots from the isolated demo database.
- `build/`, `target/` and verification databases: generated local artifacts, excluded from Git.

## Architecture

```mermaid
flowchart LR
  A[Admin and Member Swing screens] --> B[Authentication, circulation, reading and report services]
  B --> C[Store and JDBC]
  C --> D[(Embedded H2 database)]
  C --> E[(MySQL 8 database)]
  B --> F[Per-user files: uploads, backups and cache]
  G[Open Library and Gutenberg] --> H[Bounded HTTP requests and cache]
  H --> B
  I[Additive Setup and V2Schema migrations] --> C
```

The installer and portable ZIP bundle a Java 17 runtime and the application dependencies. Standalone mode writes its H2 database and files under `%LOCALAPPDATA%\LibraryOne`; MySQL mode keeps its server database external and preserves existing uploads under `%USERPROFILE%\.library-one`. Application files install separately under `%LOCALAPPDATA%\LibraryOne-App`. Schema changes are additive; upgrades do not drop existing tables or reset accounts.

## Original attribution

Library One 2.0 is based on the original [Online Library Management System by Rishi Kasliwal](https://github.com/kasliwalrishi/Online-Library-Management-System). The original project uses Java Swing, FlatLaf and MySQL. This branch retains the existing project lineage and preserves the original and third-party notices included with the source or distribution.

This development branch has not reset or merged `main`.
