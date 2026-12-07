# Online-Library-Management-System
An in-progress Java Swing library application with MySQL, physical circulation and a text-based digital reader. See the checklist for remaining features.

## Running the project

Install JDK 17 and MySQL 8. Keep MySQL Connector/J 9.1.0 in `../../drivers/`. In a PowerShell terminal opened in this project folder:

```powershell
$env:PROJ2_DB_URL = 'jdbc:mysql://localhost:3306/proj2_lms_v2_dev'
$env:PROJ2_DB_USER = 'YOUR_MYSQL_USERNAME'
$env:PROJ2_DB_PASSWORD = 'YOUR_MYSQL_PASSWORD'
powershell -ExecutionPolicy Bypass -File .\run.ps1
```

The database must already exist. The application creates missing tables without deleting existing records. The launcher downloads and verifies FlatLaf, Gson and LGoodDatePicker if needed, then recompiles the source. The account requires MySQL privileges to create tables and read/write application data.

## Digital library

Select **Digital Library** and search by title or author. The catalog tries [Gutendex](https://gutendex.com/) with a US-public-domain filter, then falls back to Project Gutenberg OPDS when it is unavailable. Gutenberg catalog entries can have different rights; check the work and the law in your location. Only UTF-8 plain-text editions are currently supported. The reader has text search, font sizing, per-user bookmarks, and automatic scroll-position saving. Closing the reader or selecting **Save position** stores your place separately from physical loans. Previously downloaded text and previously searched result pages are cached in `.library-one/cache` under your Windows user folder.

If Gutendex is unavailable, **Open Gutenberg ID** can open a text edition directly by its Project Gutenberg number. For example, `1342` opens Pride and Prejudice if its text edition is available. Check the work's rights and Project Gutenberg terms for your location before use. Gutendex remained unreachable to the Java client during verification; the Gutenberg OPDS fallback and text download were verified.

## Current scope

This is an in-progress upgrade, not the complete hybrid platform. See `CHECKLIST.md` for implemented features and outstanding work. Existing physical-library records and functionality are retained, including the classic admin tools.
