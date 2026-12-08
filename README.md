# Library One

Java 17 desktop library management with Swing, FlatLaf and MySQL 8. Development is on `feature/library-v2`. See [CHECKLIST.md](CHECKLIST.md) for verification status.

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

JDK 17 must provide `java` and `javac` on PATH. Keep MySQL Connector/J 9.1.0 at `../../drivers/mysql-connector-j-9.1.0.jar`. The launcher downloads and verifies pinned FlatLaf, Gson, LGoodDatePicker, PDFBox and jsoup dependencies from Maven Central, cleans only `build/classes`, and compiles current source. It never runs an old distribution JAR. VS Code loads `src` and `lib/*.jar`.

The development database already exists on this workstation. On a new machine, an authorized MySQL administrator can run `sql/development.sql`. Startup creates missing tables and columns additively. It does not drop databases, clear tables or overwrite existing accounts. MySQL permissions must allow these schema migrations and application reads/writes. Credentials stay in terminal environment variables.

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

Members borrow, return, renew and reserve unavailable titles. Defaults are three active loans, a fourteen-day initial loan, two seven-day renewals and a daily late fee of 1.00. Settings change these policies. Date pickers restrict initial due dates; the service validates dates independently. Returns store the actual date, and each loan retains its fee rate. Existing historic returned rows without an actual return date are not assigned invented fees.

Borrowing uses row locks and transactions. Duplicate active loans, over-limit borrowing, overdue/over-limit renewals, and renewals with waiting reservations are rejected. The earliest waiting reservation gets priority when a copy returns. Notifications show due/overdue loans and reservation availability; clearing dismisses displayed alerts for that account. A new overdue state creates a new alert. These are in-app alerts, not email delivery.

## Digital library and reading

- **Digital Library:** live Project Gutenberg OPDS search, pagination and covers. Gutendex remains an optional integration; its timeout does not block the default catalog. Downloads use bounded retries, timeouts and cached pages/text/covers.
- **Book Discovery:** Open Library metadata, covers and source links. Google Books metadata and provider-authorized previews use `GOOGLE_BOOKS_API_KEY` from the environment. Missing keys or provider failures fall back to Open Library. Open Library source links are not promises of ebook availability. Metadata is cached for 24 hours and reused after network failures.
- **Library Ebooks:** active Gutenberg titles already opened and authorized files uploaded by an administrator. Uploaded files remain separate from physical inventory.
- **Reader:** rendered PDF pages with zoom/search; reflowed EPUB, HTML and UTF-8 text; chapter/page navigation; Paper/Sepia/Night themes; fullscreen; bookmarks; autosave and resume. EPUB/HTML currently use text reflow, so publisher layouts, embedded images and interactive content are not reproduced. Encrypted/DRM content is rejected.
- **Continue Reading**, **Favourites**, **Reading History** and author/popularity-based **Recommendations** use per-account records. Reading sessions count time while the reader is focused. Profile shows annual completion count, a configurable goal and reading minutes. Reaching the final page/end marks completion.

Admin uploads accept PDF, EPUB, HTML and TXT up to 30 MB and require an explicit permission/license statement. Uploads are validated and stored in `%USERPROFILE%\.library-one\uploads\proj2_lms_v2_dev`. Network images and documents have size limits and allowed hosts. EPUB parsing limits expanded size and disables external XML entities. Gutenberg texts retain their included notices. Check the work's rights in your location; the application does not bypass DRM, paywalls or provider access controls.

## Administration, reports and backups

Physical borrowing and digital reading sessions have separate charts and data. Reports & Audit displays activity and exports CSV or PDF. CSV values are escaped against spreadsheet formula interpretation. Circulation receipts can be saved locally. Tables provide sorting, paging and full-value tooltips.

Portable ZIP backups contain database rows and uploaded ebook bytes (120 MB expanded limit). Legacy JSON backups contain database rows only. Both include account password hashes; store them privately. Restore inserts missing records in a transaction, preserves existing records, and rejects conflicting account/book identities, file contents or relational constraints. It is not a destructive rollback. ZIP restore checks archive paths and sizes, validates ebooks, and rolls back newly copied files if database restore fails. JSON restore needs its original upload files. Existing database rows are never overwritten during either restore mode.

## Verification

```powershell
powershell -ExecutionPolicy Bypass -File .\test-dev.ps1
powershell -ExecutionPolicy Bypass -File .\test-dev.ps1 -Network
powershell -ExecutionPolicy Bypass -File .\test-dev.ps1 -Ui
```

Tests are restricted to the development database. They create uniquely named QA records; completed test books are archived and test members disabled, preserving audit history. The network option checks live Open Library metadata/covers/cache and Gutenberg OPDS. The UI option opens test windows and checks theme switching, Admin/Member login and logout, and component contrast on the development database. A live keyed Google Books response is not yet verified.

`test/library/VisualSmoke.java` verifies passwords and selected roles before launching actual dashboards with clearly named QA accounts. It is test code and is not compiled by the normal launcher. Actual application screenshots are saved locally in `screenshots-verification/v2/` (Git-ignored). See CHECKLIST for tested screens and remaining visual checks.

## Structure

- `src/library/`: Swing screens, authentication, circulation/reading services, database helpers and additive migrations.
- `sql/`: database bootstrap and legacy setup scripts; current migrations are in `Setup` and `V2Schema`.
- `test/library/`: executable integration and UI verification harnesses.
- `lib/`, `build/`, screenshots and generated reports: local generated artifacts, excluded from Git.

Third-party JARs retain their bundled license notices. Original notices required by the source license must be preserved. This development branch has not reset or merged `main`.
