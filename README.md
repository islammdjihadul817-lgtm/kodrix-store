# KODRIX Store

Mini apps you can install from the **Explore** tab in KODRIX.

Every app is a complete Android project (Java + XML, Material 3, Inter font, light and dark mode)
that builds offline on the phone.

| App | What it does |
|---|---|
| Calculator | Basic and scientific calculator with live results and history |
| Unit Converter | Eight categories, swap, copy, every unit at once |
| Todo Manager | Tasks with priority, due dates, filters and progress |
| Notes | Colorful notes with folders, favorites, search and share |
| Focus Timer | Pomodoro timer with notifications, streaks and a weekly chart |
| Habit Tracker | Daily habits with streaks and a 16-week heatmap |
| Expense Tracker | Monthly income and expenses, budget, donut chart, CSV export |
| Color Studio | Color picker, harmonies, contrast checker, palette generator |
| Inventory Manager | Stock tracking with low-stock alerts, history and CSV export |
| Mini POS | Cart, cash and change, receipts and daily sales |
| Invoice Maker | Invoices with tax and discount, customers, PDF sharing |
| Font Generator | 32 fancy Unicode text styles to copy |
| Bio Generator | Social bios matched to each platform's character limit |
| Currency Converter | Live rates for 38 currencies, works offline with the last rates |
| Wallpapers | 60 code-drawn wallpapers, set on home or lock screen |
| QR Scanner | Scan and create QR codes and barcodes, with history (needs internet for the first build) |

- `index.json` is the catalog KODRIX reads.
- `apps/` holds the source of each app.
- `downloads/` holds the zip KODRIX installs.

The Inter font is used under the SIL Open Font License (see each app's `assets/INTER_LICENSE.txt`).

## Publish your app

Anyone can publish a project from KODRIX: **Dashboard → ⋮ on a project → Publish to Explore**.
KODRIX sends it here as a pull request (`submissions/<you>-<app>.json`, the zip, the icon and screenshots).
A check runs on every request; after the KODRIX team merges it, `index.json` is rebuilt automatically
and the app appears in Explore under your GitHub name.
