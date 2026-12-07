# Hybrid upgrade checklist

- [x] Add separate digital asset and per-user reading-position tables with idempotent startup setup.
- [x] Add a digital catalog screen with asynchronous Gutendex search and pagination; cached search pages are available offline after a successful request.
- [x] Add direct Project Gutenberg ID opening and UTF-8 text reader with search, font size and position save/resume.
- [x] Verify digital progress and physical-inventory isolation in an isolated MySQL test database.
- [ ] Verify Gutendex search end to end on a network where the endpoint is reachable.
- [x] Add bounded retries, cached pages and official Gutenberg OPDS fallback; verify live fallback search and pagination.
- [x] Download and cache Gutenberg covers asynchronously; verify a real cover.
- [ ] Full redesign and visual verification against the supplied examples for every role and screen.
- [ ] PDF, EPUB and HTML reader support; chapter navigation, reading sessions, goals, themes and completion statistics.
- [x] Add per-user text-reader bookmarks and ordered automatic position saving; verify database isolation.
- [ ] Open Library and Google Books integration, metadata import, covers, licensing controls and uploads.
- [ ] Digital favourites, history dashboard, reading analytics and recommendations.
- [ ] Physical renewals, reservations, fines and configurable calendar policies.
- [x] Add a calendar date picker for physical borrowing with a past-date restriction.
- [ ] Complete admin analytics, audit logging, reports, backup and restore.
- [x] Add database-backed physical and digital activity charts and administrator-only member activation controls; verify on the development database.
- [ ] Full end-to-end Admin and Member workflow testing and requested screenshots.
