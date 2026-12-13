# Hybrid upgrade checklist

Checked items have prior or current test evidence; unchecked items still require work or broader verification. The application remains on `feature/library-v2`.

## Foundation and interface

- [x] Add separate digital assets and per-user progress with idempotent additive setup.
- [x] Launch freshly compiled Java 17-compatible source with a development-only branch/database guard.
- [x] Build rounded dashboard cards, icon navigation, cover grids, reading progress, profile menu and separate physical/digital charts. Capture actual Admin and Member dashboard screenshots.
- [x] Inspect the login, physical and Gutenberg catalogs, Member ebook shelf, Continue Reading, history, recommendations, Admin member/content/reports/settings pages and profile.
- [x] Verify the onboarding wizard at 700×580 and 150% Java UI scale; check light/dark contrast plus splash, startup error, password prompt, confirmation and About windows in both themes.
- [ ] Finish narrow-screen/high-DPI clipping checks across all Admin/Member management dialogs and tables. The setup wizard and reader resizing are covered; every management dialog is not.

## Digital reading and discovery

- [x] Default to Project Gutenberg OPDS; test live search, pagination, real cover downloads, caching and direct ID text reading.
- [ ] Verify Gutendex end to end on a network where that endpoint responds.
- [x] Render PDF pages; load unencrypted EPUB, HTML and TXT with chapter/page navigation. Verify fixture documents and capture PDF, EPUB, HTML and Gutenberg reader screenshots.
- [x] Store independent reading progress, bookmarks, favourites and sessions; test per-user isolation and physical inventory independence. Inspect Continue Reading and history.
- [x] Exercise reader Night theme and fullscreen. Add Paper/Sepia themes, annual goal and completion statistics.
- [x] Verify saved-position restoration after close/reopen, font/window resizing and Paper/Sepia/Night contrast in TXT, HTML, EPUB and PDF reader windows using isolated H2 fixtures.
- [ ] Verify bookmarks and completion through the reader UI for all formats and inspect long-document behavior. EPUB/HTML currently reflow text and do not reproduce embedded images or publisher layout.
- [x] Test live Open Library metadata and cover retrieval, caching, authorized upload validation and administrator metadata import. Use Open Library fallback when Google Books is unavailable or lacks a key.
- [ ] Verify a live Google Books response with a user-provided API key and test its provider-authorized preview links. Verify upload and import screens end to end for every supported format.
- [ ] Expand and verify recommendation quality and complete digital analytics beyond basic session/history metrics.

## Physical circulation and administration

- [x] Test calendar past-date restriction, borrow limits, duplicate loans, concurrent last-copy allocation, first-come reservation queue, renewals, returns and overdue fee calculation.
- [x] Verify every date from today through the 14-day loan limit remains selectable; the picker defaults to day seven and displays the allowed window.
- [x] Add configurable policy controls, in-app due/overdue and reservation alerts, administrator issue, physical metadata import, member activation, author/genre renaming and separate physical/digital activity reports.
- [x] Test role/password checks, inactive accounts, password changes, administrator-only member controls and a physical import/author rename.
- [x] Test CSV and PDF generation, JSON backup conflict rejection, missing-record restore and a portable ZIP backup/restore round trip with ebook data present.
- [ ] Verify policy editing, catalog editing/archive, member CRUD/reset, circulation actions, exports and backup/restore through their actual UI dialogs. Verify ZIP restoration to a separate clean database and storage location.
- [ ] Complete broader Admin analytics, reporting and audit coverage for every management operation.

## End-to-end verification

- [x] Launch the actual login through `run-dev.ps1` and capture it. Authenticate both roles using the same production authentication service in the visual test harness.
- [x] Run the isolated H2 core and safety suites (30 core and 25 safety checks, including password/date/member and concurrency cases) and live Open Library/Gutenberg OPDS checks with `test-standalone.ps1 -Network`.
- [x] Exercise the new first-launch wizard in light and dark themes: selectable mode cards, Standalone default, asynchronous H2 setup and Ready state; MySQL form, password reveal, safe original-database rejection and simulated connection failure. Successful MySQL initialization is not verified.
- [ ] Complete interactive sign-in and all Admin/Member workflows across every navigation page in both modes, including management dialogs, and inspect all final screens. H2 UI tests pass; MySQL UI verification was unavailable in this run because local database credentials were not set. Inspection captures are in the Git-ignored `screenshots-verification/v2` directory.

