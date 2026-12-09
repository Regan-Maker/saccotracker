# SACCO Member & Loan Tracker (Web App)

Bishop Stuart University – Object Oriented Programming.
Web version of the Java Swing SACCO tracker: same features, now in the browser and
**responsive** (phone, tablet, laptop) using Bootstrap 5.

## Features
- **Members:** see own savings balance, contributions and loans; apply for a loan.
- **Treasurer dashboard:** group totals, record contributions (deposits), approve/reject loan
  requests, record loan repayments, search members by name or ID.
- **Registration forms** for Members and Treasurers, with telephone details:
  - phone number (checked and saved in international form, e.g. `0772 123 456` → `+256772123456`),
    optional alternative phone, required password-recovery email, and one account per phone number
  - Members also give village/address and **next of kin** (name + phone)
  - Treasurers need the authorisation code
- **Communication:** the Treasurer sees every member's phone as a tap-to-call link and a
  **WhatsApp** button (loan requests, contributions, repayments, search), and can search members
  **by phone**. Members see the Treasurer's contacts under *My Profile*.
- **My Profile** tab for everyone to update their own phone numbers, email, address and next of kin.
- Members and treasurers can change their password while signed in or reset it using a single-use,
  30-minute link sent to their account email. Existing accounts must add a valid email in My Profile.
- Login / Create Account, 3-strikes login lockout, passwords stored only as SHA-256 hashes.
- No database: records live in memory in `DataStore` (ArrayLists), also saved to `sacco_data.ser`
  so data survives restarts on your own computer.

## OOP concepts kept from the desktop version
| Concept | Where |
|---|---|
| Abstraction | `Payable` interface |
| Inheritance | `Member`, `Treasurer` extend abstract `User` |
| Polymorphism (overriding) | `dashboardPath()` in `Member` / `Treasurer` |
| Polymorphism (overloading) | `Treasurer.searchMember(String)` / `searchMember(int)` |
| Encapsulation | `Contribution.setAmount`, `Loan.setBalanceRemaining` |

## Run on your computer
Needs Java 17+ and Maven.
```bash
./build.sh
# or manually:
mvn package && java -jar target/saccotracker.jar
```
Open http://localhost:8080

**First login:** Treasurer `T001` / `treasurer123`. Members create their own account
(IDs start at `M201`). New Treasurer accounts need the code `SACCO2026`.

## Deploy free on Render.com
1. Push this folder to a GitHub repository.
2. On https://render.com → **New +** → **Blueprint** → connect the repo (Render reads `render.yaml`).
   Or **New + → Web Service**, Language **Docker**, plan **Free**.
3. Wait for the build. You get a link like `https://saccotracker.onrender.com`.
4. In Render → your service → **Environment**, read the generated values:
   - `DEFAULT_TREASURER_PASSWORD` = password for `T001` (use this instead of the demo password)
   - `DEFAULT_TREASURER_EMAIL` = recovery email for `T001`
   - `TREASURER_CODE` = code for registering new Treasurers
   - `SMTP_HOST`, `SMTP_PORT` (usually `587`), `SMTP_USERNAME`, and `SMTP_PASSWORD`
   - `SMTP_FROM_EMAIL` and optionally `SMTP_FROM_NAME`
   - `APP_BASE_URL` = the public app URL, e.g. `https://saccotracker.onrender.com`

Password reset uses SMTP with STARTTLS. `SMTP_USERNAME` and `SMTP_PASSWORD` must either both
be set or both be omitted. Configure mail credentials as private service environment variables;
never commit them to the repository.

> **Free-tier notes:** the site sleeps after ~15 minutes without visitors (first open takes
> ~30 s). With no database, **data resets whenever the service restarts or redeploys.** Fine for a
> class demo; for real records add a database or a paid persistent disk.

## Project layout
```
src/saccotracker/
  Main.java      web server, routing, sessions
  Views.java     all HTML pages (Bootstrap)
  User, Member, Treasurer, Contribution, Loan, Payable, DataStore   (model)
  Util.java      money formatting, amount parsing, HTML escaping
Dockerfile, render.yaml    deployment
```
