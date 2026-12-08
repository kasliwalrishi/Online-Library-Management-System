# Hybrid upgrade checklist

Checked items below have been exercised against `proj2_lms_v2_dev`; unchecked items still require work or broader verification. The application remains on `feature/library-v2`.

## Foundation and interface

- [x] Add separate digital assets and per-user progress with idempotent additive setup.
- [x] Launch freshly compiled Java 17-compatible source with a development-only branch/database guard.
- [x] Build rounded dashboard cards, icon navigation, cover grids, reading progress, profile menu and separate physical/digital charts. Capture actual Admin and Member dashboard screenshots.
- [x] Inspect the login, physical and Gutenberg catalogs, Member ebook shelf, Continue Reading, history, recommendations, Admin member/content/reports/settings pages and profile.
- [ ] Finish visual and interaction checks for every page, resizing and both roles; refine remaining dark-theme contrast and long labels.

## Digital reading and discovery

- [x] Default to Project Gutenberg OPDS; test live search, pagination, real cover downloads, caching and direct ID text reading.
- [ ] Verify Gutendex end to end on a network where that endpoint responds.
- [x] Render PDF pages; load unencrypted EPUB, HTML and TXT with chapter/page navigation. Verify fixture documents and capture PDF, EPUB, HTML and Gutenberg reader screenshots.
- [x] Store independent reading progress, bookmarks, favourites and sessions; test per-user isolation and physical inventory independence. Inspect Continue Reading and history.
- [x] Exercise reader Night theme and fullscreen. Add Paper/Sepia themes, annual goal and completion statistics.
- [ ] Verify reader position restoration, theme switching, bookmarks and completion across all formats through the UI, including long documents and resize cases. EPUB/HTML currently reflow text and do not reproduce embedded images or publisher layout.
- [x] Test live Open Library metadata and cover retrieval, caching, authorized upload validation and administrator metadata import. Use Open Library fallback when Google Books is unavailable or lacks a key.
- [ ] Verify a live Google Books response with a user-provided API key and test its provider-authorized preview links. Verify upload and import screens end to end for every supported format.
- [ ] Expand and verify recommendation quality and complete digital analytics beyond basic session/history metrics.

## Physical circulation and administration

- [x] Test calendar past-date restriction, borrow limits, duplicate loans, concurrent last-copy allocation, first-come reservation queue, renewals, returns and overdue fee calculation.
- [x] Add configurable policy controls, in-app due/overdue and reservation alerts, administrator issue, physical metadata import, member activation, author/genre renaming and separate physical/digital activity reports.
- [x] Test role/password checks, inactive accounts, password changes, administrator-only member controls and a physical import/author rename.
- [x] Test CSV and PDF generation, JSON backup conflict rejection, missing-record restore and a portable ZIP backup/restore round trip with ebook data present.
- [ ] Verify policy editing, catalog editing/archive, member CRUD/reset, circulation actions, exports and backup/restore through their actual UI dialogs. Verify ZIP restoration to a separate clean database and storage location.
- [ ] Complete broader Admin analytics, reporting and audit coverage for every management operation.

## End-to-end verification

- [x] Launch the actual login through `run-dev.ps1` and capture it. Authenticate both roles using the same production authentication service in the visual test harness.
- [x] Run `test-dev.ps1` (30 core and 25 safety checks, password/date/member tests) and live Open Library/Gutenberg checks with `-Network`.
- [ ] Complete interactive sign-in and all Admin/Member workflows across every navigation page, and visually inspect all final screens. Screenshots captured so far are in the Git-ignored `screenshots-verification/v2` directory.