## Database deployment preview

- [ ] Remove or replace public bootstrap password values before a public production release. `Setup` seeds `admin/admin123` and `user/user123`; both require a password change at first login, but these values are still credentials committed in source and documentation.
- [x] Add first-launch standalone / MySQL choice, persistent local H2 storage and optional Windows DPAPI protection for saved MySQL credentials.
- [x] Review installer/source path configuration: the current per-user package targets `%LOCALAPPDATA%\LibraryOne-App`, while standalone database and files use `%LOCALAPPDATA%\LibraryOne`.
- [x] Test H2 schema initialization, authentication, circulation and reading state across JVM restart; run core and concurrency suites in an isolated H2 database, plus Admin and Member database-page navigation.
- [ ] Run core, concurrency, theme and full Admin/Member workflow suites against a configured MySQL development database. Not run because MySQL credentials were unavailable.
- [ ] Install and launch the EXE and portable ZIP from a clean profile with Java, MySQL and Maven unavailable; verify install, upgrade and uninstall data preservation using a disposable marker. The package-image launcher loaded its bundled Java 17 runtime under a system-only `PATH` and entered startup, but the UI inspector did not expose its dialog. Installation lifecycle remains unverified.
- [x] Rebuild the JDK 17 Windows EXE installer and portable ZIP after the onboarding changes, then independently verify their SHA-256 checksums and bundled runtime.
- [ ] Verify the rebuilt installer and portable standalone application on a clean Windows system without Java, MySQL, Maven or VS Code.
- [ ] Run GitHub Actions packaging and automated Release creation; then verify every user workflow in both modes on clean installations before declaring standalone deployment complete.

## Current-run evidence (2026-12-08)

- `test-standalone.ps1` passed the isolated H2 schema, auth, circulation, concurrency, backup/restore, offline-cache and restart-persistence checks.
- `test-standalone.ps1 -Ui` passed first-run mode selection, Admin/Member page navigation, 23 Admin/Member workflow checks (physical book/member creation, first-login password change, borrow and return), and 269 login/theme checks. `ReaderProgressUiTest` passed 16 checks for reader position restore, close/save, resize and theme contrast in four formats.
- The latest `test-standalone.ps1 -Ui` run passed the isolated H2 core and safety suites, offline persistence/restart checks, Admin/Member UI workflow (including first-login password setup and borrow/return), 269 theme checks and 16 reader restore/resize checks across TXT, HTML, EPUB and PDF. The updated onboarding test then passed 54 checks at default scale and at simulated 150% Java UI scale.
- The wizard and login screenshots were regenerated from isolated H2 data in `docs/images/`; the MySQL screenshot shows the form only and is not evidence of a live MySQL connection.
- `package.ps1` rebuilt the final EXE and portable ZIP with Temurin JDK 17 and WiX 3.14.1. Independent SHA-256 checks passed; the portable archive contains Java 17 and no user database, connection settings or test records. Artifacts and hashes are in ignored `dist/`.
- The installer is unsigned. Registry inspection found an earlier LibraryOne entry pointing at the shared `%LOCALAPPDATA%\Programs` directory. It has not been removed or upgraded; verify its contents before any uninstall or upgrade test.
- Repository audit found no private database password, API key, database file or generated test records; public bootstrap passwords remain in source and README and are tracked as pending above.
- MySQL connection credentials were not available in this run. Installer install/upgrade/uninstall preservation, the remote GitHub Actions workflow and a separate clean-machine install have not been run. The Gutendex endpoint and keyed Google Books provider remain unverified.
