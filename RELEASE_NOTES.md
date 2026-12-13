# Library One 2.0.1

Library One combines physical circulation and a digital reading catalog in a Java desktop application.

## Included

- Per-user Windows installer and portable ZIP, each bundling a Java runtime.
- First-launch setup for a persistent local H2 library or an existing MySQL 8 database.
- Three-step onboarding with recommended Standalone selection, asynchronous H2 initialization, light/dark themes, MySQL status feedback and optional Windows DPAPI credential storage.
- Sign-in shortcut for the first-run Admin account and a themed required password-change prompt.
- Borrow-date picker supports all dates through the policy limit and defaults to day seven.
- Admin and Member dashboards, physical circulation, digital reading progress, reports, and portable backups.
- Separate application and user-data paths in package configuration; upgrade and removal behavior remains pending verification.

## Verification and limits

- The isolated H2 workflow, offline/cache path, database restart persistence, concurrency checks, and Admin/Member UI workflows passed on the developer Windows machine. The UI workflow created a physical book and Member, completed first-login password setup, borrowed the title, and returned it.
- MySQL end-to-end UI verification and installation on a separate clean Windows machine remain pending; see `CHECKLIST.md`.
- The MySQL onboarding form and simulated connection failure were exercised in light and dark themes. A successful live MySQL connection was not verified because connection credentials were unavailable.
- The onboarding flow passed at default scale, a 700×580 window, and simulated 150% Java UI scaling. Separate-device high-DPI behavior remains unverified.
- The application seeds the public bootstrap accounts `admin/admin123` and `user/user123`; both must change password at first login. Replacing these public passwords before a public production release remains pending.
- Install, upgrade and uninstall data preservation remain pending because an earlier LibraryOne entry is registered at the shared `%LOCALAPPDATA%\Programs` location. That legacy entry is being preserved until its directory contents are checked.
- Installers are unsigned. EPUB and HTML reading uses text reflow, without publisher page layout or embedded images.
- Remote discovery requires Internet access; Google Books requires an API key. See `README.md` for the supported providers and other limits.

## Attribution

This release is based on the original Online Library Management System by Rishi Kasliwal: <https://github.com/kasliwalrishi/Online-Library-Management-System>.
